package com.example

import com.example.data.InMemoryVaultMetaStore
import com.example.data.RoomCredentialRepository
import com.example.data.documents.DocumentExpiryReminderCalculator
import com.example.data.documents.InMemoryDocumentFileStorage
import com.example.data.documents.RoomDocumentRepository
import com.example.data.local.CredentialDao
import com.example.data.local.CredentialEntity
import com.example.data.local.VaultDocumentDao
import com.example.data.local.VaultDocumentEntity
import com.example.data.local.WalletCardDao
import com.example.data.local.WalletCardEntity
import com.example.data.security.BackupDecryptResult
import com.example.data.security.InMemoryAuthStorage
import com.example.data.security.PassthroughKeySealProvider
import com.example.data.security.VaultAuthRepository
import com.example.data.security.VaultBackupManager
import com.example.data.security.VaultSessionManager
import com.example.data.wallet.RoomWalletRepository
import com.example.model.DocumentType
import com.example.model.VaultDocument
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DocumentReminderUnitTest {
  private val testDispatcher = UnconfinedTestDispatcher()

  private class InMemoryDocDao : VaultDocumentDao {
    private val rows = MutableStateFlow<Map<String, VaultDocumentEntity>>(emptyMap())
    override fun observeAllRaw(): Flow<List<VaultDocumentEntity>> = rows.map { it.values.toList() }
    override suspend fun getAllRaw(): List<VaultDocumentEntity> = rows.value.values.toList()
    override fun observeByIdRaw(id: String): Flow<VaultDocumentEntity?> = rows.map { it[id] }
    override suspend fun getByIdRaw(id: String): VaultDocumentEntity? = rows.value[id]
    override suspend fun count(): Int = rows.value.size
    override suspend fun upsert(entity: VaultDocumentEntity) { rows.update { it + (entity.id to entity) } }
    override suspend fun upsertAll(entities: List<VaultDocumentEntity>) {
      rows.update { current -> current + entities.associateBy { it.id } }
    }
    override suspend fun deleteById(id: String) { rows.update { it - id } }
    override suspend fun deleteAll() { rows.value = emptyMap() }
  }

  private class InMemoryCredDao : CredentialDao {
    private val rows = MutableStateFlow<Map<String, CredentialEntity>>(emptyMap())
    override fun observeAllRaw(): Flow<List<CredentialEntity>> = rows.map { it.values.toList() }
    override suspend fun getAllRaw(): List<CredentialEntity> = rows.value.values.toList()
    override fun observeByIdRaw(id: String): Flow<CredentialEntity?> = rows.map { it[id] }
    override suspend fun getByIdRaw(id: String): CredentialEntity? = rows.value[id]
    override suspend fun count(): Int = rows.value.size
    override suspend fun upsert(entity: CredentialEntity) { rows.update { it + (entity.id to entity) } }
    override suspend fun upsertAll(entities: List<CredentialEntity>) {
      rows.update { current -> current + entities.associateBy { it.id } }
    }
    override suspend fun deleteById(id: String) { rows.update { it - id } }
    override suspend fun deleteAll() { rows.value = emptyMap() }
  }

  private class InMemoryWalletDao : WalletCardDao {
    private val rows = MutableStateFlow<Map<String, WalletCardEntity>>(emptyMap())
    override fun observeAllRaw(): Flow<List<WalletCardEntity>> = rows.map { it.values.toList() }
    override suspend fun getAllRaw(): List<WalletCardEntity> = rows.value.values.toList()
    override fun observeByIdRaw(id: String): Flow<WalletCardEntity?> = rows.map { it[id] }
    override suspend fun getByIdRaw(id: String): WalletCardEntity? = rows.value[id]
    override suspend fun count(): Int = rows.value.size
    override suspend fun upsert(entity: WalletCardEntity) { rows.update { it + (entity.id to entity) } }
    override suspend fun upsertAll(entities: List<WalletCardEntity>) {
      rows.update { current -> current + entities.associateBy { it.id } }
    }
    override suspend fun deleteById(id: String) { rows.update { it - id } }
    override suspend fun deleteAll() { rows.value = emptyMap() }
  }

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun `computeTriggerAtMillis schedules 30 days prior at 09_00 and respects edges`() {
    val now = 1_700_000_000_000L
    val dayMs = 86_400_000L

    assertNull(DocumentExpiryReminderCalculator.computeTriggerAtMillis(now + dayMs * 60, false, false, now))
    assertNull(DocumentExpiryReminderCalculator.computeTriggerAtMillis(null, true, false, now))
    assertNull(DocumentExpiryReminderCalculator.computeTriggerAtMillis(now + dayMs * 60, true, true, now))
    assertNull(DocumentExpiryReminderCalculator.computeTriggerAtMillis(now - dayMs, true, false, now))

    val futureExpiry = now + dayMs * 90
    val scheduled = DocumentExpiryReminderCalculator.computeTriggerAtMillis(futureExpiry, true, false, now)
    assertNotNull(scheduled)
    val triggerMs = scheduled!!
    val cal = Calendar.getInstance().apply { timeInMillis = triggerMs }
    assertEquals(9, cal.get(Calendar.HOUR_OF_DAY))
    assertEquals(0, cal.get(Calendar.MINUTE))
    assertTrue(triggerMs > now && triggerMs < futureExpiry)

    val nearExpiry = now + dayMs * 10
    val prompt = DocumentExpiryReminderCalculator.computeTriggerAtMillis(nearExpiry, true, false, now)
    assertEquals(now + DocumentExpiryReminderCalculator.PROMPT_DELAY_MILLIS, prompt)
  }

  @Test
  fun `notifyOneMonthBefore roundtrips in encrypted repository and backup v4`() = runTest {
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
        id = "doc-notify-true",
        name = "Passaporto",
        type = DocumentType.PASSPORT,
        expiryDateMillis = futureExpiry,
        notifyOneMonthBefore = true,
      )
    )
    docRepo.saveDocument(
      VaultDocument(
        id = "doc-notify-false",
        name = "Codice Fiscale",
        type = DocumentType.TAX_CODE,
        notifyOneMonthBefore = false,
      )
    )

    val savedDocs = docRepo.documents.first().associateBy { it.id }
    assertTrue(savedDocs.getValue("doc-notify-true").notifyOneMonthBefore)
    assertFalse(savedDocs.getValue("doc-notify-false").notifyOneMonthBefore)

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
    val restoredById = decrypted.documentEntries.associateBy { it.document.id }
    assertTrue(restoredById.getValue("doc-notify-true").document.notifyOneMonthBefore)
    assertFalse(restoredById.getValue("doc-notify-false").document.notifyOneMonthBefore)
  }
}
