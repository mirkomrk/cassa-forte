package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.KeyRecoveryDialog
import com.example.ui.components.PatternLockView
import com.example.ui.components.PinIndicatorRow
import com.example.ui.components.PinKeypad
import com.example.ui.security.BiometricPromptHelper
import com.example.ui.security.findFragmentActivity
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.KeyRecoveryStage
import com.example.ui.viewmodel.LockAuthMethod
import com.example.ui.viewmodel.LockUiState
import javax.crypto.Cipher

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultLockScreen(
  uiState: LockUiState,
  onSelectMethod: (LockAuthMethod) -> Unit,
  onPinDigit: (Char) -> Unit,
  onPinBackspace: () -> Unit,
  onPinSubmit: () -> Unit,
  onPatternSubmit: (List<Int>) -> Unit,
  onCreateBiometricCipher: () -> Cipher?,
  onBiometricSuccess: (Cipher) -> Unit,
  onBiometricError: (String?) -> Unit,
  onOpenRecoveryModal: () -> Unit,
  onDismissRecoveryModal: () -> Unit,
  onSelectRecoveryStage: (KeyRecoveryStage) -> Unit,
  onRecoveryCodeChange: (String) -> Unit,
  onRecoveryBackupPasswordChange: (String) -> Unit,
  onRecoveryNewPinChange: (String) -> Unit,
  onRecoveryConfirmPinChange: (String) -> Unit,
  onSubmitRecoveryCode: () -> Unit,
  onRecoveryBackupUriPicked: (Uri) -> Unit,
  onSubmitRecoveryBackupDecrypt: () -> Unit,
  onSubmitRecoveryBackupNewPin: () -> Unit,
  onConfirmVaultReset: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val context = LocalContext.current
  val promptTitle = stringResource(R.string.auth_biometric_prompt_title)
  val promptSubtitle = stringResource(R.string.auth_biometric_prompt_subtitle)
  val negativePin = stringResource(R.string.auth_biometric_negative_pin)

  val launchBiometricPrompt: () -> Unit = {
    val activity = context.findFragmentActivity()
    val cipher = onCreateBiometricCipher()
    if (activity != null && cipher != null) {
      BiometricPromptHelper.authenticateWithCipher(
        activity = activity,
        cipher = cipher,
        title = promptTitle,
        subtitle = promptSubtitle,
        negativeButtonText = negativePin,
        onAuthenticated = onBiometricSuccess,
        onFallbackOrCancel = { onSelectMethod(LockAuthMethod.PIN) },
        onError = { err -> onBiometricError(err) },
      )
    }
  }

  var autoPromptTriggered by rememberSaveable { mutableStateOf(false) }
  LaunchedEffect(
    uiState.isBiometricEnabled,
    uiState.isStrongBiometricAvailable,
    uiState.lockoutRemainingSeconds,
  ) {
    if (
      !autoPromptTriggered &&
      uiState.isBiometricEnabled &&
      uiState.isStrongBiometricAvailable &&
      uiState.lockoutRemainingSeconds == 0L
    ) {
      autoPromptTriggered = true
      launchBiometricPrompt()
    }
  }

  val isLockedOut = uiState.lockoutRemainingSeconds > 0L

  Scaffold(
    containerColor = customColors.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { innerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .windowInsetsPadding(WindowInsets.safeDrawing),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxSize()
            .widthIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Spacer(modifier = Modifier.height(10.dp))

        Image(
          painter = painterResource(R.drawable.ic_safe_logo),
          contentDescription = stringResource(R.string.cd_vault_shield),
          modifier = Modifier.size(56.dp).clip(CircleShape),
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
          text = stringResource(R.string.auth_lock_title),
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
          color = customColors.primaryText,
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
          text =
            stringResource(
              if (uiState.activeMethod == LockAuthMethod.PATTERN) {
                R.string.auth_lock_subtitle_pattern
              } else {
                R.string.auth_lock_subtitle_pin
              },
            ),
          style = MaterialTheme.typography.bodyMedium,
          color = customColors.secondaryText,
          textAlign = TextAlign.Center,
        )

        if (uiState.isPatternEnabled) {
          Spacer(modifier = Modifier.height(16.dp))
          val methods =
            listOf(
              LockAuthMethod.PIN to stringResource(R.string.auth_lock_method_pin),
              LockAuthMethod.PATTERN to stringResource(R.string.auth_lock_method_pattern),
            )
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth(0.75f)) {
            methods.forEachIndexed { index, (method, label) ->
              SegmentedButton(
                selected = uiState.activeMethod == method,
                onClick = { onSelectMethod(method) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = methods.size),
                colors =
                  SegmentedButtonDefaults.colors(
                    activeContainerColor = customColors.selectedButton,
                    activeContentColor = customColors.selectedButtonText,
                    inactiveContainerColor = customColors.surface,
                    inactiveContentColor = customColors.secondaryText,
                    activeBorderColor = customColors.border,
                    inactiveBorderColor = customColors.border,
                  ),
                modifier =
                  Modifier.testTag(
                    if (method == LockAuthMethod.PIN) "lock_method_pin" else "lock_method_pattern",
                  ),
              ) {
                Text(text = label)
              }
            }
          }
        }

        AnimatedVisibility(visible = uiState.isKeystoreSealBroken) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
            modifier =
              Modifier
                .fillMaxWidth()
                .padding(top = 14.dp)
                .testTag("lock_keystore_broken_banner"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = stringResource(R.string.lock_keystore_broken_banner),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }

        AnimatedVisibility(visible = isLockedOut) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
            modifier =
              Modifier
                .fillMaxWidth()
                .padding(top = 14.dp)
                .testTag("lock_cooldown_banner"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = Icons.Outlined.Timer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.auth_lockout_message, uiState.lockoutRemainingSeconds),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }

        val errorText =
          when {
            isLockedOut -> null
            uiState.errorRes != null -> stringResource(uiState.errorRes)
            !uiState.errorMessageText.isNullOrBlank() -> uiState.errorMessageText
            else -> null
          }

        AnimatedVisibility(visible = errorText != null) {
          errorText?.let { msg ->
            Text(
              text = msg,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(top = 10.dp).testTag("lock_error_text"),
            )
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        AnimatedContent(
          targetState = uiState.activeMethod,
          label = "lockMethodTransition",
          modifier = Modifier.fillMaxWidth(),
        ) { method ->
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            when (method) {
              LockAuthMethod.PIN -> {
                PinIndicatorRow(
                  pinLength = uiState.pinInput.length,
                  isError = uiState.errorRes != null,
                )
                Spacer(modifier = Modifier.height(18.dp))
                PinKeypad(
                  onDigitClick = onPinDigit,
                  onBackspaceClick = onPinBackspace,
                  onConfirmClick = onPinSubmit,
                  canConfirm = uiState.pinInput.length >= AuthViewModel.MIN_PIN_LENGTH,
                  canBackspace = uiState.pinInput.isNotEmpty(),
                  enabled = !isLockedOut && !uiState.isVerifying,
                )
              }
              LockAuthMethod.PATTERN -> {
                Spacer(modifier = Modifier.height(6.dp))
                PatternLockView(
                  onPatternComplete = onPatternSubmit,
                  enabled = !isLockedOut && !uiState.isVerifying,
                  isError = uiState.errorRes != null,
                  maxGridSize = 288.dp,
                )
              }
            }
          }
        }

        if (uiState.isBiometricEnabled && uiState.isStrongBiometricAvailable && !uiState.isKeystoreSealBroken) {
          Spacer(modifier = Modifier.height(22.dp))
          OutlinedButton(
            onClick = launchBiometricPrompt,
            enabled = !isLockedOut && !uiState.isVerifying,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, customColors.border),
            colors =
              ButtonDefaults.outlinedButtonColors(
                containerColor = customColors.surface,
                contentColor = customColors.primaryText,
              ),
            modifier = Modifier.height(50.dp).testTag("lock_biometric_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Fingerprint,
              contentDescription = null,
              tint = customColors.icon,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.auth_lock_use_biometric))
          }
        }

        Spacer(modifier = Modifier.height(14.dp))
        TextButton(
          onClick = onOpenRecoveryModal,
          modifier = Modifier.testTag("lock_access_help_button"),
        ) {
          Text(
            text = stringResource(R.string.lock_access_help_button),
            color = customColors.secondaryText,
          )
        }
      }
    }
  }

  uiState.recoveryModal?.let { modal ->
    KeyRecoveryDialog(
      modalState = modal,
      hasRecoveryCode = uiState.hasRecoveryCode,
      onSelectStage = onSelectRecoveryStage,
      onRecoveryCodeChange = onRecoveryCodeChange,
      onBackupPasswordChange = onRecoveryBackupPasswordChange,
      onNewPinChange = onRecoveryNewPinChange,
      onConfirmPinChange = onRecoveryConfirmPinChange,
      onSubmitRecoveryCode = onSubmitRecoveryCode,
      onBackupUriPicked = onRecoveryBackupUriPicked,
      onSubmitBackupDecrypt = onSubmitRecoveryBackupDecrypt,
      onSubmitBackupNewPin = onSubmitRecoveryBackupNewPin,
      onConfirmVaultReset = onConfirmVaultReset,
      onDismiss = onDismissRecoveryModal,
    )
  }
}
