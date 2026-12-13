package com.example.data.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VaultGateState {
  NEEDS_SETUP,
  LOCKED,
  UNLOCKED,
}

class VaultSessionManager(
  private val authRepository: VaultAuthRepository,
  private val clock: () -> Long = { System.currentTimeMillis() },
) {
  private val _gateState =
    MutableStateFlow(
      if (authRepository.isConfigured.value) VaultGateState.LOCKED else VaultGateState.NEEDS_SETUP
    )
  val gateState: StateFlow<VaultGateState> = _gateState.asStateFlow()

  private val _isDocumentsUnlocked = MutableStateFlow(false)
  val isDocumentsUnlocked: StateFlow<Boolean> = _isDocumentsUnlocked.asStateFlow()

  private var unlockedMasterKey: ByteArray? = null
  private var lastInteractionMillis: Long = clock()
  private var backgroundedAtMillis: Long? = null
  @Volatile private var externalPickerActiveSinceMillis: Long? = null

  fun unlockWithKey(masterKey: ByteArray) {
    unlockedMasterKey?.let { VaultCryptoEngine.wipe(it) }
    unlockedMasterKey = masterKey.copyOf()
    VaultCryptoEngine.wipe(masterKey)
    _isDocumentsUnlocked.value = false
    lastInteractionMillis = clock()
    backgroundedAtMillis = null
    externalPickerActiveSinceMillis = null
    _gateState.value = VaultGateState.UNLOCKED
  }

  fun getMasterKeyCopy(): ByteArray? = unlockedMasterKey?.copyOf()

  fun unlockDocumentsSection() {
    if (_gateState.value == VaultGateState.UNLOCKED && unlockedMasterKey != null) {
      _isDocumentsUnlocked.value = true
    }
  }

  fun lockDocumentsSection() {
    _isDocumentsUnlocked.value = false
  }

  fun lock() {
    _isDocumentsUnlocked.value = false
    unlockedMasterKey?.let { VaultCryptoEngine.wipe(it) }
    unlockedMasterKey = null
    backgroundedAtMillis = null
    externalPickerActiveSinceMillis = null
    _gateState.value =
      if (authRepository.isConfigured.value) VaultGateState.LOCKED else VaultGateState.NEEDS_SETUP
  }

  fun beginExternalPicker() {
    if (_gateState.value == VaultGateState.UNLOCKED) {
      val now = clock()
      externalPickerActiveSinceMillis = now
      lastInteractionMillis = now
    }
  }

  fun endExternalPicker() {
    externalPickerActiveSinceMillis = null
    backgroundedAtMillis = null
    if (_gateState.value == VaultGateState.UNLOCKED) {
      lastInteractionMillis = clock()
    }
  }

  private fun isWithinExternalPickerGrace(now: Long): Boolean {
    val startedAt = externalPickerActiveSinceMillis ?: return false
    return (now - startedAt) in 0L until EXTERNAL_PICKER_GRACE_MS
  }

  fun recordUserInteraction() {
    if (_gateState.value == VaultGateState.UNLOCKED) {
      lastInteractionMillis = clock()
    }
  }

  fun onAppBackgrounded() {
    if (_gateState.value == VaultGateState.UNLOCKED) {
      val now = clock()
      if (!isWithinExternalPickerGrace(now)) {
        backgroundedAtMillis = now
      }
    }
  }

  fun onAppForegrounded() {
    if (_gateState.value != VaultGateState.UNLOCKED) return
    val now = clock()
    if (isWithinExternalPickerGrace(now)) {
      backgroundedAtMillis = null
      lastInteractionMillis = now
      return
    }
    val bgAt = backgroundedAtMillis
    backgroundedAtMillis = null
    if (bgAt != null && authRepository.autoLockEnabled.value) {
      val elapsed = now - bgAt
      val timeoutMs = authRepository.autoLockTimeoutSeconds.value * 1_000L
      if (elapsed >= timeoutMs) {
        lock()
        return
      }
    }
    checkInactivityTimeout()
  }

  fun checkInactivityTimeout() {
    if (_gateState.value != VaultGateState.UNLOCKED) return
    if (!authRepository.autoLockEnabled.value) return
    val now = clock()
    if (isWithinExternalPickerGrace(now)) return
    val timeoutMs = authRepository.autoLockTimeoutSeconds.value * 1_000L
    if ((now - lastInteractionMillis) >= timeoutMs) {
      lock()
    }
  }

  private companion object {
    const val EXTERNAL_PICKER_GRACE_MS = 10 * 60 * 1_000L
  }
}
