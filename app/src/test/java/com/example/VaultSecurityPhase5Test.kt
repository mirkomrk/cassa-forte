package com.example

import com.example.data.InMemoryAppPreferencesRepository
import com.example.data.InMemoryVaultMetaStore
import com.example.data.RoomCredentialRepository
import com.example.data.local.CredentialDao
import com.example.data.local.CredentialEntity
import com.example.data.security.AuthUnlockResult
import com.example.data.security.BackupDecryptResult
import com.example.data.security.InMemoryAuthStorage
import com.example.data.security.PassthroughKeySealProvider
import com.example.data.security.VaultAuthRepository
import com.example.data.security.VaultBackupManager
import com.example.data.security.VaultCryptoEngine
import com.example.data.security.VaultGateState
import com.example.data.security.VaultSessionManager
import com.example.model.Credential
import com.example.model.CredentialCategory
import com.example.model.ServiceIconType
import com.example.ui.viewmodel.SecurityAction
import com.example.ui.viewmodel.SecurityModalStage
import com.example.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VaultSecurityPhase5Test {
  private val testDispatcher = UnconfinedTestDispatcher()

  private class InMemoryCredentialDao(
    initialRows: List<CredentialEntity> = emptyList(),
  ) : CredentialDao {
    private val rows = MutableStateFlow(initialRows.associateBy { it.id })

    fun snapshotRaw(): List<CredentialEntity> = rows.value.values.toList()

    override fun observeAllRaw(): Flow<List<CredentialEntity>> =
      rows.map { it.values.toList() }

    override suspend fun getAllRaw(): List<CredentialEntity> =
      rows.value.values.toList()

    override fun observeByIdRaw(id: String): Flow<CredentialEntity?> =
      rows.map { it[id] }

    override suspend fun getByIdRaw(id: String): CredentialEntity? =
      rows.value[id]

    override suspend fun count(): Int = rows.value.size

    override suspend fun upsert(entity: CredentialEntity) {
      rows.update { current -> current + (entity.id to entity) }
    }

    override suspend fun upsertAll(entities: List<CredentialEntity>) {
      rows.update { current ->
        val next = current.toMutableMap()
        entities.forEach { next[it.id] = it }
        next
      }
    }

    override suspend fun deleteById(id: String) {
      rows.update { current -> current - id }
    }

    override suspend fun deleteAll() {
      rows.value = emptyMap()
    }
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
  fun `AES-256-GCM payload encryption uses unique IVs enforces AAD binding and rejects tampering`() {
    val key = VaultCryptoEngine.generateMasterKey()
    val plaintext = "SegretoUltraRiservato!42"

    val blob1 = VaultCryptoEngine.encryptUtf8(plaintext, key, aad = "cred-1")
    val blob2 = VaultCryptoEngine.encryptUtf8(plaintext, key, aad = "cred-1")

    assertNotEquals(blob1.ivHex, blob2.ivHex)
    assertNotEquals(blob1.ciphertextHex, blob2.ciphertextHex)
    assertEquals(plaintext, VaultCryptoEngine.decryptUtf8(blob1, key, aad = "cred-1"))

    // Wrong AAD (e.g. swapped row ID) must fail GCM authentication
    assertNull(VaultCryptoEngine.decryptUtf8(blob1, key, aad = "cred-2"))

    // Tampered ciphertext byte must fail GCM authentication
    val flippedHex =
      buildString(blob1.ciphertextHex.length) {
        append(if (blob1.ciphertextHex[0] == '0') '1' else '0')
        append(blob1.ciphertextHex.substring(1))
      }
    assertNull(
      VaultCryptoEngine.decryptUtf8(blob1.copy(ciphertextHex = flippedHex), key, aad = "cred-1")
    )
  }

  @Test
  fun `RoomCredentialRepository encrypts credentials at rest emits empty when locked and scrubs legacy plaintext on unlock`() =
    runTest(testDispatcher) {
      val legacyEntity =
        CredentialEntity(
          id = "legacy-1",
          encryptedPayload = "",
          payloadIv = "",
          isEncrypted = false,
          serviceName = "VecchioServizio",
          username = "mario.rossi",
          email = "mario@esempio.it",
          password = "PlaintextLegacyPassword99!",
          website = "https://esempio.it",
          notes = "Nota sensibile",
          category = CredentialCategory.FINANCE.name,
          iconType = ServiceIconType.BANK.name,
        )
      val dao = InMemoryCredentialDao(listOf(legacyEntity))
      val authRepo =
        VaultAuthRepository(
          storage = InMemoryAuthStorage(),
          keySealProvider = PassthroughKeySealProvider(),
          pbkdf2Iterations = 1_000,
          cryptoDispatcher = testDispatcher,
        )
      val masterKey = authRepo.setupInitialAuth("4829".toCharArray())
      val sessionManager = VaultSessionManager(authRepo)

      val repository =
        RoomCredentialRepository(
          dao = dao,
          sessionManager = sessionManager,
          metaStore = InMemoryVaultMetaStore(),
          cryptoDispatcher = testDispatcher,
        )

      // While LOCKED, repository emits empty list even though DAO contains data
      assertEquals(VaultGateState.LOCKED, sessionManager.gateState.value)
      assertTrue(repository.credentials.first().isEmpty())

      // Unlock vault -> triggers decrypt & migration of legacy row + encrypted persistence of new items
      sessionManager.unlockWithKey(masterKey)
      val decryptedAfterUnlock = repository.credentials.first()
      assertEquals(1, decryptedAfterUnlock.size)
      assertEquals("VecchioServizio", decryptedAfterUnlock.first().serviceName)
      assertEquals("PlaintextLegacyPassword99!", decryptedAfterUnlock.first().password)

      // Save an additional sensitive credential
      repository.saveCredential(
        Credential(
          id = "cred-new-1",
          serviceName = "Fineco",
          username = "utente.fineco",
          email = "utente@fineco.it",
          password = "SuperSecretFinecoPassword!88",
          notes = "Codice dispositivo",
          category = CredentialCategory.FINANCE,
        )
      )

      // Inspect raw SQLite rows in DAO: NO plaintext sensitive strings may remain
      val rawRows = dao.snapshotRaw()
      assertEquals(2, rawRows.size)
      rawRows.forEach { row ->
        assertTrue(row.isEncrypted)
        assertTrue(row.encryptedPayload.isNotBlank())
        assertTrue(row.payloadIv.isNotBlank())
        assertEquals("", row.serviceName)
        assertEquals("", row.username)
        assertEquals("", row.email)
        assertEquals("", row.password)
        assertEquals("", row.website)
        assertEquals("", row.notes)
        assertFalse(row.encryptedPayload.contains("PlaintextLegacyPassword99!"))
        assertFalse(row.encryptedPayload.contains("SuperSecretFinecoPassword!88"))
      }

      // Lock again -> credentials stream returns empty and session key is wiped
      sessionManager.lock()
      assertTrue(repository.credentials.first().isEmpty())
      assertNull(sessionManager.getMasterKeyCopy())
    }

  @Test
  fun `PIN KDF enforces 210000 default iterations with unique random salts and detects keystore seal loss`() =
    runTest(testDispatcher) {
      assertEquals(210_000, VaultCryptoEngine.DEFAULT_PBKDF2_ITERATIONS)

      val s1 = VaultCryptoEngine.generateSalt()
      val s2 = VaultCryptoEngine.generateSalt()
      assertFalse(s1.contentEquals(s2))
      val k1 = VaultCryptoEngine.deriveKeyFromSecret("2468".toCharArray(), s1, iterations = 2_000)
      val k2 = VaultCryptoEngine.deriveKeyFromSecret("2468".toCharArray(), s2, iterations = 2_000)
      assertFalse(k1.contentEquals(k2))

      // Verify Keystore Seal loss detection
      val storage = InMemoryAuthStorage()
      val sealProvider = PassthroughKeySealProvider()
      val authRepo =
        VaultAuthRepository(
          storage = storage,
          keySealProvider = sealProvider,
          pbkdf2Iterations = 1_000,
          cryptoDispatcher = testDispatcher,
        )
      authRepo.setupInitialAuth("1357".toCharArray())
      assertTrue(authRepo.checkKeystoreIntegrity())
      assertFalse(authRepo.isKeystoreSealBroken.value)

      // Simulate AndroidKeyStore key loss (e.g. hardware keystore wipe)
      sealProvider.simulateKeyLoss()
      assertFalse(authRepo.checkKeystoreIntegrity())
      assertTrue(authRepo.isKeystoreSealBroken.value)
      val unlockAttempt = authRepo.verifyPinAndUnwrap("1357".toCharArray())
      assertTrue(unlockAttempt is AuthUnlockResult.KeystoreLost)
    }

  @Test
  fun `recovery code survives keystore seal loss restores exact MasterKey and preserves encrypted Room credentials`() =
    runTest(testDispatcher) {
      val storage = InMemoryAuthStorage()
      val sealProvider = PassthroughKeySealProvider()
      val dao = InMemoryCredentialDao()
      val metaStore = InMemoryVaultMetaStore()
      val authRepo =
        VaultAuthRepository(
          storage = storage,
          keySealProvider = sealProvider,
          pbkdf2Iterations = 1_000,
          cryptoDispatcher = testDispatcher,
        )
      val sessionManager = VaultSessionManager(authRepo)
      val repository =
        RoomCredentialRepository(
          dao = dao,
          sessionManager = sessionManager,
          metaStore = metaStore,
          cryptoDispatcher = testDispatcher,
        )

      val originalKey = authRepo.setupInitialAuth("1234".toCharArray())
      val originalKeySnapshot = originalKey.copyOf()
      val recoveryCode = authRepo.generateAndSaveRecoveryCode(originalKey)
      assertTrue(authRepo.hasRecoveryCode.value)

      sessionManager.unlockWithKey(originalKey)
      repository.replaceAllCredentials(
        listOf(
          Credential(
            id = "rec-cred-1",
            serviceName = "SPID Poste",
            username = "luca.spid",
            password = "SpidPass#2026!",
            category = CredentialCategory.PERSONAL,
          )
        )
      )

      // Lock and wipe device Keystore seal key
      sessionManager.lock()
      sealProvider.simulateKeyLoss()
      assertTrue(authRepo.verifyPinAndUnwrap("1234".toCharArray()) is AuthUnlockResult.KeystoreLost)

      // Recover with offline recovery code (lowercase without dashes to test normalization) and set new PIN
      val rawInput = recoveryCode.replace("-", "").lowercase()
      val recoveryResult = authRepo.recoverWithRecoveryCode(rawInput, "8520".toCharArray())
      assertTrue(recoveryResult is AuthUnlockResult.Success)
      val recoveredKey = (recoveryResult as AuthUnlockResult.Success).masterKey
      assertArrayEquals(originalKeySnapshot, recoveredKey)

      sessionManager.unlockWithKey(recoveredKey)
      val restoredCreds = repository.credentials.first()
      assertEquals(1, restoredCreds.size)
      assertEquals("SpidPass#2026!", restoredCreds.first().password)

      // New PIN unlocks cleanly and Keystore seal is re-established
      assertFalse(authRepo.isKeystoreSealBroken.value)
      val newPinResult = authRepo.verifyPinAndUnwrap("8520".toCharArray())
      assertTrue(newPinResult is AuthUnlockResult.Success)
      assertArrayEquals(originalKeySnapshot, (newPinResult as AuthUnlockResult.Success).masterKey)
    }

  @Test
  fun `VaultBackupManager exports AES-256-GCM archive rejects wrong password and restores after vault reset`() =
    runTest(testDispatcher) {
      val storage = InMemoryAuthStorage()
      val sealProvider = PassthroughKeySealProvider()
      val dao = InMemoryCredentialDao()
      val metaStore = InMemoryVaultMetaStore()
      val authRepo =
        VaultAuthRepository(
          storage = storage,
          keySealProvider = sealProvider,
          pbkdf2Iterations = 1_000,
          cryptoDispatcher = testDispatcher,
        )
      val sessionManager = VaultSessionManager(authRepo)
      val repository =
        RoomCredentialRepository(
          dao = dao,
          sessionManager = sessionManager,
          metaStore = metaStore,
          cryptoDispatcher = testDispatcher,
        )
      val backupManager =
        VaultBackupManager(
          context = null,
          credentialRepository = repository,
          metaStore = metaStore,
          pbkdf2Iterations = 1_000,
          ioDispatcher = testDispatcher,
          cryptoDispatcher = testDispatcher,
        )

      val originalKey = authRepo.setupInitialAuth("1111".toCharArray())
      sessionManager.unlockWithKey(originalKey)
      val items =
        listOf(
          Credential(
            id = "bk-1",
            serviceName = "Unicredit",
            username = "99001122",
            email = "luca@bank.it",
            password = "UniCredit#Secret91",
            notes = "Token mobile",
            category = CredentialCategory.FINANCE,
            isFavorite = true,
          ),
          Credential(
            id = "bk-2",
            serviceName = "GitLab",
            username = "luca-gl",
            password = "Gl!7721pQxZ",
            category = CredentialCategory.WORK,
          ),
        )
      repository.replaceAllCredentials(items)

      val backupBytes =
        backupManager.createEncryptedBackupBytes(
          credentials = repository.getAllCredentialsSnapshot(),
          passphrase = "BackupPasswordSicura!2026".toCharArray(),
        )
      val envelopeString = backupBytes.toString(Charsets.UTF_8)
      assertTrue(envelopeString.contains(VaultBackupManager.BACKUP_FORMAT_V2))
      assertFalse(envelopeString.contains("UniCredit#Secret91"))
      assertFalse(envelopeString.contains("Unicredit"))

      // Wrong password must be rejected
      val wrongDecrypt =
        backupManager.decryptBackupBytes(backupBytes, "PasswordErrata123".toCharArray())
      assertEquals(BackupDecryptResult.WrongPasswordOrCorrupted, wrongDecrypt)

      // Simulate complete key loss + full vault reset
      repository.wipeAllData()
      authRepo.resetAllAuthAndKeys()
      sessionManager.lock()
      assertEquals(0, dao.count())

      // Decrypt backup & set new vault PIN
      val rightDecrypt =
        backupManager.decryptBackupBytes(backupBytes, "BackupPasswordSicura!2026".toCharArray())
      assertTrue(rightDecrypt is BackupDecryptResult.Success)
      val recoveredCreds = (rightDecrypt as BackupDecryptResult.Success).credentials
      assertEquals(2, recoveredCreds.size)

      val freshMasterKey = authRepo.setupInitialAuth("9876".toCharArray())
      sessionManager.unlockWithKey(freshMasterKey)
      repository.replaceAllCredentials(recoveredCreds)

      val loaded = repository.credentials.first()
      assertEquals(listOf("GitLab", "Unicredit"), loaded.map { it.serviceName })
      assertEquals("UniCredit#Secret91", loaded.first { it.id == "bk-1" }.password)
      assertTrue(loaded.first { it.id == "bk-1" }.isFavorite)
    }

  @Test
  fun `SettingsViewModel requires identity verification before generating recovery key`() =
    runTest(testDispatcher) {
      val repo =
        VaultAuthRepository(
          storage = InMemoryAuthStorage(),
          pbkdf2Iterations = 1_000,
          cryptoDispatcher = testDispatcher,
        )
      val session = VaultSessionManager(repo)
      val key = repo.setupInitialAuth("4321".toCharArray())
      session.unlockWithKey(key)

      val settingsVm =
        SettingsViewModel(
          preferencesRepository = InMemoryAppPreferencesRepository(),
          authRepository = repo,
          sessionManager = session,
        )
      val collectJob = launch { settingsVm.uiState.collect() }

      assertFalse(settingsVm.uiState.value.hasRecoveryCode)
      settingsVm.openSecurityAction(SecurityAction.GENERATE_RECOVERY_KEY)
      assertEquals(SecurityModalStage.VERIFY_IDENTITY, settingsVm.uiState.value.securityModal?.stage)

      "4321".forEach { settingsVm.onModalPinDigit(it) }
      settingsVm.onModalPinConfirm()

      val modalAfter = settingsVm.uiState.value.securityModal
      assertNotNull(modalAfter)
      assertEquals(SecurityModalStage.SHOW_RECOVERY_KEY, modalAfter?.stage)
      assertTrue(modalAfter?.generatedRecoveryCode.orEmpty().length >= 24)
      assertTrue(repo.hasRecoveryCode.value)

      settingsVm.dismissSecurityModal()
      assertNull(settingsVm.uiState.value.securityModal)
      collectJob.cancel()
    }

  @Test
  fun `shouldEnableFlagSecure enforces FLAG_SECURE on standard release and unlocks screenshots on debug or screenshot-test`() {
    assertTrue(shouldEnableFlagSecure(isDebugBuild = false, allowScreenshots = false))
    assertFalse(shouldEnableFlagSecure(isDebugBuild = true, allowScreenshots = false))
    assertFalse(shouldEnableFlagSecure(isDebugBuild = false, allowScreenshots = true))
    assertFalse(shouldEnableFlagSecure(isDebugBuild = true, allowScreenshots = true))
  }
}
