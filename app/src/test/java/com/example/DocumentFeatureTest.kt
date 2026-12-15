package com.example

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.InMemoryVaultMetaStore
import com.example.data.RoomCredentialRepository
import com.example.data.documents.DocumentExpiryAlarmReceiver
import com.example.data.documents.DocumentExpiryNotificationConstants
import com.example.data.documents.DocumentExpiryReminderCalculator
import com.example.data.documents.DocumentRepository
import com.example.data.documents.EncryptedDocumentFileStorage
import com.example.data.documents.InMemoryDocumentFileStorage
import com.example.data.documents.InMemoryDocumentRepository
import com.example.data.documents.RoomDocumentRepository
import com.example.data.local.VaultDatabase
import com.example.data.local.VaultDocumentDao
import com.example.data.local.VaultDocumentEntity
import com.example.data.local.CredentialDao
import com.example.data.local.CredentialEntity
import com.example.data.local.WalletCardDao
import com.example.data.local.WalletCardEntity
import com.example.data.security.BackupDecryptResult
import com.example.data.security.BackupOperationResult
import com.example.data.security.InMemoryAuthStorage
import com.example.data.security.PassthroughKeySealProvider
import com.example.data.security.RestoreMergeMode
import com.example.data.security.VaultAuthRepository
import com.example.data.security.VaultBackupManager
import com.example.data.security.VaultSessionManager
import com.example.data.wallet.RoomWalletRepository
import com.example.model.Credential
import com.example.model.CredentialCategory
import com.example.model.DocumentExpiryEvaluator
import com.example.model.DocumentExpiryStatus
import com.example.model.DocumentSortOrder
import com.example.model.DocumentType
import com.example.model.ServiceIconType
import com.example.model.VaultDocument
import com.example.model.WalletCard
import com.example.model.WalletCategory
import com.example.model.WalletCodeFormat
import com.example.ui.viewmodel.AddEditDocumentViewModel
import com.example.ui.viewmodel.DocumentsAuthGateViewModel
import com.example.ui.viewmodel.DocumentsListFilter
import com.example.ui.viewmodel.DocumentsListViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Calendar

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DocumentFeatureTest {
  private val testDispatcher = UnconfinedTestDispatcher()

  private class InMemoryDocDao : VaultDocumentDao {
    private val rows = MutableStateFlow<Map<String, VaultDocumentEntity>>(emptyMap())

    fun rawEntities(): List<VaultDocumentEntity> = rows.value.values.toList()

    override fun observeAllRaw(): Flow<List<VaultDocumentEntity>> = rows.map { it.values.toList() }

    override suspend fun getAllRaw(): List<VaultDocumentEntity> = rows.value.values.toList()

    override fun observeByIdRaw(id: String): Flow<VaultDocumentEntity?> = rows.map { it[id] }

    override suspend fun getByIdRaw(id: String): VaultDocumentEntity? = rows.value[id]

    override suspend fun count(): Int = rows.value.size

    override suspend fun upsert(entity: VaultDocumentEntity) {
      rows.update { it + (entity.id to entity) }
    }

    override suspend fun upsertAll(entities: List<VaultDocumentEntity>) {
      rows.update { current ->
        val next = current.toMutableMap()
        entities.forEach { next[it.id] = it }
        next
      }
    }

    override suspend fun deleteById(id: String) {
      rows.update { it - id }
    }

    override suspend fun deleteAll() {
      rows.value = emptyMap()
    }
  }

  private class InMemoryCredDao : CredentialDao {
    private val rows = MutableStateFlow<Map<String, CredentialEntity>>(emptyMap())

    override fun observeAllRaw(): Flow<List<CredentialEntity>> = rows.map { it.values.toList() }

    override suspend fun getAllRaw(): List<CredentialEntity> = rows.value.values.toList()

    override fun observeByIdRaw(id: String): Flow<CredentialEntity?> = rows.map { it[id] }

    override suspend fun getByIdRaw(id: String): CredentialEntity? = rows.value[id]

    override suspend fun count(): Int = rows.value.size

    override suspend fun upsert(entity: CredentialEntity) {
      rows.update { it + (entity.id to entity) }
    }

    override suspend fun upsertAll(entities: List<CredentialEntity>) {
      rows.update { current ->
        val next = current.toMutableMap()
        entities.forEach { next[it.id] = it }
        next
      }
    }

    override suspend fun deleteById(id: String) {
      rows.update { it - id }
    }

    override suspend fun deleteAll() {
      rows.value = emptyMap()
    }
  }

  private class InMemoryWalletDao : WalletCardDao {
    private val rows = MutableStateFlow<Map<String, WalletCardEntity>>(emptyMap())

    override fun observeAllRaw(): Flow<List<WalletCardEntity>> = rows.map { it.values.toList() }

    override suspend fun getAllRaw(): List<WalletCardEntity> = rows.value.values.toList()

    override fun observeByIdRaw(id: String): Flow<WalletCardEntity?> = rows.map { it[id] }

    override suspend fun getByIdRaw(id: String): WalletCardEntity? = rows.value[id]

    override suspend fun count(): Int = rows.value.size

    override suspend fun upsert(entity: WalletCardEntity) {
      rows.update { it + (entity.id to entity) }
    }

    override suspend fun upsertAll(entities: List<WalletCardEntity>) {
      rows.update { current ->
        val next = current.toMutableMap()
        entities.forEach { next[it.id] = it }
        next
      }
    }

    override suspend fun deleteById(id: String) {
      rows.update { it - id }
    }

    override suspend fun deleteAll() {
      rows.value = emptyMap()
    }
  }

  private fun createAddEditVmStore(
    repository: DocumentRepository,
    fileStorage: InMemoryDocumentFileStorage,
  ): Pair<ViewModelStore, AddEditDocumentViewModel> {
    val store = ViewModelStore()
    val vm =
      ViewModelProvider(
        store,
        object : ViewModelProvider.Factory {
          @Suppress("UNCHECKED_CAST")
          override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AddEditDocumentViewModel(repository, fileStorage, null) as T
        },
      )[AddEditDocumentViewModel::class.java]
    return store to vm
  }

  @Before
  fun setup() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun documentExpiryEvaluator_evaluatesAllStatesAccurately() {
    val now = 1_700_000_000_000L
    val dayMs = 86_400_000L

    assertEquals(DocumentExpiryStatus.NONE, DocumentExpiryEvaluator.evaluate(null, now).status)

    val expired = DocumentExpiryEvaluator.evaluate(now - dayMs * 3, now)
    assertEquals(DocumentExpiryStatus.EXPIRED, expired.status)
    assertEquals(-3L, expired.daysRemaining)

    val soon = DocumentExpiryEvaluator.evaluate(now + dayMs * 15, now)
    assertEquals(DocumentExpiryStatus.EXPIRING_SOON, soon.status)
    assertEquals(15L, soon.daysRemaining)

    val boundary = DocumentExpiryEvaluator.evaluate(now + dayMs * 60, now)
    assertEquals(DocumentExpiryStatus.EXPIRING_SOON, boundary.status)

    val valid = DocumentExpiryEvaluator.evaluate(now + dayMs * 120, now)
    assertEquals(DocumentExpiryStatus.VALID, valid.status)
  }

  @Test
  fun documentsListViewModel_searchesFiltersAndSorts() = runTest {
    val now = System.currentTimeMillis()
    val dayMs = 86_400_000L
    val docs =
      listOf(
        VaultDocument(
          id = "1",
          name = "Passaporto Mario",
          type = DocumentType.PASSPORT,
          holderName = "Mario Rossi",
          expiryDateMillis = now + dayMs * 20,
          updatedAtMillis = 100L,
        ),
        VaultDocument(
          id = "2",
          name = "Carta d'Identità Anna",
          type = DocumentType.IDENTITY_CARD,
          holderName = "Anna Verdi",
          expiryDateMillis = now + dayMs * 400,
          updatedAtMillis = 300L,
        ),
        VaultDocument(
          id = "3",
          name = "Certificato Medico",
          type = DocumentType.CUSTOM,
          customTypeName = "Certificato Sportivo",
          holderName = "Mario Rossi",
          expiryDateMillis = now - dayMs * 2,
          updatedAtMillis = 200L,
        ),
      )
    val repo = InMemoryDocumentRepository(docs)
    val vm = DocumentsListViewModel(repo)
    val collector = launch(testDispatcher) { vm.uiState.collect {} }

    assertEquals(3, vm.uiState.value.totalCount)
    assertEquals(2, vm.uiState.value.expiringOrExpiredCount)
    assertEquals(listOf("Carta d'Identità Anna", "Certificato Medico", "Passaporto Mario"), vm.uiState.value.documents.map { it.name })

    vm.onSearchQueryChange("sportivo")
    assertEquals(listOf("Certificato Medico"), vm.uiState.value.documents.map { it.name })

    vm.onSearchQueryChange("")
    vm.onFilterSelected(DocumentsListFilter.ExpiringSoon)
    assertEquals(2, vm.uiState.value.documents.size)

    vm.onFilterSelected(DocumentsListFilter.ByType(DocumentType.PASSPORT))
    assertEquals(listOf("Passaporto Mario"), vm.uiState.value.documents.map { it.name })

    vm.onFilterSelected(DocumentsListFilter.All)
    vm.onSortOrderSelected(DocumentSortOrder.EXPIRY_ASC)
    assertEquals(listOf("Certificato Medico", "Passaporto Mario", "Carta d'Identità Anna"), vm.uiState.value.documents.map { it.name })

    vm.onSortOrderSelected(DocumentSortOrder.UPDATED_DESC)
    assertEquals(listOf("Carta d'Identità Anna", "Certificato Medico", "Passaporto Mario"), vm.uiState.value.documents.map { it.name })

    collector.cancel()
  }

  @Test
  fun addEditDocumentViewModel_validatesAndCleansUpOrphanedAttachments() = runTest {
    val repo = InMemoryDocumentRepository()
    val storage = InMemoryDocumentFileStorage()
    val (store1, vm) = createAddEditVmStore(repo, storage)

    var saved = false
    vm.saveDocument { saved = true }
    assertFalse(saved)
    assertTrue(vm.uiState.value.showNameError)

    vm.onTypeSelected(DocumentType.CUSTOM)
    vm.onNameChange("Tessera Biblioteca")
    vm.saveDocument { saved = true }
    assertFalse(saved)
    assertTrue(vm.uiState.value.showCustomTypeError)

    vm.onCapturedFrontImageBytes(byteArrayOf(10, 20, 30))
    val orphanId = vm.uiState.value.frontImagePath
    assertTrue(orphanId.isNotBlank())
    assertNotNull(storage.readDecryptedBytes(orphanId))

    // Cancel without saving -> orphaned file should be cleaned on clear
    store1.clear()
    Thread.sleep(60)
    assertNull(storage.readDecryptedBytes(orphanId))

    // Save flow
    val (store2, vm2) = createAddEditVmStore(repo, storage)
    vm2.onTypeSelected(DocumentType.DRIVING_LICENSE)
    vm2.onNameChange("Patente B")
    vm2.onHolderNameChange("Luca Bianchi")
    vm2.onCapturedFrontImageBytes(byteArrayOf(1, 2, 3))
    vm2.onCapturedBackImageBytes(byteArrayOf(4, 5, 6))
    val keptFront = vm2.uiState.value.frontImagePath
    val keptBack = vm2.uiState.value.backImagePath
    vm2.saveDocument { saved = true }
    assertTrue(saved)
    store2.clear()
    Thread.sleep(60)
    assertNotNull(storage.readDecryptedBytes(keptFront))
    assertNotNull(storage.readDecryptedBytes(keptBack))
    assertEquals(1, repo.getAllDocumentsSnapshot().size)
  }

  @Test
  fun documentsAuthGateViewModel_enforcesPinPatternAndSectionLock() = runTest {
    val authRepo =
      VaultAuthRepository(
        storage = InMemoryAuthStorage(),
        keySealProvider = PassthroughKeySealProvider(),
        pbkdf2Iterations = 1_000,
        cryptoDispatcher = testDispatcher,
      )
    val mk = authRepo.setupInitialAuth("4321".toCharArray(), patternNodes = listOf(0, 1, 4, 7))
    val sessionManager = VaultSessionManager(authRepo)
    sessionManager.unlockWithKey(mk)

    assertFalse(sessionManager.isDocumentsUnlocked.value)

    val gateVm = DocumentsAuthGateViewModel(authRepo, sessionManager)
    // Wrong PIN keeps section locked
    "9999".forEach(gateVm::onPinDigit)
    gateVm.onPinSubmit()
    assertFalse(sessionManager.isDocumentsUnlocked.value)
    assertNotNull(gateVm.uiState.value.errorRes)

    // Correct PIN unlocks Documents section
    "4321".forEach(gateVm::onPinDigit)
    gateVm.onPinSubmit()
    assertTrue(sessionManager.isDocumentsUnlocked.value)

    // Leaving section locks Documents again while main vault stays unlocked
    sessionManager.lockDocumentsSection()
    assertFalse(sessionManager.isDocumentsUnlocked.value)

    // Pattern unlocks Documents section
    gateVm.onPatternSubmit(listOf(0, 1, 4, 7))
    assertTrue(sessionManager.isDocumentsUnlocked.value)

    // Full vault lock also locks Documents section
    sessionManager.lock()
    assertFalse(sessionManager.isDocumentsUnlocked.value)
  }

  @Test
  fun encryptedDocumentFileStorage_encryptsImagesAndPdfLocally_andNeverWritesPlaintext() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val authRepo =
      VaultAuthRepository(
        storage = InMemoryAuthStorage(),
        keySealProvider = PassthroughKeySealProvider(),
        pbkdf2Iterations = 1_000,
        cryptoDispatcher = testDispatcher,
      )
    val mk = authRepo.setupInitialAuth("2468".toCharArray())
    val sessionManager = VaultSessionManager(authRepo)
    sessionManager.unlockWithKey(mk)

    val storage = EncryptedDocumentFileStorage(context, sessionManager, ioDispatcher = testDispatcher)
    storage.wipeAllAttachments()

    // Create a valid temporary JPEG source file
    val bmp = Bitmap.createBitmap(32, 24, Bitmap.Config.ARGB_8888)
    val jpegOut = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, 90, jpegOut)
    bmp.recycle()
    val rawJpeg = jpegOut.toByteArray()

    val imgId = storage.saveImageFromBytes(rawJpeg)
    assertNotNull(imgId)

    // Create a temporary PDF file to import via URI
    val tempPdfSource = File(context.cacheDir, "sample_doc.pdf")
    val samplePdfBytes = "%PDF-1.4\n1 0 obj\n<< /Type /Catalog >>\nendobj\nSecretDocumentText\n%%EOF".toByteArray()
    tempPdfSource.writeBytes(samplePdfBytes)
    val pdfResult = storage.savePdfFromUri(Uri.fromFile(tempPdfSource))
    assertNotNull(pdfResult)
    assertEquals("sample_doc.pdf", pdfResult!!.displayName)
    tempPdfSource.delete()

    // Verify encrypted files live strictly inside app private filesDir/vault_documents_enc
    val encDir = File(context.filesDir, "vault_documents_enc")
    val encPdfFile = File(encDir, "${pdfResult.attachmentId}.enc")
    assertTrue(encPdfFile.exists())
    val onDiskRaw = encPdfFile.readBytes().toString(Charsets.ISO_8859_1)
    assertFalse(onDiskRaw.contains("%PDF-"))
    assertFalse(onDiskRaw.contains("SecretDocumentText"))

    // Verify decryption returns exact PDF bytes while unlocked
    val decryptedPdf = storage.readDecryptedBytes(pdfResult.attachmentId)
    assertArrayEquals(samplePdfBytes, decryptedPdf)
    assertNotNull(storage.decodeImageBitmap(imgId!!))

    // Verify locked vault cannot read decrypted bytes or image
    sessionManager.lock()
    assertNull(storage.readDecryptedBytes(pdfResult.attachmentId))
    assertNull(storage.decodeImageBitmap(imgId))

    // Re-unlock & delete attachment
    val reUnlocked = authRepo.verifyPinAndUnwrap("2468".toCharArray()) as com.example.data.security.AuthUnlockResult.Success
    sessionManager.unlockWithKey(reUnlocked.masterKey)
    storage.deleteAttachment(pdfResult.attachmentId)
    assertFalse(encPdfFile.exists())
    storage.wipeAllAttachments()
  }

  @Test
  fun backupAndMigration_encryptsDocumentsInRoomAndVaultBackup_andPreservesV4Data() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "migration_test_${System.currentTimeMillis()}.db"
    val dbFile = context.getDatabasePath(dbName)
    dbFile.parentFile?.mkdirs()

    // 1. Seed a real v4 SQLite database on disk with credentials and wallet_cards
    val openHelper =
      FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(context)
          .name(dbName)
          .callback(
            object : SupportSQLiteOpenHelper.Callback(4) {
              override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                  """
                  CREATE TABLE IF NOT EXISTS `credentials` (
                    `id` TEXT NOT NULL,
                    `encryptedPayload` TEXT NOT NULL,
                    `payloadIv` TEXT NOT NULL,
                    `isEncrypted` INTEGER NOT NULL,
                    `serviceName` TEXT NOT NULL,
                    `username` TEXT NOT NULL,
                    `email` TEXT NOT NULL,
                    `password` TEXT NOT NULL,
                    `website` TEXT NOT NULL,
                    `notes` TEXT NOT NULL,
                    `category` TEXT NOT NULL,
                    `iconType` TEXT NOT NULL,
                    `iconSource` TEXT NOT NULL,
                    `customIconPath` TEXT NOT NULL,
                    `iconLabel` TEXT NOT NULL,
                    `isFavorite` INTEGER NOT NULL,
                    `updatedLabel` TEXT NOT NULL,
                    PRIMARY KEY(`id`)
                  )
                  """.trimIndent()
                )
                db.execSQL(
                  """
                  CREATE TABLE IF NOT EXISTS `wallet_cards` (
                    `id` TEXT NOT NULL,
                    `encryptedPayload` TEXT NOT NULL,
                    `payloadIv` TEXT NOT NULL,
                    `isEncrypted` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                  )
                  """.trimIndent()
                )
              }

              override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }
          )
          .build()
      )
    val v4Db = openHelper.writableDatabase
    v4Db.execSQL(
      "INSERT INTO credentials VALUES ('c-old', 'enc-c', 'iv-c', 1, '', '', '', '', '', '', '', '', '', '', '', 0, '')"
    )
    v4Db.execSQL("INSERT INTO wallet_cards VALUES ('w-old', 'enc-w', 'iv-w', 1)")
    v4Db.close()
    openHelper.close()

    // 2. Open with Room VaultDatabase using MIGRATION_4_5 and verify existing rows remain intact
    val migratedDb =
      Room.databaseBuilder(context, VaultDatabase::class.java, dbName)
        .addMigrations(
          VaultDatabase.MIGRATION_1_2,
          VaultDatabase.MIGRATION_2_3,
          VaultDatabase.MIGRATION_3_4,
          VaultDatabase.MIGRATION_4_5,
          VaultDatabase.MIGRATION_5_6,
        )
        .allowMainThreadQueries()
        .build()
    try {
      assertEquals(1, migratedDb.credentialDao().count())
      assertEquals(1, migratedDb.walletCardDao().count())
      assertEquals(0, migratedDb.vaultDocumentDao().count())
    } finally {
      migratedDb.close()
      dbFile.delete()
    }

    // 3. Verify RoomDocumentRepository encrypts at rest & VaultBackupManager exports/restores v4 with attachments
    val docDao = InMemoryDocDao()
    val credDao = InMemoryCredDao()
    val walletDao = InMemoryWalletDao()
    val metaStore = InMemoryVaultMetaStore().apply { setDemoSeeded(true) }
    val authRepo =
      VaultAuthRepository(
        storage = InMemoryAuthStorage(),
        keySealProvider = PassthroughKeySealProvider(),
        pbkdf2Iterations = 1_000,
        cryptoDispatcher = testDispatcher,
      )
    val mk = authRepo.setupInitialAuth("1357".toCharArray())
    val sessionManager = VaultSessionManager(authRepo)
    sessionManager.unlockWithKey(mk)

    val fileStorage = InMemoryDocumentFileStorage()
    val docRepo = RoomDocumentRepository(docDao, sessionManager, fileStorage, cryptoDispatcher = testDispatcher)
    val credRepo = RoomCredentialRepository(credDao, sessionManager, metaStore, cryptoDispatcher = testDispatcher)
    val walletRepo = RoomWalletRepository(walletDao, sessionManager, cryptoDispatcher = testDispatcher)

    val frontId = fileStorage.saveEncryptedRawAttachment(byteArrayOf(11, 22, 33), isPdf = false)!!
    val backId = fileStorage.saveEncryptedRawAttachment(byteArrayOf(44, 55, 66), isPdf = false)!!
    val pdfBytes = "%PDF-1.4\nPassportScan\n%%EOF".toByteArray()
    val pdfId = fileStorage.saveEncryptedRawAttachment(pdfBytes, isPdf = true)!!

    credRepo.saveCredential(
      Credential(
        id = "cred-1",
        serviceName = "SPID",
        username = "mario.rossi",
        password = "Password!1",
        category = CredentialCategory.PERSONAL,
        iconType = ServiceIconType.KEY,
      )
    )
    walletRepo.saveCard(
      WalletCard(
        id = "card-1",
        storeName = "Conad",
        category = WalletCategory.SUPERMARKET,
        barcodeValue = "8001234567893",
        barcodeFormat = WalletCodeFormat.EAN_13,
      )
    )
    val doc =
      VaultDocument(
        id = "doc-1",
        name = "Passaporto Italiano",
        type = DocumentType.PASSPORT,
        holderName = "Mario Rossi",
        documentNumber = "YA9988776",
        issuingAuthority = "Questura di Roma",
        frontImagePath = frontId,
        backImagePath = backId,
        pdfPath = pdfId,
        pdfFileName = "passaporto.pdf",
        notes = "Rinnovo 2030",
      )
    docRepo.saveDocument(doc)

    // Verify encrypted payload in Room does not contain plaintext document fields
    val rawDocEntity = docDao.rawEntities().single()
    assertTrue(rawDocEntity.isEncrypted)
    assertFalse(rawDocEntity.encryptedPayload.contains("Passaporto"))
    assertFalse(rawDocEntity.encryptedPayload.contains("YA9988776"))

    val backupManager =
      VaultBackupManager(
        context = null,
        credentialRepository = credRepo,
        metaStore = metaStore,
        pbkdf2Iterations = 1_000,
        ioDispatcher = testDispatcher,
        cryptoDispatcher = testDispatcher,
        walletRepository = walletRepo,
        documentRepository = docRepo,
        documentFileStorage = fileStorage,
      )
    val backupBytes =
      backupManager.createEncryptedBackupBytes(
        credentials = credRepo.getAllCredentialsSnapshot(),
        passphrase = "backup-password-123".toCharArray(),
        walletCards = walletRepo.getAllCardsSnapshot(),
        documents = docRepo.getAllDocumentsSnapshot(),
      )

    // Backup file itself must not leak plaintext
    val backupString = backupBytes.toString(Charsets.UTF_8)
    assertFalse(backupString.contains("YA9988776"))
    assertFalse(backupString.contains("PassportScan"))

    // Wrong password rejected
    val wrongResult = backupManager.decryptBackupBytes(backupBytes, "wrong-pass-999".toCharArray())
    assertEquals(BackupDecryptResult.WrongPasswordOrCorrupted, wrongResult)

    // Restore into a fresh repository + storage
    val targetFileStorage = InMemoryDocumentFileStorage()
    val targetDocRepo =
      RoomDocumentRepository(InMemoryDocDao(), sessionManager, targetFileStorage, cryptoDispatcher = testDispatcher)
    val targetCredRepo =
      RoomCredentialRepository(InMemoryCredDao(), sessionManager, metaStore, cryptoDispatcher = testDispatcher)
    val targetWalletRepo =
      RoomWalletRepository(InMemoryWalletDao(), sessionManager, cryptoDispatcher = testDispatcher)
    val targetBackupManager =
      VaultBackupManager(
        context = null,
        credentialRepository = targetCredRepo,
        metaStore = metaStore,
        pbkdf2Iterations = 1_000,
        ioDispatcher = testDispatcher,
        cryptoDispatcher = testDispatcher,
        walletRepository = targetWalletRepo,
        documentRepository = targetDocRepo,
        documentFileStorage = targetFileStorage,
      )

    val decrypted =
      targetBackupManager.decryptBackupBytes(backupBytes, "backup-password-123".toCharArray())
        as BackupDecryptResult.Success
    assertEquals(4, decrypted.formatVersion)
    assertEquals(1, decrypted.entries.size)
    assertEquals(1, decrypted.walletEntries.size)
    assertEquals(1, decrypted.documentEntries.size)

    val restoreRes =
      targetBackupManager.applyBackupRestore(
        entries = decrypted.entries,
        mergeMode = RestoreMergeMode.REPLACE_ALL,
        walletEntries = decrypted.walletEntries,
        documentEntries = decrypted.documentEntries,
      )
    assertEquals(BackupOperationResult.Success(3), restoreRes)

    val restoredDoc = targetDocRepo.documents.first().single()
    assertEquals("Passaporto Italiano", restoredDoc.name)
    assertEquals("YA9988776", restoredDoc.documentNumber)
    assertEquals("passaporto.pdf", restoredDoc.pdfFileName)
    assertArrayEquals(byteArrayOf(11, 22, 33), targetFileStorage.readDecryptedBytes(restoredDoc.frontImagePath))
    assertArrayEquals(byteArrayOf(44, 55, 66), targetFileStorage.readDecryptedBytes(restoredDoc.backImagePath))
    assertArrayEquals(pdfBytes, targetFileStorage.readDecryptedBytes(restoredDoc.pdfPath))
  }

  @Test
  fun documentExpiryReminderCalculator_computesThirtyDaysBeforeAtNineAmAndHandlesEdgeCases() {
    val now = 1_700_000_000_000L
    val dayMs = 86_400_000L

    // Disabled / missing / already notified / expired -> null
    assertNull(
      DocumentExpiryReminderCalculator.computeTriggerAtMillis(
        expiryDateMillis = now + dayMs * 60,
        notifyEnabled = false,
        alreadyNotified = false,
        nowMillis = now,
      )
    )
    assertNull(
      DocumentExpiryReminderCalculator.computeTriggerAtMillis(
        expiryDateMillis = null,
        notifyEnabled = true,
        alreadyNotified = false,
        nowMillis = now,
      )
    )
    assertNull(
      DocumentExpiryReminderCalculator.computeTriggerAtMillis(
        expiryDateMillis = now + dayMs * 60,
        notifyEnabled = true,
        alreadyNotified = true,
        nowMillis = now,
      )
    )
    assertNull(
      DocumentExpiryReminderCalculator.computeTriggerAtMillis(
        expiryDateMillis = now - dayMs,
        notifyEnabled = true,
        alreadyNotified = false,
        nowMillis = now,
      )
    )

    // 90 days ahead -> scheduled ~30 days before expiry at 09:00 local time
    val futureExpiry = now + dayMs * 90
    val scheduled =
      DocumentExpiryReminderCalculator.computeTriggerAtMillis(
        expiryDateMillis = futureExpiry,
        notifyEnabled = true,
        alreadyNotified = false,
        nowMillis = now,
      )
    assertNotNull(scheduled)
    val scheduledVal = scheduled!!
    val cal = Calendar.getInstance().apply { timeInMillis = scheduledVal }
    assertEquals(9, cal.get(Calendar.HOUR_OF_DAY))
    assertEquals(0, cal.get(Calendar.MINUTE))
    assertTrue(scheduledVal < futureExpiry)
    assertTrue(scheduledVal > now)

    // Already inside the 30-day window (10 days before expiry) -> prompt trigger (+15s)
    val nearExpiry = now + dayMs * 10
    val prompt =
      DocumentExpiryReminderCalculator.computeTriggerAtMillis(
        expiryDateMillis = nearExpiry,
        notifyEnabled = true,
        alreadyNotified = false,
        nowMillis = now,
      )
    assertEquals(now + DocumentExpiryReminderCalculator.PROMPT_DELAY_MILLIS, prompt)
  }

  @Test
  fun documentExpiryAlarmReceiver_postsPrivacySafeNotificationAndStoresZeroPii() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    val notificationManager =
      app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    notificationManager.cancelAll()
    val shadowNm = Shadows.shadowOf(notificationManager)

    val token = DocumentExpiryReminderCalculator.buildToken("doc-uuid-123", 1_900_000_000_000L)
    val receiver = DocumentExpiryAlarmReceiver()
    receiver.onReceive(
      app,
      Intent(DocumentExpiryNotificationConstants.ACTION_DOCUMENT_EXPIRY_REMINDER).apply {
        putExtra(DocumentExpiryNotificationConstants.EXTRA_DOC_TOKEN, token)
      },
    )

    val posted = shadowNm.allNotifications
    assertEquals(1, posted.size)
    val notification = posted.single()
    assertEquals(Notification.VISIBILITY_PRIVATE, notification.visibility)

    val title = notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
    val text = notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
    assertTrue(title.isNotBlank())
    assertTrue(text.isNotBlank())
    assertFalse(title.contains("doc-uuid-123"))
    assertFalse(text.contains("doc-uuid-123"))
    assertFalse(text.contains("Passaporto", ignoreCase = true))

    val prefs =
      app.getSharedPreferences(DocumentExpiryNotificationConstants.PREFS_NAME, Context.MODE_PRIVATE)
    val fired =
      prefs.getStringSet(DocumentExpiryNotificationConstants.KEY_FIRED_TOKENS, emptySet()).orEmpty()
    assertTrue(token in fired)
  }

  @Test
  fun vaultDocument_notifyOneMonthBefore_persistsInRoomAndV4Backup() = runTest {
    val docDao = InMemoryDocDao()
    val credDao = InMemoryCredDao()
    val walletDao = InMemoryWalletDao()
    val metaStore = InMemoryVaultMetaStore().apply { setDemoSeeded(true) }
    val authRepo =
      VaultAuthRepository(
        storage = InMemoryAuthStorage(),
        keySealProvider = PassthroughKeySealProvider(),
        pbkdf2Iterations = 1_000,
        cryptoDispatcher = testDispatcher,
      )
    val mk = authRepo.setupInitialAuth("1357".toCharArray())
    val sessionManager = VaultSessionManager(authRepo)
    sessionManager.unlockWithKey(mk)

    val fileStorage = InMemoryDocumentFileStorage()
    val docRepo = RoomDocumentRepository(docDao, sessionManager, fileStorage, cryptoDispatcher = testDispatcher)
    val credRepo = RoomCredentialRepository(credDao, sessionManager, metaStore, cryptoDispatcher = testDispatcher)
    val walletRepo = RoomWalletRepository(walletDao, sessionManager, cryptoDispatcher = testDispatcher)

    val futureExpiry = System.currentTimeMillis() + 60L * 86_400_000L
    docRepo.saveDocument(
      VaultDocument(
        id = "doc-reminder-1",
        name = "Carta d'Identità",
        type = DocumentType.IDENTITY_CARD,
        expiryDateMillis = futureExpiry,
        notifyOneMonthBefore = true,
      )
    )
    assertTrue(docRepo.documents.first().single().notifyOneMonthBefore)

    val backupManager =
      VaultBackupManager(
        context = null,
        credentialRepository = credRepo,
        metaStore = metaStore,
        pbkdf2Iterations = 1_000,
        ioDispatcher = testDispatcher,
        cryptoDispatcher = testDispatcher,
        walletRepository = walletRepo,
        documentRepository = docRepo,
        documentFileStorage = fileStorage,
      )
    val bytes =
      backupManager.createEncryptedBackupBytes(
        credentials = emptyList(),
        passphrase = "backup-pass-notify".toCharArray(),
        walletCards = emptyList(),
        documents = docRepo.getAllDocumentsSnapshot(),
      )
    val decrypted =
      backupManager.decryptBackupBytes(bytes, "backup-pass-notify".toCharArray())
        as BackupDecryptResult.Success
    assertTrue(decrypted.documentEntries.single().document.notifyOneMonthBefore)
  }
}
