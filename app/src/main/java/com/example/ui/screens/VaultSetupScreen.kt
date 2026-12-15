package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.security.VaultClipboardHelper
import com.example.ui.components.PatternLockView
import com.example.ui.components.PinIndicatorRow
import com.example.ui.components.PinKeypad
import com.example.ui.components.VaultScreenSecurity
import com.example.ui.security.BiometricPromptHelper
import com.example.ui.security.findFragmentActivity
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultMonoTextStyle
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.PatternDrawStage
import com.example.ui.viewmodel.SetupStep
import com.example.ui.viewmodel.SetupUiState
import javax.crypto.Cipher

@Composable
fun VaultSetupScreen(
  uiState: SetupUiState,
  onPinDigit: (Char) -> Unit,
  onPinBackspace: () -> Unit,
  onPinConfirmStep: () -> Unit,
  onStepBack: () -> Unit,
  onOpenPatternDialog: () -> Unit,
  onDismissPatternDialog: () -> Unit,
  onPatternDrawn: (List<Int>) -> Unit,
  onRemovePattern: () -> Unit,
  onCreateBiometricCipher: () -> Cipher?,
  onBiometricSuccess: (Cipher) -> Unit,
  onBiometricError: (String?) -> Unit,
  onRemoveBiometric: () -> Unit,
  onGenerateRecoveryCode: () -> Unit,
  onDismissRecoveryDialog: () -> Unit,
  onCompleteSetup: () -> Unit,
  clipboardAutoClearEnabled: Boolean = true,
) {
  val customColors = VaultThemeColors.current
  val onPrimary =
    Color(ThemeContrastChecker.bestOnColorArgb(customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL))
  val context = LocalContext.current
  val enrollTitle = stringResource(R.string.auth_biometric_enroll_title)
  val enrollSubtitle = stringResource(R.string.auth_biometric_enroll_subtitle)
  val enrollCancel = stringResource(R.string.auth_biometric_negative_cancel)
  var recoveryCopied by remember { mutableStateOf(false) }

  Scaffold(
    containerColor = customColors.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { innerPadding ->
    VaultAdaptiveContainer(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .windowInsetsPadding(WindowInsets.safeDrawing),
    ) { spec ->
      val contentMaxWidth =
        if (spec.useSplitAuthLayout || spec.useTwoColumnLayout) spec.wideContentMaxWidth
        else spec.singleColumnMaxWidth

      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = if (spec.useSplitAuthLayout) Alignment.Center else Alignment.TopCenter,
      ) {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .widthIn(max = contentMaxWidth)
              .verticalScroll(rememberScrollState())
              .padding(horizontal = spec.horizontalPadding, vertical = spec.verticalPadding),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          if (!spec.isShortHeight) {
            Spacer(modifier = Modifier.height(6.dp))
          }

          AnimatedContent(
            targetState = uiState.step,
            label = "setupStepTransition",
            modifier = Modifier.fillMaxWidth(),
          ) { step ->
            when (step) {
              SetupStep.CREATE_PIN, SetupStep.CONFIRM_PIN -> {
                val isConfirm = step == SetupStep.CONFIRM_PIN
                val activePin = if (isConfirm) uiState.confirmPinInput else uiState.pinInput

                if (spec.useSplitAuthLayout) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(
                      modifier = Modifier.weight(1f),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Image(
                        painter = painterResource(R.drawable.ic_safe_logo),
                        contentDescription = stringResource(R.string.cd_vault_shield),
                        modifier = Modifier.size(if (spec.isShortHeight) 46.dp else 56.dp).clip(CircleShape),
                      )
                      Text(
                        text = stringResource(R.string.auth_setup_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = customColors.primaryText,
                        textAlign = TextAlign.Center,
                      )
                      SetupStepIndicators(activeIndex = uiState.step.ordinal)
                      Text(
                        text =
                          stringResource(
                            if (isConfirm) R.string.auth_setup_step_confirm_pin
                            else R.string.auth_setup_step_create_pin,
                          ),
                        style = MaterialTheme.typography.titleMedium,
                        color = customColors.primaryText,
                        textAlign = TextAlign.Center,
                      )
                      if (!isConfirm) {
                        Text(
                          text = stringResource(R.string.auth_setup_subtitle),
                          style = MaterialTheme.typography.bodySmall,
                          color = customColors.secondaryText,
                          textAlign = TextAlign.Center,
                        )
                      }
                      Spacer(modifier = Modifier.height(4.dp))
                      PinIndicatorRow(
                        pinLength = activePin.length,
                        isError = uiState.errorRes != null,
                      )
                      AnimatedVisibility(visible = uiState.errorRes != null) {
                        uiState.errorRes?.let { errorId ->
                          Text(
                            text = stringResource(errorId),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp),
                          )
                        }
                      }
                    }

                    Column(
                      modifier = Modifier.weight(1f),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                      PinKeypad(
                        onDigitClick = onPinDigit,
                        onBackspaceClick = onPinBackspace,
                        onConfirmClick = onPinConfirmStep,
                        canConfirm = activePin.length >= AuthViewModel.MIN_PIN_LENGTH,
                        canBackspace = activePin.isNotEmpty(),
                        buttonSize = spec.pinButtonSize,
                        rowSpacing = spec.pinRowSpacing,
                        columnSpacing = spec.pinColumnSpacing,
                      )
                      SetupPinActionRow(
                        isConfirm = isConfirm,
                        canConfirm = activePin.length >= AuthViewModel.MIN_PIN_LENGTH,
                        onStepBack = onStepBack,
                        onPinConfirmStep = onPinConfirmStep,
                        onPrimary = onPrimary,
                        modifier = Modifier.widthIn(max = 320.dp),
                      )
                    }
                  }
                } else {
                  Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                  ) {
                    Image(
                      painter = painterResource(R.drawable.ic_safe_logo),
                      contentDescription = stringResource(R.string.cd_vault_shield),
                      modifier = Modifier.size(if (spec.isUltraCompactWidth) 48.dp else 56.dp).clip(CircleShape),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                      text = stringResource(R.string.auth_setup_title),
                      style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = customColors.primaryText,
                      textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SetupStepIndicators(activeIndex = uiState.step.ordinal)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                      text =
                        stringResource(
                          if (isConfirm) R.string.auth_setup_step_confirm_pin
                          else R.string.auth_setup_step_create_pin,
                        ),
                      style = MaterialTheme.typography.titleMedium,
                      color = customColors.primaryText,
                      textAlign = TextAlign.Center,
                    )
                    if (!isConfirm) {
                      Spacer(modifier = Modifier.height(6.dp))
                      Text(
                        text = stringResource(R.string.auth_setup_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = customColors.secondaryText,
                        textAlign = TextAlign.Center,
                      )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    PinIndicatorRow(
                      pinLength = activePin.length,
                      isError = uiState.errorRes != null,
                    )
                    AnimatedVisibility(visible = uiState.errorRes != null) {
                      uiState.errorRes?.let { errorId ->
                        Text(
                          text = stringResource(errorId),
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.error,
                          textAlign = TextAlign.Center,
                          modifier = Modifier.padding(top = 6.dp),
                        )
                      }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    PinKeypad(
                      onDigitClick = onPinDigit,
                      onBackspaceClick = onPinBackspace,
                      onConfirmClick = onPinConfirmStep,
                      canConfirm = activePin.length >= AuthViewModel.MIN_PIN_LENGTH,
                      canBackspace = activePin.isNotEmpty(),
                      buttonSize = spec.pinButtonSize,
                      rowSpacing = spec.pinRowSpacing,
                      columnSpacing = spec.pinColumnSpacing,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    SetupPinActionRow(
                      isConfirm = isConfirm,
                      canConfirm = activePin.length >= AuthViewModel.MIN_PIN_LENGTH,
                      onStepBack = onStepBack,
                      onPinConfirmStep = onPinConfirmStep,
                      onPrimary = onPrimary,
                      modifier = Modifier.fillMaxWidth(),
                    )
                  }
                }
              }

              SetupStep.OPTIONAL_METHODS -> {
                val hasRecovery = !uiState.recoveryCode.isNullOrBlank()
                Column(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .widthIn(max = if (spec.useTwoColumnLayout) 760.dp else spec.singleColumnMaxWidth),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Image(
                    painter = painterResource(R.drawable.ic_safe_logo),
                    contentDescription = stringResource(R.string.cd_vault_shield),
                    modifier = Modifier.size(if (spec.isShortHeight) 46.dp else 54.dp).clip(CircleShape),
                  )
                  Text(
                    text = stringResource(R.string.auth_setup_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = customColors.primaryText,
                    textAlign = TextAlign.Center,
                  )
                  SetupStepIndicators(activeIndex = uiState.step.ordinal)
                  Text(
                    text = stringResource(R.string.auth_setup_optional_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = customColors.primaryText,
                    textAlign = TextAlign.Center,
                  )
                  Text(
                    text = stringResource(R.string.auth_setup_optional_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = customColors.secondaryText,
                    textAlign = TextAlign.Center,
                  )

                  if (spec.useTwoColumnLayout) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      SetupMethodOptionCard(
                        icon = Icons.Outlined.Gesture,
                        title = stringResource(R.string.settings_pattern_title),
                        subtitle =
                          stringResource(
                            if (uiState.isPatternConfigured) R.string.auth_setup_pattern_configured
                            else R.string.auth_setup_enable_pattern,
                          ),
                        isConfigured = uiState.isPatternConfigured,
                        onClick = onOpenPatternDialog,
                        onRemove = if (uiState.isPatternConfigured) onRemovePattern else null,
                        testTag = "setup_pattern_card",
                        modifier = Modifier.weight(1f),
                      )

                      if (uiState.isBiometricAvailable) {
                        SetupMethodOptionCard(
                          icon = Icons.Outlined.Fingerprint,
                          title = stringResource(R.string.settings_biometric_title),
                          subtitle =
                            stringResource(
                              if (uiState.isBiometricEnrolled) R.string.auth_setup_biometric_ready
                              else R.string.auth_setup_enable_biometric,
                            ),
                          isConfigured = uiState.isBiometricEnrolled,
                          onClick = {
                            val activity = context.findFragmentActivity()
                            val cipher = onCreateBiometricCipher()
                            if (activity != null && cipher != null) {
                              BiometricPromptHelper.authenticateWithCipher(
                                activity = activity,
                                cipher = cipher,
                                title = enrollTitle,
                                subtitle = enrollSubtitle,
                                negativeButtonText = enrollCancel,
                                onAuthenticated = onBiometricSuccess,
                                onFallbackOrCancel = {},
                                onError = { msg -> onBiometricError(msg) },
                              )
                            }
                          },
                          onRemove = if (uiState.isBiometricEnrolled) onRemoveBiometric else null,
                          testTag = "setup_biometric_card",
                          modifier = Modifier.weight(1f),
                        )
                      } else {
                        SetupMethodOptionCard(
                          icon = Icons.Outlined.Key,
                          title = stringResource(R.string.settings_recovery_key_title),
                          subtitle =
                            stringResource(
                              if (hasRecovery) R.string.auth_setup_recovery_ready
                              else R.string.auth_setup_enable_recovery,
                            ),
                          isConfigured = hasRecovery,
                          onClick = {
                            recoveryCopied = false
                            onGenerateRecoveryCode()
                          },
                          onRemove = null,
                          testTag = "setup_recovery_card",
                          modifier = Modifier.weight(1f),
                        )
                      }
                    }

                    if (uiState.isBiometricAvailable) {
                      SetupMethodOptionCard(
                        icon = Icons.Outlined.Key,
                        title = stringResource(R.string.settings_recovery_key_title),
                        subtitle =
                          stringResource(
                            if (hasRecovery) R.string.auth_setup_recovery_ready
                            else R.string.auth_setup_enable_recovery,
                          ),
                        isConfigured = hasRecovery,
                        onClick = {
                          recoveryCopied = false
                          onGenerateRecoveryCode()
                        },
                        onRemove = null,
                        testTag = "setup_recovery_card",
                      )
                    }
                  } else {
                    SetupMethodOptionCard(
                      icon = Icons.Outlined.Gesture,
                      title = stringResource(R.string.settings_pattern_title),
                      subtitle =
                        stringResource(
                          if (uiState.isPatternConfigured) R.string.auth_setup_pattern_configured
                          else R.string.auth_setup_enable_pattern,
                        ),
                      isConfigured = uiState.isPatternConfigured,
                      onClick = onOpenPatternDialog,
                      onRemove = if (uiState.isPatternConfigured) onRemovePattern else null,
                      testTag = "setup_pattern_card",
                    )

                    if (uiState.isBiometricAvailable) {
                      SetupMethodOptionCard(
                        icon = Icons.Outlined.Fingerprint,
                        title = stringResource(R.string.settings_biometric_title),
                        subtitle =
                          stringResource(
                            if (uiState.isBiometricEnrolled) R.string.auth_setup_biometric_ready
                            else R.string.auth_setup_enable_biometric,
                          ),
                        isConfigured = uiState.isBiometricEnrolled,
                        onClick = {
                          val activity = context.findFragmentActivity()
                          val cipher = onCreateBiometricCipher()
                          if (activity != null && cipher != null) {
                            BiometricPromptHelper.authenticateWithCipher(
                              activity = activity,
                              cipher = cipher,
                              title = enrollTitle,
                              subtitle = enrollSubtitle,
                              negativeButtonText = enrollCancel,
                              onAuthenticated = onBiometricSuccess,
                              onFallbackOrCancel = {},
                              onError = { msg -> onBiometricError(msg) },
                            )
                          }
                        },
                        onRemove = if (uiState.isBiometricEnrolled) onRemoveBiometric else null,
                        testTag = "setup_biometric_card",
                      )
                    }

                    SetupMethodOptionCard(
                      icon = Icons.Outlined.Key,
                      title = stringResource(R.string.settings_recovery_key_title),
                      subtitle =
                        stringResource(
                          if (hasRecovery) R.string.auth_setup_recovery_ready
                          else R.string.auth_setup_enable_recovery,
                        ),
                      isConfigured = hasRecovery,
                      onClick = {
                        recoveryCopied = false
                        onGenerateRecoveryCode()
                      },
                      onRemove = null,
                      testTag = "setup_recovery_card",
                    )
                  }

                  uiState.biometricErrorText?.let { bioErr ->
                    Text(
                      text = bioErr,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.error,
                      textAlign = TextAlign.Center,
                    )
                  }

                  Spacer(modifier = Modifier.height(6.dp))

                  Row(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    OutlinedButton(
                      onClick = onStepBack,
                      enabled = !uiState.isBusy,
                      shape = RoundedCornerShape(12.dp),
                      border = BorderStroke(1.dp, customColors.border),
                      modifier = Modifier.heightIn(min = 50.dp),
                    ) {
                      Text(
                        text = stringResource(R.string.auth_setup_back_step),
                        color = customColors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Button(
                      onClick = onCompleteSetup,
                      enabled = !uiState.isBusy,
                      shape = RoundedCornerShape(12.dp),
                      colors =
                        ButtonDefaults.buttonColors(
                          containerColor = customColors.primaryButton,
                          contentColor = onPrimary,
                        ),
                      modifier =
                        Modifier
                          .weight(1f)
                          .heightIn(min = 50.dp)
                          .testTag("setup_complete_button"),
                    ) {
                      Text(
                        text = stringResource(R.string.auth_setup_finish_button),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
  }

  if (uiState.showPatternDialog) {
    Dialog(
      onDismissRequest = onDismissPatternDialog,
      properties =
        DialogProperties(
          usePlatformDefaultWidth = false,
          securePolicy = VaultScreenSecurity.dialogSecurePolicy,
        ),
    ) {
      VaultAdaptiveContainer(modifier = Modifier.fillMaxWidth().imePadding()) { dialogSpec ->
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = customColors.surface,
            border = BorderStroke(1.dp, customColors.border),
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = dialogSpec.dialogMaxWidth)
                .heightIn(max = (dialogSpec.maxHeight * 0.92f).coerceAtLeast(300.dp))
                .padding(horizontal = 16.dp),
          ) {
            Column(
              modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(
                text =
                  stringResource(
                    if (uiState.patternDrawStage == PatternDrawStage.DRAW) {
                      R.string.auth_pattern_setup_title
                    } else {
                      R.string.auth_pattern_confirm_title
                    },
                  ),
                style = MaterialTheme.typography.titleMedium,
                color = customColors.primaryText,
                textAlign = TextAlign.Center,
              )

              uiState.patternDialogErrorRes?.let { errRes ->
                Text(
                  text = stringResource(errRes),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                  textAlign = TextAlign.Center,
                )
              }

              PatternLockView(
                onPatternComplete = onPatternDrawn,
                isError = uiState.patternDialogErrorRes != null,
                maxGridSize = minOf(dialogSpec.patternMaxSize, 264.dp),
              )

              TextButton(
                onClick = onDismissPatternDialog,
                modifier = Modifier.heightIn(min = 48.dp),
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
  }

  val setupRecoveryCode = uiState.recoveryCode
  if (uiState.showRecoveryDialog && !setupRecoveryCode.isNullOrBlank()) {
    Dialog(
      onDismissRequest = onDismissRecoveryDialog,
      properties =
        DialogProperties(
          usePlatformDefaultWidth = false,
          securePolicy = VaultScreenSecurity.dialogSecurePolicy,
        ),
    ) {
      VaultAdaptiveContainer(modifier = Modifier.fillMaxWidth().imePadding()) { dialogSpec ->
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = customColors.surface,
            border = BorderStroke(1.dp, customColors.border),
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = dialogSpec.dialogMaxWidth)
                .heightIn(max = (dialogSpec.maxHeight * 0.92f).coerceAtLeast(300.dp))
                .padding(horizontal = 16.dp)
                .testTag("setup_recovery_dialog"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = stringResource(R.string.recovery_key_dialog_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = customColors.primaryText,
                textAlign = TextAlign.Center,
              )
              Spacer(modifier = Modifier.height(10.dp))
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
                    text = setupRecoveryCode,
                    style = VaultMonoTextStyle.copy(fontWeight = FontWeight.Bold),
                    color = customColors.primaryText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("setup_recovery_code_text"),
                  )
                }
              }
              if (recoveryCopied) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                  text = stringResource(R.string.recovery_key_copied),
                  style = MaterialTheme.typography.labelMedium,
                  color = customColors.secondary,
                )
              }
              Spacer(modifier = Modifier.height(16.dp))
              OutlinedButton(
                onClick = {
                  VaultClipboardHelper.copySensitive(
                    context = context,
                    label = "Cassa Forte Recovery Key",
                    text = setupRecoveryCode,
                    autoClearEnabled = clipboardAutoClearEnabled,
                  )
                  recoveryCopied = true
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, customColors.border),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.ContentCopy,
                  contentDescription = null,
                  tint = customColors.icon,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = stringResource(R.string.recovery_key_copy_button),
                  color = customColors.primaryText,
                )
              }
              Spacer(modifier = Modifier.height(10.dp))
              Button(
                onClick = onDismissRecoveryDialog,
                shape = RoundedCornerShape(12.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = customColors.primaryButton,
                    contentColor = onPrimary,
                  ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
              ) {
                Text(stringResource(R.string.recovery_key_done_button))
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SetupStepIndicators(activeIndex: Int) {
  val customColors = VaultThemeColors.current
  Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(3) { idx ->
      Box(
        modifier =
          Modifier
            .height(4.dp)
            .width(if (idx == activeIndex) 28.dp else 14.dp)
            .clip(RoundedCornerShape(50))
            .background(
              if (idx <= activeIndex) customColors.primaryButton
              else customColors.border,
            ),
      )
    }
  }
}

@Composable
private fun SetupPinActionRow(
  isConfirm: Boolean,
  canConfirm: Boolean,
  onStepBack: () -> Unit,
  onPinConfirmStep: () -> Unit,
  onPrimary: Color,
  modifier: Modifier = Modifier,
) {
  val customColors = VaultThemeColors.current
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (isConfirm) {
      OutlinedButton(
        onClick = onStepBack,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, customColors.border),
        modifier = Modifier.weight(1f).heightIn(min = 50.dp),
      ) {
        Text(
          text = stringResource(R.string.auth_setup_back_step),
          color = customColors.primaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    Button(
      onClick = onPinConfirmStep,
      enabled = canConfirm,
      shape = RoundedCornerShape(12.dp),
      colors =
        ButtonDefaults.buttonColors(
          containerColor = customColors.primaryButton,
          contentColor = onPrimary,
        ),
      modifier =
        Modifier
          .weight(1f)
          .heightIn(min = 50.dp)
          .testTag("setup_pin_continue_button"),
    ) {
      Text(
        text = stringResource(R.string.auth_setup_continue_button),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun SetupMethodOptionCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  isConfigured: Boolean,
  onClick: () -> Unit,
  onRemove: (() -> Unit)?,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  val customColors = VaultThemeColors.current
  val containerColor = if (isConfigured) customColors.selectedButton else customColors.surface
  val titleColor = if (isConfigured) customColors.selectedButtonText else customColors.primaryText
  val subtitleColor =
    if (isConfigured) customColors.selectedButtonText.copy(alpha = 0.8f)
    else customColors.secondaryText
  val iconTint = if (isConfigured) customColors.selectedButtonText else customColors.icon

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = containerColor,
    border =
      BorderStroke(
        width = 1.dp,
        color = if (isConfigured) customColors.selectedButton else customColors.border,
      ),
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(24.dp),
      )

      Spacer(modifier = Modifier.width(14.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color = titleColor,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = subtitleColor,
        )
      }

      if (isConfigured) {
        Icon(
          imageVector = Icons.Outlined.CheckCircle,
          contentDescription = null,
          tint = iconTint,
        )
        if (onRemove != null) {
          TextButton(onClick = onRemove) {
            Text(
              text = stringResource(R.string.icon_remove_button),
              color = titleColor,
            )
          }
        }
      }
    }
  }
}
