package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.security.VaultClipboardHelper
import com.example.ui.security.BiometricPromptHelper
import com.example.ui.security.findFragmentActivity
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultMonoTextStyle
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.LockAuthMethod
import com.example.ui.viewmodel.SecurityModalStage
import com.example.ui.viewmodel.SecurityModalState
import javax.crypto.Cipher

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityActionDialog(
  modalState: SecurityModalState,
  onSelectVerifyMethod: (LockAuthMethod) -> Unit,
  onPinDigit: (Char) -> Unit,
  onPinBackspace: () -> Unit,
  onPinConfirm: () -> Unit,
  onPatternDrawn: (List<Int>) -> Unit,
  onCreateBiometricVerifyCipher: () -> Cipher?,
  onBiometricVerified: (Cipher) -> Unit,
  onBiometricError: (String?) -> Unit,
  onDismiss: () -> Unit,
  clipboardAutoClearEnabled: Boolean = true,
) {
  val context = LocalContext.current
  val customColors = VaultThemeColors.current
  val onPrimary =
    Color(ThemeContrastChecker.bestOnColorArgb(customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL))
  val promptTitle = stringResource(R.string.auth_verify_title)
  val promptSubtitle = stringResource(R.string.auth_verify_subtitle)
  val cancelLabel = stringResource(R.string.auth_biometric_negative_cancel)
  var copiedNotice by remember { mutableStateOf(false) }

  val titleRes =
    when (modalState.stage) {
      SecurityModalStage.VERIFY_IDENTITY -> R.string.auth_verify_title
      SecurityModalStage.ENTER_NEW_PIN -> R.string.auth_change_pin_new_title
      SecurityModalStage.CONFIRM_NEW_PIN -> R.string.auth_change_pin_confirm_title
      SecurityModalStage.DRAW_NEW_PATTERN -> R.string.auth_pattern_setup_title
      SecurityModalStage.CONFIRM_NEW_PATTERN -> R.string.auth_pattern_confirm_title
      SecurityModalStage.SHOW_RECOVERY_KEY -> R.string.recovery_key_dialog_title
    }

  val isVerifyLockedOut =
    modalState.stage == SecurityModalStage.VERIFY_IDENTITY && modalState.lockoutRemainingSeconds > 0L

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
            .padding(horizontal = if (spec.isUltraCompactWidth) 12.dp else 18.dp, vertical = 12.dp)
            .testTag("security_action_dialog"),
      ) {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(if (spec.isUltraCompactWidth) 16.dp else 22.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = customColors.primaryText,
            textAlign = TextAlign.Center,
          )

        if (modalState.stage == SecurityModalStage.SHOW_RECOVERY_KEY) {
          Spacer(modifier = Modifier.height(8.dp))
          Text(
            text = stringResource(R.string.recovery_key_dialog_warning),
            style = MaterialTheme.typography.bodySmall,
            color = customColors.secondaryText,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(16.dp))
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = customColors.background,
            border = BorderStroke(1.dp, customColors.border),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Key,
                contentDescription = null,
                tint = customColors.icon,
              )
              Text(
                text = modalState.generatedRecoveryCode,
                style = VaultMonoTextStyle.copy(fontWeight = FontWeight.SemiBold),
                color = customColors.primaryText,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("recovery_key_code_text"),
              )
            }
          }
          if (copiedNotice) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = stringResource(R.string.recovery_key_copied),
              style = MaterialTheme.typography.labelMedium,
              color = customColors.primaryButton,
            )
          }
          Spacer(modifier = Modifier.height(16.dp))
          OutlinedButton(
            onClick = {
              VaultClipboardHelper.copySensitive(
                context = context,
                label = "Cassa Forte Recovery Key",
                text = modalState.generatedRecoveryCode,
                autoClearEnabled = clipboardAutoClearEnabled,
              )
              copiedNotice = true
            },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, customColors.border),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = customColors.primaryText),
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.ContentCopy,
              contentDescription = null,
              tint = customColors.icon,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.recovery_key_copy_button))
          }
          Spacer(modifier = Modifier.height(10.dp))
          Button(
            onClick = onDismiss,
            shape = RoundedCornerShape(12.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = customColors.primaryButton,
                contentColor = onPrimary,
              ),
            modifier = Modifier.fillMaxWidth().height(48.dp),
          ) {
            Text(stringResource(R.string.recovery_key_done_button))
          }
          return@Column
        }

        if (modalState.stage == SecurityModalStage.VERIFY_IDENTITY) {
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = stringResource(R.string.auth_verify_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = customColors.secondaryText,
            textAlign = TextAlign.Center,
          )

          if (modalState.canVerifyWithPattern) {
            Spacer(modifier = Modifier.height(12.dp))
            val methods =
              listOf(
                LockAuthMethod.PIN to stringResource(R.string.auth_lock_method_pin),
                LockAuthMethod.PATTERN to stringResource(R.string.auth_lock_method_pattern),
              )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth(0.85f)) {
              methods.forEachIndexed { index, (method, label) ->
                SegmentedButton(
                  selected = modalState.verifyMethod == method,
                  onClick = { onSelectVerifyMethod(method) },
                  shape = SegmentedButtonDefaults.itemShape(index = index, count = methods.size),
                  colors =
                    SegmentedButtonDefaults.colors(
                      activeContainerColor = customColors.selectedButton,
                      activeContentColor = customColors.selectedButtonText,
                      inactiveContainerColor = customColors.background,
                      inactiveContentColor = customColors.secondaryText,
                      activeBorderColor = customColors.border,
                      inactiveBorderColor = customColors.border,
                    ),
                ) {
                  Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }

        AnimatedVisibility(visible = isVerifyLockedOut) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = Icons.Outlined.Timer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text =
                  stringResource(
                    R.string.auth_lockout_message,
                    modalState.lockoutRemainingSeconds,
                  ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }

        AnimatedVisibility(visible = !isVerifyLockedOut && modalState.errorRes != null) {
          modalState.errorRes?.let { errId ->
            Text(
              text = stringResource(errId),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(top = 10.dp),
            )
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val showPattern =
          modalState.stage == SecurityModalStage.DRAW_NEW_PATTERN ||
            modalState.stage == SecurityModalStage.CONFIRM_NEW_PATTERN ||
            (modalState.stage == SecurityModalStage.VERIFY_IDENTITY &&
              modalState.verifyMethod == LockAuthMethod.PATTERN)

        if (showPattern) {
          PatternLockView(
            onPatternComplete = onPatternDrawn,
            enabled = !isVerifyLockedOut && !modalState.isBusy,
            isError = modalState.errorRes != null,
            maxGridSize = minOf(spec.patternMaxSize, 256.dp),
          )
        } else {
          PinIndicatorRow(
            pinLength = modalState.pinInput.length,
            isError = modalState.errorRes != null,
          )
          Spacer(modifier = Modifier.height(12.dp))
          PinKeypad(
            onDigitClick = onPinDigit,
            onBackspaceClick = onPinBackspace,
            onConfirmClick = onPinConfirm,
            canConfirm = modalState.pinInput.length >= AuthViewModel.MIN_PIN_LENGTH,
            canBackspace = modalState.pinInput.isNotEmpty(),
            enabled = !isVerifyLockedOut && !modalState.isBusy,
            buttonSize = minOf(spec.pinButtonSize, 62.dp),
            rowSpacing = spec.pinRowSpacing,
            columnSpacing = spec.pinColumnSpacing,
          )
        }

        if (
          modalState.stage == SecurityModalStage.VERIFY_IDENTITY &&
          modalState.canVerifyWithBiometric
        ) {
          Spacer(modifier = Modifier.height(14.dp))
          OutlinedButton(
            onClick = {
              val activity = context.findFragmentActivity()
              val cipher = onCreateBiometricVerifyCipher()
              if (activity != null && cipher != null) {
                BiometricPromptHelper.authenticateWithCipher(
                  activity = activity,
                  cipher = cipher,
                  title = promptTitle,
                  subtitle = promptSubtitle,
                  negativeButtonText = cancelLabel,
                  onAuthenticated = onBiometricVerified,
                  onFallbackOrCancel = {},
                  onError = { err -> onBiometricError(err) },
                )
              }
            },
            enabled = !isVerifyLockedOut && !modalState.isBusy,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, customColors.border),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = customColors.primaryText),
          ) {
            Icon(
              imageVector = Icons.Outlined.Fingerprint,
              contentDescription = null,
              tint = customColors.icon,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.auth_lock_use_biometric))
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        TextButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("security_dialog_cancel"),
        ) {
          Text(
            text = stringResource(R.string.add_cancel_button),
            color = customColors.secondaryText,
          )
        }
      }
    }
  }
}
}
