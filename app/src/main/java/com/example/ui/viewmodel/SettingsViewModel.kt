package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.AppPreferencesRepository
import com.example.data.security.AuthUnlockResult
import com.example.data.security.VaultAuthRepository
import com.example.data.security.VaultCryptoEngine
import com.example.data.security.VaultSessionManager
import com.example.model.CustomThemePalette
import com.example.model.SavedCustomTheme
import com.example.model.ThemeColorSlot
import com.example.model.ThemePreference
import com.example.model.ThemePreset
import com.example.model.ThemeTransferCodec
import com.example.ui.theme.ContrastWarning
import com.example.ui.theme.ThemeContrastChecker
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.crypto.Cipher

enum class SecurityAction {
  CHANGE_PIN,
  CONFIGURE_PATTERN,
  DISABLE_PATTERN,
  GENERATE_RECOVERY_KEY,
}

enum class SecurityModalStage {
  VERIFY_IDENTITY,
  ENTER_NEW_PIN,
  CONFIRM_NEW_PIN,
  DRAW_NEW_PATTERN,
  CONFIRM_NEW_PATTERN,
  SHOW_RECOVERY_KEY,
}

data class SecurityModalState(
  val action: SecurityAction,
  val stage: SecurityModalStage = SecurityModalStage.VERIFY_IDENTITY,
  val verifyMethod: LockAuthMethod = LockAuthMethod.PIN,
  val pinInput: String = "",
  val generatedRecoveryCode: String = "",
  val errorRes: Int? = null,
  val lockoutRemainingSeconds: Long = 0L,
  val isBusy: Boolean = false,
  val canVerifyWithPattern: Boolean = false,
  val canVerifyWithBiometric: Boolean = false,
)

private data class SettingsAuthSnapshot(
  val isBiometricEnabled: Boolean,
  val isPatternEnabled: Boolean,
  val hasRecoveryCode: Boolean,
  val autoLockEnabled: Boolean,
  val autoLockTimeoutSeconds: Int,
)

sealed interface SavedThemeDialogState {
  data class Create(
    val nameInput: String = "",
    val showNameError: Boolean = false,
  ) : SavedThemeDialogState

  data class Edit(
    val themeId: String,
    val nameInput: String,
    val overwriteWithCurrentColors: Boolean = false,
    val showNameError: Boolean = false,
  ) : SavedThemeDialogState

  data class ConfirmDelete(
    val theme: SavedCustomTheme,
  ) : SavedThemeDialogState
}

private data class SettingsAppearanceSnapshot(
  val themePreference: ThemePreference,
  val dynamicColorEnabled: Boolean,
  val lightPalette: CustomThemePalette,
  val darkPalette: CustomThemePalette,
  val editingDarkPalette: Boolean,
  val savedThemes: List<SavedCustomTheme>,
)

private data class SettingsTransientState(
  val activeColorPickerSlot: ThemeColorSlot? = null,
  val savedThemeDialog: SavedThemeDialogState? = null,
  val snackbarMessageRes: Int? = null,
  val snackbarMessageArg: String? = null,
  val snackbarMessageText: String? = null,
)

data class SettingsUiState(
  val themePreference: ThemePreference = ThemePreference.SYSTEM,
  val dynamicColorEnabled: Boolean = false,
  val lightPalette: CustomThemePalette = CustomThemePalette.DEFAULT_LIGHT,
  val darkPalette: CustomThemePalette = CustomThemePalette.DEFAULT_DARK,
  val editingDarkPalette: Boolean = false,
  val savedCustomThemes: List<SavedCustomTheme> = emptyList(),
  val activeSavedThemeId: String? = null,
  val activeColorPickerSlot: ThemeColorSlot? = null,
  val savedThemeDialog: SavedThemeDialogState? = null,
  val contrastWarnings: List<ContrastWarning> = emptyList(),
  val isBiometricAvailable: Boolean = false,
  val isBiometricEnabled: Boolean = false,
  val isPatternEnabled: Boolean = false,
  val hasRecoveryCode: Boolean = false,
  val autoLockEnabled: Boolean = true,
  val autoLockTimeoutSeconds: Int = 60,
  val clipboardClearPreviewEnabled: Boolean = false,
  val securityModal: SecurityModalState? = null,
  val snackbarMessageRes: Int? = null,
  val snackbarMessageArg: String? = null,
  val snackbarMessageText: String? = null,
) {
  val activeEditingPalette: CustomThemePalette
    get() = if (editingDarkPalette) darkPalette else lightPalette
}

class SettingsViewModel(
  private val preferencesRepository: AppPreferencesRepository,
  private val authRepository: VaultAuthRepository,
  private val sessionManager: VaultSessionManager,
) : ViewModel() {

  private val editingDarkFlow =
    MutableStateFlow(preferencesRepository.themePreference.value == ThemePreference.DARK)
  private val modalState = MutableStateFlow<SecurityModalState?>(null)
  private val transientState = MutableStateFlow(SettingsTransientState())

  private var verifiedMasterKey: ByteArray? = null
  private var pendingNewPin: String = ""
  private var pendingNewPattern: List<Int>? = null
  private var lockoutTickerJob: Job? = null

  private val authSnapshotFlow =
    combine(
      authRepository.isBiometricEnabled,
      authRepository.isPatternEnabled,
      authRepository.hasRecoveryCode,
      authRepository.autoLockEnabled,
      authRepository.autoLockTimeoutSeconds,
    ) { bio, pattern, hasRecovery, autoLock, timeoutSec ->
      SettingsAuthSnapshot(
        isBiometricEnabled = bio,
        isPatternEnabled = pattern,
        hasRecoveryCode = hasRecovery,
        autoLockEnabled = autoLock,
        autoLockTimeoutSeconds = timeoutSec,
      )
    }

  private val baseAppearanceFlow =
    combine(
      preferencesRepository.themePreference,
      preferencesRepository.dynamicColorEnabled,
      preferencesRepository.lightPalette,
      preferencesRepository.darkPalette,
      editingDarkFlow,
    ) { theme, dynamic, lightPalette, darkPalette, editingDark ->
      SettingsAppearanceSnapshot(
        themePreference = theme,
        dynamicColorEnabled = dynamic,
        lightPalette = lightPalette,
        darkPalette = darkPalette,
        editingDarkPalette = editingDark,
        savedThemes = emptyList(),
      )
    }

  private val appearanceSnapshotFlow =
    combine(baseAppearanceFlow, preferencesRepository.savedCustomThemes) { base, savedThemes ->
      base.copy(savedThemes = savedThemes)
    }

  val uiState: StateFlow<SettingsUiState> =
    combine(
      appearanceSnapshotFlow,
      authSnapshotFlow,
      preferencesRepository.clipboardAutoClearEnabled,
      modalState,
      transientState,
    ) { appearance, authSnap, clipboardAutoClear, modal, transient ->
      val editedPalette =
        if (appearance.editingDarkPalette) appearance.darkPalette else appearance.lightPalette
      val warnings = ThemeContrastChecker.auditPalette(editedPalette)
      val activeSavedId =
        if (!appearance.dynamicColorEnabled) {
          appearance.savedThemes.firstOrNull { saved ->
            saved.toLightCustomPalette() == appearance.lightPalette &&
              saved.toDarkCustomPalette() == appearance.darkPalette
          }?.id
        } else {
          null
        }
      SettingsUiState(
        themePreference = appearance.themePreference,
        dynamicColorEnabled = appearance.dynamicColorEnabled,
        lightPalette = appearance.lightPalette,
        darkPalette = appearance.darkPalette,
        editingDarkPalette = appearance.editingDarkPalette,
        savedCustomThemes = appearance.savedThemes,
        activeSavedThemeId = activeSavedId,
        activeColorPickerSlot = transient.activeColorPickerSlot,
        savedThemeDialog = transient.savedThemeDialog,
        contrastWarnings = warnings,
        isBiometricAvailable = authRepository.isStrongBiometricAvailable(),
        isBiometricEnabled = authSnap.isBiometricEnabled,
        isPatternEnabled = authSnap.isPatternEnabled,
        hasRecoveryCode = authSnap.hasRecoveryCode,
        autoLockEnabled = authSnap.autoLockEnabled,
        autoLockTimeoutSeconds = authSnap.autoLockTimeoutSeconds,
        clipboardClearPreviewEnabled = clipboardAutoClear,
        securityModal = modal,
        snackbarMessageRes = transient.snackbarMessageRes,
        snackbarMessageArg = transient.snackbarMessageArg,
        snackbarMessageText = transient.snackbarMessageText,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue =
        SettingsUiState(
          themePreference = preferencesRepository.themePreference.value,
          dynamicColorEnabled = preferencesRepository.dynamicColorEnabled.value,
          lightPalette = preferencesRepository.lightPalette.value,
          darkPalette = preferencesRepository.darkPalette.value,
          editingDarkPalette = editingDarkFlow.value,
          savedCustomThemes = preferencesRepository.savedCustomThemes.value,
          contrastWarnings =
            ThemeContrastChecker.auditPalette(
              if (editingDarkFlow.value) preferencesRepository.darkPalette.value
              else preferencesRepository.lightPalette.value
            ),
          isBiometricAvailable = authRepository.isStrongBiometricAvailable(),
          isBiometricEnabled = authRepository.isBiometricEnabled.value,
          isPatternEnabled = authRepository.isPatternEnabled.value,
          hasRecoveryCode = authRepository.hasRecoveryCode.value,
          autoLockEnabled = authRepository.autoLockEnabled.value,
          autoLockTimeoutSeconds = authRepository.autoLockTimeoutSeconds.value,
          clipboardClearPreviewEnabled = preferencesRepository.clipboardAutoClearEnabled.value,
        ),
    )

  fun onThemeSelected(preference: ThemePreference) {
    preferencesRepository.setThemePreference(preference)
    when (preference) {
      ThemePreference.LIGHT -> editingDarkFlow.value = false
      ThemePreference.DARK -> editingDarkFlow.value = true
      ThemePreference.SYSTEM -> Unit
    }
  }

  fun onDynamicColorChanged(enabled: Boolean) {
    preferencesRepository.setDynamicColorEnabled(enabled)
  }

  fun onEditingDarkPaletteChanged(isDark: Boolean) {
    editingDarkFlow.value = isDark
  }

  fun onOpenColorPicker(slot: ThemeColorSlot) {
    transientState.update { it.copy(activeColorPickerSlot = slot) }
  }

  fun onDismissColorPicker() {
    transientState.update { it.copy(activeColorPickerSlot = null) }
  }

  fun onUpdatePaletteColor(slot: ThemeColorSlot, argb: Long) {
    preferencesRepository.updatePaletteColor(isDark = editingDarkFlow.value, slot = slot, argb = argb)
  }

  fun onResetSinglePaletteColor(slot: ThemeColorSlot) {
    preferencesRepository.resetPaletteColor(isDark = editingDarkFlow.value, slot = slot)
  }

  fun onApplyPreset(preset: ThemePreset) {
    val isDark = editingDarkFlow.value
    val targetPalette = if (isDark) preset.darkPalette else preset.lightPalette
    preferencesRepository.setPalette(isDark = isDark, palette = targetPalette)
  }

  fun onApplyContrastSuggestion(warning: ContrastWarning) {
    preferencesRepository.updatePaletteColor(
      isDark = editingDarkFlow.value,
      slot = warning.slotToFix,
      argb = warning.suggestedArgb,
    )
  }

  fun onResetFullPalette() {
    preferencesRepository.resetPaletteToDefault(isDark = false)
    preferencesRepository.resetPaletteToDefault(isDark = true)
    preferencesRepository.setDynamicColorEnabled(false)
    transientState.update {
      it.copy(
        activeColorPickerSlot = null,
        snackbarMessageRes = R.string.custom_theme_reset_all_done,
        snackbarMessageArg = null,
        snackbarMessageText = null,
      )
    }
  }

  // ---- Saved Custom Themes ("Salva tema") ----

  fun openSaveCustomThemeDialog() {
    transientState.update {
      it.copy(savedThemeDialog = SavedThemeDialogState.Create(nameInput = ""))
    }
  }

  fun openEditSavedCustomThemeDialog(theme: SavedCustomTheme) {
    transientState.update {
      it.copy(
        savedThemeDialog =
          SavedThemeDialogState.Edit(
            themeId = theme.id,
            nameInput = theme.name,
            overwriteWithCurrentColors = false,
          )
      )
    }
  }

  fun onSavedThemeNameChanged(name: String) {
    transientState.update { state ->
      val nextDialog =
        when (val dialog = state.savedThemeDialog) {
          is SavedThemeDialogState.Create -> dialog.copy(nameInput = name, showNameError = false)
          is SavedThemeDialogState.Edit -> dialog.copy(nameInput = name, showNameError = false)
          else -> dialog
        }
      state.copy(savedThemeDialog = nextDialog)
    }
  }

  fun onSavedThemeOverwriteColorsChanged(overwrite: Boolean) {
    transientState.update { state ->
      val dialog = state.savedThemeDialog
      if (dialog is SavedThemeDialogState.Edit) {
        state.copy(savedThemeDialog = dialog.copy(overwriteWithCurrentColors = overwrite))
      } else {
        state
      }
    }
  }

  fun confirmSavedThemeDialog() {
    when (val dialog = transientState.value.savedThemeDialog) {
      is SavedThemeDialogState.Create -> {
        val clean = dialog.nameInput.trim()
        if (clean.isEmpty()) {
          transientState.update {
            it.copy(savedThemeDialog = dialog.copy(showNameError = true))
          }
          return
        }
        val saved = preferencesRepository.saveCustomTheme(clean)
        transientState.update {
          it.copy(
            savedThemeDialog = null,
            snackbarMessageRes = if (saved != null) R.string.custom_theme_saved_snackbar else null,
            snackbarMessageArg = saved?.name,
            snackbarMessageText = null,
          )
        }
      }
      is SavedThemeDialogState.Edit -> {
        val clean = dialog.nameInput.trim()
        if (clean.isEmpty()) {
          transientState.update {
            it.copy(savedThemeDialog = dialog.copy(showNameError = true))
          }
          return
        }
        val updated =
          preferencesRepository.updateSavedCustomTheme(
            id = dialog.themeId,
            newName = clean,
            overwriteWithCurrentColors = dialog.overwriteWithCurrentColors,
          )
        transientState.update {
          it.copy(
            savedThemeDialog = null,
            snackbarMessageRes = if (updated != null) R.string.custom_theme_updated_snackbar else null,
            snackbarMessageArg = updated?.name,
            snackbarMessageText = null,
          )
        }
      }
      else -> Unit
    }
  }

  fun dismissSavedThemeDialog() {
    transientState.update { it.copy(savedThemeDialog = null) }
  }

  fun applyCurrentCustomTheme() {
    preferencesRepository.setDynamicColorEnabled(false)
    preferencesRepository.setPalette(isDark = false, palette = preferencesRepository.lightPalette.value)
    preferencesRepository.setPalette(isDark = true, palette = preferencesRepository.darkPalette.value)
    transientState.update {
      it.copy(
        snackbarMessageRes = R.string.custom_theme_current_applied_snackbar,
        snackbarMessageArg = null,
        snackbarMessageText = null,
      )
    }
  }

  fun applySavedCustomTheme(themeId: String) {
    val applied = preferencesRepository.applySavedCustomTheme(themeId) ?: return
    transientState.update {
      it.copy(
        snackbarMessageRes = R.string.custom_theme_applied_snackbar,
        snackbarMessageArg = applied.name,
        snackbarMessageText = null,
      )
    }
  }

  fun duplicateSavedCustomTheme(
    themeId: String,
    copyNameFormatter: (String) -> String = { "$it (copia)" },
  ) {
    val duplicated =
      preferencesRepository.duplicateSavedCustomTheme(themeId, copyNameFormatter) ?: return
    transientState.update {
      it.copy(
        snackbarMessageRes = R.string.custom_theme_duplicated_snackbar,
        snackbarMessageArg = duplicated.name,
        snackbarMessageText = null,
      )
    }
  }

  fun requestDeleteSavedCustomTheme(theme: SavedCustomTheme) {
    transientState.update {
      it.copy(savedThemeDialog = SavedThemeDialogState.ConfirmDelete(theme))
    }
  }

  fun confirmDeleteSavedCustomTheme() {
    val dialog = transientState.value.savedThemeDialog as? SavedThemeDialogState.ConfirmDelete ?: return
    val deleted = preferencesRepository.deleteSavedCustomTheme(dialog.theme.id)
    transientState.update {
      it.copy(
        savedThemeDialog = null,
        snackbarMessageRes = if (deleted != null) R.string.custom_theme_deleted_snackbar else null,
        snackbarMessageArg = deleted?.name,
        snackbarMessageText = null,
      )
    }
  }

  fun exportActiveThemePackage(defaultName: String): Pair<String, String> {
    val state = uiState.value
    val activeSaved =
      state.activeSavedThemeId?.let { id ->
        preferencesRepository.savedCustomThemes.value.firstOrNull { it.id == id }
      }
    val resolvedName = activeSaved?.name?.takeIf { it.isNotBlank() } ?: defaultName
    val json =
      ThemeTransferCodec.encodeExportPackage(
        name = resolvedName,
        light = preferencesRepository.lightPalette.value,
        dark = preferencesRepository.darkPalette.value,
      )
    return ThemeTransferCodec.suggestedFileName(resolvedName) to json
  }

  fun exportSavedThemePackage(themeId: String): Pair<String, String>? {
    val target =
      preferencesRepository.savedCustomThemes.value.firstOrNull { it.id == themeId } ?: return null
    val json =
      ThemeTransferCodec.encodeExportPackage(
        name = target.name,
        light = target.toLightCustomPalette(),
        dark = target.toDarkCustomPalette(),
      )
    return ThemeTransferCodec.suggestedFileName(target.name) to json
  }

  fun importCustomThemeFromJson(json: String) {
    val decoded = ThemeTransferCodec.decodeImportPackage(json)
    if (decoded == null) {
      transientState.update {
        it.copy(
          snackbarMessageRes = R.string.custom_theme_import_error,
          snackbarMessageArg = null,
          snackbarMessageText = null,
        )
      }
      return
    }
    val imported =
      preferencesRepository.importCustomTheme(
        name = decoded.name,
        light = decoded.lightPalette,
        dark = decoded.darkPalette,
        applyImmediately = true,
      )
    transientState.update {
      it.copy(
        snackbarMessageRes =
          if (imported != null) R.string.custom_theme_imported_snackbar
          else R.string.custom_theme_import_error,
        snackbarMessageArg = imported?.name,
        snackbarMessageText = null,
      )
    }
  }

  fun onThemeExportFeedback(success: Boolean) {
    transientState.update {
      it.copy(
        snackbarMessageRes =
          if (success) R.string.custom_theme_export_success else R.string.custom_theme_export_error,
        snackbarMessageArg = null,
        snackbarMessageText = null,
      )
    }
  }

  fun onAutoLockChanged(enabled: Boolean) {
    authRepository.setAutoLock(enabled = enabled)
  }

  fun onAutoLockTimeoutSelected(timeoutSeconds: Int) {
    authRepository.setAutoLock(enabled = true, timeoutSeconds = timeoutSeconds)
  }

  fun onClipboardClearPreviewChanged(enabled: Boolean) {
    preferencesRepository.setClipboardAutoClearEnabled(enabled)
  }

  fun lockVaultNow() {
    dismissSecurityModal()
    sessionManager.lock()
  }

  fun consumeSnackbar() {
    transientState.update {
      it.copy(snackbarMessageRes = null, snackbarMessageArg = null, snackbarMessageText = null)
    }
  }

  // ---- Biometric Settings ----

  fun onBiometricDisableRequested() {
    authRepository.disableBiometric()
  }

  fun prepareBiometricEnrollCipher(): Cipher? {
    if (!authRepository.isStrongBiometricAvailable()) {
      transientState.update {
        it.copy(snackbarMessageRes = R.string.settings_biometric_unavailable, snackbarMessageText = null)
      }
      return null
    }
    val cipher = authRepository.createBiometricEnrollCipher()
    if (cipher == null) {
      transientState.update {
        it.copy(snackbarMessageRes = R.string.settings_biometric_unavailable, snackbarMessageText = null)
      }
    }
    return cipher
  }

  fun onBiometricEnrollSuccess(cipher: Cipher) {
    val masterKey = sessionManager.getMasterKeyCopy()
    if (masterKey == null) {
      sessionManager.lock()
      return
    }
    val enrolled =
      try {
        authRepository.enrollBiometricWithCipher(masterKey, cipher)
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    if (!enrolled) {
      transientState.update {
        it.copy(snackbarMessageRes = R.string.auth_error_biometric_failed, snackbarMessageText = null)
      }
    }
  }

  fun onBiometricError(message: String?) {
    if (!message.isNullOrBlank()) {
      transientState.update {
        it.copy(snackbarMessageText = message, snackbarMessageRes = null)
      }
    }
  }

  // ---- Verified Security Modal (Change PIN / Pattern) ----

  fun openSecurityAction(action: SecurityAction) {
    clearVerifiedSecrets()
    val remaining = authRepository.remainingLockoutSeconds()
    modalState.value =
      SecurityModalState(
        action = action,
        stage = SecurityModalStage.VERIFY_IDENTITY,
        verifyMethod = LockAuthMethod.PIN,
        lockoutRemainingSeconds = remaining,
        canVerifyWithPattern = authRepository.isPatternEnabled.value,
        canVerifyWithBiometric =
          authRepository.isBiometricEnabled.value && authRepository.isStrongBiometricAvailable(),
      )
    if (remaining > 0L) {
      startModalLockoutTicker()
    }
  }

  fun dismissSecurityModal() {
    lockoutTickerJob?.cancel()
    clearVerifiedSecrets()
    modalState.value = null
  }

  fun onModalSelectVerifyMethod(method: LockAuthMethod) {
    if (method == LockAuthMethod.PATTERN && !authRepository.isPatternEnabled.value) return
    modalState.update { current ->
      current?.copy(verifyMethod = method, pinInput = "", errorRes = null)
    }
  }

  fun onModalPinDigit(digit: Char) {
    if (!digit.isDigit()) return
    val current = modalState.value ?: return
    if (current.isBusy) return
    if (current.stage == SecurityModalStage.VERIFY_IDENTITY && current.lockoutRemainingSeconds > 0L) {
      return
    }
    if (current.pinInput.length >= AuthViewModel.MAX_PIN_LENGTH) return
    modalState.update { it?.copy(pinInput = current.pinInput + digit, errorRes = null) }
  }

  fun onModalPinBackspace() {
    val current = modalState.value ?: return
    if (current.isBusy) return
    modalState.update { it?.copy(pinInput = current.pinInput.dropLast(1), errorRes = null) }
  }

  fun onModalPinConfirm() {
    val current = modalState.value ?: return
    if (current.isBusy) return
    when (current.stage) {
      SecurityModalStage.VERIFY_IDENTITY -> {
        val remaining = authRepository.remainingLockoutSeconds()
        if (remaining > 0L) {
          modalState.update { it?.copy(pinInput = "", lockoutRemainingSeconds = remaining) }
          startModalLockoutTicker()
          return
        }
        if (current.pinInput.length < AuthViewModel.MIN_PIN_LENGTH) {
          modalState.update { it?.copy(errorRes = R.string.auth_setup_pin_too_short) }
          return
        }
        val pinChars = current.pinInput.toCharArray()
        modalState.update { it?.copy(isBusy = true, pinInput = "", errorRes = null) }
        viewModelScope.launch {
          val result = authRepository.verifyPinAndUnwrap(pinChars)
          handleModalVerificationResult(result, failureErrorRes = R.string.auth_error_wrong_pin)
        }
      }
      SecurityModalStage.ENTER_NEW_PIN -> {
        if (current.pinInput.length < AuthViewModel.MIN_PIN_LENGTH) {
          modalState.update { it?.copy(errorRes = R.string.auth_setup_pin_too_short) }
          return
        }
        pendingNewPin = current.pinInput
        modalState.update {
          it?.copy(
            stage = SecurityModalStage.CONFIRM_NEW_PIN,
            pinInput = "",
            errorRes = null,
          )
        }
      }
      SecurityModalStage.CONFIRM_NEW_PIN -> {
        if (current.pinInput.length < AuthViewModel.MIN_PIN_LENGTH) {
          modalState.update { it?.copy(errorRes = R.string.auth_setup_pin_too_short) }
          return
        }
        if (current.pinInput != pendingNewPin) {
          modalState.update {
            it?.copy(pinInput = "", errorRes = R.string.auth_setup_pin_mismatch)
          }
          return
        }
        val key = verifiedMasterKey ?: run {
          dismissSecurityModal()
          return
        }
        val newPinChars = current.pinInput.toCharArray()
        modalState.update { it?.copy(isBusy = true, pinInput = "", errorRes = null) }
        viewModelScope.launch {
          val updated = authRepository.changePin(key, newPinChars)
          dismissSecurityModal()
          if (updated) {
            transientState.update {
              it.copy(snackbarMessageRes = R.string.auth_change_pin_success, snackbarMessageText = null)
            }
          }
        }
      }
      else -> Unit
    }
  }

  fun onModalPatternDrawn(nodes: List<Int>) {
    val current = modalState.value ?: return
    if (current.isBusy) return
    when (current.stage) {
      SecurityModalStage.VERIFY_IDENTITY -> {
        val remaining = authRepository.remainingLockoutSeconds()
        if (remaining > 0L) {
          modalState.update { it?.copy(lockoutRemainingSeconds = remaining) }
          startModalLockoutTicker()
          return
        }
        if (nodes.size < AuthViewModel.MIN_PATTERN_NODES) {
          modalState.update { it?.copy(errorRes = R.string.auth_error_pattern_short) }
          return
        }
        modalState.update { it?.copy(isBusy = true, errorRes = null) }
        viewModelScope.launch {
          val result = authRepository.verifyPatternAndUnwrap(nodes)
          handleModalVerificationResult(result, failureErrorRes = R.string.auth_error_wrong_pattern)
        }
      }
      SecurityModalStage.DRAW_NEW_PATTERN -> {
        if (nodes.size < AuthViewModel.MIN_PATTERN_NODES) {
          modalState.update { it?.copy(errorRes = R.string.auth_error_pattern_short) }
          return
        }
        pendingNewPattern = nodes
        modalState.update {
          it?.copy(stage = SecurityModalStage.CONFIRM_NEW_PATTERN, errorRes = null)
        }
      }
      SecurityModalStage.CONFIRM_NEW_PATTERN -> {
        if (nodes.size < AuthViewModel.MIN_PATTERN_NODES) {
          modalState.update { it?.copy(errorRes = R.string.auth_error_pattern_short) }
          return
        }
        if (pendingNewPattern != nodes) {
          modalState.update { it?.copy(errorRes = R.string.auth_pattern_mismatch) }
          return
        }
        val key = verifiedMasterKey ?: run {
          dismissSecurityModal()
          return
        }
        modalState.update { it?.copy(isBusy = true, errorRes = null) }
        viewModelScope.launch {
          val saved = authRepository.setOrChangePattern(key, nodes)
          dismissSecurityModal()
          if (saved) {
            transientState.update {
              it.copy(snackbarMessageRes = R.string.auth_pattern_saved, snackbarMessageText = null)
            }
          }
        }
      }
      else -> Unit
    }
  }

  fun createModalBiometricVerifyCipher(): Cipher? {
    val remaining = authRepository.remainingLockoutSeconds()
    if (remaining > 0L) {
      modalState.update { it?.copy(lockoutRemainingSeconds = remaining) }
      startModalLockoutTicker()
      return null
    }
    return authRepository.createBiometricUnlockCipher()
  }

  fun onModalBiometricVerified(cipher: Cipher) {
    val result = authRepository.unlockWithBiometricCipher(cipher)
    handleModalVerificationResult(result, failureErrorRes = R.string.auth_error_biometric_failed)
  }

  private fun handleModalVerificationResult(result: AuthUnlockResult, failureErrorRes: Int) {
    val current = modalState.value ?: return
    when (result) {
      is AuthUnlockResult.Success -> {
        lockoutTickerJob?.cancel()
        verifiedMasterKey?.let { VaultCryptoEngine.wipe(it) }
        verifiedMasterKey = result.masterKey
        when (current.action) {
          SecurityAction.CHANGE_PIN -> {
            modalState.update {
              it?.copy(
                stage = SecurityModalStage.ENTER_NEW_PIN,
                pinInput = "",
                errorRes = null,
                isBusy = false,
                lockoutRemainingSeconds = 0L,
              )
            }
          }
          SecurityAction.CONFIGURE_PATTERN -> {
            modalState.update {
              it?.copy(
                stage = SecurityModalStage.DRAW_NEW_PATTERN,
                pinInput = "",
                errorRes = null,
                isBusy = false,
                lockoutRemainingSeconds = 0L,
              )
            }
          }
          SecurityAction.DISABLE_PATTERN -> {
            authRepository.disablePattern()
            dismissSecurityModal()
            transientState.update {
              it.copy(
                snackbarMessageRes = R.string.auth_pattern_disabled_msg,
                snackbarMessageText = null,
              )
            }
          }
          SecurityAction.GENERATE_RECOVERY_KEY -> {
            modalState.update { it?.copy(isBusy = true, errorRes = null) }
            viewModelScope.launch {
              val code = authRepository.generateAndSaveRecoveryCode(result.masterKey)
              modalState.update {
                it?.copy(
                  stage = SecurityModalStage.SHOW_RECOVERY_KEY,
                  generatedRecoveryCode = code,
                  pinInput = "",
                  errorRes = null,
                  isBusy = false,
                  lockoutRemainingSeconds = 0L,
                )
              }
            }
          }
        }
      }
      is AuthUnlockResult.Failed -> {
        modalState.update {
          it?.copy(isBusy = false, errorRes = failureErrorRes)
        }
      }
      is AuthUnlockResult.LockedOut -> {
        modalState.update {
          it?.copy(
            isBusy = false,
            errorRes = null,
            lockoutRemainingSeconds = result.remainingSeconds,
          )
        }
        startModalLockoutTicker()
      }
      AuthUnlockResult.KeystoreLost -> {
        dismissSecurityModal()
        sessionManager.lock()
      }
    }
  }

  private fun startModalLockoutTicker() {
    lockoutTickerJob?.cancel()
    lockoutTickerJob =
      viewModelScope.launch {
        while (true) {
          val remaining = authRepository.remainingLockoutSeconds()
          modalState.update { it?.copy(lockoutRemainingSeconds = remaining) }
          if (remaining <= 0L) break
          delay(1_000L)
        }
      }
  }

  private fun clearVerifiedSecrets() {
    verifiedMasterKey?.let { VaultCryptoEngine.wipe(it) }
    verifiedMasterKey = null
    pendingNewPin = ""
    pendingNewPattern = null
  }

  override fun onCleared() {
    super.onCleared()
    lockoutTickerJob?.cancel()
    clearVerifiedSecrets()
  }
}
