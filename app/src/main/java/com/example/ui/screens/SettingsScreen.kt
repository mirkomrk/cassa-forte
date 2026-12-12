package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.model.CustomThemePalette
import com.example.model.SavedCustomTheme
import com.example.model.ThemeColorSlot
import com.example.model.ThemePreference
import com.example.model.ThemePreset
import com.example.ui.components.ColorPickerDialog
import com.example.ui.components.SavedThemeDialogHost
import com.example.ui.components.SecurityActionDialog
import com.example.ui.components.ThemeCustomizationSection
import com.example.ui.components.VaultSubScreenTopBar
import com.example.ui.security.BiometricPromptHelper
import com.example.ui.security.findFragmentActivity
import com.example.ui.theme.ContrastWarning
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.LockAuthMethod
import com.example.ui.viewmodel.SecurityAction
import com.example.ui.viewmodel.SettingsUiState
import javax.crypto.Cipher

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  uiState: SettingsUiState,
  onThemeSelected: (ThemePreference) -> Unit,
  onDynamicColorChanged: (Boolean) -> Unit,
  onEditingDarkPaletteChanged: (Boolean) -> Unit,
  onApplyPreset: (ThemePreset) -> Unit,
  onOpenColorPicker: (ThemeColorSlot) -> Unit,
  onDismissColorPicker: () -> Unit,
  onUpdatePaletteColor: (ThemeColorSlot, Long) -> Unit,
  onResetSinglePaletteColor: (ThemeColorSlot) -> Unit,
  onApplyContrastSuggestion: (ContrastWarning) -> Unit,
  onResetFullPalette: () -> Unit,
  onOpenSaveCustomTheme: () -> Unit,
  onApplySavedTheme: (String) -> Unit,
  onEditSavedTheme: (SavedCustomTheme) -> Unit,
  onDuplicateSavedTheme: (SavedCustomTheme) -> Unit,
  onDeleteSavedTheme: (SavedCustomTheme) -> Unit,
  onSavedThemeNameChanged: (String) -> Unit,
  onSavedThemeOverwriteColorsChanged: (Boolean) -> Unit,
  onConfirmSavedThemeDialog: () -> Unit,
  onConfirmDeleteSavedTheme: () -> Unit,
  onDismissSavedThemeDialog: () -> Unit,
  onCreateBiometricEnrollCipher: () -> Cipher?,
  onBiometricEnrollSuccess: (Cipher) -> Unit,
  onBiometricDisableRequested: () -> Unit,
  onBiometricError: (String?) -> Unit,
  onAutoLockChanged: (Boolean) -> Unit,
  onAutoLockTimeoutSelected: (Int) -> Unit,
  onOpenSecurityAction: (SecurityAction) -> Unit,
  onDismissSecurityModal: () -> Unit,
  onModalSelectVerifyMethod: (LockAuthMethod) -> Unit,
  onModalPinDigit: (Char) -> Unit,
  onModalPinBackspace: () -> Unit,
  onModalPinConfirm: () -> Unit,
  onModalPatternDrawn: (List<Int>) -> Unit,
  onCreateModalBiometricVerifyCipher: () -> Cipher?,
  onModalBiometricVerified: (Cipher) -> Unit,
  onLockNow: () -> Unit,
  onClipboardClearPreviewChanged: (Boolean) -> Unit,
  onConsumeSnackbar: () -> Unit,
  onOpenBackup: () -> Unit,
  onOpenUpdates: () -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val customColors = VaultThemeColors.current
  val snackbarHostState = remember { SnackbarHostState() }
  val enrollTitle = stringResource(R.string.auth_biometric_enroll_title)
  val enrollSubtitle = stringResource(R.string.auth_biometric_enroll_subtitle)
  val cancelLabel = stringResource(R.string.auth_biometric_negative_cancel)

  val snackbarMsgFromRes =
    uiState.snackbarMessageRes?.let { resId ->
      val arg = uiState.snackbarMessageArg
      if (arg != null) stringResource(resId, arg) else stringResource(resId)
    }
  val snackbarText = snackbarMsgFromRes ?: uiState.snackbarMessageText
  LaunchedEffect(snackbarText) {
    if (!snackbarText.isNullOrBlank()) {
      snackbarHostState.showSnackbar(snackbarText)
      onConsumeSnackbar()
    }
  }

  Scaffold(
    containerColor = customColors.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      VaultSubScreenTopBar(
        title = stringResource(R.string.settings_title),
        onBack = onBack,
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        // Appearance & Full Color Customization section
        SettingsSectionTitle(text = stringResource(R.string.settings_section_appearance))
        ThemeCustomizationSection(
          themePreference = uiState.themePreference,
          dynamicColorEnabled = uiState.dynamicColorEnabled,
          editingDarkPalette = uiState.editingDarkPalette,
          editedPalette = uiState.activeEditingPalette,
          savedCustomThemes = uiState.savedCustomThemes,
          activeSavedThemeId = uiState.activeSavedThemeId,
          contrastWarnings = uiState.contrastWarnings,
          onThemeSelected = onThemeSelected,
          onDynamicColorChanged = onDynamicColorChanged,
          onEditingDarkPaletteChanged = onEditingDarkPaletteChanged,
          onApplyPreset = onApplyPreset,
          onOpenColorPicker = onOpenColorPicker,
          onApplyContrastSuggestion = onApplyContrastSuggestion,
          onOpenSaveCustomTheme = onOpenSaveCustomTheme,
          onApplySavedTheme = onApplySavedTheme,
          onEditSavedTheme = onEditSavedTheme,
          onDuplicateSavedTheme = onDuplicateSavedTheme,
          onDeleteSavedTheme = onDeleteSavedTheme,
          onResetFullPalette = onResetFullPalette,
        )

        // Security section
        SettingsSectionTitle(text = stringResource(R.string.settings_section_security))
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            SettingsActionRow(
              icon = Icons.Outlined.Pin,
              title = stringResource(R.string.settings_change_pin_title),
              subtitle = stringResource(R.string.settings_change_pin_desc),
              onClick = { onOpenSecurityAction(SecurityAction.CHANGE_PIN) },
              testTag = "settings_change_pin_row",
            )

            HorizontalDivider(color = customColors.border)

            SettingsActionRow(
              icon = Icons.Outlined.Gesture,
              title = stringResource(R.string.settings_pattern_title),
              subtitle =
                stringResource(
                  if (uiState.isPatternEnabled) R.string.settings_pattern_desc_enabled
                  else R.string.settings_pattern_desc_disabled,
                ),
              onClick = { onOpenSecurityAction(SecurityAction.CONFIGURE_PATTERN) },
              testTag = "settings_pattern_row",
            )

            if (uiState.isPatternEnabled) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
              ) {
                TextButton(
                  onClick = { onOpenSecurityAction(SecurityAction.DISABLE_PATTERN) },
                  modifier = Modifier.testTag("settings_disable_pattern_button"),
                ) {
                  Text(
                    text = stringResource(R.string.settings_pattern_disable),
                    color = MaterialTheme.colorScheme.error,
                  )
                }
              }
            }

            HorizontalDivider(color = customColors.border)

            SettingsActionRow(
              icon = Icons.Outlined.Key,
              title = stringResource(R.string.settings_recovery_key_title),
              subtitle =
                stringResource(
                  if (uiState.hasRecoveryCode) R.string.settings_recovery_key_desc_configured
                  else R.string.settings_recovery_key_desc_empty,
                ),
              onClick = { onOpenSecurityAction(SecurityAction.GENERATE_RECOVERY_KEY) },
              testTag = "settings_recovery_key_row",
            )

            HorizontalDivider(color = customColors.border)

            SettingsToggleRow(
              icon = Icons.Outlined.Fingerprint,
              title = stringResource(R.string.settings_biometric_title),
              subtitle =
                stringResource(
                  if (uiState.isBiometricAvailable) R.string.settings_biometric_desc
                  else R.string.settings_biometric_unavailable,
                ),
              checked = uiState.isBiometricEnabled,
              enabled = uiState.isBiometricAvailable || uiState.isBiometricEnabled,
              onCheckedChange = { enable ->
                if (!enable) {
                  onBiometricDisableRequested()
                } else {
                  val activity = context.findFragmentActivity()
                  val cipher = onCreateBiometricEnrollCipher()
                  if (activity != null && cipher != null) {
                    BiometricPromptHelper.authenticateWithCipher(
                      activity = activity,
                      cipher = cipher,
                      title = enrollTitle,
                      subtitle = enrollSubtitle,
                      negativeButtonText = cancelLabel,
                      onAuthenticated = onBiometricEnrollSuccess,
                      onFallbackOrCancel = {},
                      onError = { err -> onBiometricError(err) },
                    )
                  }
                }
              },
              testTag = "settings_biometric_switch",
            )

            HorizontalDivider(color = customColors.border)

            SettingsToggleRow(
              icon = Icons.Outlined.Timer,
              title = stringResource(R.string.settings_autolock_title),
              subtitle = stringResource(R.string.settings_autolock_desc),
              checked = uiState.autoLockEnabled,
              onCheckedChange = onAutoLockChanged,
              testTag = "settings_autolock_switch",
            )

            AnimatedVisibility(visible = uiState.autoLockEnabled) {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  text = stringResource(R.string.settings_autolock_timeout_label),
                  style = MaterialTheme.typography.labelLarge,
                  color = customColors.secondaryText,
                )
                val timeoutOptions =
                  listOf(
                    30 to stringResource(R.string.settings_autolock_30s),
                    60 to stringResource(R.string.settings_autolock_1m),
                    300 to stringResource(R.string.settings_autolock_5m),
                  )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                  timeoutOptions.forEachIndexed { index, (seconds, label) ->
                    SegmentedButton(
                      selected = uiState.autoLockTimeoutSeconds == seconds,
                      onClick = { onAutoLockTimeoutSelected(seconds) },
                      shape =
                        SegmentedButtonDefaults.itemShape(
                          index = index,
                          count = timeoutOptions.size,
                        ),
                      colors =
                        SegmentedButtonDefaults.colors(
                          activeContainerColor = customColors.selectedButton,
                          activeContentColor = customColors.selectedButtonText,
                          inactiveContainerColor = customColors.surface,
                          inactiveContentColor = customColors.secondaryText,
                          activeBorderColor = customColors.border,
                          inactiveBorderColor = customColors.border,
                        ),
                      modifier = Modifier.testTag("settings_autolock_timeout_$seconds"),
                    ) {
                      Text(text = label, style = MaterialTheme.typography.labelMedium)
                    }
                  }
                }
              }
            }

            HorizontalDivider(color = customColors.border)

            OutlinedButton(
              onClick = onLockNow,
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, customColors.border),
              colors =
                ButtonDefaults.outlinedButtonColors(
                  contentColor = customColors.primaryText,
                ),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_lock_now_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = customColors.icon,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(text = stringResource(R.string.settings_lock_now))
            }

            HorizontalDivider(color = customColors.border)

            SettingsToggleRow(
              icon = Icons.Outlined.CleaningServices,
              title = stringResource(R.string.settings_clipboard_title),
              subtitle = stringResource(R.string.settings_clipboard_desc),
              checked = uiState.clipboardClearPreviewEnabled,
              onCheckedChange = onClipboardClearPreviewChanged,
              testTag = "settings_clipboard_switch",
            )
          }
        }

        // Data & Backup section
        SettingsSectionTitle(text = stringResource(R.string.settings_section_data))
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                  .clickable(onClick = onOpenBackup)
                  .padding(16.dp)
                  .testTag("settings_open_backup_card"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.CloudSync,
                contentDescription = null,
                tint = customColors.icon,
                modifier = Modifier.size(22.dp),
              )
              Spacer(modifier = Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.settings_backup_shortcut),
                  style = MaterialTheme.typography.titleSmall,
                  color = customColors.primaryText,
                )
                Text(
                  text = stringResource(R.string.settings_backup_shortcut_desc),
                  style = MaterialTheme.typography.bodySmall,
                  color = customColors.secondaryText,
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = customColors.icon,
              )
            }

            HorizontalDivider(color = customColors.border)

            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp))
                  .clickable(onClick = onOpenUpdates)
                  .padding(16.dp)
                  .testTag("settings_open_updates_card"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.SystemUpdate,
                contentDescription = null,
                tint = customColors.icon,
                modifier = Modifier.size(22.dp),
              )
              Spacer(modifier = Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.settings_updates_title),
                  style = MaterialTheme.typography.titleSmall,
                  color = customColors.primaryText,
                )
                Text(
                  text =
                    stringResource(
                      R.string.settings_updates_desc,
                      BuildConfig.VERSION_NAME,
                    ),
                  style = MaterialTheme.typography.bodySmall,
                  color = customColors.secondaryText,
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = customColors.icon,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
          text = stringResource(R.string.settings_version_footer, BuildConfig.VERSION_NAME),
          style = MaterialTheme.typography.labelMedium,
          color = customColors.secondaryText,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        )
      }
    }
  }

  uiState.activeColorPickerSlot?.let { slot ->
    val editedPalette = uiState.activeEditingPalette
    val defaultSlotArgb =
      CustomThemePalette.defaultFor(uiState.editingDarkPalette).colorFor(slot)
    ColorPickerDialog(
      slot = slot,
      initialArgb = editedPalette.colorFor(slot),
      defaultSlotArgb = defaultSlotArgb,
      currentPalette = editedPalette,
      onApply = { argb -> onUpdatePaletteColor(slot, argb) },
      onResetSingle = { onResetSinglePaletteColor(slot) },
      onDismiss = onDismissColorPicker,
    )
  }

  uiState.securityModal?.let { modal ->
    SecurityActionDialog(
      modalState = modal,
      onSelectVerifyMethod = onModalSelectVerifyMethod,
      onPinDigit = onModalPinDigit,
      onPinBackspace = onModalPinBackspace,
      onPinConfirm = onModalPinConfirm,
      onPatternDrawn = onModalPatternDrawn,
      onCreateBiometricVerifyCipher = onCreateModalBiometricVerifyCipher,
      onBiometricVerified = onModalBiometricVerified,
      onBiometricError = onBiometricError,
      onDismiss = onDismissSecurityModal,
      clipboardAutoClearEnabled = uiState.clipboardClearPreviewEnabled,
    )
  }

  SavedThemeDialogHost(
    dialogState = uiState.savedThemeDialog,
    onNameChanged = onSavedThemeNameChanged,
    onOverwriteColorsChanged = onSavedThemeOverwriteColorsChanged,
    onConfirmSaveOrEdit = onConfirmSavedThemeDialog,
    onConfirmDelete = onConfirmDeleteSavedTheme,
    onDismiss = onDismissSavedThemeDialog,
  )
}

@Composable
private fun SettingsSectionTitle(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = VaultThemeColors.current.secondaryText,
    modifier = Modifier.padding(horizontal = 4.dp),
  )
}

@Composable
private fun SettingsActionRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  testTag: String,
) {
  val customColors = VaultThemeColors.current
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .clickable(onClick = onClick)
        .padding(vertical = 6.dp)
        .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = customColors.icon,
      modifier = Modifier.size(22.dp),
    )

    Spacer(modifier = Modifier.width(14.dp))

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = customColors.primaryText,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = customColors.secondaryText,
      )
    }

    Spacer(modifier = Modifier.width(8.dp))

    Icon(
      imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
      contentDescription = null,
      tint = customColors.icon,
    )
  }
}

@Composable
private fun SettingsToggleRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
  enabled: Boolean = true,
) {
  val customColors = VaultThemeColors.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = customColors.icon,
      modifier = Modifier.size(22.dp),
    )

    Spacer(modifier = Modifier.width(14.dp))

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = customColors.primaryText,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = customColors.secondaryText,
      )
    }

    Spacer(modifier = Modifier.width(10.dp))

    Switch(
      checked = checked,
      enabled = enabled,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}
