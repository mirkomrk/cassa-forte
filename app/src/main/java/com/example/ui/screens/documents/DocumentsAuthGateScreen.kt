package com.example.ui.screens.documents

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Timer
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.PatternLockView
import com.example.ui.components.PinIndicatorRow
import com.example.ui.components.PinKeypad
import com.example.ui.components.VaultSubScreenTopBar
import com.example.ui.security.BiometricPromptHelper
import com.example.ui.security.findFragmentActivity
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.DocumentsAuthGateUiState
import com.example.ui.viewmodel.LockAuthMethod
import javax.crypto.Cipher

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentsAuthGateScreen(
  uiState: DocumentsAuthGateUiState,
  onSelectMethod: (LockAuthMethod) -> Unit,
  onPinDigit: (Char) -> Unit,
  onPinBackspace: () -> Unit,
  onPinSubmit: () -> Unit,
  onPatternSubmit: (List<Int>) -> Unit,
  onCreateBiometricCipher: () -> Cipher?,
  onBiometricSuccess: (Cipher) -> Unit,
  onBiometricError: (String?) -> Unit,
  onBack: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val context = LocalContext.current
  val promptTitle = stringResource(R.string.doc_auth_biometric_title)
  val promptSubtitle = stringResource(R.string.doc_auth_biometric_subtitle)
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
  val errorText =
    when {
      isLockedOut -> null
      uiState.errorRes != null -> stringResource(uiState.errorRes)
      !uiState.errorMessageText.isNullOrBlank() -> uiState.errorMessageText
      else -> null
    }

  Scaffold(
    containerColor = customColors.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    topBar = {
      VaultSubScreenTopBar(
        title = stringResource(R.string.documents_title),
        onBack = onBack,
      )
    },
  ) { innerPadding ->
    VaultAdaptiveContainer(
      modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
    ) { spec ->
      if (spec.useSplitAuthLayout) {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.Center,
        ) {
          Row(
            modifier =
              Modifier
                .fillMaxSize()
                .widthIn(max = 980.dp)
                .padding(horizontal = spec.horizontalPadding, vertical = spec.verticalPadding),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(
              modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              DocumentsGateHeaderBlock(
                uiState = uiState,
                isLockedOut = isLockedOut,
                errorText = errorText,
                isCompactVertical = spec.isShortHeight,
                onSelectMethod = onSelectMethod,
              )
              DocumentsGateBiometricButton(
                uiState = uiState,
                isLockedOut = isLockedOut,
                onClick = launchBiometricPrompt,
              )
            }

            Column(
              modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              DocumentsGateInputBlock(
                uiState = uiState,
                isLockedOut = isLockedOut,
                pinButtonSize = spec.pinButtonSize,
                pinRowSpacing = spec.pinRowSpacing,
                pinColumnSpacing = spec.pinColumnSpacing,
                patternMaxSize = spec.patternMaxSize,
                onPinDigit = onPinDigit,
                onPinBackspace = onPinBackspace,
                onPinSubmit = onPinSubmit,
                onPatternSubmit = onPatternSubmit,
              )
            }
          }
        }
      } else {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.TopCenter,
        ) {
          Column(
            modifier =
              Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spec.horizontalPadding, vertical = spec.verticalPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            DocumentsGateHeaderBlock(
              uiState = uiState,
              isLockedOut = isLockedOut,
              errorText = errorText,
              isCompactVertical = spec.isShortHeight || spec.isUltraCompactWidth,
              onSelectMethod = onSelectMethod,
            )

            Spacer(modifier = Modifier.height(if (spec.isShortHeight) 8.dp else 14.dp))

            DocumentsGateInputBlock(
              uiState = uiState,
              isLockedOut = isLockedOut,
              pinButtonSize = spec.pinButtonSize,
              pinRowSpacing = spec.pinRowSpacing,
              pinColumnSpacing = spec.pinColumnSpacing,
              patternMaxSize = spec.patternMaxSize,
              onPinDigit = onPinDigit,
              onPinBackspace = onPinBackspace,
              onPinSubmit = onPinSubmit,
              onPatternSubmit = onPatternSubmit,
            )

            DocumentsGateBiometricButton(
              uiState = uiState,
              isLockedOut = isLockedOut,
              onClick = launchBiometricPrompt,
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DocumentsGateHeaderBlock(
  uiState: DocumentsAuthGateUiState,
  isLockedOut: Boolean,
  errorText: String?,
  isCompactVertical: Boolean,
  onSelectMethod: (LockAuthMethod) -> Unit,
) {
  val customColors = VaultThemeColors.current

  Surface(
    shape = CircleShape,
    color = customColors.surface,
    border = BorderStroke(1.dp, customColors.border),
    modifier = Modifier.size(if (isCompactVertical) 52.dp else 62.dp),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = Icons.Outlined.Description,
        contentDescription = null,
        tint = customColors.icon,
        modifier = Modifier.size(if (isCompactVertical) 24.dp else 28.dp),
      )
      Icon(
        imageVector = Icons.Outlined.Lock,
        contentDescription = null,
        tint = customColors.primaryButton,
        modifier =
          Modifier
            .align(Alignment.BottomEnd)
            .padding(if (isCompactVertical) 8.dp else 10.dp)
            .size(14.dp),
      )
    }
  }

  Spacer(modifier = Modifier.height(if (isCompactVertical) 10.dp else 14.dp))

  Text(
    text = stringResource(R.string.doc_auth_title),
    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    color = customColors.primaryText,
    textAlign = TextAlign.Center,
  )

  Spacer(modifier = Modifier.height(4.dp))

  Text(
    text =
      stringResource(
        if (uiState.activeMethod == LockAuthMethod.PATTERN) {
          R.string.doc_auth_subtitle_pattern
        } else {
          R.string.doc_auth_subtitle_pin
        },
      ),
    style = MaterialTheme.typography.bodyMedium,
    color = customColors.secondaryText,
    textAlign = TextAlign.Center,
  )

  if (uiState.isPatternEnabled) {
    Spacer(modifier = Modifier.height(if (isCompactVertical) 10.dp else 16.dp))
    val methods =
      listOf(
        LockAuthMethod.PIN to stringResource(R.string.auth_lock_method_pin),
        LockAuthMethod.PATTERN to stringResource(R.string.auth_lock_method_pattern),
      )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp)) {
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
              if (method == LockAuthMethod.PIN) "doc_gate_method_pin"
              else "doc_gate_method_pattern",
            ),
        ) {
          Text(text = label)
        }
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
          .padding(top = 12.dp)
          .testTag("doc_gate_cooldown_banner"),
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

  AnimatedVisibility(visible = errorText != null) {
    errorText?.let { msg ->
      Text(
        text = msg,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 10.dp).testTag("doc_gate_error_text"),
      )
    }
  }
}

@Composable
private fun DocumentsGateInputBlock(
  uiState: DocumentsAuthGateUiState,
  isLockedOut: Boolean,
  pinButtonSize: androidx.compose.ui.unit.Dp,
  pinRowSpacing: androidx.compose.ui.unit.Dp,
  pinColumnSpacing: androidx.compose.ui.unit.Dp,
  patternMaxSize: androidx.compose.ui.unit.Dp,
  onPinDigit: (Char) -> Unit,
  onPinBackspace: () -> Unit,
  onPinSubmit: () -> Unit,
  onPatternSubmit: (List<Int>) -> Unit,
) {
  AnimatedContent(
    targetState = uiState.activeMethod,
    label = "docAuthMethodTransition",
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
          Spacer(modifier = Modifier.height(pinRowSpacing))
          PinKeypad(
            onDigitClick = onPinDigit,
            onBackspaceClick = onPinBackspace,
            onConfirmClick = onPinSubmit,
            canConfirm = uiState.pinInput.length >= AuthViewModel.MIN_PIN_LENGTH,
            canBackspace = uiState.pinInput.isNotEmpty(),
            enabled = !isLockedOut && !uiState.isVerifying,
            buttonSize = pinButtonSize,
            rowSpacing = pinRowSpacing,
            columnSpacing = pinColumnSpacing,
          )
        }
        LockAuthMethod.PATTERN -> {
          Spacer(modifier = Modifier.height(6.dp))
          PatternLockView(
            onPatternComplete = onPatternSubmit,
            enabled = !isLockedOut && !uiState.isVerifying,
            isError = uiState.errorRes != null,
            maxGridSize = patternMaxSize,
          )
        }
      }
    }
  }
}

@Composable
private fun DocumentsGateBiometricButton(
  uiState: DocumentsAuthGateUiState,
  isLockedOut: Boolean,
  onClick: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  if (uiState.isBiometricEnabled && uiState.isStrongBiometricAvailable) {
    Spacer(modifier = Modifier.height(18.dp))
    OutlinedButton(
      onClick = onClick,
      enabled = !isLockedOut && !uiState.isVerifying,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, customColors.border),
      colors =
        ButtonDefaults.outlinedButtonColors(
          containerColor = customColors.surface,
          contentColor = customColors.primaryText,
        ),
      modifier = Modifier.height(50.dp).testTag("doc_gate_biometric_button"),
    ) {
      Icon(
        imageVector = Icons.Outlined.Fingerprint,
        contentDescription = null,
        tint = customColors.icon,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(text = stringResource(R.string.doc_auth_use_biometric))
    }
  }
}
