package com.example.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.VaultAppContainer
import com.example.ui.screens.AddCredentialScreen
import com.example.ui.screens.BackupRestoreScreen
import com.example.ui.screens.CredentialDetailScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UpdatesScreen
import com.example.ui.viewmodel.AddCredentialViewModel
import com.example.ui.viewmodel.BackupViewModel
import com.example.ui.viewmodel.CredentialDetailViewModel
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.UpdatesViewModel
import com.example.ui.viewmodel.VaultViewModelFactory
import androidx.compose.ui.res.stringResource

object VaultRoutes {
  const val DASHBOARD = "dashboard"
  const val ADD_CREDENTIAL = "add_credential"
  const val CREDENTIAL_DETAIL_ARG = "credentialId"
  const val CREDENTIAL_DETAIL = "credential_detail/{$CREDENTIAL_DETAIL_ARG}"
  const val EDIT_CREDENTIAL = "edit_credential/{$CREDENTIAL_DETAIL_ARG}"
  const val SETTINGS = "settings"
  const val BACKUP_RESTORE = "backup_restore"
  const val UPDATES = "updates"

  fun credentialDetail(id: String): String = "credential_detail/${Uri.encode(id)}"

  fun editCredential(id: String): String = "edit_credential/${Uri.encode(id)}"
}

@Composable
fun VaultNavGraph(appContainer: VaultAppContainer) {
  val navController = rememberNavController()
  val clipboardAutoClearEnabled by
    appContainer.appPreferencesRepository.clipboardAutoClearEnabled.collectAsStateWithLifecycle()
  val factory =
    VaultViewModelFactory(
      credentialRepository = appContainer.credentialRepository,
      appPreferencesRepository = appContainer.appPreferencesRepository,
      iconStorageManager = appContainer.iconStorageManager,
      installedAppsProvider = appContainer.installedAppsProvider,
      iconPackProvider = appContainer.iconPackProvider,
      authRepository = appContainer.authRepository,
      sessionManager = appContainer.sessionManager,
      backupManager = appContainer.backupManager,
      csvExportManager = appContainer.csvExportManager,
      metaStore = appContainer.metaStore,
    )

  NavHost(
    navController = navController,
    startDestination = VaultRoutes.DASHBOARD,
    enterTransition = {
      slideIntoContainer(
        towards = AnimatedContentTransitionScope.SlideDirection.Start,
        animationSpec = tween(260),
      ) + fadeIn(animationSpec = tween(220))
    },
    exitTransition = {
      slideOutOfContainer(
        towards = AnimatedContentTransitionScope.SlideDirection.Start,
        animationSpec = tween(260),
        targetOffset = { it / 4 },
      ) + fadeOut(animationSpec = tween(180))
    },
    popEnterTransition = {
      slideIntoContainer(
        towards = AnimatedContentTransitionScope.SlideDirection.End,
        animationSpec = tween(260),
        initialOffset = { it / 4 },
      ) + fadeIn(animationSpec = tween(220))
    },
    popExitTransition = {
      slideOutOfContainer(
        towards = AnimatedContentTransitionScope.SlideDirection.End,
        animationSpec = tween(260),
      ) + fadeOut(animationSpec = tween(180))
    },
  ) {
    composable(route = VaultRoutes.DASHBOARD) {
      val viewModel: DashboardViewModel = viewModel(factory = factory)
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      DashboardScreen(
        uiState = uiState,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onFilterSelected = viewModel::onFilterSelected,
        onCredentialClick = { credentialId ->
          navController.navigate(VaultRoutes.credentialDetail(credentialId))
        },
        onToggleFavorite = viewModel::onToggleFavorite,
        onAddCredentialClick = { navController.navigate(VaultRoutes.ADD_CREDENTIAL) },
        onBackupClick = { navController.navigate(VaultRoutes.BACKUP_RESTORE) },
        onSettingsClick = { navController.navigate(VaultRoutes.SETTINGS) },
      )
    }

    composable(route = VaultRoutes.ADD_CREDENTIAL) {
      val viewModel: AddCredentialViewModel = viewModel(factory = factory)
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      AddCredentialScreen(
        uiState = uiState,
        onServiceNameChange = viewModel::onServiceNameChange,
        onUsernameChange = viewModel::onUsernameChange,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onWebsiteChange = viewModel::onWebsiteChange,
        onNotesChange = viewModel::onNotesChange,
        onCategorySelected = viewModel::onCategorySelected,
        onBuiltinIconSelected = viewModel::onBuiltinIconSelected,
        onOpenIconPacksSheet = viewModel::openIconPacksSheet,
        onDismissIconPacksSheet = viewModel::dismissIconPacksSheet,
        onSelectIconPack = viewModel::onSelectIconPack,
        onBackToIconPackList = viewModel::onBackToIconPackList,
        loadIconPackEntryBitmap = viewModel::loadIconPackEntryBitmap,
        onIconPackEntrySelected = viewModel::onIconPackEntrySelected,
        onOpenInstalledAppsSheet = viewModel::openInstalledAppsSheet,
        onDismissInstalledAppsSheet = viewModel::dismissInstalledAppsSheet,
        onInstalledAppSelected = viewModel::onInstalledAppSelected,
        onRemoveCustomIcon = viewModel::onRemoveCustomIcon,
        onDismissIconError = viewModel::dismissIconError,
        onFavoriteToggle = viewModel::onFavoriteToggle,
        onTogglePasswordVisibility = viewModel::onTogglePasswordVisibility,
        onSuggestPassword = viewModel::fillSuggestedPreviewPassword,
        onSaveClick = {
          viewModel.saveCredential { navController.popBackStack() }
        },
        onBack = { navController.popBackStack() },
      )
    }

    composable(
      route = VaultRoutes.EDIT_CREDENTIAL,
      arguments = listOf(navArgument(VaultRoutes.CREDENTIAL_DETAIL_ARG) { type = NavType.StringType }),
    ) { backStackEntry ->
      val credentialId =
        backStackEntry.arguments?.getString(VaultRoutes.CREDENTIAL_DETAIL_ARG).orEmpty()
      val editFactory =
        VaultViewModelFactory(
          credentialRepository = appContainer.credentialRepository,
          appPreferencesRepository = appContainer.appPreferencesRepository,
          iconStorageManager = appContainer.iconStorageManager,
          installedAppsProvider = appContainer.installedAppsProvider,
          iconPackProvider = appContainer.iconPackProvider,
          credentialId = credentialId,
        )
      val viewModel: AddCredentialViewModel = viewModel(factory = editFactory)
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      AddCredentialScreen(
        uiState = uiState,
        onServiceNameChange = viewModel::onServiceNameChange,
        onUsernameChange = viewModel::onUsernameChange,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onWebsiteChange = viewModel::onWebsiteChange,
        onNotesChange = viewModel::onNotesChange,
        onCategorySelected = viewModel::onCategorySelected,
        onBuiltinIconSelected = viewModel::onBuiltinIconSelected,
        onOpenIconPacksSheet = viewModel::openIconPacksSheet,
        onDismissIconPacksSheet = viewModel::dismissIconPacksSheet,
        onSelectIconPack = viewModel::onSelectIconPack,
        onBackToIconPackList = viewModel::onBackToIconPackList,
        loadIconPackEntryBitmap = viewModel::loadIconPackEntryBitmap,
        onIconPackEntrySelected = viewModel::onIconPackEntrySelected,
        onOpenInstalledAppsSheet = viewModel::openInstalledAppsSheet,
        onDismissInstalledAppsSheet = viewModel::dismissInstalledAppsSheet,
        onInstalledAppSelected = viewModel::onInstalledAppSelected,
        onRemoveCustomIcon = viewModel::onRemoveCustomIcon,
        onDismissIconError = viewModel::dismissIconError,
        onFavoriteToggle = viewModel::onFavoriteToggle,
        onTogglePasswordVisibility = viewModel::onTogglePasswordVisibility,
        onSuggestPassword = viewModel::fillSuggestedPreviewPassword,
        onSaveClick = {
          viewModel.saveCredential { navController.popBackStack() }
        },
        onBack = { navController.popBackStack() },
      )
    }

    composable(
      route = VaultRoutes.CREDENTIAL_DETAIL,
      arguments = listOf(navArgument(VaultRoutes.CREDENTIAL_DETAIL_ARG) { type = NavType.StringType }),
    ) { backStackEntry ->
      val credentialId =
        backStackEntry.arguments?.getString(VaultRoutes.CREDENTIAL_DETAIL_ARG).orEmpty()
      val detailFactory =
        VaultViewModelFactory(
          credentialRepository = appContainer.credentialRepository,
          appPreferencesRepository = appContainer.appPreferencesRepository,
          iconStorageManager = appContainer.iconStorageManager,
          installedAppsProvider = appContainer.installedAppsProvider,
          iconPackProvider = appContainer.iconPackProvider,
          credentialId = credentialId,
        )
      val viewModel: CredentialDetailViewModel = viewModel(factory = detailFactory)
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      CredentialDetailScreen(
        uiState = uiState,
        onBack = { navController.popBackStack() },
        onEditClick = { navController.navigate(VaultRoutes.editCredential(credentialId)) },
        onTogglePasswordVisibility = viewModel::togglePasswordVisibility,
        onToggleFavorite = viewModel::toggleFavorite,
        onOpenDeleteDialog = viewModel::openDeleteDialog,
        onDismissDeleteDialog = viewModel::dismissDeleteDialog,
        onConfirmDelete = {
          viewModel.confirmDelete { navController.popBackStack() }
        },
        onOpenIconManager = viewModel::openIconManagerSheet,
        onDismissIconManager = viewModel::dismissIconManagerSheet,
        onBuiltinIconSelected = viewModel::onBuiltinIconSelected,
        onOpenIconPacksSheet = viewModel::openIconPacksSheet,
        onDismissIconPacksSheet = viewModel::dismissIconPacksSheet,
        onSelectIconPack = viewModel::onSelectIconPack,
        onBackToIconPackList = viewModel::onBackToIconPackList,
        loadIconPackEntryBitmap = viewModel::loadIconPackEntryBitmap,
        onIconPackEntrySelected = viewModel::onIconPackEntrySelected,
        onOpenInstalledAppsSheet = viewModel::openInstalledAppsSheet,
        onDismissInstalledAppsSheet = viewModel::dismissInstalledAppsSheet,
        onInstalledAppSelected = viewModel::onInstalledAppSelected,
        onRemoveCustomIcon = viewModel::onRemoveCustomIcon,
        onDismissIconError = viewModel::dismissIconError,
        clipboardAutoClearEnabled = clipboardAutoClearEnabled,
      )
    }

    composable(route = VaultRoutes.SETTINGS) {
      val viewModel: SettingsViewModel = viewModel(factory = factory)
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      val copySuffixPattern = stringResource(R.string.custom_theme_copy_suffix, "%1\$s")

      SettingsScreen(
        uiState = uiState,
        onThemeSelected = viewModel::onThemeSelected,
        onDynamicColorChanged = viewModel::onDynamicColorChanged,
        onEditingDarkPaletteChanged = viewModel::onEditingDarkPaletteChanged,
        onApplyPreset = viewModel::onApplyPreset,
        onOpenColorPicker = viewModel::onOpenColorPicker,
        onDismissColorPicker = viewModel::onDismissColorPicker,
        onUpdatePaletteColor = viewModel::onUpdatePaletteColor,
        onResetSinglePaletteColor = viewModel::onResetSinglePaletteColor,
        onApplyContrastSuggestion = viewModel::onApplyContrastSuggestion,
        onResetFullPalette = viewModel::onResetFullPalette,
        onOpenSaveCustomTheme = viewModel::openSaveCustomThemeDialog,
        onApplySavedTheme = viewModel::applySavedCustomTheme,
        onEditSavedTheme = viewModel::openEditSavedCustomThemeDialog,
        onDuplicateSavedTheme = { theme ->
          viewModel.duplicateSavedCustomTheme(theme.id) { sourceName ->
            String.format(copySuffixPattern, sourceName)
          }
        },
        onDeleteSavedTheme = viewModel::requestDeleteSavedCustomTheme,
        onSavedThemeNameChanged = viewModel::onSavedThemeNameChanged,
        onSavedThemeOverwriteColorsChanged = viewModel::onSavedThemeOverwriteColorsChanged,
        onConfirmSavedThemeDialog = viewModel::confirmSavedThemeDialog,
        onConfirmDeleteSavedTheme = viewModel::confirmDeleteSavedCustomTheme,
        onDismissSavedThemeDialog = viewModel::dismissSavedThemeDialog,
        onCreateBiometricEnrollCipher = viewModel::prepareBiometricEnrollCipher,
        onBiometricEnrollSuccess = viewModel::onBiometricEnrollSuccess,
        onBiometricDisableRequested = viewModel::onBiometricDisableRequested,
        onBiometricError = viewModel::onBiometricError,
        onAutoLockChanged = viewModel::onAutoLockChanged,
        onAutoLockTimeoutSelected = viewModel::onAutoLockTimeoutSelected,
        onOpenSecurityAction = viewModel::openSecurityAction,
        onDismissSecurityModal = viewModel::dismissSecurityModal,
        onModalSelectVerifyMethod = viewModel::onModalSelectVerifyMethod,
        onModalPinDigit = viewModel::onModalPinDigit,
        onModalPinBackspace = viewModel::onModalPinBackspace,
        onModalPinConfirm = viewModel::onModalPinConfirm,
        onModalPatternDrawn = viewModel::onModalPatternDrawn,
        onCreateModalBiometricVerifyCipher = viewModel::createModalBiometricVerifyCipher,
        onModalBiometricVerified = viewModel::onModalBiometricVerified,
        onLockNow = viewModel::lockVaultNow,
        onClipboardClearPreviewChanged = viewModel::onClipboardClearPreviewChanged,
        onConsumeSnackbar = viewModel::consumeSnackbar,
        onOpenBackup = { navController.navigate(VaultRoutes.BACKUP_RESTORE) },
        onOpenUpdates = { navController.navigate(VaultRoutes.UPDATES) },
        onBack = { navController.popBackStack() },
      )
    }

    composable(route = VaultRoutes.UPDATES) {
      val viewModel: UpdatesViewModel = viewModel(factory = factory)
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      UpdatesScreen(
        uiState = uiState,
        onRepoInputChanged = viewModel::onRepoInputChanged,
        onSaveRepoSlug = { viewModel.saveRepositorySlug() },
        onCheckForUpdates = viewModel::checkForUpdates,
        onBack = { navController.popBackStack() },
      )
    }

    composable(route = VaultRoutes.BACKUP_RESTORE) {
      val viewModel: BackupViewModel = viewModel(factory = factory)
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      BackupRestoreScreen(
        uiState = uiState,
        onPeriodicReminderChanged = viewModel::onPeriodicReminderChanged,
        onExportUriSelected = viewModel::onExportUriSelected,
        onRestoreUriSelected = viewModel::onRestoreUriSelected,
        onPassphraseChange = viewModel::onPassphraseChange,
        onConfirmPassphraseChange = viewModel::onConfirmPassphraseChange,
        onSubmitDialog = viewModel::submitDialog,
        onDismissDialog = viewModel::dismissDialog,
        onRestoreMergeModeSelected = viewModel::onRestoreMergeModeSelected,
        onConfirmRestore = viewModel::confirmRestoreFromPreview,
        onOpenCsvExport = viewModel::openCsvExportModal,
        onCsvScopeChanged = viewModel::onCsvScopeChanged,
        onCsvToggleCredential = viewModel::onCsvCredentialToggled,
        onCsvSelectAll = viewModel::onCsvSelectAll,
        onCsvDeselectAll = viewModel::onCsvDeselectAll,
        onCsvRiskConfirmedChanged = viewModel::onCsvRiskConfirmedChanged,
        onPrepareCsvDestination = viewModel::prepareCsvDestinationLaunch,
        onCsvUriSelected = viewModel::onCsvUriSelected,
        onCsvDestinationCancelled = viewModel::onCsvDestinationCancelled,
        onDismissCsvModal = viewModel::dismissCsvModal,
        onCsvImportUriSelected = viewModel::onCsvImportUriSelected,
        onCsvImportMergeModeSelected = viewModel::onCsvImportMergeModeSelected,
        onCsvImportConfirmChecked = viewModel::onCsvImportConfirmChecked,
        onConfirmCsvImport = viewModel::confirmCsvImport,
        onDismissCsvImportModal = viewModel::dismissCsvImportModal,
        onConsumeSnackbar = viewModel::consumeSnackbar,
        onBack = { navController.popBackStack() },
      )
    }
  }
}
