package com.example

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.VaultAppContainer
import com.example.data.security.VaultClipboardHelper
import com.example.data.security.VaultGateState
import com.example.ui.components.LocalExternalPickerActive
import com.example.ui.components.VaultScreenSecurity
import com.example.ui.navigation.VaultNavGraph
import com.example.ui.screens.VaultLockScreen
import com.example.ui.screens.VaultSetupScreen
import com.example.ui.theme.VaultTheme
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.VaultViewModelFactory
import kotlinx.coroutines.delay

class MainActivity : FragmentActivity() {
  private val appContainer by lazy { VaultAppContainer.getInstance(applicationContext) }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (!VaultScreenSecurity.isCaptureAllowed) {
      window.setFlags(
        WindowManager.LayoutParams.FLAG_SECURE,
        WindowManager.LayoutParams.FLAG_SECURE,
      )
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        setRecentsScreenshotEnabled(false)
      }
    }
    enableEdgeToEdge()
    setContent {
      val themePreference by
        appContainer.appPreferencesRepository.themePreference.collectAsStateWithLifecycle()
      val dynamicColorEnabled by
        appContainer.appPreferencesRepository.dynamicColorEnabled.collectAsStateWithLifecycle()
      val lightPalette by
        appContainer.appPreferencesRepository.lightPalette.collectAsStateWithLifecycle()
      val darkPalette by
        appContainer.appPreferencesRepository.darkPalette.collectAsStateWithLifecycle()
      val clipboardAutoClearEnabled by
        appContainer.appPreferencesRepository.clipboardAutoClearEnabled.collectAsStateWithLifecycle()
      val gateState by appContainer.sessionManager.gateState.collectAsStateWithLifecycle()

      val authFactory =
        VaultViewModelFactory(
          credentialRepository = appContainer.credentialRepository,
          appPreferencesRepository = appContainer.appPreferencesRepository,
          authRepository = appContainer.authRepository,
          sessionManager = appContainer.sessionManager,
          backupManager = appContainer.backupManager,
          walletRepository = appContainer.walletRepository,
          documentRepository = appContainer.documentRepository,
          documentNotificationScheduler = appContainer.documentExpiryNotificationScheduler,
        )
      val authViewModel: AuthViewModel = viewModel(factory = authFactory)
      val setupState by authViewModel.setupState.collectAsStateWithLifecycle()
      val lockState by authViewModel.lockState.collectAsStateWithLifecycle()

      val lifecycleOwner = LocalLifecycleOwner.current
      DisposableEffect(lifecycleOwner) {
        val observer =
          LifecycleEventObserver { _, event ->
            when (event) {
              Lifecycle.Event.ON_STOP -> appContainer.sessionManager.onAppBackgrounded()
              Lifecycle.Event.ON_START -> appContainer.sessionManager.onAppForegrounded()
              else -> Unit
            }
          }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
      }

      LaunchedEffect(gateState, lifecycleOwner) {
        when (gateState) {
          VaultGateState.LOCKED -> {
            appContainer.documentFileStorage.clearMemoryCache()
            VaultClipboardHelper.clearTrackedIfPresent(applicationContext)
            authViewModel.syncLockState()
          }
          VaultGateState.UNLOCKED -> {
            while (true) {
              delay(1_000L)
              if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                appContainer.sessionManager.checkInactivityTimeout()
              }
            }
          }
          VaultGateState.NEEDS_SETUP -> Unit
        }
      }

      CompositionLocalProvider(
        LocalExternalPickerActive provides { active ->
          if (active) {
            appContainer.sessionManager.beginExternalPicker()
          } else {
            appContainer.sessionManager.endExternalPicker()
          }
        }
      ) {
        VaultTheme(
          themePreference = themePreference,
          dynamicColor = dynamicColorEnabled,
          lightPalette = lightPalette,
          darkPalette = darkPalette,
        ) {
          Crossfade(
            targetState = gateState,
            animationSpec = tween(durationMillis = 240),
            label = "vaultGateCrossfade",
          ) { currentGate ->
          when (currentGate) {
            VaultGateState.NEEDS_SETUP -> {
              VaultSetupScreen(
                uiState = setupState,
                onPinDigit = authViewModel::onSetupPinDigit,
                onPinBackspace = authViewModel::onSetupPinBackspace,
                onPinConfirmStep = authViewModel::onSetupPinConfirmStep,
                onStepBack = authViewModel::onSetupStepBack,
                onOpenPatternDialog = authViewModel::openSetupPatternDialog,
                onDismissPatternDialog = authViewModel::dismissSetupPatternDialog,
                onPatternDrawn = authViewModel::onSetupPatternDrawn,
                onRemovePattern = authViewModel::removeSetupPattern,
                onCreateBiometricCipher = authViewModel::createSetupBiometricCipher,
                onBiometricSuccess = authViewModel::onSetupBiometricSuccess,
                onBiometricError = authViewModel::onSetupBiometricError,
                onRemoveBiometric = authViewModel::removeSetupBiometric,
                onGenerateRecoveryCode = authViewModel::generateSetupRecoveryCode,
                onDismissRecoveryDialog = authViewModel::dismissSetupRecoveryDialog,
                onCompleteSetup = authViewModel::completeSetup,
                clipboardAutoClearEnabled = clipboardAutoClearEnabled,
              )
            }
            VaultGateState.LOCKED -> {
              VaultLockScreen(
                uiState = lockState,
                onSelectMethod = authViewModel::onSelectLockMethod,
                onPinDigit = authViewModel::onLockPinDigit,
                onPinBackspace = authViewModel::onLockPinBackspace,
                onPinSubmit = authViewModel::submitLockPin,
                onPatternSubmit = authViewModel::submitLockPattern,
                onCreateBiometricCipher = authViewModel::createBiometricUnlockCipher,
                onBiometricSuccess = authViewModel::onBiometricUnlockSuccess,
                onBiometricError = authViewModel::onBiometricUnlockError,
                onOpenRecoveryModal = authViewModel::openRecoveryModal,
                onDismissRecoveryModal = authViewModel::dismissRecoveryModal,
                onSelectRecoveryStage = authViewModel::selectRecoveryStage,
                onRecoveryCodeChange = authViewModel::onRecoveryCodeInputChange,
                onRecoveryBackupPasswordChange = authViewModel::onRecoveryBackupPasswordChange,
                onRecoveryNewPinChange = authViewModel::onRecoveryNewPinChange,
                onRecoveryConfirmPinChange = authViewModel::onRecoveryConfirmPinChange,
                onSubmitRecoveryCode = authViewModel::submitRecoveryWithCode,
                onRecoveryBackupUriPicked = authViewModel::onRecoveryBackupUriPicked,
                onSubmitRecoveryBackupDecrypt = authViewModel::submitRecoveryBackupDecrypt,
                onSubmitRecoveryBackupNewPin = authViewModel::submitRecoveryBackupNewPin,
                onConfirmVaultReset = authViewModel::confirmVaultResetAfterKeyLoss,
              )
            }
            VaultGateState.UNLOCKED -> {
              Box(
                modifier =
                  Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                      awaitPointerEventScope {
                        while (true) {
                          awaitPointerEvent(PointerEventPass.Initial)
                          appContainer.sessionManager.recordUserInteraction()
                        }
                      }
                    },
              ) {
                VaultNavGraph(appContainer = appContainer)
              }
            }
          }
        }
      }
    }
  }
}
}
