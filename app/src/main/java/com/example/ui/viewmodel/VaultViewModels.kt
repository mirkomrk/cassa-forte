package com.example.ui.viewmodel

import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.AppPreferencesRepository
import com.example.data.CredentialRepository
import com.example.data.VaultMetaStore
import com.example.data.documents.DocumentExpiryNotificationScheduler
import com.example.data.documents.DocumentFileStorage
import com.example.data.documents.DocumentRepository
import com.example.data.documents.NoOpDocumentExpiryNotificationScheduler
import com.example.data.icons.IconPackEntry
import com.example.data.icons.IconPackInfo
import com.example.data.icons.IconPackProvider
import com.example.data.icons.IconStorageManager
import com.example.data.icons.InstalledAppInfo
import com.example.data.icons.InstalledAppsProvider
import com.example.data.remote.PrivateServerRepository
import com.example.data.remote.RemoteBackupTransport
import com.example.data.security.AuthUnlockResult
import com.example.data.security.VaultAuthRepository
import com.example.data.security.VaultCryptoEngine
import com.example.data.security.VaultCsvExportManager
import com.example.data.security.VaultSessionManager
import com.example.data.wallet.WalletRepository
import com.example.model.Credential
import com.example.model.CredentialCategory
import com.example.model.CredentialIconSource
import com.example.model.ServiceIconType
import com.example.model.ThemePreference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.crypto.Cipher

enum class DashboardFilter {
  ALL,
  FAVORITES,
}

data class DashboardUiState(
  val searchQuery: String = "",
  val activeFilter: DashboardFilter = DashboardFilter.ALL,
  val credentials: List<Credential> = emptyList(),
  val totalCount: Int = 0,
  val favoriteCount: Int = 0,
)

class DashboardViewModel(
  private val repository: CredentialRepository,
) : ViewModel() {
  private val searchQuery = MutableStateFlow("")
  private val activeFilter = MutableStateFlow(DashboardFilter.ALL)

  val uiState: StateFlow<DashboardUiState> =
    combine(repository.credentials, searchQuery, activeFilter) { allItems, query, filter ->
      val sortedAll = allItems.sortedBy { it.serviceName.lowercase(Locale.getDefault()) }
      val filteredByTab =
        when (filter) {
          DashboardFilter.ALL -> sortedAll
          DashboardFilter.FAVORITES -> sortedAll.filter { it.isFavorite }
        }
      val trimmed = query.trim()
      val filtered =
        if (trimmed.isEmpty()) {
          filteredByTab
        } else {
          filteredByTab.filter { item ->
            item.serviceName.contains(trimmed, ignoreCase = true) ||
              item.username.contains(trimmed, ignoreCase = true) ||
              item.email.contains(trimmed, ignoreCase = true) ||
              item.category.italianName.contains(trimmed, ignoreCase = true)
          }
        }
      DashboardUiState(
        searchQuery = query,
        activeFilter = filter,
        credentials = filtered,
        totalCount = sortedAll.size,
        favoriteCount = sortedAll.count { it.isFavorite },
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = DashboardUiState(),
    )

  fun onSearchQueryChange(query: String) {
    searchQuery.value = query
  }

  fun onFilterSelected(filter: DashboardFilter) {
    activeFilter.value = filter
  }

  fun onToggleFavorite(id: String) {
    viewModelScope.launch { repository.toggleFavorite(id) }
  }
}

data class AddCredentialUiState(
  val isEditMode: Boolean = false,
  val serviceName: String = "",
  val username: String = "",
  val email: String = "",
  val password: String = "",
  val website: String = "",
  val notes: String = "",
  val category: CredentialCategory = CredentialCategory.PERSONAL,
  val iconType: ServiceIconType = ServiceIconType.KEY,
  val iconSource: CredentialIconSource = CredentialIconSource.BUILTIN,
  val customIconPath: String = "",
  val iconLabel: String = "",
  val isFavorite: Boolean = false,
  val isPasswordVisible: Boolean = false,
  val showValidationError: Boolean = false,
  val showInstalledAppsSheet: Boolean = false,
  val isLoadingInstalledApps: Boolean = false,
  val installedApps: List<InstalledAppInfo> = emptyList(),
  val showIconPacksSheet: Boolean = false,
  val isLoadingIconPacks: Boolean = false,
  val iconPacks: List<IconPackInfo> = emptyList(),
  val selectedIconPack: IconPackInfo? = null,
  val isLoadingPackEntries: Boolean = false,
  val iconPackEntries: List<IconPackEntry> = emptyList(),
  val showIconError: Boolean = false,
)

class AddCredentialViewModel(
  private val repository: CredentialRepository,
  private val credentialId: String? = null,
  private val iconStorageManager: IconStorageManager? = null,
  private val installedAppsProvider: InstalledAppsProvider? = null,
  private val iconPackProvider: IconPackProvider? = null,
) : ViewModel() {
  private val _uiState = MutableStateFlow(AddCredentialUiState(isEditMode = credentialId != null))
  val uiState: StateFlow<AddCredentialUiState> = _uiState.asStateFlow()

  private val pendingIconFiles = mutableSetOf<String>()
  private var savedIconPath: String? = null
  private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  init {
    if (!credentialId.isNullOrBlank()) {
      viewModelScope.launch {
        repository.getCredential(credentialId)?.let { existing ->
          _uiState.update {
            it.copy(
              isEditMode = true,
              serviceName = existing.serviceName,
              username = existing.username,
              email = existing.email,
              password = existing.password,
              website = existing.website,
              notes = existing.notes,
              category = existing.category,
              iconType = existing.iconType,
              iconSource = existing.iconSource,
              customIconPath = existing.customIconPath,
              iconLabel = existing.iconLabel,
              isFavorite = existing.isFavorite,
            )
          }
        }
      }
    }
  }

  fun onServiceNameChange(value: String) {
    _uiState.update { it.copy(serviceName = value, showValidationError = false) }
  }

  fun onUsernameChange(value: String) {
    _uiState.update { it.copy(username = value, showValidationError = false) }
  }

  fun onEmailChange(value: String) {
    _uiState.update { it.copy(email = value) }
  }

  fun onPasswordChange(value: String) {
    _uiState.update { it.copy(password = value, showValidationError = false) }
  }

  fun onWebsiteChange(value: String) {
    _uiState.update { it.copy(website = value) }
  }

  fun onNotesChange(value: String) {
    _uiState.update { it.copy(notes = value) }
  }

  fun onCategorySelected(category: CredentialCategory) {
    _uiState.update { it.copy(category = category) }
  }

  fun onBuiltinIconSelected(iconType: ServiceIconType) {
    _uiState.update {
      it.copy(
        iconType = iconType,
        iconSource = CredentialIconSource.BUILTIN,
        customIconPath = "",
        iconLabel = "",
        showIconError = false,
      )
    }
  }

  fun onRemoveCustomIcon() {
    _uiState.update {
      it.copy(
        iconSource = CredentialIconSource.BUILTIN,
        customIconPath = "",
        iconLabel = "",
        showIconError = false,
      )
    }
  }

  fun openIconPacksSheet() {
    _uiState.update { it.copy(showIconPacksSheet = true) }
    val provider = iconPackProvider ?: return
    if (_uiState.value.iconPacks.isEmpty() && !_uiState.value.isLoadingIconPacks) {
      viewModelScope.launch {
        _uiState.update { it.copy(isLoadingIconPacks = true) }
        val packs = provider.loadIconPacks()
        _uiState.update { it.copy(iconPacks = packs, isLoadingIconPacks = false) }
      }
    }
  }

  fun dismissIconPacksSheet() {
    _uiState.update {
      it.copy(
        showIconPacksSheet = false,
        selectedIconPack = null,
        iconPackEntries = emptyList(),
        isLoadingPackEntries = false,
      )
    }
  }

  fun onSelectIconPack(pack: IconPackInfo) {
    _uiState.update {
      it.copy(
        selectedIconPack = pack,
        iconPackEntries = emptyList(),
        isLoadingPackEntries = true,
      )
    }
    val provider = iconPackProvider
    if (provider == null) {
      _uiState.update { it.copy(isLoadingPackEntries = false) }
      return
    }
    viewModelScope.launch {
      val entries = provider.loadPackIcons(pack.packageName)
      _uiState.update {
        if (it.selectedIconPack?.packageName == pack.packageName) {
          it.copy(iconPackEntries = entries, isLoadingPackEntries = false)
        } else {
          it
        }
      }
    }
  }

  fun onBackToIconPackList() {
    _uiState.update {
      it.copy(
        selectedIconPack = null,
        iconPackEntries = emptyList(),
        isLoadingPackEntries = false,
      )
    }
  }

  suspend fun loadIconPackEntryBitmap(entry: IconPackEntry): ImageBitmap? =
    iconPackProvider?.loadEntryBitmap(entry.packageName, entry.resId)

  fun onIconPackEntrySelected(pack: IconPackInfo, entry: IconPackEntry) {
    val storage = iconStorageManager ?: return
    viewModelScope.launch {
      val path = storage.saveFromIconPack(entry.packageName, entry.resId)
      if (path != null) {
        pendingIconFiles.add(path)
        _uiState.update {
          it.copy(
            iconSource = CredentialIconSource.ICON_PACK,
            customIconPath = path,
            iconLabel = "${pack.label} • ${entry.displayName}",
            showIconPacksSheet = false,
            selectedIconPack = null,
            iconPackEntries = emptyList(),
            isLoadingPackEntries = false,
            showIconError = false,
          )
        }
      } else {
        _uiState.update {
          it.copy(
            showIconPacksSheet = false,
            selectedIconPack = null,
            iconPackEntries = emptyList(),
            isLoadingPackEntries = false,
            showIconError = true,
          )
        }
      }
    }
  }

  fun openInstalledAppsSheet() {
    _uiState.update { it.copy(showInstalledAppsSheet = true) }
    val provider = installedAppsProvider ?: return
    if (_uiState.value.installedApps.isEmpty() && !_uiState.value.isLoadingInstalledApps) {
      viewModelScope.launch {
        _uiState.update { it.copy(isLoadingInstalledApps = true) }
        val apps = provider.loadLaunchableApps()
        _uiState.update {
          it.copy(installedApps = apps, isLoadingInstalledApps = false)
        }
      }
    }
  }

  fun dismissInstalledAppsSheet() {
    _uiState.update { it.copy(showInstalledAppsSheet = false) }
  }

  fun onInstalledAppSelected(app: InstalledAppInfo) {
    val storage = iconStorageManager ?: return
    viewModelScope.launch {
      val path = storage.saveFromInstalledApp(app.packageName)
      if (path != null) {
        pendingIconFiles.add(path)
        _uiState.update {
          it.copy(
            iconSource = CredentialIconSource.INSTALLED_APP,
            customIconPath = path,
            iconLabel = app.appName,
            showInstalledAppsSheet = false,
            showIconError = false,
          )
        }
      } else {
        _uiState.update {
          it.copy(showInstalledAppsSheet = false, showIconError = true)
        }
      }
    }
  }

  fun dismissIconError() {
    _uiState.update { it.copy(showIconError = false) }
  }

  fun onFavoriteToggle(isFavorite: Boolean) {
    _uiState.update { it.copy(isFavorite = isFavorite) }
  }

  fun onTogglePasswordVisibility() {
    _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
  }

  fun applyGeneratedPassword(password: String) {
    _uiState.update {
      it.copy(
        password = password,
        isPasswordVisible = true,
        showValidationError = false,
      )
    }
  }

  fun saveCredential(onSaved: () -> Unit) {
    val state = _uiState.value
    if (state.serviceName.isBlank() || state.username.isBlank() || state.password.isBlank()) {
      _uiState.update { it.copy(showValidationError = true) }
      return
    }
    val dateLabel = SimpleDateFormat("dd MMM yyyy", Locale.ITALIAN).format(Date())
    val targetId = credentialId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
    savedIconPath = state.customIconPath.takeIf { it.isNotBlank() }
    viewModelScope.launch {
      repository.saveCredential(
        Credential(
          id = targetId,
          serviceName = state.serviceName.trim(),
          username = state.username.trim(),
          email = state.email.trim(),
          password = state.password,
          website = state.website.trim(),
          notes = state.notes.trim(),
          category = state.category,
          iconType = state.iconType,
          iconSource = state.iconSource,
          customIconPath = state.customIconPath,
          iconLabel = state.iconLabel,
          isFavorite = state.isFavorite,
          updatedLabel = dateLabel,
        )
      )
      onSaved()
    }
  }

  override fun onCleared() {
    super.onCleared()
    val storage = iconStorageManager ?: return
    val toDelete = pendingIconFiles.filter { it != savedIconPath }
    if (toDelete.isNotEmpty()) {
      cleanupScope.launch {
        toDelete.forEach { storage.deleteIconFile(it) }
      }
    }
  }
}

sealed interface CredentialDetailUiState {
  data object NotFound : CredentialDetailUiState
  data class Loaded(
    val credential: Credential,
    val isPasswordRevealed: Boolean = false,
    val showDeleteDialog: Boolean = false,
    val showIconManagerSheet: Boolean = false,
    val showInstalledAppsSheet: Boolean = false,
    val isLoadingInstalledApps: Boolean = false,
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val showIconPacksSheet: Boolean = false,
    val isLoadingIconPacks: Boolean = false,
    val iconPacks: List<IconPackInfo> = emptyList(),
    val selectedIconPack: IconPackInfo? = null,
    val isLoadingPackEntries: Boolean = false,
    val iconPackEntries: List<IconPackEntry> = emptyList(),
    val showIconError: Boolean = false,
  ) : CredentialDetailUiState
}

private data class DetailModalState(
  val showIconManagerSheet: Boolean = false,
  val showInstalledAppsSheet: Boolean = false,
  val isLoadingInstalledApps: Boolean = false,
  val installedApps: List<InstalledAppInfo> = emptyList(),
  val showIconPacksSheet: Boolean = false,
  val isLoadingIconPacks: Boolean = false,
  val iconPacks: List<IconPackInfo> = emptyList(),
  val selectedIconPack: IconPackInfo? = null,
  val isLoadingPackEntries: Boolean = false,
  val iconPackEntries: List<IconPackEntry> = emptyList(),
  val showIconError: Boolean = false,
)

class CredentialDetailViewModel(
  private val credentialId: String,
  private val repository: CredentialRepository,
  private val iconStorageManager: IconStorageManager? = null,
  private val installedAppsProvider: InstalledAppsProvider? = null,
  private val iconPackProvider: IconPackProvider? = null,
) : ViewModel() {
  private val isPasswordRevealed = MutableStateFlow(false)
  private val showDeleteDialog = MutableStateFlow(false)
  private val modalState = MutableStateFlow(DetailModalState())

  val uiState: StateFlow<CredentialDetailUiState> =
    combine(
      repository.observeCredential(credentialId),
      isPasswordRevealed,
      showDeleteDialog,
      modalState,
    ) { credential, revealed, deleteDialog, modal ->
      if (credential == null) {
        CredentialDetailUiState.NotFound
      } else {
        CredentialDetailUiState.Loaded(
          credential = credential,
          isPasswordRevealed = revealed,
          showDeleteDialog = deleteDialog,
          showIconManagerSheet = modal.showIconManagerSheet,
          showInstalledAppsSheet = modal.showInstalledAppsSheet,
          isLoadingInstalledApps = modal.isLoadingInstalledApps,
          installedApps = modal.installedApps,
          showIconPacksSheet = modal.showIconPacksSheet,
          isLoadingIconPacks = modal.isLoadingIconPacks,
          iconPacks = modal.iconPacks,
          selectedIconPack = modal.selectedIconPack,
          isLoadingPackEntries = modal.isLoadingPackEntries,
          iconPackEntries = modal.iconPackEntries,
          showIconError = modal.showIconError,
        )
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = CredentialDetailUiState.NotFound,
    )

  fun togglePasswordVisibility() {
    isPasswordRevealed.value = !isPasswordRevealed.value
  }

  fun toggleFavorite() {
    viewModelScope.launch { repository.toggleFavorite(credentialId) }
  }

  fun openDeleteDialog() {
    showDeleteDialog.value = true
  }

  fun dismissDeleteDialog() {
    showDeleteDialog.value = false
  }

  fun confirmDelete(onDeleted: () -> Unit) {
    showDeleteDialog.value = false
    viewModelScope.launch {
      repository.deleteCredential(credentialId)
      onDeleted()
    }
  }

  fun openIconManagerSheet() {
    modalState.update { it.copy(showIconManagerSheet = true) }
  }

  fun dismissIconManagerSheet() {
    modalState.update { it.copy(showIconManagerSheet = false) }
  }

  fun openInstalledAppsSheet() {
    modalState.update { it.copy(showInstalledAppsSheet = true) }
    val provider = installedAppsProvider ?: return
    if (modalState.value.installedApps.isEmpty() && !modalState.value.isLoadingInstalledApps) {
      viewModelScope.launch {
        modalState.update { it.copy(isLoadingInstalledApps = true) }
        val apps = provider.loadLaunchableApps()
        modalState.update { it.copy(installedApps = apps, isLoadingInstalledApps = false) }
      }
    }
  }

  fun dismissInstalledAppsSheet() {
    modalState.update { it.copy(showInstalledAppsSheet = false) }
  }

  fun onBuiltinIconSelected(iconType: ServiceIconType) {
    viewModelScope.launch {
      val current = repository.getCredential(credentialId) ?: return@launch
      repository.saveCredential(
        current.copy(
          iconType = iconType,
          iconSource = CredentialIconSource.BUILTIN,
          customIconPath = "",
          iconLabel = "",
        )
      )
    }
  }

  fun onRemoveCustomIcon() {
    viewModelScope.launch {
      val current = repository.getCredential(credentialId) ?: return@launch
      repository.saveCredential(
        current.copy(
          iconSource = CredentialIconSource.BUILTIN,
          customIconPath = "",
          iconLabel = "",
        )
      )
    }
  }

  fun openIconPacksSheet() {
    modalState.update { it.copy(showIconPacksSheet = true) }
    val provider = iconPackProvider ?: return
    if (modalState.value.iconPacks.isEmpty() && !modalState.value.isLoadingIconPacks) {
      viewModelScope.launch {
        modalState.update { it.copy(isLoadingIconPacks = true) }
        val packs = provider.loadIconPacks()
        modalState.update { it.copy(iconPacks = packs, isLoadingIconPacks = false) }
      }
    }
  }

  fun dismissIconPacksSheet() {
    modalState.update {
      it.copy(
        showIconPacksSheet = false,
        selectedIconPack = null,
        iconPackEntries = emptyList(),
        isLoadingPackEntries = false,
      )
    }
  }

  fun onSelectIconPack(pack: IconPackInfo) {
    modalState.update {
      it.copy(
        selectedIconPack = pack,
        iconPackEntries = emptyList(),
        isLoadingPackEntries = true,
      )
    }
    val provider = iconPackProvider
    if (provider == null) {
      modalState.update { it.copy(isLoadingPackEntries = false) }
      return
    }
    viewModelScope.launch {
      val entries = provider.loadPackIcons(pack.packageName)
      modalState.update {
        if (it.selectedIconPack?.packageName == pack.packageName) {
          it.copy(iconPackEntries = entries, isLoadingPackEntries = false)
        } else {
          it
        }
      }
    }
  }

  fun onBackToIconPackList() {
    modalState.update {
      it.copy(
        selectedIconPack = null,
        iconPackEntries = emptyList(),
        isLoadingPackEntries = false,
      )
    }
  }

  suspend fun loadIconPackEntryBitmap(entry: IconPackEntry): ImageBitmap? =
    iconPackProvider?.loadEntryBitmap(entry.packageName, entry.resId)

  fun onIconPackEntrySelected(pack: IconPackInfo, entry: IconPackEntry) {
    val storage = iconStorageManager ?: return
    viewModelScope.launch {
      val current = repository.getCredential(credentialId) ?: return@launch
      val path = storage.saveFromIconPack(entry.packageName, entry.resId)
      if (path != null) {
        repository.saveCredential(
          current.copy(
            iconSource = CredentialIconSource.ICON_PACK,
            customIconPath = path,
            iconLabel = "${pack.label} • ${entry.displayName}",
          )
        )
        modalState.update {
          it.copy(
            showIconPacksSheet = false,
            selectedIconPack = null,
            iconPackEntries = emptyList(),
            isLoadingPackEntries = false,
            showIconError = false,
          )
        }
      } else {
        modalState.update {
          it.copy(
            showIconPacksSheet = false,
            selectedIconPack = null,
            iconPackEntries = emptyList(),
            isLoadingPackEntries = false,
            showIconError = true,
          )
        }
      }
    }
  }

  fun dismissIconError() {
    modalState.update { it.copy(showIconError = false) }
  }

  fun onInstalledAppSelected(app: InstalledAppInfo) {
    val storage = iconStorageManager ?: return
    viewModelScope.launch {
      val current = repository.getCredential(credentialId) ?: return@launch
      val path = storage.saveFromInstalledApp(app.packageName) ?: return@launch
      repository.saveCredential(
        current.copy(
          iconSource = CredentialIconSource.INSTALLED_APP,
          customIconPath = path,
          iconLabel = app.appName,
        )
      )
      modalState.update { it.copy(showInstalledAppsSheet = false) }
    }
  }
}

class VaultViewModelFactory(
  private val credentialRepository: CredentialRepository,
  private val appPreferencesRepository: AppPreferencesRepository,
  private val iconStorageManager: IconStorageManager? = null,
  private val installedAppsProvider: InstalledAppsProvider? = null,
  private val iconPackProvider: IconPackProvider? = null,
  private val authRepository: VaultAuthRepository? = null,
  private val sessionManager: VaultSessionManager? = null,
  private val backupManager: com.example.data.security.VaultBackupManager? = null,
  private val csvExportManager: VaultCsvExportManager? = null,
  private val metaStore: VaultMetaStore? = null,
  private val credentialId: String? = null,
  private val walletRepository: WalletRepository? = null,
  private val walletCardId: String? = null,
  private val documentRepository: DocumentRepository? = null,
  private val documentFileStorage: DocumentFileStorage? = null,
  private val documentId: String? = null,
  private val appContext: Context? = null,
  private val privateServerRepository: PrivateServerRepository? = null,
  private val remoteBackupTransport: RemoteBackupTransport? = null,
  private val documentNotificationScheduler: DocumentExpiryNotificationScheduler = NoOpDocumentExpiryNotificationScheduler,
) : ViewModelProvider.Factory {
  @Suppress("UNCHECKED_CAST")
  override fun <T : ViewModel> create(modelClass: Class<T>): T {
    return when {
      modelClass.isAssignableFrom(DashboardViewModel::class.java) ->
        DashboardViewModel(credentialRepository) as T
      modelClass.isAssignableFrom(AddCredentialViewModel::class.java) ->
        AddCredentialViewModel(
          repository = credentialRepository,
          credentialId = credentialId,
          iconStorageManager = iconStorageManager,
          installedAppsProvider = installedAppsProvider,
          iconPackProvider = iconPackProvider,
        ) as T
      modelClass.isAssignableFrom(CredentialDetailViewModel::class.java) ->
        CredentialDetailViewModel(
          credentialId = requireNotNull(credentialId),
          repository = credentialRepository,
          iconStorageManager = iconStorageManager,
          installedAppsProvider = installedAppsProvider,
          iconPackProvider = iconPackProvider,
        ) as T
      modelClass.isAssignableFrom(SettingsViewModel::class.java) ->
        SettingsViewModel(
          preferencesRepository = appPreferencesRepository,
          authRepository = requireNotNull(authRepository),
          sessionManager = requireNotNull(sessionManager),
        ) as T
      modelClass.isAssignableFrom(AuthViewModel::class.java) ->
        AuthViewModel(
          authRepository = requireNotNull(authRepository),
          sessionManager = requireNotNull(sessionManager),
          credentialRepository = credentialRepository,
          backupManager = backupManager,
          walletRepository = walletRepository,
          documentRepository = documentRepository,
          documentNotificationScheduler = documentNotificationScheduler,
        ) as T
      modelClass.isAssignableFrom(BackupViewModel::class.java) ->
        BackupViewModel(
          repository = credentialRepository,
          backupManager = requireNotNull(backupManager),
          csvExportManager = csvExportManager,
          metaStore = metaStore,
          walletRepository = walletRepository,
          documentRepository = documentRepository,
          privateServerRepository = privateServerRepository,
          remoteBackupTransport = remoteBackupTransport,
        ) as T
      modelClass.isAssignableFrom(UpdatesViewModel::class.java) ->
        UpdatesViewModel(
          preferencesRepository = appPreferencesRepository,
        ) as T
      modelClass.isAssignableFrom(WalletListViewModel::class.java) ->
        WalletListViewModel(repository = requireNotNull(walletRepository)) as T
      modelClass.isAssignableFrom(AddEditWalletCardViewModel::class.java) ->
        AddEditWalletCardViewModel(
          repository = requireNotNull(walletRepository),
          cardId = walletCardId,
          iconStorageManager = iconStorageManager,
          appContext = appContext,
        ) as T
      modelClass.isAssignableFrom(WalletCardDetailViewModel::class.java) ->
        WalletCardDetailViewModel(
          cardId = requireNotNull(walletCardId),
          repository = requireNotNull(walletRepository),
        ) as T
      modelClass.isAssignableFrom(DocumentsAuthGateViewModel::class.java) ->
        DocumentsAuthGateViewModel(
          authRepository = requireNotNull(authRepository),
          sessionManager = requireNotNull(sessionManager),
        ) as T
      modelClass.isAssignableFrom(DocumentsListViewModel::class.java) ->
        DocumentsListViewModel(
          repository = requireNotNull(documentRepository),
          notificationScheduler = documentNotificationScheduler,
        ) as T
      modelClass.isAssignableFrom(AddEditDocumentViewModel::class.java) ->
        AddEditDocumentViewModel(
          repository = requireNotNull(documentRepository),
          fileStorage = documentFileStorage,
          documentId = documentId,
          notificationScheduler = documentNotificationScheduler,
        ) as T
      modelClass.isAssignableFrom(DocumentDetailViewModel::class.java) ->
        DocumentDetailViewModel(
          documentId = requireNotNull(documentId),
          repository = requireNotNull(documentRepository),
          fileStorage = documentFileStorage,
          notificationScheduler = documentNotificationScheduler,
        ) as T
      else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
  }
}
