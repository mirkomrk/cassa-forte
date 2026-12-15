package com.example.data

import android.content.Context
import com.example.data.documents.AndroidDocumentExpiryNotificationScheduler
import com.example.data.documents.DocumentExpiryNotificationScheduler
import com.example.data.documents.DocumentFileStorage
import com.example.data.documents.DocumentRepository
import com.example.data.documents.EncryptedDocumentFileStorage
import com.example.data.documents.RoomDocumentRepository
import com.example.data.icons.AndroidIconPackProvider
import com.example.data.icons.AndroidIconStorageManager
import com.example.data.icons.AndroidInstalledAppsProvider
import com.example.data.icons.IconPackProvider
import com.example.data.icons.IconStorageManager
import com.example.data.icons.InstalledAppsProvider
import com.example.data.local.VaultDatabase
import com.example.data.remote.OkHttpWebDavBackupClient
import com.example.data.remote.PrivateServerRepository
import com.example.data.remote.RemoteBackupTransport
import com.example.data.remote.RoomPrivateServerRepository
import com.example.data.security.AndroidKeystoreSealProvider
import com.example.data.security.BiometricKeyManager
import com.example.data.security.KeySealProvider
import com.example.data.security.SharedPrefsAuthStorage
import com.example.data.security.VaultAuthRepository
import com.example.data.security.VaultBackupManager
import com.example.data.security.VaultCsvExportManager
import com.example.data.security.VaultSessionManager
import com.example.data.wallet.RoomWalletRepository
import com.example.data.wallet.WalletRepository

class VaultAppContainer(context: Context) {
  private val appContext = context.applicationContext
  private val database: VaultDatabase by lazy { VaultDatabase.getInstance(appContext) }

  val iconStorageManager: IconStorageManager by lazy {
    AndroidIconStorageManager(appContext)
  }

  val installedAppsProvider: InstalledAppsProvider by lazy {
    AndroidInstalledAppsProvider(appContext)
  }

  val iconPackProvider: IconPackProvider by lazy {
    AndroidIconPackProvider(appContext)
  }

  val metaStore: VaultMetaStore by lazy {
    SharedPrefsVaultMetaStore(appContext)
  }

  val keySealProvider: KeySealProvider by lazy {
    AndroidKeystoreSealProvider()
  }

  val biometricKeyManager: BiometricKeyManager by lazy {
    BiometricKeyManager(appContext)
  }

  val authRepository: VaultAuthRepository by lazy {
    VaultAuthRepository(
      storage = SharedPrefsAuthStorage(appContext),
      biometricKeyManager = biometricKeyManager,
      keySealProvider = keySealProvider,
    )
  }

  val sessionManager: VaultSessionManager by lazy {
    VaultSessionManager(authRepository = authRepository)
  }

  val credentialRepository: CredentialRepository by lazy {
    RoomCredentialRepository(
      dao = database.credentialDao(),
      sessionManager = sessionManager,
      metaStore = metaStore,
      iconStorageManager = iconStorageManager,
    )
  }

  val walletRepository: WalletRepository by lazy {
    RoomWalletRepository(
      dao = database.walletCardDao(),
      sessionManager = sessionManager,
      iconStorageManager = iconStorageManager,
    )
  }

  val documentFileStorage: DocumentFileStorage by lazy {
    EncryptedDocumentFileStorage(
      context = appContext,
      sessionManager = sessionManager,
    )
  }

  val documentRepository: DocumentRepository by lazy {
    RoomDocumentRepository(
      dao = database.vaultDocumentDao(),
      sessionManager = sessionManager,
      fileStorage = documentFileStorage,
    )
  }

  val documentExpiryNotificationScheduler: DocumentExpiryNotificationScheduler by lazy {
    AndroidDocumentExpiryNotificationScheduler(appContext)
  }

  val backupManager: VaultBackupManager by lazy {
    VaultBackupManager(
      context = appContext,
      credentialRepository = credentialRepository,
      metaStore = metaStore,
      iconStorageManager = iconStorageManager,
      walletRepository = walletRepository,
      documentRepository = documentRepository,
      documentFileStorage = documentFileStorage,
      documentNotificationScheduler = documentExpiryNotificationScheduler,
    )
  }

  val csvExportManager: VaultCsvExportManager by lazy {
    VaultCsvExportManager(
      context = appContext,
      credentialRepository = credentialRepository,
      sessionManager = sessionManager,
    )
  }

  val privateServerRepository: PrivateServerRepository by lazy {
    RoomPrivateServerRepository(
      dao = database.privateBackupServerDao(),
      sessionManager = sessionManager,
    )
  }

  val remoteBackupTransport: RemoteBackupTransport by lazy {
    OkHttpWebDavBackupClient()
  }

  val appPreferencesRepository: AppPreferencesRepository by lazy {
    DataStoreAppPreferencesRepository(appContext)
  }

  companion object {
    @Volatile private var instance: VaultAppContainer? = null

    fun getInstance(context: Context): VaultAppContainer =
      instance
        ?: synchronized(this) {
          instance ?: VaultAppContainer(context.applicationContext).also { instance = it }
        }
  }
}
