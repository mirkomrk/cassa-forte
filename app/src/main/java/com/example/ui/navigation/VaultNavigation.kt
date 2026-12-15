package com.example.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.VaultAppContainer
import com.example.ui.components.PasswordGeneratorDialog
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.example.ui.screens.AddCredentialScreen
import com.example.ui.screens.BackupRestoreScreen
import com.example.ui.screens.CredentialDetailScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UpdatesScreen
import com.example.ui.screens.documents.AddEditDocumentScreen
import com.example.ui.screens.documents.DocumentDetailScreen
import com.example.ui.screens.documents.DocumentsAuthGateScreen
import com.example.ui.screens.documents.DocumentsListScreen
import com.example.ui.screens.wallet.AddEditWalletCardScreen
import com.example.ui.screens.wallet.WalletCardDetailScreen
import com.example.ui.screens.wallet.WalletListScreen
import com.example.ui.viewmodel.AddCredentialViewModel
import com.example.ui.viewmodel.AddEditDocumentViewModel
import com.example.ui.viewmodel.AddEditWalletCardViewModel
import com.example.ui.viewmodel.BackupViewModel
import com.example.ui.viewmodel.CredentialDetailViewModel
import com.example.ui.viewmodel.DashboardViewModel
import com.example.ui.viewmodel.DocumentDetailViewModel
import com.example.ui.viewmodel.DocumentsAuthGateViewModel
import com.example.ui.viewmodel.DocumentsListViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.ui.viewmodel.UpdatesViewModel
import com.example.ui.viewmodel.VaultViewModelFactory
import com.example.ui.viewmodel.WalletCardDetailViewModel
import com.example.ui.viewmodel.WalletListViewModel

object VaultRoutes {
  const val DASHBOARD = "dashboard"
  const val ADD_CREDENTIAL = "add_credential"
  const val CREDENTIAL_DETAIL_ARG = "credentialId"
  const val CREDENTIAL_DETAIL = "credential_detail/{$CREDENTIAL_DETAIL_ARG}"
  const val EDIT_CREDENTIAL = "edit_credential/{$CREDENTIAL_DETAIL_ARG}"
  const val SETTINGS = "settings"
  const val BACKUP_RESTORE = "backup_restore"
  const val UPDATES = "updates"
  const val WALLET = "wallet"
  const val WALLET_ADD = "wallet_add"
  const val WALLET_CARD_ID_ARG = "walletCardId"
  const val WALLET_DETAIL = "wallet_detail/{$WALLET_CARD_ID_ARG}"
  const val WALLET_EDIT = "wallet_edit/{$WALLET_CARD_ID_ARG}"
  const val DOCUMENTS = "documents"
  const val DOCUMENTS_ADD = "documents_add"
  const val DOCUMENT_ID_ARG = "documentId"
  const val DOCUMENTS_DETAIL = "documents_detail/{$DOCUMENT_ID_ARG}"
  const val DOCUMENTS_EDIT = "documents_edit/{$DOCUMENT_ID_ARG}"

  fun credentialDetail(id: String): String = "credential_detail/${Uri.encode(id)}"

  fun editCredential(id: String): String = "edit_credential/${Uri.encode(id)}"

  fun walletDetail(id: String): String = "wallet_detail/${Uri.encode(id)}"

  fun walletEdit(id: String): String = "wallet_edit/${Uri.encode(id)}"

  fun documentDetail(id: String): String = "documents_detail/${Uri.encode(id)}"

  fun documentEdit(id: String): String = "documents_edit/${Uri.encode(id)}"
}

@Composable
fun VaultNavGraph(appContainer: VaultAppContainer) {
  val navController = rememberNavController()
  val appContext = LocalContext.current.applicationContext
  val clipboardAutoClearEnabled by
    appContainer.appPreferencesRepository.clipboardAutoClearEnabled.collectAsStateWithLifecycle()
  val isDocumentsUnlocked by
    appContainer.sessionManager.isDocumentsUnlocked.collectAsStateWithLifecycle()
  var showStandalonePasswordGenerator by remember { mutableStateOf(false) }
  var pendingGeneratedPassword by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(navController) {
    navController.currentBackStackEntryFlow.collect { entry ->
      val route = entry.destination.route
      if (route != null && !route.startsWith(VaultRoutes.DOCUMENTS)) {
        appContainer.sessionManager.lockDocumentsSection()
        appContainer.documentFileStorage.clearMemoryCache()
      }
    }
  }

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
      walletRepository = appContainer.walletRepository,
      documentRepository = appContainer.documentRepository,
      documentFileStorage = appContainer.documentFileStorage,
      appContext = appContext,
      privateServerRepository = appContainer.privateServerRepository,
      remoteBackupTransport = appContainer.remoteBackupTransport,
      documentNotificationScheduler = appContainer.documentExpiryNotificationScheduler,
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
        onWalletClick = { navController.navigate(VaultRoutes.WALLET) },
        onDocumentsClick = { navController.navigate(VaultRoutes.DOCUMENTS) },
        onOpenPasswordGenerator = { showStandalonePasswordGenerator = true },
      )
    }

    composable(route = VaultRoutes.ADD_CREDENTIAL) {
      val viewModel: AddCredentialViewModel = viewModel(factory = factory)
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      LaunchedEffect(pendingGeneratedPassword) {
        val generated = pendingGeneratedPassword
        if (generated != null) {
          viewModel.applyGeneratedPassword(generated)
          pendingGeneratedPassword = null
        }
      }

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
        onApplyGeneratedPassword = viewModel::applyGeneratedPassword,
        onSaveClick = {
          viewModel.saveCredential { navController.popBackStack() }
        },
        onBack = { navController.popBackStack() },
        clipboardAutoClearEnabled = clipboardAutoClearEnabled,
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
        onApplyGeneratedPassword = viewModel::applyGeneratedPassword,
        onSaveClick = {
          viewModel.saveCredential { navController.popBackStack() }
        },
        onBack = { navController.popBackStack() },
        clipboardAutoClearEnabled = clipboardAutoClearEnabled,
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
        onExportCurrentThemeJson = viewModel::exportActiveThemePackage,
        onExportSavedThemeJson = viewModel::exportSavedThemePackage,
        onImportThemeJson = viewModel::importCustomThemeFromJson,
        onThemeExportFeedback = viewModel::onThemeExportFeedback,
        onApplyCurrentTheme = viewModel::applyCurrentCustomTheme,
        onOpenPasswordGenerator = { showStandalonePasswordGenerator = true },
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
        onOpenAddServer = viewModel::openAddServerModal,
        onOpenEditServer = viewModel::openEditServerModal,
        onDismissServerEditor = viewModel::dismissServerEditorModal,
        onServerNameChange = viewModel::onServerNameChange,
        onServerTypeSelected = viewModel::onServerTypeSelected,
        onServerUrlChange = viewModel::onServerUrlChange,
        onServerUsernameChange = viewModel::onServerUsernameChange,
        onServerPasswordChange = viewModel::onServerPasswordChange,
        onServerFolderChange = viewModel::onServerFolderChange,
        onTestServerConnection = viewModel::testServerEditorConnection,
        onSaveServer = viewModel::saveServerEditor,
        onRequestDeleteServer = viewModel::requestDeleteServer,
        onDismissDeleteServer = viewModel::dismissDeleteServer,
        onConfirmDeleteServer = viewModel::confirmDeleteServer,
        onStartCreateAndUploadToServer = viewModel::startCreateAndUploadToServer,
        onExistingVaultFilePickedForServer = viewModel::onExistingVaultFilePickedForServer,
        onOpenRemoteServerBackups = viewModel::openRemoteServerBackups,
        onRefreshRemoteServerBackups = viewModel::refreshRemoteServerBackups,
        onSelectRemoteBackupForRestore = viewModel::selectRemoteBackupForRestore,
        onDismissRemoteServerBackups = viewModel::dismissRemoteServerBackups,
      )
    }

    composable(route = VaultRoutes.WALLET) {
      val viewModel: WalletListViewModel = viewModel(factory = factory)
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      WalletListScreen(
        uiState = uiState,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onFilterSelected = viewModel::onFilterSelected,
        onSortOrderSelected = viewModel::onSortOrderSelected,
        onCardClick = { cardId ->
          navController.navigate(VaultRoutes.walletDetail(cardId))
        },
        onToggleFavorite = viewModel::onToggleFavorite,
        onAddCardClick = { navController.navigate(VaultRoutes.WALLET_ADD) },
        onBack = { navController.popBackStack() },
      )
    }

    composable(route = VaultRoutes.WALLET_ADD) {
      val viewModel: AddEditWalletCardViewModel = viewModel(factory = factory)
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      AddEditWalletCardScreen(
        uiState = uiState,
        onStoreNameChange = viewModel::onStoreNameChange,
        onCardNameChange = viewModel::onCardNameChange,
        onCategorySelected = viewModel::onCategorySelected,
        onCardNumberChange = viewModel::onCardNumberChange,
        onBarcodeValueChange = viewModel::onBarcodeValueChange,
        onBarcodeFormatSelected = viewModel::onBarcodeFormatSelected,
        onQrCodeValueChange = viewModel::onQrCodeValueChange,
        onNotesChange = viewModel::onNotesChange,
        onFavoriteToggle = viewModel::onFavoriteToggle,
        onCodeScannedFromCamera = viewModel::onCodeScannedFromCamera,
        onLogoImagePicked = viewModel::onLogoImagePicked,
        onRemoveLogo = viewModel::onRemoveLogo,
        onImportCodeFromImage = viewModel::onImportCodeFromImage,
        onConsumeFeedbackMessage = viewModel::consumeFeedbackMessage,
        onSaveClick = {
          viewModel.saveCard { navController.popBackStack() }
        },
        onBack = { navController.popBackStack() },
      )
    }

    composable(
      route = VaultRoutes.WALLET_EDIT,
      arguments = listOf(navArgument(VaultRoutes.WALLET_CARD_ID_ARG) { type = NavType.StringType }),
    ) { backStackEntry ->
      val cardId = backStackEntry.arguments?.getString(VaultRoutes.WALLET_CARD_ID_ARG).orEmpty()
      val editFactory =
        VaultViewModelFactory(
          credentialRepository = appContainer.credentialRepository,
          appPreferencesRepository = appContainer.appPreferencesRepository,
          iconStorageManager = appContainer.iconStorageManager,
          walletRepository = appContainer.walletRepository,
          walletCardId = cardId,
          appContext = appContext,
        )
      val viewModel: AddEditWalletCardViewModel = viewModel(factory = editFactory)
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      AddEditWalletCardScreen(
        uiState = uiState,
        onStoreNameChange = viewModel::onStoreNameChange,
        onCardNameChange = viewModel::onCardNameChange,
        onCategorySelected = viewModel::onCategorySelected,
        onCardNumberChange = viewModel::onCardNumberChange,
        onBarcodeValueChange = viewModel::onBarcodeValueChange,
        onBarcodeFormatSelected = viewModel::onBarcodeFormatSelected,
        onQrCodeValueChange = viewModel::onQrCodeValueChange,
        onNotesChange = viewModel::onNotesChange,
        onFavoriteToggle = viewModel::onFavoriteToggle,
        onCodeScannedFromCamera = viewModel::onCodeScannedFromCamera,
        onLogoImagePicked = viewModel::onLogoImagePicked,
        onRemoveLogo = viewModel::onRemoveLogo,
        onImportCodeFromImage = viewModel::onImportCodeFromImage,
        onConsumeFeedbackMessage = viewModel::consumeFeedbackMessage,
        onSaveClick = {
          viewModel.saveCard { navController.popBackStack() }
        },
        onBack = { navController.popBackStack() },
      )
    }

    composable(
      route = VaultRoutes.WALLET_DETAIL,
      arguments = listOf(navArgument(VaultRoutes.WALLET_CARD_ID_ARG) { type = NavType.StringType }),
    ) { backStackEntry ->
      val cardId = backStackEntry.arguments?.getString(VaultRoutes.WALLET_CARD_ID_ARG).orEmpty()
      val detailFactory =
        VaultViewModelFactory(
          credentialRepository = appContainer.credentialRepository,
          appPreferencesRepository = appContainer.appPreferencesRepository,
          walletRepository = appContainer.walletRepository,
          walletCardId = cardId,
        )
      val viewModel: WalletCardDetailViewModel = viewModel(factory = detailFactory)
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()

      WalletCardDetailScreen(
        uiState = uiState,
        onBack = { navController.popBackStack() },
        onEditClick = { navController.navigate(VaultRoutes.walletEdit(cardId)) },
        onToggleFavorite = viewModel::onToggleFavorite,
        onSelectDisplayMode = viewModel::onSelectDisplayMode,
        onOpenFullscreen = viewModel::onOpenFullscreen,
        onDismissFullscreen = viewModel::onDismissFullscreen,
        onOpenDeleteDialog = viewModel::onOpenDeleteDialog,
        onDismissDeleteDialog = viewModel::onDismissDeleteDialog,
        onConfirmDelete = {
          viewModel.onConfirmDelete { navController.popBackStack() }
        },
        clipboardAutoClearEnabled = clipboardAutoClearEnabled,
      )
    }

    composable(route = VaultRoutes.DOCUMENTS) {
      if (!isDocumentsUnlocked) {
        val gateVm: DocumentsAuthGateViewModel = viewModel(factory = factory)
        LaunchedEffect(Unit) { gateVm.syncState() }
        val gateState by gateVm.uiState.collectAsStateWithLifecycle()

        DocumentsAuthGateScreen(
          uiState = gateState,
          onSelectMethod = gateVm::selectMethod,
          onPinDigit = gateVm::onPinDigit,
          onPinBackspace = gateVm::onPinBackspace,
          onPinSubmit = gateVm::onPinSubmit,
          onPatternSubmit = gateVm::onPatternSubmit,
          onCreateBiometricCipher = gateVm::createBiometricCipher,
          onBiometricSuccess = gateVm::onBiometricSuccess,
          onBiometricError = gateVm::onBiometricError,
          onBack = {
            appContainer.sessionManager.lockDocumentsSection()
            appContainer.documentFileStorage.clearMemoryCache()
            navController.popBackStack()
          },
        )
      } else {
        val listVm: DocumentsListViewModel = viewModel(factory = factory)
        val uiState by listVm.uiState.collectAsStateWithLifecycle()

        DocumentsListScreen(
          uiState = uiState,
          onSearchQueryChange = listVm::onSearchQueryChange,
          onFilterSelected = listVm::onFilterSelected,
          onCycleSortOrder = listVm::cycleSortOrder,
          onDocumentClick = { docId ->
            navController.navigate(VaultRoutes.documentDetail(docId))
          },
          onAddDocumentClick = { navController.navigate(VaultRoutes.DOCUMENTS_ADD) },
          onBack = {
            appContainer.sessionManager.lockDocumentsSection()
            appContainer.documentFileStorage.clearMemoryCache()
            navController.popBackStack()
          },
        )
      }
    }

    composable(route = VaultRoutes.DOCUMENTS_ADD) {
      if (!isDocumentsUnlocked) {
        val gateVm: DocumentsAuthGateViewModel = viewModel(factory = factory)
        val gateState by gateVm.uiState.collectAsStateWithLifecycle()
        DocumentsAuthGateScreen(
          uiState = gateState,
          onSelectMethod = gateVm::selectMethod,
          onPinDigit = gateVm::onPinDigit,
          onPinBackspace = gateVm::onPinBackspace,
          onPinSubmit = gateVm::onPinSubmit,
          onPatternSubmit = gateVm::onPatternSubmit,
          onCreateBiometricCipher = gateVm::createBiometricCipher,
          onBiometricSuccess = gateVm::onBiometricSuccess,
          onBiometricError = gateVm::onBiometricError,
          onBack = { navController.popBackStack() },
        )
      } else {
        val addVm: AddEditDocumentViewModel = viewModel(factory = factory)
        val uiState by addVm.uiState.collectAsStateWithLifecycle()

        AddEditDocumentScreen(
          uiState = uiState,
          onNameChange = addVm::onNameChange,
          onTypeSelected = addVm::onTypeSelected,
          onCustomTypeNameChange = addVm::onCustomTypeNameChange,
          onHolderNameChange = addVm::onHolderNameChange,
          onDocumentNumberChange = addVm::onDocumentNumberChange,
          onIssueDateSelected = addVm::onIssueDateSelected,
          onExpiryDateSelected = addVm::onExpiryDateSelected,
          onAuthorityChange = addVm::onAuthorityChange,
          onNotesChange = addVm::onNotesChange,
          onCapturedFrontBytes = addVm::onCapturedFrontImageBytes,
          onCapturedBackBytes = addVm::onCapturedBackImageBytes,
          onFrontImagePicked = addVm::onFrontImagePicked,
          onBackImagePicked = addVm::onBackImagePicked,
          onRemoveFrontImage = addVm::onRemoveFrontImage,
          onRemoveBackImage = addVm::onRemoveBackImage,
          onPdfPicked = addVm::onPdfPicked,
          onRemovePdf = addVm::onRemovePdf,
          onConsumeFeedbackError = addVm::consumeFeedbackError,
          onSaveClick = {
            addVm.saveDocument { navController.popBackStack() }
          },
          onBack = { navController.popBackStack() },
          onNotifyOneMonthBeforeChanged = addVm::onNotifyOneMonthBeforeChanged,
        )
      }
    }

    composable(
      route = VaultRoutes.DOCUMENTS_EDIT,
      arguments = listOf(navArgument(VaultRoutes.DOCUMENT_ID_ARG) { type = NavType.StringType }),
    ) { backStackEntry ->
      if (!isDocumentsUnlocked) {
        val gateVm: DocumentsAuthGateViewModel = viewModel(factory = factory)
        val gateState by gateVm.uiState.collectAsStateWithLifecycle()
        DocumentsAuthGateScreen(
          uiState = gateState,
          onSelectMethod = gateVm::selectMethod,
          onPinDigit = gateVm::onPinDigit,
          onPinBackspace = gateVm::onPinBackspace,
          onPinSubmit = gateVm::onPinSubmit,
          onPatternSubmit = gateVm::onPatternSubmit,
          onCreateBiometricCipher = gateVm::createBiometricCipher,
          onBiometricSuccess = gateVm::onBiometricSuccess,
          onBiometricError = gateVm::onBiometricError,
          onBack = { navController.popBackStack() },
        )
      } else {
        val docId = backStackEntry.arguments?.getString(VaultRoutes.DOCUMENT_ID_ARG).orEmpty()
        val editFactory =
          VaultViewModelFactory(
            credentialRepository = appContainer.credentialRepository,
            appPreferencesRepository = appContainer.appPreferencesRepository,
            documentRepository = appContainer.documentRepository,
            documentFileStorage = appContainer.documentFileStorage,
            documentId = docId,
            appContext = appContext,
            documentNotificationScheduler = appContainer.documentExpiryNotificationScheduler,
          )
        val editVm: AddEditDocumentViewModel = viewModel(factory = editFactory)
        val uiState by editVm.uiState.collectAsStateWithLifecycle()

        AddEditDocumentScreen(
          uiState = uiState,
          onNameChange = editVm::onNameChange,
          onTypeSelected = editVm::onTypeSelected,
          onCustomTypeNameChange = editVm::onCustomTypeNameChange,
          onHolderNameChange = editVm::onHolderNameChange,
          onDocumentNumberChange = editVm::onDocumentNumberChange,
          onIssueDateSelected = editVm::onIssueDateSelected,
          onExpiryDateSelected = editVm::onExpiryDateSelected,
          onAuthorityChange = editVm::onAuthorityChange,
          onNotesChange = editVm::onNotesChange,
          onCapturedFrontBytes = editVm::onCapturedFrontImageBytes,
          onCapturedBackBytes = editVm::onCapturedBackImageBytes,
          onFrontImagePicked = editVm::onFrontImagePicked,
          onBackImagePicked = editVm::onBackImagePicked,
          onRemoveFrontImage = editVm::onRemoveFrontImage,
          onRemoveBackImage = editVm::onRemoveBackImage,
          onPdfPicked = editVm::onPdfPicked,
          onRemovePdf = editVm::onRemovePdf,
          onConsumeFeedbackError = editVm::consumeFeedbackError,
          onSaveClick = {
            editVm.saveDocument { navController.popBackStack() }
          },
          onBack = { navController.popBackStack() },
          onNotifyOneMonthBeforeChanged = editVm::onNotifyOneMonthBeforeChanged,
        )
      }
    }

    composable(
      route = VaultRoutes.DOCUMENTS_DETAIL,
      arguments = listOf(navArgument(VaultRoutes.DOCUMENT_ID_ARG) { type = NavType.StringType }),
    ) { backStackEntry ->
      if (!isDocumentsUnlocked) {
        val gateVm: DocumentsAuthGateViewModel = viewModel(factory = factory)
        val gateState by gateVm.uiState.collectAsStateWithLifecycle()
        DocumentsAuthGateScreen(
          uiState = gateState,
          onSelectMethod = gateVm::selectMethod,
          onPinDigit = gateVm::onPinDigit,
          onPinBackspace = gateVm::onPinBackspace,
          onPinSubmit = gateVm::onPinSubmit,
          onPatternSubmit = gateVm::onPatternSubmit,
          onCreateBiometricCipher = gateVm::createBiometricCipher,
          onBiometricSuccess = gateVm::onBiometricSuccess,
          onBiometricError = gateVm::onBiometricError,
          onBack = { navController.popBackStack() },
        )
      } else {
        val docId = backStackEntry.arguments?.getString(VaultRoutes.DOCUMENT_ID_ARG).orEmpty()
        val detailFactory =
          VaultViewModelFactory(
            credentialRepository = appContainer.credentialRepository,
            appPreferencesRepository = appContainer.appPreferencesRepository,
            documentRepository = appContainer.documentRepository,
            documentFileStorage = appContainer.documentFileStorage,
            documentId = docId,
            appContext = appContext,
            documentNotificationScheduler = appContainer.documentExpiryNotificationScheduler,
          )
        val detailVm: DocumentDetailViewModel = viewModel(factory = detailFactory)
        val uiState by detailVm.uiState.collectAsStateWithLifecycle()

        DocumentDetailScreen(
          uiState = uiState,
          clipboardAutoClearEnabled = clipboardAutoClearEnabled,
          onBack = { navController.popBackStack() },
          onEditClick = { navController.navigate(VaultRoutes.documentEdit(docId)) },
          onOpenFullscreenFront = detailVm::openFullscreenFront,
          onOpenFullscreenBack = detailVm::openFullscreenBack,
          onDismissFullscreenImage = detailVm::dismissFullscreenImage,
          onOpenFullscreenPdf = detailVm::openFullscreenPdf,
          onSelectPdfPage = detailVm::selectPdfPage,
          onDismissFullscreenPdf = detailVm::dismissFullscreenPdf,
          onReplaceFrontFromBytes = detailVm::replaceFrontFromBytes,
          onReplaceFrontFromUri = detailVm::replaceFrontFromUri,
          onRemoveFrontImage = detailVm::removeFrontImage,
          onReplaceBackFromBytes = detailVm::replaceBackFromBytes,
          onReplaceBackFromUri = detailVm::replaceBackFromUri,
          onRemoveBackImage = detailVm::removeBackImage,
          onReplacePdfFromUri = detailVm::replacePdfFromUri,
          onRemovePdf = detailVm::removePdf,
          onOpenDeleteDialog = detailVm::openDeleteDialog,
          onDismissDeleteDialog = detailVm::dismissDeleteDialog,
          onConfirmDelete = {
            detailVm.confirmDelete { navController.popBackStack() }
          },
          onConsumeFeedbackError = detailVm::consumeFeedbackError,
        )
      }
    }
  }

  if (showStandalonePasswordGenerator) {
    PasswordGeneratorDialog(
      clipboardAutoClearEnabled = clipboardAutoClearEnabled,
      onDismiss = { showStandalonePasswordGenerator = false },
      onCreateCredentialWithPassword = { generated ->
        pendingGeneratedPassword = generated
        showStandalonePasswordGenerator = false
        navController.navigate(VaultRoutes.ADD_CREDENTIAL)
      },
    )
  }
}
