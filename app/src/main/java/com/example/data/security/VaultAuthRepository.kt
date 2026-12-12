package com.example.data.security

import android.content.Context
import android.content.SharedPreferences
import com.example.data.security.VaultCryptoEngine.hexToByteArray
import com.example.data.security.VaultCryptoEngine.toHexString
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.crypto.Cipher

sealed interface AuthUnlockResult {
  data class Success(val masterKey: ByteArray) : AuthUnlockResult
  data class Failed(val failedAttempts: Int) : AuthUnlockResult
  data class LockedOut(val remainingSeconds: Long, val failedAttempts: Int) : AuthUnlockResult
  data object KeystoreLost : AuthUnlockResult
}

interface AuthStorage {
  fun getString(key: String): String?
  fun putString(key: String, value: String?)
  fun getInt(key: String, default: Int): Int
  fun putInt(key: String, value: Int)
  fun getLong(key: String, default: Long): Long
  fun putLong(key: String, value: Long)
  fun getBoolean(key: String, default: Boolean): Boolean
  fun putBoolean(key: String, value: Boolean)
  fun clearAll()
}

class SharedPrefsAuthStorage(context: Context) : AuthStorage {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences("vault_auth_store", Context.MODE_PRIVATE)

  override fun getString(key: String): String? = prefs.getString(key, null)

  override fun putString(key: String, value: String?) {
    prefs.edit().apply {
      if (value == null) remove(key) else putString(key, value)
    }.apply()
  }

  override fun getInt(key: String, default: Int): Int = prefs.getInt(key, default)

  override fun putInt(key: String, value: Int) {
    prefs.edit().putInt(key, value).apply()
  }

  override fun getLong(key: String, default: Long): Long = prefs.getLong(key, default)

  override fun putLong(key: String, value: Long) {
    prefs.edit().putLong(key, value).apply()
  }

  override fun getBoolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)

  override fun putBoolean(key: String, value: Boolean) {
    prefs.edit().putBoolean(key, value).apply()
  }

  override fun clearAll() {
    prefs.edit().clear().apply()
  }
}

class InMemoryAuthStorage : AuthStorage {
  private val map = mutableMapOf<String, Any?>()

  override fun getString(key: String): String? = map[key] as? String

  override fun putString(key: String, value: String?) {
    if (value == null) map.remove(key) else map[key] = value
  }

  override fun getInt(key: String, default: Int): Int = (map[key] as? Int) ?: default

  override fun putInt(key: String, value: Int) {
    map[key] = value
  }

  override fun getLong(key: String, default: Long): Long = (map[key] as? Long) ?: default

  override fun putLong(key: String, value: Long) {
    map[key] = value
  }

  override fun getBoolean(key: String, default: Boolean): Boolean = (map[key] as? Boolean) ?: default

  override fun putBoolean(key: String, value: Boolean) {
    map[key] = value
  }

  override fun clearAll() {
    map.clear()
  }
}

class VaultAuthRepository(
  private val storage: AuthStorage,
  private val biometricKeyManager: BiometricKeyManager? = null,
  private val keySealProvider: KeySealProvider = PassthroughKeySealProvider(),
  private val pbkdf2Iterations: Int = VaultCryptoEngine.DEFAULT_PBKDF2_ITERATIONS,
  private val clock: () -> Long = { System.currentTimeMillis() },
  private val cryptoDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
  private val _isConfigured = MutableStateFlow(readIsConfigured())
  val isConfigured: StateFlow<Boolean> = _isConfigured.asStateFlow()

  private val _isPatternEnabled = MutableStateFlow(readIsPatternEnabled())
  val isPatternEnabled: StateFlow<Boolean> = _isPatternEnabled.asStateFlow()

  private val _isBiometricEnabled = MutableStateFlow(readIsBiometricEnabled())
  val isBiometricEnabled: StateFlow<Boolean> = _isBiometricEnabled.asStateFlow()

  private val _hasRecoveryCode = MutableStateFlow(readHasRecoveryCode())
  val hasRecoveryCode: StateFlow<Boolean> = _hasRecoveryCode.asStateFlow()

  private val _isKeystoreSealBroken = MutableStateFlow(readIsKeystoreSealBroken())
  val isKeystoreSealBroken: StateFlow<Boolean> = _isKeystoreSealBroken.asStateFlow()

  private val _autoLockEnabled = MutableStateFlow(storage.getBoolean(KEY_AUTOLOCK_ENABLED, true))
  val autoLockEnabled: StateFlow<Boolean> = _autoLockEnabled.asStateFlow()

  private val _autoLockTimeoutSeconds =
    MutableStateFlow(storage.getInt(KEY_AUTOLOCK_TIMEOUT_SEC, 60))
  val autoLockTimeoutSeconds: StateFlow<Int> = _autoLockTimeoutSeconds.asStateFlow()

  private val _failedAttempts = MutableStateFlow(storage.getInt(KEY_FAILED_ATTEMPTS, 0))
  val failedAttempts: StateFlow<Int> = _failedAttempts.asStateFlow()

  private val _lockoutUntilMillis = MutableStateFlow(storage.getLong(KEY_LOCKOUT_UNTIL_MS, 0L))
  val lockoutUntilMillis: StateFlow<Long> = _lockoutUntilMillis.asStateFlow()

  fun isStrongBiometricAvailable(): Boolean =
    biometricKeyManager?.isStrongBiometricAvailable() == true

  fun checkKeystoreIntegrity(): Boolean {
    if (!readIsConfigured()) {
      _isKeystoreSealBroken.value = false
      return true
    }
    val sealedFlag = storage.getBoolean(KEY_PIN_KEYSTORE_SEALED, false)
    val intact = !sealedFlag || keySealProvider.hasSealKey()
    _isKeystoreSealBroken.value = !intact
    return intact
  }

  fun remainingLockoutSeconds(): Long {
    val now = clock()
    val until = _lockoutUntilMillis.value
    if (until <= now) return 0L
    val clampedRemainingMs = (until - now).coerceAtMost(MAX_LOCKOUT_SECONDS * 1_000L)
    return ((clampedRemainingMs + 999L) / 1_000L).coerceAtLeast(1L)
  }

  suspend fun setupInitialAuth(
    pin: CharArray,
    patternNodes: List<Int>? = null,
  ): ByteArray =
    withContext(cryptoDispatcher) {
      val masterKey = VaultCryptoEngine.generateMasterKey()
      completeInitialSetup(
        masterKey = masterKey,
        pin = pin,
        patternNodes = patternNodes,
        biometricBlob = null,
      )
      masterKey
    }

  suspend fun completeInitialSetup(
    masterKey: ByteArray,
    pin: CharArray,
    patternNodes: List<Int>? = null,
    biometricBlob: WrappedKeyBlob? = null,
    recoveryCodeToSave: String? = null,
  ) =
    withContext(cryptoDispatcher) {
      savePinSlot(masterKey = masterKey, pin = pin)
      if (!patternNodes.isNullOrEmpty() && patternNodes.size >= 4) {
        savePatternSlot(masterKey = masterKey, nodes = patternNodes)
      } else {
        clearPatternSlot()
      }
      if (biometricBlob != null) {
        storage.putString(KEY_BIO_WRAPPED_DEK, biometricBlob.ciphertextHex)
        storage.putString(KEY_BIO_IV, biometricBlob.ivHex)
        storage.putBoolean(KEY_BIO_ENABLED, true)
        _isBiometricEnabled.value = true
      } else {
        disableBiometric()
      }
      if (!recoveryCodeToSave.isNullOrBlank()) {
        saveRecoverySlot(masterKey = masterKey, recoveryCode = recoveryCodeToSave)
      }
      resetFailures()
      _isKeystoreSealBroken.value = false
      storage.putBoolean(KEY_CONFIGURED, true)
      _isConfigured.value = true
    }

  suspend fun verifyPinAndUnwrap(pin: CharArray): AuthUnlockResult =
    withContext(cryptoDispatcher) {
      val lockedSeconds = remainingLockoutSeconds()
      if (lockedSeconds > 0L) {
        VaultCryptoEngine.wipe(pin)
        return@withContext AuthUnlockResult.LockedOut(lockedSeconds, _failedAttempts.value)
      }

      val saltHex = storage.getString(KEY_PIN_SALT)
      val cipherHex = storage.getString(KEY_PIN_WRAPPED_DEK)
      val ivHex = storage.getString(KEY_PIN_IV)
      if (saltHex == null || cipherHex == null || ivHex == null) {
        VaultCryptoEngine.wipe(pin)
        return@withContext AuthUnlockResult.Failed(_failedAttempts.value)
      }

      val storedBlob = WrappedKeyBlob(cipherHex, ivHex)
      val innerBlob =
        if (storage.getBoolean(KEY_PIN_KEYSTORE_SEALED, false)) {
          when (val unsealed = keySealProvider.unsealBlob(storedBlob, AAD_PIN_SLOT)) {
            is KeySealResult.Success -> unsealed.blob
            KeySealResult.KeyLostOrCorrupted -> {
              VaultCryptoEngine.wipe(pin)
              _isKeystoreSealBroken.value = true
              return@withContext AuthUnlockResult.KeystoreLost
            }
          }
        } else {
          storedBlob
        }

      val salt = saltHex.hexToByteArray()
      val kek = VaultCryptoEngine.deriveKeyFromSecret(pin, salt, pbkdf2Iterations)
      VaultCryptoEngine.wipe(pin)
      return@withContext try {
        val unwrapped =
          VaultCryptoEngine.unwrapMasterKey(innerBlob, kek, AAD_PIN_SLOT.toByteArray())
            ?: VaultCryptoEngine.unwrapMasterKey(innerBlob, kek, null)
        if (unwrapped != null) {
          resetFailures()
          _isKeystoreSealBroken.value = false
          AuthUnlockResult.Success(unwrapped)
        } else {
          registerFailure()
        }
      } finally {
        VaultCryptoEngine.wipe(kek, salt)
      }
    }

  suspend fun verifyPatternAndUnwrap(nodes: List<Int>): AuthUnlockResult =
    withContext(cryptoDispatcher) {
      val lockedSeconds = remainingLockoutSeconds()
      if (lockedSeconds > 0L) {
        return@withContext AuthUnlockResult.LockedOut(lockedSeconds, _failedAttempts.value)
      }

      val saltHex = storage.getString(KEY_PATTERN_SALT)
      val cipherHex = storage.getString(KEY_PATTERN_WRAPPED_DEK)
      val ivHex = storage.getString(KEY_PATTERN_IV)
      if (saltHex == null || cipherHex == null || ivHex == null) {
        return@withContext AuthUnlockResult.Failed(_failedAttempts.value)
      }

      val storedBlob = WrappedKeyBlob(cipherHex, ivHex)
      val innerBlob =
        if (storage.getBoolean(KEY_PATTERN_KEYSTORE_SEALED, false)) {
          when (val unsealed = keySealProvider.unsealBlob(storedBlob, AAD_PATTERN_SLOT)) {
            is KeySealResult.Success -> unsealed.blob
            KeySealResult.KeyLostOrCorrupted -> {
              _isKeystoreSealBroken.value = true
              return@withContext AuthUnlockResult.KeystoreLost
            }
          }
        } else {
          storedBlob
        }

      val salt = saltHex.hexToByteArray()
      val patternChars = VaultCryptoEngine.serializePattern(nodes)
      val kek = VaultCryptoEngine.deriveKeyFromSecret(patternChars, salt, pbkdf2Iterations)
      VaultCryptoEngine.wipe(patternChars)
      return@withContext try {
        val unwrapped =
          VaultCryptoEngine.unwrapMasterKey(innerBlob, kek, AAD_PATTERN_SLOT.toByteArray())
            ?: VaultCryptoEngine.unwrapMasterKey(innerBlob, kek, null)
        if (unwrapped != null) {
          resetFailures()
          _isKeystoreSealBroken.value = false
          AuthUnlockResult.Success(unwrapped)
        } else {
          registerFailure()
        }
      } finally {
        VaultCryptoEngine.wipe(kek, salt)
      }
    }

  suspend fun generateAndSaveRecoveryCode(masterKey: ByteArray): String =
    withContext(cryptoDispatcher) {
      val code = VaultCryptoEngine.generateRecoveryCode()
      saveRecoverySlot(masterKey = masterKey, recoveryCode = code)
      code
    }

  suspend fun recoverWithRecoveryCode(
    recoveryCode: String,
    newPin: CharArray,
  ): AuthUnlockResult =
    withContext(cryptoDispatcher) {
      if (newPin.size < 4) {
        VaultCryptoEngine.wipe(newPin)
        return@withContext AuthUnlockResult.Failed(_failedAttempts.value)
      }
      val lockedSeconds = remainingLockoutSeconds()
      if (lockedSeconds > 0L) {
        VaultCryptoEngine.wipe(newPin)
        return@withContext AuthUnlockResult.LockedOut(lockedSeconds, _failedAttempts.value)
      }

      val saltHex = storage.getString(KEY_RECOVERY_SALT)
      val cipherHex = storage.getString(KEY_RECOVERY_WRAPPED_DEK)
      val ivHex = storage.getString(KEY_RECOVERY_IV)
      if (saltHex == null || cipherHex == null || ivHex == null) {
        VaultCryptoEngine.wipe(newPin)
        return@withContext AuthUnlockResult.Failed(_failedAttempts.value)
      }

      val normalized = VaultCryptoEngine.normalizeRecoveryCode(recoveryCode)
      if (normalized.isEmpty()) {
        VaultCryptoEngine.wipe(newPin)
        return@withContext registerFailure()
      }
      val salt = saltHex.hexToByteArray()
      val kek = VaultCryptoEngine.deriveKeyFromSecret(normalized, salt, pbkdf2Iterations)
      VaultCryptoEngine.wipe(normalized)

      return@withContext try {
        val masterKey =
          VaultCryptoEngine.unwrapMasterKey(
            WrappedKeyBlob(cipherHex, ivHex),
            kek,
            AAD_RECOVERY_SLOT.toByteArray(),
          )
        if (masterKey != null) {
          keySealProvider.resetSealKey()
          disableBiometric()
          clearPatternSlot()
          savePinSlot(masterKey = masterKey, pin = newPin)
          resetFailures()
          _isKeystoreSealBroken.value = false
          storage.putBoolean(KEY_CONFIGURED, true)
          _isConfigured.value = true
          AuthUnlockResult.Success(masterKey)
        } else {
          VaultCryptoEngine.wipe(newPin)
          registerFailure()
        }
      } finally {
        VaultCryptoEngine.wipe(kek, salt)
      }
    }

  fun createBiometricEnrollCipher(): Cipher? = biometricKeyManager?.createEnrollCipher()

  fun wrapPendingBiometricKey(masterKey: ByteArray, authenticatedCipher: Cipher): WrappedKeyBlob? {
    val manager = biometricKeyManager ?: return null
    return runCatching {
      manager.wrapWithAuthenticatedCipher(masterKey, authenticatedCipher)
    }.getOrNull()
  }

  fun enrollBiometricWithCipher(masterKey: ByteArray, authenticatedCipher: Cipher): Boolean {
    val manager = biometricKeyManager ?: return false
    return runCatching {
      val wrapped = manager.wrapWithAuthenticatedCipher(masterKey, authenticatedCipher)
      storage.putString(KEY_BIO_WRAPPED_DEK, wrapped.ciphertextHex)
      storage.putString(KEY_BIO_IV, wrapped.ivHex)
      storage.putBoolean(KEY_BIO_ENABLED, true)
      _isBiometricEnabled.value = true
      true
    }.getOrDefault(false)
  }

  fun createBiometricUnlockCipher(): Cipher? {
    val manager = biometricKeyManager ?: return null
    val ivHex = storage.getString(KEY_BIO_IV) ?: return null
    val cipher = manager.createUnlockCipher(ivHex)
    if (cipher == null) {
      disableBiometric()
    }
    return cipher
  }

  fun unlockWithBiometricCipher(authenticatedCipher: Cipher): AuthUnlockResult {
    val lockedSeconds = remainingLockoutSeconds()
    if (lockedSeconds > 0L) {
      return AuthUnlockResult.LockedOut(lockedSeconds, _failedAttempts.value)
    }
    val manager = biometricKeyManager ?: return AuthUnlockResult.Failed(_failedAttempts.value)
    val cipherHex = storage.getString(KEY_BIO_WRAPPED_DEK)
    val ivHex = storage.getString(KEY_BIO_IV)
    if (cipherHex == null || ivHex == null) {
      return AuthUnlockResult.Failed(_failedAttempts.value)
    }
    val unwrapped =
      manager.unwrapWithAuthenticatedCipher(
        WrappedKeyBlob(cipherHex, ivHex),
        authenticatedCipher,
      )
    return if (unwrapped != null) {
      resetFailures()
      AuthUnlockResult.Success(unwrapped)
    } else {
      AuthUnlockResult.Failed(_failedAttempts.value)
    }
  }

  fun disableBiometric() {
    biometricKeyManager?.deleteBiometricKey()
    storage.putString(KEY_BIO_WRAPPED_DEK, null)
    storage.putString(KEY_BIO_IV, null)
    storage.putBoolean(KEY_BIO_ENABLED, false)
    _isBiometricEnabled.value = false
  }

  suspend fun changePin(currentMasterKey: ByteArray, newPin: CharArray): Boolean =
    withContext(cryptoDispatcher) {
      if (newPin.size < 4) {
        VaultCryptoEngine.wipe(newPin)
        return@withContext false
      }
      savePinSlot(masterKey = currentMasterKey, pin = newPin)
      true
    }

  suspend fun setOrChangePattern(currentMasterKey: ByteArray, nodes: List<Int>): Boolean =
    withContext(cryptoDispatcher) {
      if (nodes.size < 4) return@withContext false
      savePatternSlot(masterKey = currentMasterKey, nodes = nodes)
      true
    }

  fun disablePattern() {
    clearPatternSlot()
  }

  fun setAutoLock(enabled: Boolean, timeoutSeconds: Int = _autoLockTimeoutSeconds.value) {
    storage.putBoolean(KEY_AUTOLOCK_ENABLED, enabled)
    storage.putInt(KEY_AUTOLOCK_TIMEOUT_SEC, timeoutSeconds)
    _autoLockEnabled.value = enabled
    _autoLockTimeoutSeconds.value = timeoutSeconds
  }

  fun resetAllAuthAndKeys() {
    biometricKeyManager?.deleteBiometricKey()
    keySealProvider.resetSealKey()
    storage.clearAll()
    _isConfigured.value = false
    _isPatternEnabled.value = false
    _isBiometricEnabled.value = false
    _hasRecoveryCode.value = false
    _isKeystoreSealBroken.value = false
    _autoLockEnabled.value = true
    _autoLockTimeoutSeconds.value = 60
    _failedAttempts.value = 0
    _lockoutUntilMillis.value = 0L
  }

  private fun savePinSlot(masterKey: ByteArray, pin: CharArray) {
    val salt = VaultCryptoEngine.generateSalt()
    val kek = VaultCryptoEngine.deriveKeyFromSecret(pin, salt, pbkdf2Iterations)
    VaultCryptoEngine.wipe(pin)
    try {
      val inner = VaultCryptoEngine.wrapMasterKey(masterKey, kek, AAD_PIN_SLOT.toByteArray())
      val sealed = keySealProvider.sealBlob(inner, AAD_PIN_SLOT)
      val blobToStore = sealed ?: inner
      storage.putString(KEY_PIN_SALT, salt.toHexString())
      storage.putString(KEY_PIN_WRAPPED_DEK, blobToStore.ciphertextHex)
      storage.putString(KEY_PIN_IV, blobToStore.ivHex)
      storage.putBoolean(KEY_PIN_KEYSTORE_SEALED, sealed != null)
    } finally {
      VaultCryptoEngine.wipe(kek, salt)
    }
  }

  private fun savePatternSlot(masterKey: ByteArray, nodes: List<Int>) {
    val salt = VaultCryptoEngine.generateSalt()
    val patternChars = VaultCryptoEngine.serializePattern(nodes)
    val kek = VaultCryptoEngine.deriveKeyFromSecret(patternChars, salt, pbkdf2Iterations)
    VaultCryptoEngine.wipe(patternChars)
    try {
      val inner = VaultCryptoEngine.wrapMasterKey(masterKey, kek, AAD_PATTERN_SLOT.toByteArray())
      val sealed = keySealProvider.sealBlob(inner, AAD_PATTERN_SLOT)
      val blobToStore = sealed ?: inner
      storage.putString(KEY_PATTERN_SALT, salt.toHexString())
      storage.putString(KEY_PATTERN_WRAPPED_DEK, blobToStore.ciphertextHex)
      storage.putString(KEY_PATTERN_IV, blobToStore.ivHex)
      storage.putBoolean(KEY_PATTERN_KEYSTORE_SEALED, sealed != null)
      _isPatternEnabled.value = true
    } finally {
      VaultCryptoEngine.wipe(kek, salt)
    }
  }

  private fun saveRecoverySlot(masterKey: ByteArray, recoveryCode: String) {
    val salt = VaultCryptoEngine.generateSalt()
    val normalized = VaultCryptoEngine.normalizeRecoveryCode(recoveryCode)
    val kek = VaultCryptoEngine.deriveKeyFromSecret(normalized, salt, pbkdf2Iterations)
    VaultCryptoEngine.wipe(normalized)
    try {
      // Recovery slot is wrapped directly with the offline 120-bit recovery key (not tied to device Keystore)
      // so it survives AndroidKeyStore reset/loss on the device.
      val wrapped = VaultCryptoEngine.wrapMasterKey(masterKey, kek, AAD_RECOVERY_SLOT.toByteArray())
      storage.putString(KEY_RECOVERY_SALT, salt.toHexString())
      storage.putString(KEY_RECOVERY_WRAPPED_DEK, wrapped.ciphertextHex)
      storage.putString(KEY_RECOVERY_IV, wrapped.ivHex)
      storage.putBoolean(KEY_RECOVERY_CONFIGURED, true)
      _hasRecoveryCode.value = true
    } finally {
      VaultCryptoEngine.wipe(kek, salt)
    }
  }

  private fun clearPatternSlot() {
    storage.putString(KEY_PATTERN_SALT, null)
    storage.putString(KEY_PATTERN_WRAPPED_DEK, null)
    storage.putString(KEY_PATTERN_IV, null)
    storage.putBoolean(KEY_PATTERN_KEYSTORE_SEALED, false)
    _isPatternEnabled.value = false
  }

  private fun registerFailure(): AuthUnlockResult {
    val nextAttempts = _failedAttempts.value + 1
    storage.putInt(KEY_FAILED_ATTEMPTS, nextAttempts)
    _failedAttempts.value = nextAttempts

    val delaySeconds = progressiveDelaySecondsForAttempts(nextAttempts)
    return if (delaySeconds > 0L) {
      val until = clock() + delaySeconds * 1_000L
      storage.putLong(KEY_LOCKOUT_UNTIL_MS, until)
      _lockoutUntilMillis.value = until
      AuthUnlockResult.LockedOut(delaySeconds, nextAttempts)
    } else {
      AuthUnlockResult.Failed(nextAttempts)
    }
  }

  private fun resetFailures() {
    storage.putInt(KEY_FAILED_ATTEMPTS, 0)
    storage.putLong(KEY_LOCKOUT_UNTIL_MS, 0L)
    _failedAttempts.value = 0
    _lockoutUntilMillis.value = 0L
  }

  private fun readIsConfigured(): Boolean =
    storage.getBoolean(KEY_CONFIGURED, false) &&
      storage.getString(KEY_PIN_WRAPPED_DEK) != null

  private fun readIsPatternEnabled(): Boolean =
    storage.getString(KEY_PATTERN_WRAPPED_DEK) != null

  private fun readIsBiometricEnabled(): Boolean =
    storage.getBoolean(KEY_BIO_ENABLED, false) &&
      storage.getString(KEY_BIO_WRAPPED_DEK) != null

  private fun readHasRecoveryCode(): Boolean =
    storage.getBoolean(KEY_RECOVERY_CONFIGURED, false) &&
      storage.getString(KEY_RECOVERY_WRAPPED_DEK) != null

  private fun readIsKeystoreSealBroken(): Boolean =
    readIsConfigured() &&
      storage.getBoolean(KEY_PIN_KEYSTORE_SEALED, false) &&
      !keySealProvider.hasSealKey()

  companion object {
    const val MAX_LOCKOUT_SECONDS = 300L

    fun progressiveDelaySecondsForAttempts(attempts: Int): Long =
      when {
        attempts < 3 -> 0L
        attempts == 3 -> 10L
        attempts == 4 -> 30L
        attempts == 5 -> 60L
        attempts == 6 -> 120L
        else -> MAX_LOCKOUT_SECONDS
      }

    private const val AAD_PIN_SLOT = "vault_slot_pin_v1"
    private const val AAD_PATTERN_SLOT = "vault_slot_pattern_v1"
    private const val AAD_RECOVERY_SLOT = "vault_slot_recovery_v1"

    private const val KEY_CONFIGURED = "auth_configured"
    private const val KEY_PIN_SALT = "pin_salt"
    private const val KEY_PIN_WRAPPED_DEK = "pin_wrapped_dek"
    private const val KEY_PIN_IV = "pin_iv"
    private const val KEY_PIN_KEYSTORE_SEALED = "pin_keystore_sealed"
    private const val KEY_PATTERN_SALT = "pattern_salt"
    private const val KEY_PATTERN_WRAPPED_DEK = "pattern_wrapped_dek"
    private const val KEY_PATTERN_IV = "pattern_iv"
    private const val KEY_PATTERN_KEYSTORE_SEALED = "pattern_keystore_sealed"
    private const val KEY_BIO_ENABLED = "bio_enabled"
    private const val KEY_BIO_WRAPPED_DEK = "bio_wrapped_dek"
    private const val KEY_BIO_IV = "bio_iv"
    private const val KEY_RECOVERY_CONFIGURED = "recovery_configured"
    private const val KEY_RECOVERY_SALT = "recovery_salt"
    private const val KEY_RECOVERY_WRAPPED_DEK = "recovery_wrapped_dek"
    private const val KEY_RECOVERY_IV = "recovery_iv"
    private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
    private const val KEY_LOCKOUT_UNTIL_MS = "lockout_until_ms"
    private const val KEY_AUTOLOCK_ENABLED = "autolock_enabled"
    private const val KEY_AUTOLOCK_TIMEOUT_SEC = "autolock_timeout_sec"
  }
}
