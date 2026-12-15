package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.KeyRecoveryModalState
import com.example.ui.viewmodel.KeyRecoveryStage

@Composable
fun KeyRecoveryDialog(
  modalState: KeyRecoveryModalState,
  hasRecoveryCode: Boolean,
  onSelectStage: (KeyRecoveryStage) -> Unit,
  onRecoveryCodeChange: (String) -> Unit,
  onBackupPasswordChange: (String) -> Unit,
  onNewPinChange: (String) -> Unit,
  onConfirmPinChange: (String) -> Unit,
  onSubmitRecoveryCode: () -> Unit,
  onBackupUriPicked: (Uri) -> Unit,
  onSubmitBackupDecrypt: () -> Unit,
  onSubmitBackupNewPin: () -> Unit,
  onConfirmVaultReset: () -> Unit,
  onDismiss: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val setExternalPickerActive = LocalExternalPickerActive.current
  val onPrimary =
    Color(ThemeContrastChecker.bestOnColorArgb(customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL))
  val restoreLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      setExternalPickerActive(false)
      if (uri != null) {
        onBackupUriPicked(uri)
      }
    }

  val textFieldColors =
    OutlinedTextFieldDefaults.colors(
      focusedTextColor = customColors.primaryText,
      unfocusedTextColor = customColors.primaryText,
      focusedBorderColor = customColors.primaryButton,
      unfocusedBorderColor = customColors.border,
      focusedLabelColor = customColors.primaryButton,
      unfocusedLabelColor = customColors.secondaryText,
      focusedPlaceholderColor = customColors.secondaryText,
      unfocusedPlaceholderColor = customColors.secondaryText,
      cursorColor = customColors.primaryButton,
    )

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        securePolicy = VaultScreenSecurity.dialogSecurePolicy,
      ),
  ) {
    VaultAdaptiveContainer { spec ->
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = customColors.surface,
        border = BorderStroke(1.dp, customColors.border),
        modifier =
          Modifier
            .widthIn(max = spec.dialogMaxWidth)
            .heightIn(max = (spec.maxHeight * 0.92f).coerceAtLeast(320.dp))
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = if (spec.isUltraCompactWidth) 12.dp else 18.dp, vertical = 12.dp)
            .testTag("key_recovery_dialog"),
      ) {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(if (spec.isUltraCompactWidth) 16.dp else 22.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
        when (modalState.stage) {
          KeyRecoveryStage.MENU -> {
            Text(
              text = stringResource(R.string.lock_recovery_sheet_title),
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
              color = customColors.primaryText,
            )
            Text(
              text = stringResource(R.string.lock_recovery_sheet_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = customColors.secondaryText,
            )

            RecoveryOptionCard(
              icon = Icons.Outlined.Key,
              title = stringResource(R.string.lock_recover_with_code_title),
              subtitle =
                stringResource(
                  if (hasRecoveryCode) R.string.lock_recover_with_code_desc
                  else R.string.recovery_not_configured,
                ),
              enabled = hasRecoveryCode,
              onClick = { onSelectStage(KeyRecoveryStage.RECOVER_WITH_CODE) },
              testTag = "recovery_option_code",
            )

            RecoveryOptionCard(
              icon = Icons.Outlined.CloudDownload,
              title = stringResource(R.string.lock_recover_backup_title),
              subtitle = stringResource(R.string.lock_recover_backup_desc),
              enabled = true,
              onClick = {
                setExternalPickerActive(true)
                runCatching { restoreLauncher.launch(arrayOf("*/*")) }
                  .onFailure { setExternalPickerActive(false) }
              },
              testTag = "recovery_option_backup",
            )

            RecoveryOptionCard(
              icon = Icons.Outlined.DeleteForever,
              title = stringResource(R.string.lock_reset_vault_title),
              subtitle = stringResource(R.string.lock_reset_vault_desc),
              enabled = true,
              isDestructive = true,
              onClick = { onSelectStage(KeyRecoveryStage.CONFIRM_VAULT_RESET) },
              testTag = "recovery_option_reset",
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              TextButton(onClick = onDismiss) {
                Text(
                  text = stringResource(R.string.add_cancel_button),
                  color = customColors.secondaryText,
                )
              }
            }
          }

          KeyRecoveryStage.RECOVER_WITH_CODE -> {
            Text(
              text = stringResource(R.string.lock_recover_with_code_title),
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
              color = customColors.primaryText,
            )
            val hasInvalidRecoveryChars = !modalState.recoveryInvalidCharsWarning.isNullOrBlank()
            val hasCodeError =
              hasInvalidRecoveryChars ||
                modalState.errorRes == R.string.recovery_error_unsupported_chars ||
                modalState.errorRes == R.string.recovery_error_incomplete_code ||
                modalState.errorRes == R.string.recovery_error_invalid_code
            OutlinedTextField(
              value = modalState.recoveryCodeInput,
              onValueChange = onRecoveryCodeChange,
              label = { Text(stringResource(R.string.recovery_code_label)) },
              placeholder = { Text(stringResource(R.string.recovery_code_placeholder)) },
              isError = hasCodeError,
              supportingText = {
                val invalidCharsText = modalState.recoveryInvalidCharsWarning
                Text(
                  text =
                    if (!invalidCharsText.isNullOrBlank()) {
                      stringResource(R.string.recovery_error_unsupported_chars, invalidCharsText)
                    } else {
                      stringResource(R.string.recovery_code_helper)
                    },
                  color =
                    if (!invalidCharsText.isNullOrBlank()) MaterialTheme.colorScheme.error
                    else customColors.secondaryText,
                )
              },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              colors = textFieldColors,
              modifier = Modifier.fillMaxWidth().testTag("recovery_code_input"),
            )
            OutlinedTextField(
              value = modalState.newPinInput,
              onValueChange = onNewPinChange,
              label = { Text(stringResource(R.string.recovery_new_pin_label)) },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              shape = RoundedCornerShape(12.dp),
              colors = textFieldColors,
              modifier = Modifier.fillMaxWidth().testTag("recovery_new_pin_input"),
            )
            OutlinedTextField(
              value = modalState.confirmPinInput,
              onValueChange = onConfirmPinChange,
              label = { Text(stringResource(R.string.recovery_confirm_pin_label)) },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              shape = RoundedCornerShape(12.dp),
              colors = textFieldColors,
              modifier = Modifier.fillMaxWidth().testTag("recovery_confirm_pin_input"),
            )

            modalState.errorRes?.let { errId ->
              val formattedError =
                when {
                  modalState.errorArgString != null ->
                    stringResource(errId, modalState.errorArgString)
                  modalState.errorArgInt != null ->
                    stringResource(errId, modalState.errorArgInt)
                  else -> stringResource(errId)
                }
              Text(
                text = formattedError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = { onSelectStage(KeyRecoveryStage.MENU) },
                enabled = !modalState.isBusy,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, customColors.border),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = customColors.primaryText),
                modifier = Modifier.height(48.dp),
              ) {
                Text(stringResource(R.string.auth_setup_back_step))
              }
              Button(
                onClick = onSubmitRecoveryCode,
                enabled = !modalState.isBusy,
                shape = RoundedCornerShape(12.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = customColors.primaryButton,
                    contentColor = onPrimary,
                  ),
                modifier = Modifier.weight(1f).height(48.dp).testTag("recovery_submit_button"),
              ) {
                Text(stringResource(R.string.recovery_submit_button))
              }
            }
          }

          KeyRecoveryStage.RESTORE_BACKUP_PASSWORD -> {
            Text(
              text = stringResource(R.string.backup_restore_dialog_title),
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
              color = customColors.primaryText,
            )
            Text(
              text = stringResource(R.string.backup_restore_dialog_desc),
              style = MaterialTheme.typography.bodySmall,
              color = customColors.secondaryText,
            )
            OutlinedTextField(
              value = modalState.backupPasswordInput,
              onValueChange = onBackupPasswordChange,
              label = { Text(stringResource(R.string.backup_password_label)) },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              shape = RoundedCornerShape(12.dp),
              colors = textFieldColors,
              modifier = Modifier.fillMaxWidth(),
            )
            modalState.errorRes?.let { errId ->
              Text(
                text = stringResource(errId),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = { onSelectStage(KeyRecoveryStage.MENU) },
                enabled = !modalState.isBusy,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, customColors.border),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = customColors.primaryText),
                modifier = Modifier.height(48.dp),
              ) {
                Text(stringResource(R.string.auth_setup_back_step))
              }
              Button(
                onClick = onSubmitBackupDecrypt,
                enabled = !modalState.isBusy,
                shape = RoundedCornerShape(12.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = customColors.primaryButton,
                    contentColor = onPrimary,
                  ),
                modifier = Modifier.weight(1f).height(48.dp),
              ) {
                Text(stringResource(R.string.auth_setup_continue_button))
              }
            }
          }

          KeyRecoveryStage.RESTORE_BACKUP_NEW_PIN -> {
            Text(
              text = stringResource(R.string.backup_restore_set_pin_title),
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
              color = customColors.primaryText,
            )
            Text(
              text = stringResource(R.string.backup_restore_set_pin_desc),
              style = MaterialTheme.typography.bodySmall,
              color = customColors.secondaryText,
            )
            OutlinedTextField(
              value = modalState.newPinInput,
              onValueChange = onNewPinChange,
              label = { Text(stringResource(R.string.recovery_new_pin_label)) },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              shape = RoundedCornerShape(12.dp),
              colors = textFieldColors,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = modalState.confirmPinInput,
              onValueChange = onConfirmPinChange,
              label = { Text(stringResource(R.string.recovery_confirm_pin_label)) },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
              shape = RoundedCornerShape(12.dp),
              colors = textFieldColors,
              modifier = Modifier.fillMaxWidth(),
            )
            modalState.errorRes?.let { errId ->
              Text(
                text = stringResource(errId),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
            Button(
              onClick = onSubmitBackupNewPin,
              enabled = !modalState.isBusy,
              shape = RoundedCornerShape(12.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = customColors.primaryButton,
                  contentColor = onPrimary,
                ),
              modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
              Text(stringResource(R.string.recovery_submit_button))
            }
          }

          KeyRecoveryStage.CONFIRM_VAULT_RESET -> {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
              )
              Text(
                text = stringResource(R.string.reset_vault_confirm_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.error,
              )
            }
            Text(
              text = stringResource(R.string.reset_vault_confirm_body),
              style = MaterialTheme.typography.bodyMedium,
              color = customColors.secondaryText,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = { onSelectStage(KeyRecoveryStage.MENU) },
                enabled = !modalState.isBusy,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, customColors.border),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = customColors.primaryText),
                modifier = Modifier.height(48.dp),
              ) {
                Text(stringResource(R.string.add_cancel_button))
              }
              Button(
                onClick = onConfirmVaultReset,
                enabled = !modalState.isBusy,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                  ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("confirm_vault_reset_button"),
              ) {
                Text(
                  text = stringResource(R.string.reset_vault_confirm_button),
                  textAlign = TextAlign.Center,
                )
              }
            }
          }
        }
      }
    }
  }
}
}

@Composable
private fun RecoveryOptionCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  enabled: Boolean,
  onClick: () -> Unit,
  testTag: String,
  isDestructive: Boolean = false,
) {
  val customColors = VaultThemeColors.current
  Surface(
    shape = RoundedCornerShape(12.dp),
    color =
      if (isDestructive) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
      else customColors.background,
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (isDestructive) MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
          else customColors.border,
      ),
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .clickable(enabled = enabled, onClick = onClick)
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint =
          when {
            !enabled -> customColors.secondaryText.copy(alpha = 0.4f)
            isDestructive -> MaterialTheme.colorScheme.error
            else -> customColors.icon
          },
        modifier = Modifier.size(22.dp),
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color =
            if (enabled) customColors.primaryText
            else customColors.secondaryText.copy(alpha = 0.5f),
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = customColors.secondaryText,
        )
      }
    }
  }
}
