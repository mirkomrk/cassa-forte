package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.CredentialRepository
import com.example.data.documents.DocumentExpiryNotificationScheduler
import com.example.data.documents.DocumentRepository
import com.example.data.documents.NoOpDocumentExpiryNotificationScheduler
import com.example.data.security.AuthUnlockResult
import com.example.data.security.BackupDecryptResult
import com.example.data.security.RestoreMergeMode
import com.example.data.security.RestoredBackupEntry
import com.example.data.security.RestoredDocumentEntry
import com.example.data.security.RestoredWalletCardEntry
import com.example.data.security.VaultAuthRepository
import com.example.data.security.VaultBackupManager
import com.example.data.security.VaultCryptoEngine
import com.example.data.security.VaultSessionManager
import com.example.data.security.WrappedKeyBlob
import com.example.data.wallet.WalletRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.crypto.Cipher

enum class SetupStep {
  CREATE_PIN,
  CONFIRM_PIN,
  OPTIONAL_METHODS,
}

enum class PatternDrawStage {
  DRAW,
  CONFIRM,
}

enum class LockAuthMethod {
  PIN,
  PATTERN,
}

enum class KeyRecoveryStage {
  MENU,
  RECOVER_WITH_CODE,
  RESTORE_BACKUP_PASSWORD,
  RESTORE_BACKUP_NEW_PIN,
  CONFIRM_VAULT_RESET,
}

data class KeyRecoveryModalState(
  val stage: KeyRecoveryStage = KeyRecoveryStage.MENU,
  val recoveryCodeInput: String = "",
  val recoveryInvalidCharsWarning: String? = null,
  val backupPasswordInput: String = "",
  val newPinInput: String = "",
  val confirmPinInput: String = "",
  val errorRes: Int? = null,
  val errorArgString: String? = null,
  val errorArgInt: Int? = null,
  val isBusy: Boolean = false,
)

data class SetupUiState(
  val step: SetupStep = SetupStep.CREATE_PIN,
  val pinInput: String = "",
  val confirmPinInput: String = "",
  val errorRes: Int? = null,
  val isPatternConfigured: Boolean = false,
  val showPatternDialog: Boolean = false,
  val patternDrawStage: PatternDrawStage = PatternDrawStage.DRAW,
  val patternDialogErrorRes: Int? = null,
  val isBiometricAvailable: Boolean = false,
  val isBiometricEnrolled: Boolean = false,
  val biometricErrorText: String? = null,
  val recoveryCode: String? = null,
  val showRecoveryDialog: Boolean = false,
  val isBusy: Boolean = false,
)

data class LockUiState(
  val activeMethod: LockAuthMethod = LockAuthMethod.PIN,
  val pinInput: String = "",
  val errorRes: Int? = null,
  val errorMessageText: String? = null,
  val lockoutRemainingSeconds: Long = 0L,
  val isVerifying: Boolean = false,
  val isPatternEnabled: Boolean = false,
  val isBiometricEnabled: Boolean = false,
  val isStrongBiometricAvailable: Boolean = false,
  val isKeystoreSealBroken: Boolean = false,
  val hasRecoveryCode: Boolean = false,
  val recoveryModal: KeyRecoveryModalState? = null,
)

class AuthViewModel(
  private val authRepository: VaultAuthRepository,
  private val sessionManager: VaultSessionManager,
  private val credentialRepository: CredentialRepository? = null,
  private val backupManager: VaultBackupManager? = null,
  private val walletRepository: WalletRepository? = null,
  private val documentRepository: DocumentRepository? = null,
  private val documentNotificationScheduler: DocumentExpiryNotificationScheduler = NoOpDocumentExpiryNotificationScheduler,
) : ViewModel() {

  private val _setupState =
    MutableStateFlow(
      SetupUiState(isBiometricAvailable = authRepository.isStrongBiometricAvailable())
    )
  val setupState: StateFlow<SetupUiState> = _setupState.asStateFlow()

  private val _lockState = MutableStateFlow(buildInitialLockState())
  val lockState: StateFlow<LockUiState> = _lockState.asStateFlow()

  private var pendingMasterKey: ByteArray? = null
  private var pendingPinChars: CharArray? = null
  private var pendingPatternNodes: List<Int>? = null
  private var firstPatternNodes: List<Int>? = null
  private var pendingBiometricBlob: WrappedKeyBlob? = null
  private var pendingRecoveryCode: String? = null
  private var pendingRecoveryBackupUri: Uri? = null
  private var pendingRestoredEntries: List<RestoredBackupEntry>? = null
  private var pendingRestoredWalletEntries: List<RestoredWalletCardEntry>? = null
  private var pendingRestoredDocumentEntries: List<RestoredDocumentEntry>? = null
  private var lockoutTickerJob: Job? = null

  init {
    syncLockState()
  }

  private fun buildInitialLockState(): LockUiState {
    authRepository.checkKeystoreIntegrity()
    return LockUiState(
      isPatternEnabled = authRepository.isPatternEnabled.value,
      isBiometricEnabled = authRepository.isBiometricEnabled.value,
      isStrongBiometricAvailable = authRepository.isStrongBiometricAvailable(),
      isKeystoreSealBroken = authRepository.isKeystoreSealBroken.value,
      hasRecoveryCode = authRepository.hasRecoveryCode.value,
      lockoutRemainingSeconds = authRepository.remainingLockoutSeconds(),
    )
  }

  fun syncLockState() {
    authRepository.checkKeystoreIntegrity()
    val remaining = authRepository.remainingLockoutSeconds()
    _lockState.update {
      it.copy(
        activeMethod =
          if (it.activeMethod == LockAuthMethod.PATTERN && !authRepository.isPatternEnabled.value) {
            LockAuthMethod.PIN
          } else {
            it.activeMethod
          },
        pinInput = "",
        errorRes = null,
        errorMessageText = null,
        isVerifying = false,
        lockoutRemainingSeconds = remaining,
        isPatternEnabled = authRepository.isPatternEnabled.value,
        isBiometricEnabled = authRepository.isBiometricEnabled.value,
        isStrongBiometricAvailable = authRepository.isStrongBiometricAvailable(),
        isKeystoreSealBroken = authRepository.isKeystoreSealBroken.value,
        hasRecoveryCode = authRepository.hasRecoveryCode.value,
      )
    }
    if (remaining > 0L) {
      startLockoutTicker()
    } else {
      lockoutTickerJob?.cancel()
    }
  }

  // ---- Setup Flow ----

  fun onSetupPinDigit(digit: Char) {
    if (!digit.isDigit()) return
    _setupState.update { current ->
      when (current.step) {
        SetupStep.CREATE_PIN -> {
          if (current.pinInput.length >= MAX_PIN_LENGTH) current
          else current.copy(pinInput = current.pinInput + digit, errorRes = null)
        }
        SetupStep.CONFIRM_PIN -> {
          if (current.confirmPinInput.length >= MAX_PIN_LENGTH) current
          else current.copy(confirmPinInput = current.confirmPinInput + digit, errorRes = null)
        }
        SetupStep.OPTIONAL_METHODS -> current
      }
    }
  }

  fun onSetupPinBackspace() {
    _setupState.update { current ->
      when (current.step) {
        SetupStep.CREATE_PIN ->
          current.copy(pinInput = current.pinInput.dropLast(1), errorRes = null)
        SetupStep.CONFIRM_PIN ->
          current.copy(confirmPinInput = current.confirmPinInput.dropLast(1), errorRes = null)
        SetupStep.OPTIONAL_METHODS -> current
      }
    }
  }

  fun onSetupPinConfirmStep() {
    val current = _setupState.value
    when (current.step) {
      SetupStep.CREATE_PIN -> {
        if (current.pinInput.length < MIN_PIN_LENGTH) {
          _setupState.update { it.copy(errorRes = R.string.auth_setup_pin_too_short) }
          return
        }
        _setupState.update {
          it.copy(step = SetupStep.CONFIRM_PIN, confirmPinInput = "", errorRes = null)
        }
      }
      SetupStep.CONFIRM_PIN -> {
        if (current.confirmPinInput.length < MIN_PIN_LENGTH) {
          _setupState.update { it.copy(errorRes = R.string.auth_setup_pin_too_short) }
          return
        }
        if (current.confirmPinInput != current.pinInput) {
          _setupState.update {
            it.copy(confirmPinInput = "", errorRes = R.string.auth_setup_pin_mismatch)
          }
          return
        }
        wipePendingSetupSecrets()
        pendingMasterKey = VaultCryptoEngine.generateMasterKey()
        pendingPinChars = current.pinInput.toCharArray()
        _setupState.update {
          it.copy(
            step = SetupStep.OPTIONAL_METHODS,
            pinInput = "",
            confirmPinInput = "",
            errorRes = null,
            isBiometricAvailable = authRepository.isStrongBiometricAvailable(),
          )
        }
      }
      SetupStep.OPTIONAL_METHODS -> Unit
    }
  }

  fun onSetupStepBack() {
    val current = _setupState.value
    when (current.step) {
      SetupStep.CREATE_PIN -> Unit
      SetupStep.CONFIRM_PIN ->
        _setupState.update {
          it.copy(step = SetupStep.CREATE_PIN, confirmPinInput = "", errorRes = null)
        }
      SetupStep.OPTIONAL_METHODS -> {
        wipePendingSetupSecrets()
        authRepository.disableBiometric()
        _setupState.update {
          it.copy(
            step = SetupStep.CREATE_PIN,
            pinInput = "",
            confirmPinInput = "",
            errorRes = null,
            isPatternConfigured = false,
            isBiometricEnrolled = false,
            biometricErrorText = null,
            recoveryCode = null,
            showRecoveryDialog = false,
          )
        }
      }
    }
  }

  fun openSetupPatternDialog() {
    firstPatternNodes = null
    _setupState.update {
      it.copy(
        showPatternDialog = true,
        patternDrawStage = PatternDrawStage.DRAW,
        patternDialogErrorRes = null,
      )
    }
  }

  fun dismissSetupPatternDialog() {
    firstPatternNodes = null
    _setupState.update {
      it.copy(showPatternDialog = false, patternDialogErrorRes = null)
    }
  }

  fun onSetupPatternDrawn(nodes: List<Int>) {
    if (nodes.size < MIN_PATTERN_NODES) {
      _setupState.update { it.copy(patternDialogErrorRes = R.string.auth_error_pattern_short) }
      return
    }
    val current = _setupState.value
    when (current.patternDrawStage) {
      PatternDrawStage.DRAW -> {
        firstPatternNodes = nodes
        _setupState.update {
          it.copy(
            patternDrawStage = PatternDrawStage.CONFIRM,
            patternDialogErrorRes = null,
          )
        }
      }
      PatternDrawStage.CONFIRM -> {
        if (firstPatternNodes == nodes) {
          pendingPatternNodes = nodes
          firstPatternNodes = null
          _setupState.update {
            it.copy(
              showPatternDialog = false,
              isPatternConfigured = true,
              patternDialogErrorRes = null,
            )
          }
        } else {
          _setupState.update {
            it.copy(patternDialogErrorRes = R.string.auth_pattern_mismatch)
          }
        }
      }
    }
  }

  fun removeSetupPattern() {
    pendingPatternNodes = null
    _setupState.update { it.copy(isPatternConfigured = false) }
  }

  fun generateSetupRecoveryCode() {
    val code = pendingRecoveryCode ?: VaultCryptoEngine.generateRecoveryCode()
    pendingRecoveryCode = code
    _setupState.update { it.copy(recoveryCode = code, showRecoveryDialog = true) }
  }

  fun dismissSetupRecoveryDialog() {
    _setupState.update { it.copy(showRecoveryDialog = false) }
  }

  fun createSetupBiometricCipher(): Cipher? =
    if (pendingMasterKey != null) authRepository.createBiometricEnrollCipher() else null

  fun onSetupBiometricSuccess(cipher: Cipher) {
    val masterKey = pendingMasterKey ?: return
    val wrapped = authRepository.wrapPendingBiometricKey(masterKey, cipher)
    if (wrapped != null) {
      pendingBiometricBlob = wrapped
      _setupState.update {
        it.copy(isBiometricEnrolled = true, biometricErrorText = null)
      }
    } else {
      _setupState.update {
        it.copy(isBiometricEnrolled = false)
      }
    }
  }

  fun onSetupBiometricError(message: String?) {
    _setupState.update {
      it.copy(biometricErrorText = message?.takeIf { msg -> msg.isNotBlank() })
    }
  }

  fun removeSetupBiometric() {
    pendingBiometricBlob = null
    authRepository.disableBiometric()
    _setupState.update { it.copy(isBiometricEnrolled = false, biometricErrorText = null) }
  }

  fun completeSetup() {
    val masterKey = pendingMasterKey ?: return
    val pinChars = pendingPinChars ?: return
    if (_setupState.value.isBusy) return
    _setupState.update { it.copy(isBusy = true) }
    viewModelScope.launch {
      try {
        authRepository.completeInitialSetup(
          masterKey = masterKey,
          pin = pinChars,
          patternNodes = pendingPatternNodes,
          biometricBlob = pendingBiometricBlob,
          recoveryCodeToSave = pendingRecoveryCode,
        )
        pendingMasterKey = null
        pendingPinChars = null
        pendingPatternNodes = null
        pendingBiometricBlob = null
        pendingRecoveryCode = null
        _setupState.update {
          SetupUiState(isBiometricAvailable = authRepository.isStrongBiometricAvailable())
        }
        sessionManager.unlockWithKey(masterKey)
        syncLockState()
      } finally {
        _setupState.update { it.copy(isBusy = false) }
      }
    }
  }

  // ---- Lock Screen Flow ----

  fun onSelectLockMethod(method: LockAuthMethod) {
    if (method == LockAuthMethod.PATTERN && !authRepository.isPatternEnabled.value) return
    _lockState.update {
      it.copy(
        activeMethod = method,
        pinInput = "",
        errorRes = null,
        errorMessageText = null,
      )
    }
  }

  fun onLockPinDigit(digit: Char) {
    if (!digit.isDigit()) return
    if (_lockState.value.lockoutRemainingSeconds > 0L || _lockState.value.isVerifying) return
    _lockState.update { current ->
      if (current.pinInput.length >= MAX_PIN_LENGTH) current
      else current.copy(pinInput = current.pinInput + digit, errorRes = null, errorMessageText = null)
    }
  }

  fun onLockPinBackspace() {
    if (_lockState.value.lockoutRemainingSeconds > 0L || _lockState.value.isVerifying) return
    _lockState.update {
      it.copy(pinInput = it.pinInput.dropLast(1), errorRes = null, errorMessageText = null)
    }
  }

  fun submitLockPin() {
    val current = _lockState.value
    if (current.isVerifying) return
    val remaining = authRepository.remainingLockoutSeconds()
    if (remaining > 0L) {
      _lockState.update { it.copy(pinInput = "", lockoutRemainingSeconds = remaining) }
      startLockoutTicker()
      return
    }
    if (current.pinInput.length < MIN_PIN_LENGTH) {
      _lockState.update { it.copy(errorRes = R.string.auth_setup_pin_too_short) }
      return
    }
    val pinCopy = current.pinInput.toCharArray()
    _lockState.update {
      it.copy(isVerifying = true, pinInput = "", errorRes = null, errorMessageText = null)
    }
    viewModelScope.launch {
      val result = authRepository.verifyPinAndUnwrap(pinCopy)
      handleUnlockResult(result, failureErrorRes = R.string.auth_error_wrong_pin)
    }
  }

  fun submitLockPattern(nodes: List<Int>) {
    val current = _lockState.value
    if (current.isVerifying) return
    val remaining = authRepository.remainingLockoutSeconds()
    if (remaining > 0L) {
      _lockState.update { it.copy(lockoutRemainingSeconds = remaining) }
      startLockoutTicker()
      return
    }
    if (nodes.size < MIN_PATTERN_NODES) {
      _lockState.update { it.copy(errorRes = R.string.auth_error_pattern_short) }
      return
    }
    _lockState.update { it.copy(isVerifying = true, errorRes = null, errorMessageText = null) }
    viewModelScope.launch {
      val result = authRepository.verifyPatternAndUnwrap(nodes)
      handleUnlockResult(result, failureErrorRes = R.string.auth_error_wrong_pattern)
    }
  }

  fun createBiometricUnlockCipher(): Cipher? {
    val remaining = authRepository.remainingLockoutSeconds()
    if (remaining > 0L) {
      _lockState.update { it.copy(lockoutRemainingSeconds = remaining) }
      startLockoutTicker()
      return null
    }
    val cipher = authRepository.createBiometricUnlockCipher()
    if (cipher == null) {
      _lockState.update {
        it.copy(
          isBiometricEnabled = authRepository.isBiometricEnabled.value,
          errorRes = R.string.auth_error_biometric_failed,
        )
      }
    }
    return cipher
  }

  fun onBiometricUnlockSuccess(cipher: Cipher) {
    val result = authRepository.unlockWithBiometricCipher(cipher)
    handleUnlockResult(result, failureErrorRes = R.string.auth_error_biometric_failed)
  }

  fun onBiometricUnlockError(message: String?) {
    _lockState.update {
      it.copy(
        errorRes = if (message.isNullOrBlank()) R.string.auth_error_biometric_failed else null,
        errorMessageText = message?.takeIf { msg -> msg.isNotBlank() },
      )
    }
  }

  // ---- Key Loss & Recovery Flow ----

  fun openRecoveryModal() {
    pendingRecoveryBackupUri = null
    pendingRestoredEntries = null
    pendingRestoredWalletEntries = null
    pendingRestoredDocumentEntries = null
    _lockState.update {
      it.copy(recoveryModal = KeyRecoveryModalState(stage = KeyRecoveryStage.MENU))
    }
  }

  fun dismissRecoveryModal() {
    pendingRecoveryBackupUri = null
    pendingRestoredEntries = null
    pendingRestoredWalletEntries = null
    pendingRestoredDocumentEntries = null
    _lockState.update { it.copy(recoveryModal = null) }
  }

  fun selectRecoveryStage(stage: KeyRecoveryStage) {
    _lockState.update { current ->
      current.copy(
        recoveryModal = KeyRecoveryModalState(stage = stage)
      )
    }
  }

  fun onRecoveryCodeInputChange(value: String) {
    val invalidChars = VaultCryptoEngine.findInvalidRecoveryChars(value)
    _lockState.update { current ->
      current.copy(
        recoveryModal =
          current.recoveryModal?.copy(
            recoveryCodeInput = value,
            recoveryInvalidCharsWarning =
              invalidChars.takeIf { it.isNotEmpty() }?.joinToString(", "),
            errorRes = null,
            errorArgString = null,
            errorArgInt = null,
          )
      )
    }
  }

  fun onRecoveryNewPinChange(value: String) {
    val digitsOnly = value.filter { it.isDigit() }.take(MAX_PIN_LENGTH)
    _lockState.update { current ->
      current.copy(
        recoveryModal =
          current.recoveryModal?.copy(
            newPinInput = digitsOnly,
            errorRes = null,
            errorArgString = null,
            errorArgInt = null,
          )
      )
    }
  }

  fun onRecoveryConfirmPinChange(value: String) {
    val digitsOnly = value.filter { it.isDigit() }.take(MAX_PIN_LENGTH)
    _lockState.update { current ->
      current.copy(
        recoveryModal =
          current.recoveryModal?.copy(
            confirmPinInput = digitsOnly,
            errorRes = null,
            errorArgString = null,
            errorArgInt = null,
          )
      )
    }
  }

  fun submitRecoveryWithCode() {
    val modal = _lockState.value.recoveryModal ?: return
    if (modal.isBusy) return
    val invalidChars = VaultCryptoEngine.findInvalidRecoveryChars(modal.recoveryCodeInput)
    if (invalidChars.isNotEmpty()) {
      _lockState.update {
        it.copy(
          recoveryModal =
            modal.copy(
              recoveryInvalidCharsWarning = invalidChars.joinToString(", "),
              errorRes = R.string.recovery_error_unsupported_chars,
              errorArgString = invalidChars.joinToString(", "),
              errorArgInt = null,
            )
        )
      }
      return
    }
    val validCharCount = VaultCryptoEngine.countValidRecoveryChars(modal.recoveryCodeInput)
    if (validCharCount != 24) {
      _lockState.update {
        it.copy(
          recoveryModal =
            modal.copy(
              errorRes = R.string.recovery_error_incomplete_code,
              errorArgString = null,
              errorArgInt = validCharCount,
            )
        )
      }
      return
    }
    if (modal.newPinInput.length < MIN_PIN_LENGTH || modal.newPinInput != modal.confirmPinInput) {
      _lockState.update {
        it.copy(
          recoveryModal =
            modal.copy(
              errorRes = R.string.recovery_error_pin_invalid,
              errorArgString = null,
              errorArgInt = null,
            )
        )
      }
      return
    }
    val remaining = authRepository.remainingLockoutSeconds()
    if (remaining > 0L) {
      _lockState.update { it.copy(recoveryModal = null, lockoutRemainingSeconds = remaining) }
      startLockoutTicker()
      return
    }

    val code = modal.recoveryCodeInput
    val pinChars = modal.newPinInput.toCharArray()
    _lockState.update {
      it.copy(
        recoveryModal =
          modal.copy(isBusy = true, errorRes = null, errorArgString = null, errorArgInt = null)
      )
    }
    viewModelScope.launch {
      when (val res = authRepository.recoverWithRecoveryCode(code, pinChars)) {
        is AuthUnlockResult.Success -> {
          lockoutTickerJob?.cancel()
          _lockState.update { it.copy(recoveryModal = null) }
          sessionManager.unlockWithKey(res.masterKey)
          syncLockState()
        }
        is AuthUnlockResult.LockedOut -> {
          _lockState.update {
            it.copy(recoveryModal = null, lockoutRemainingSeconds = res.remainingSeconds)
          }
          startLockoutTicker()
        }
        AuthUnlockResult.KeystoreLost,
        is AuthUnlockResult.Failed -> {
          _lockState.update {
            it.copy(
              recoveryModal =
                it.recoveryModal?.copy(isBusy = false, errorRes = R.string.recovery_error_invalid_code)
            )
          }
        }
      }
    }
  }

  fun onRecoveryBackupUriPicked(uri: Uri) {
    pendingRecoveryBackupUri = uri
    _lockState.update {
      it.copy(
        recoveryModal =
          KeyRecoveryModalState(stage = KeyRecoveryStage.RESTORE_BACKUP_PASSWORD),
      )
    }
  }

  fun onRecoveryBackupPasswordChange(value: String) {
    _lockState.update { current ->
      current.copy(
        recoveryModal = current.recoveryModal?.copy(backupPasswordInput = value, errorRes = null)
      )
    }
  }

  fun submitRecoveryBackupDecrypt() {
    val modal = _lockState.value.recoveryModal ?: return
    val uri = pendingRecoveryBackupUri ?: return
    val manager = backupManager ?: return
    if (modal.isBusy) return
    if (modal.backupPasswordInput.isBlank()) {
      _lockState.update {
        it.copy(recoveryModal = modal.copy(errorRes = R.string.backup_error_wrong_password))
      }
      return
    }
    val passChars = modal.backupPasswordInput.toCharArray()
    _lockState.update {
      it.copy(recoveryModal = modal.copy(isBusy = true, backupPasswordInput = "", errorRes = null))
    }
    viewModelScope.launch {
      when (val res = manager.decryptBackupFromUri(uri, passChars)) {
        is BackupDecryptResult.Success -> {
          pendingRestoredEntries = res.entries
          pendingRestoredWalletEntries = res.walletEntries
          pendingRestoredDocumentEntries = res.documentEntries
          _lockState.update {
            it.copy(
              recoveryModal =
                KeyRecoveryModalState(stage = KeyRecoveryStage.RESTORE_BACKUP_NEW_PIN),
            )
          }
        }
        BackupDecryptResult.IntegrityCheckFailed -> {
          _lockState.update {
            it.copy(
              recoveryModal =
                it.recoveryModal?.copy(isBusy = false, errorRes = R.string.backup_error_integrity)
            )
          }
        }
        BackupDecryptResult.InvalidFormat -> {
          _lockState.update {
            it.copy(
              recoveryModal =
                it.recoveryModal?.copy(isBusy = false, errorRes = R.string.backup_error_invalid_format)
            )
          }
        }
        BackupDecryptResult.WrongPasswordOrCorrupted -> {
          _lockState.update {
            it.copy(
              recoveryModal =
                it.recoveryModal?.copy(isBusy = false, errorRes = R.string.backup_error_wrong_password)
            )
          }
        }
      }
    }
  }

  fun submitRecoveryBackupNewPin() {
    val modal = _lockState.value.recoveryModal ?: return
    val restored = pendingRestoredEntries ?: return
    val restoredWallet = pendingRestoredWalletEntries.orEmpty()
    val restoredDocs = pendingRestoredDocumentEntries.orEmpty()
    if (modal.isBusy) return
    if (modal.newPinInput.length < MIN_PIN_LENGTH || modal.newPinInput != modal.confirmPinInput) {
      _lockState.update {
        it.copy(recoveryModal = modal.copy(errorRes = R.string.recovery_error_pin_invalid))
      }
      return
    }
    val pinChars = modal.newPinInput.toCharArray()
    _lockState.update {
      it.copy(recoveryModal = modal.copy(isBusy = true, errorRes = null))
    }
    viewModelScope.launch {
      credentialRepository?.wipeAllData()
      walletRepository?.wipeAllCards()
      documentRepository?.wipeAllDocuments()
      documentNotificationScheduler.cancelAll()
      authRepository.resetAllAuthAndKeys()
      val newMasterKey = authRepository.setupInitialAuth(pin = pinChars)
      sessionManager.unlockWithKey(newMasterKey)
      val manager = backupManager
      if (manager != null) {
        manager.applyBackupRestore(
          restored,
          RestoreMergeMode.REPLACE_ALL,
          restoredWallet,
          restoredDocs,
        )
      } else {
        credentialRepository?.replaceAllCredentials(restored.map { it.credential })
        if (restoredWallet.isNotEmpty()) {
          walletRepository?.replaceAllCards(restoredWallet.map { it.card })
        }
        if (restoredDocs.isNotEmpty()) {
          documentRepository?.replaceAllDocuments(restoredDocs.map { it.document })
        }
      }
      pendingRecoveryBackupUri = null
      pendingRestoredEntries = null
      pendingRestoredWalletEntries = null
      pendingRestoredDocumentEntries = null
      _lockState.update { it.copy(recoveryModal = null) }
      syncLockState()
    }
  }

  fun confirmVaultResetAfterKeyLoss() {
    val modal = _lockState.value.recoveryModal ?: return
    if (modal.isBusy) return
    _lockState.update { it.copy(recoveryModal = modal.copy(isBusy = true)) }
    viewModelScope.launch {
      credentialRepository?.wipeAllData()
      walletRepository?.wipeAllCards()
      documentRepository?.wipeAllDocuments()
      documentNotificationScheduler.cancelAll()
      authRepository.resetAllAuthAndKeys()
      pendingRecoveryBackupUri = null
      pendingRestoredEntries = null
      pendingRestoredWalletEntries = null
      pendingRestoredDocumentEntries = null
      _lockState.update { it.copy(recoveryModal = null) }
      sessionManager.lock()
      syncLockState()
    }
  }

  private fun handleUnlockResult(result: AuthUnlockResult, failureErrorRes: Int) {
    when (result) {
      is AuthUnlockResult.Success -> {
        lockoutTickerJob?.cancel()
        _lockState.update {
          it.copy(
            isVerifying = false,
            pinInput = "",
            errorRes = null,
            errorMessageText = null,
            lockoutRemainingSeconds = 0L,
            isKeystoreSealBroken = false,
          )
        }
        sessionManager.unlockWithKey(result.masterKey)
      }
      is AuthUnlockResult.Failed -> {
        _lockState.update {
          it.copy(
            isVerifying = false,
            errorRes = failureErrorRes,
            errorMessageText = null,
          )
        }
      }
      is AuthUnlockResult.LockedOut -> {
        _lockState.update {
          it.copy(
            isVerifying = false,
            errorRes = null,
            errorMessageText = null,
            lockoutRemainingSeconds = result.remainingSeconds,
          )
        }
        startLockoutTicker()
      }
      AuthUnlockResult.KeystoreLost -> {
        _lockState.update {
          it.copy(
            isVerifying = false,
            errorRes = null,
            errorMessageText = null,
            isKeystoreSealBroken = true,
          )
        }
      }
    }
  }

  private fun startLockoutTicker() {
    lockoutTickerJob?.cancel()
    lockoutTickerJob =
      viewModelScope.launch {
        while (true) {
          val remaining = authRepository.remainingLockoutSeconds()
          _lockState.update { it.copy(lockoutRemainingSeconds = remaining) }
          if (remaining <= 0L) break
          delay(1_000L)
        }
      }
  }

  private fun wipePendingSetupSecrets() {
    pendingMasterKey?.let { VaultCryptoEngine.wipe(it) }
    pendingMasterKey = null
    pendingPinChars?.let { VaultCryptoEngine.wipe(it) }
    pendingPinChars = null
    pendingPatternNodes = null
    firstPatternNodes = null
    pendingBiometricBlob = null
    pendingRecoveryCode = null
  }

  override fun onCleared() {
    super.onCleared()
    lockoutTickerJob?.cancel()
    wipePendingSetupSecrets()
  }

  companion object {
    const val MIN_PIN_LENGTH = 4
    const val MAX_PIN_LENGTH = 8
    const val MIN_PATTERN_NODES = 4
  }
}
