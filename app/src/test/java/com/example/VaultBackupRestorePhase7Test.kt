package com.example

import android.net.Uri
import com.example.data.InMemoryVaultMetaStore
import com.example.data.RoomCredentialRepository
import com.example.data.icons.IconStorageManager
import com.example.data.local.CredentialDao
import com.example.data.local.CredentialEntity
import com.example.data.security.BackupCredentialRecord
import com.example.data.security.BackupDecryptResult
import com.example.data.security.BackupOperationResult
import com.example.data.security.BackupPayload
import com.example.data.security.CsvImportApplyResult
import com.example.data.security.EncryptedBackupEnvelope
import com.example.data.security.InMemoryAuthStorage
import com.example.data.security.PassthroughKeySealProvider
import com.example.data.security.RestoreMergeMode
import com.example.data.security.VaultAuthRepository
import com.example.data.security.VaultBackupManager
import com.example.data.security.VaultCryptoEngine
import com.example.data.security.VaultCryptoEngine.toHexString
import com.example.data.security.VaultCsvExportManager
import com.example.data.security.VaultCsvExporter
import com.example.data.security.VaultCsvImporter
import com.example.data.security.VaultSessionManager
import com.example.model.Credential
import com.example.model.CredentialCategory
import com.example.model.CredentialIconSource
import com.example.model.ServiceIconType
import com.example.ui.viewmodel.BackupDialogMode
import com.example.ui.viewmodel.BackupViewModel
import com.squareup.moshi.Moshi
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
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class VaultBackupRestorePhase7Test {
  private val testDispatcher = UnconfinedTestDispatcher()

  private class InMemoryDao(
    initial: List<CredentialEntity> = emptyList(),
  ) : CredentialDao {
    private val rows = MutableStateFlow(initial.associateBy { it.id })

    fun rawEntities(): List<CredentialEntity> = rows.value.values.toList()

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

  private class InMemoryIconStorage(private val dirPrefix: String) : IconStorageManager {
    val files = linkedMapOf<String, ByteArray>()

    override suspend fun saveFromUri(uri: Uri): String? = null

    override suspend fun saveFromInstalledApp(packageName: String): String? = null

    override suspend fun deleteIconFile(path: String) {
      files.remove(path)
    }

    override suspend fun readIconBytes(path: String): ByteArray? = files[path]?.copyOf()

    override suspend fun savePngBytes(bytes: ByteArray): String? {
      if (bytes.isEmpty()) return null
      val path = "$dirPrefix/icon_${UUID.randomUUID()}.png"
      files[path] = bytes.copyOf()
      return path
    }
  }

  private data class TestVaultEnv(
    val dao: InMemoryDao,
    val metaStore: InMemoryVaultMetaStore,
    val icons: InMemoryIconStorage,
    val authRepo: VaultAuthRepository,
    val sessionManager: VaultSessionManager,
    val repository: RoomCredentialRepository,
    val backupManager: VaultBackupManager,
    val csvManager: VaultCsvExportManager,
  )

  private fun createIsolatedEnv(prefix: String): TestVaultEnv {
    val dao = InMemoryDao()
    val metaStore = InMemoryVaultMetaStore().apply { setDemoSeeded(true) }
    val icons = InMemoryIconStorage(prefix)
    val authRepo =
      VaultAuthRepository(
        storage = InMemoryAuthStorage(),
        keySealProvider = PassthroughKeySealProvider(),
        pbkdf2Iterations = 1_000,
        cryptoDispatcher = testDispatcher,
      )
    val sessionManager = VaultSessionManager(authRepo)
    val repository =
      RoomCredentialRepository(
        dao = dao,
        sessionManager = sessionManager,
        metaStore = metaStore,
        iconStorageManager = icons,
        cryptoDispatcher = testDispatcher,
      )
    val backupManager =
      VaultBackupManager(
        context = null,
        credentialRepository = repository,
        metaStore = metaStore,
        iconStorageManager = icons,
        pbkdf2Iterations = 1_000,
        ioDispatcher = testDispatcher,
        cryptoDispatcher = testDispatcher,
      )
    val csvManager =
      VaultCsvExportManager(
        context = null,
        credentialRepository = repository,
        sessionManager = sessionManager,
        ioDispatcher = testDispatcher,
      )
    return TestVaultEnv(
      dao = dao,
      metaStore = metaStore,
      icons = icons,
      authRepo = authRepo,
      sessionManager = sessionManager,
      repository = repository,
      backupManager = backupManager,
      csvManager = csvManager,
    )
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
  fun `vault backup v2 restores credentials categories notes and custom icons on completely different DB after reinstall`() =
    runTest(testDispatcher) {
      // --- Dispositivo / DB #1 ---
      val env1 = createIsolatedEnv("/device1/files")
      val key1 = env1.authRepo.setupInitialAuth("1234".toCharArray())
      env1.sessionManager.unlockWithKey(key1)

      val galleryPng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3, 4)
      val appPng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 9, 8, 7, 6, 5)
      val galleryPath = env1.icons.savePngBytes(galleryPng)!!
      val appPath = env1.icons.savePngBytes(appPng)!!

      val cred1 =
        Credential(
          id = "c1",
          serviceName = "Banca Intesa",
          username = "codice.881",
          email = "mario@banca.it",
          password = "Banca!Secret#2026",
          website = "https://intesasanpaolo.com",
          notes = "PIN dispositivo: 4490\nFiliale Milano",
          category = CredentialCategory.FINANCE,
          iconType = ServiceIconType.BANK,
          iconSource = CredentialIconSource.GALLERY_IMAGE,
          customIconPath = galleryPath,
          iconLabel = "Galleria",
          isFavorite = true,
          updatedLabel = "10 dic 2026",
        )
      val cred2 =
        Credential(
          id = "c2",
          serviceName = "GitHub Enterprise",
          username = "mrossi-dev",
          password = "Gh!Token#9911",
          notes = "Chiave SSH ufficio",
          category = CredentialCategory.WORK,
          iconType = ServiceIconType.CODE,
          iconSource = CredentialIconSource.INSTALLED_APP,
          customIconPath = appPath,
          iconLabel = "GitHub Mobile",
        )
      val cred3 =
        Credential(
          id = "c3",
          serviceName = "Amazon IT",
          username = "mario@shop.it",
          password = "Amz!Pass44",
          category = CredentialCategory.SHOPPING,
          iconType = ServiceIconType.SHOP,
          iconSource = CredentialIconSource.BUILTIN,
        )
      env1.repository.replaceAllCredentials(listOf(cred1, cred2, cred3))

      val backupBytes =
        env1.backupManager.createEncryptedBackupBytes(
          credentials = env1.repository.getAllCredentialsSnapshot(),
          passphrase = "PasswordBackupRobusta!2026".toCharArray(),
        )

      val rawEnvelope = backupBytes.toString(Charsets.UTF_8)
      assertTrue(rawEnvelope.contains(VaultBackupManager.BACKUP_FORMAT_V2))
      assertFalse(rawEnvelope.contains("Banca!Secret#2026"))
      assertFalse(rawEnvelope.contains("PIN dispositivo"))

      // --- Simulazione reinstallazione completa su DB #2 e Keystore #2 totalmente differenti ---
      val env2 = createIsolatedEnv("/reinstalled_device2/files")
      val key2 = env2.authRepo.setupInitialAuth("9999".toCharArray())
      assertFalse(key1.contentEquals(key2)) // Keystore/master key completamente indipendenti
      env2.sessionManager.unlockWithKey(key2)
      assertEquals(0, env2.dao.count())
      assertEquals(0, env2.icons.files.size)

      val decrypted =
        env2.backupManager.decryptBackupBytes(
          bytes = backupBytes,
          passphrase = "PasswordBackupRobusta!2026".toCharArray(),
        )
      assertTrue(decrypted is BackupDecryptResult.Success)
      val success = decrypted as BackupDecryptResult.Success
      assertEquals("CASSA FORTE", success.appName)
      assertEquals(2, success.customIconsCount)
      assertTrue(success.integrityVerified)
      assertEquals(listOf("Acquisti", "Finanza", "Lavoro"), success.categoriesSummary)

      // Preview must be purely non-destructive: zero files or DB writes yet
      val preview = env2.backupManager.buildPreviewReport(success)
      assertEquals(3, preview.items.size)
      assertEquals(0, preview.duplicateCount)
      assertEquals(3, preview.newCount)
      assertEquals(0, env2.dao.count())
      assertEquals(0, env2.icons.files.size)

      // Confirm restore into DB #2
      val applyRes = env2.backupManager.applyBackupRestore(preview.entries, RestoreMergeMode.REPLACE_ALL)
      assertEquals(BackupOperationResult.Success(3), applyRes)

      val restoredList = env2.repository.credentials.first()
      assertEquals(listOf("Amazon IT", "Banca Intesa", "GitHub Enterprise"), restoredList.map { it.serviceName })

      val restoredBank = restoredList.first { it.id == "c1" }
      assertEquals("Banca!Secret#2026", restoredBank.password)
      assertEquals("PIN dispositivo: 4490\nFiliale Milano", restoredBank.notes)
      assertEquals(CredentialCategory.FINANCE, restoredBank.category)
      assertEquals(CredentialIconSource.GALLERY_IMAGE, restoredBank.iconSource)
      assertNotEquals(galleryPath, restoredBank.customIconPath)
      assertTrue(restoredBank.customIconPath.startsWith("/reinstalled_device2/files"))
      assertArrayEquals(galleryPng, env2.icons.files[restoredBank.customIconPath])

      val restoredGithub = restoredList.first { it.id == "c2" }
      assertEquals(CredentialIconSource.INSTALLED_APP, restoredGithub.iconSource)
      assertArrayEquals(appPng, env2.icons.files[restoredGithub.customIconPath])

      // Verify DB #2 rows are encrypted under Master Key #2 (still locked/ciphertext at rest)
      assertTrue(env2.dao.rawEntities().all { it.isEncrypted && it.encryptedPayload.isNotBlank() })
    }

  @Test
  fun `failed or tampered restore preserves existing vault data and icons without loss`() =
    runTest(testDispatcher) {
      val env1 = createIsolatedEnv("/db1")
      val k1 = env1.authRepo.setupInitialAuth("1111".toCharArray())
      env1.sessionManager.unlockWithKey(k1)
      env1.repository.saveCredential(
        Credential(id = "src-1", serviceName = "PayPal", username = "u1", password = "P1")
      )
      val validBytes =
        env1.backupManager.createEncryptedBackupBytes(
          credentials = env1.repository.getAllCredentialsSnapshot(),
          passphrase = "SecretPassphrase123!".toCharArray(),
        )

      // DB #2 already has existing user data + custom icon
      val env2 = createIsolatedEnv("/db2")
      val k2 = env2.authRepo.setupInitialAuth("2222".toCharArray())
      env2.sessionManager.unlockWithKey(k2)
      val existingIconBytes = byteArrayOf(10, 20, 30, 40)
      val existingIconPath = env2.icons.savePngBytes(existingIconBytes)!!
      env2.repository.saveCredential(
        Credential(
          id = "keep-1",
          serviceName = "CredenzialeLocale",
          username = "utente.locale",
          password = "PasswordLocaleSicura",
          iconSource = CredentialIconSource.GALLERY_IMAGE,
          customIconPath = existingIconPath,
        )
      )

      // 1) Wrong password -> zero data loss
      assertEquals(
        BackupDecryptResult.WrongPasswordOrCorrupted,
        env2.backupManager.decryptBackupBytes(validBytes, "WrongPassword!99".toCharArray()),
      )

      // 2) Corrupt format -> zero data loss
      assertEquals(
        BackupDecryptResult.InvalidFormat,
        env2.backupManager.decryptBackupBytes("not a vault".toByteArray(), "SecretPassphrase123!".toCharArray()),
      )

      // 3) Tampered ciphertext -> zero data loss
      val moshi = Moshi.Builder().build()
      val envAdapter = moshi.adapter(EncryptedBackupEnvelope::class.java)
      val parsedEnv = envAdapter.fromJson(validBytes.toString(Charsets.UTF_8))!!
      val tamperedCipher =
        (if (parsedEnv.ciphertextHex[0] == '0') '1' else '0') + parsedEnv.ciphertextHex.substring(1)
      val tamperedBytes =
        envAdapter.toJson(parsedEnv.copy(ciphertextHex = tamperedCipher)).toByteArray(Charsets.UTF_8)
      assertEquals(
        BackupDecryptResult.WrongPasswordOrCorrupted,
        env2.backupManager.decryptBackupBytes(tamperedBytes, "SecretPassphrase123!".toCharArray()),
      )

      // 4) Corrupted internal SHA-256 checksum inside valid GCM envelope -> IntegrityCheckFailed
      val payloadAdapter = moshi.adapter(BackupPayload::class.java)
      val salt = VaultCryptoEngine.generateSalt()
      val pw = "IntegrityTest!2026".toCharArray()
      val k = VaultCryptoEngine.deriveKeyFromSecret(pw, salt, 1_000)
      val fakePayload =
        payloadAdapter.toJson(
          BackupPayload(
            version = 2,
            appName = "CASSA FORTE",
            backupId = "bad-id",
            exportedAtMillis = 123456L,
            credentialsCount = 1,
            payloadSha256Hex = "00".repeat(32),
            credentials =
              listOf(
                BackupCredentialRecord(
                  id = "x",
                  serviceName = "Fake",
                  username = "u",
                  password = "p",
                )
              ),
          )
        )
      val enc = VaultCryptoEngine.encryptUtf8(fakePayload, k, "${VaultBackupManager.BACKUP_FORMAT_V2}|${VaultBackupManager.KDF_PBKDF2_SHA256}|1000")
      val integrityBrokenBytes =
        envAdapter.toJson(
          EncryptedBackupEnvelope(
            format = VaultBackupManager.BACKUP_FORMAT_V2,
            kdf = VaultBackupManager.KDF_PBKDF2_SHA256,
            iterations = 1_000,
            saltHex = salt.toHexString(),
            ivHex = enc.ivHex,
            ciphertextHex = enc.ciphertextHex,
          )
        ).toByteArray(Charsets.UTF_8)
      assertEquals(
        BackupDecryptResult.IntegrityCheckFailed,
        env2.backupManager.decryptBackupBytes(integrityBrokenBytes, pw),
      )

      // Existing DB #2 credentials and custom icon remain 100% untouched
      val remaining = env2.repository.getAllCredentialsSnapshot()
      assertEquals(1, remaining.size)
      assertEquals("PasswordLocaleSicura", remaining.first().password)
      assertArrayEquals(existingIconBytes, env2.icons.files[existingIconPath])
      assertEquals(1, env2.icons.files.size)
    }

  @Test
  fun `restore detects duplicates and applies add-skip, add-overwrite, and replace modes accurately`() =
    runTest(testDispatcher) {
      val env = createIsolatedEnv("/merge")
      val key = env.authRepo.setupInitialAuth("1234".toCharArray())
      env.sessionManager.unlockWithKey(key)

      // Pre-existing DB
      env.repository.replaceAllCredentials(
        listOf(
          Credential(
            id = "local-unicredit",
            serviceName = "Unicredit",
            username = "mario.bank",
            password = "OldPassword!",
            notes = "Vecchia nota",
            category = CredentialCategory.FINANCE,
          ),
          Credential(
            id = "local-spotify",
            serviceName = "Spotify",
            username = "mario.music",
            password = "SpotifyPass",
            category = CredentialCategory.SOCIAL,
          ),
        )
      )

      // Incoming backup has 1 duplicate by (serviceName + username) with different ID, plus 1 new item
      val srcEnv = createIsolatedEnv("/src")
      val sk = srcEnv.authRepo.setupInitialAuth("4321".toCharArray())
      srcEnv.sessionManager.unlockWithKey(sk)
      val backupBytes =
        srcEnv.backupManager.createEncryptedBackupBytes(
          credentials =
            listOf(
              Credential(
                id = "remote-unicredit",
                serviceName = "  unicredit ",
                username = "MARIO.BANK",
                password = "NewPassword#2026",
                notes = "Nota aggiornata",
                category = CredentialCategory.FINANCE,
              ),
              Credential(
                id = "remote-gitlab",
                serviceName = "GitLab",
                username = "mario-gl",
                password = "GlPass#99",
                category = CredentialCategory.WORK,
              ),
            ),
          passphrase = "MergePassword!2026".toCharArray(),
        )

      val decrypted =
        env.backupManager.decryptBackupBytes(backupBytes, "MergePassword!2026".toCharArray())
          as BackupDecryptResult.Success

      val report = env.backupManager.buildPreviewReport(decrypted)
      assertEquals(1, report.duplicateCount)
      assertEquals(1, report.newCount)
      assertTrue(report.items.first { it.credential.id == "remote-unicredit" }.isDuplicate)
      assertFalse(report.items.first { it.credential.id == "remote-gitlab" }.isDuplicate)

      // Mode 1: ADD_SKIP_DUPLICATES
      env.backupManager.applyBackupRestore(report.entries, RestoreMergeMode.ADD_SKIP_DUPLICATES)
      var snapshot = env.repository.getAllCredentialsSnapshot()
      assertEquals(3, snapshot.size)
      assertEquals("OldPassword!", snapshot.first { it.serviceName == "Unicredit" }.password)
      assertNotNull(snapshot.firstOrNull { it.serviceName == "GitLab" })

      // Mode 2: ADD_OVERWRITE_DUPLICATES (updates Unicredit in place keeping local ID, keeps Spotify)
      env.backupManager.applyBackupRestore(report.entries, RestoreMergeMode.ADD_OVERWRITE_DUPLICATES)
      snapshot = env.repository.getAllCredentialsSnapshot()
      assertEquals(3, snapshot.size)
      val updatedBank = snapshot.first { it.id == "local-unicredit" }
      assertEquals("NewPassword#2026", updatedBank.password)
      assertEquals("Nota aggiornata", updatedBank.notes)
      assertNotNull(snapshot.firstOrNull { it.id == "local-spotify" })

      // Mode 3: REPLACE_ALL (drops local-spotify, leaves only the 2 backup items)
      env.backupManager.applyBackupRestore(report.entries, RestoreMergeMode.REPLACE_ALL)
      snapshot = env.repository.getAllCredentialsSnapshot()
      assertEquals(2, snapshot.size)
      assertNull(snapshot.firstOrNull { it.serviceName == "Spotify" })
    }

  @Test
  fun `CSV importer parses UTF-8 BOM quotes newlines semicolons, detects duplicates, and enforces insecure-format gate`() =
    runTest(testDispatcher) {
      val env = createIsolatedEnv("/csv")
      val key = env.authRepo.setupInitialAuth("1234".toCharArray())
      env.sessionManager.unlockWithKey(key)

      // Existing record to verify duplicate check + zero loss on blocked attempts
      env.repository.saveCredential(
        Credential(
          id = "existing-netflix",
          serviceName = "Netflix",
          username = "luca@mail.it",
          password = "ExistingNetflixPassword",
          category = CredentialCategory.SOCIAL,
        )
      )

      // Roundtrip RFC 4180 export CSV with BOM + tricky characters + 1 malformed row
      val trickyCsv =
        "\uFEFF" +
          VaultCsvExporter.encodeCsv(
            listOf(
              Credential(
                id = "csv-1",
                serviceName = "Netflix",
                username = "luca@mail.it",
                email = "luca@mail.it",
                password = "New, \"Quoted\"\nPass!",
                website = "https://netflix.com",
                category = CredentialCategory.SOCIAL,
                notes = "Piano 4K, famiglia \"Rossi\"",
              ),
              Credential(
                id = "csv-2",
                serviceName = "Dropbox",
                username = "luca-dbx",
                password = "Dbx#2026",
                category = CredentialCategory.WORK,
              ),
            )
          ) +
          "IncompleteRowWithoutPassword,userOnly,,\r\n"

      val parsed = VaultCsvImporter.parseCsvBytes(trickyCsv.toByteArray(Charsets.UTF_8))
      assertEquals(2, parsed.credentials.size)
      assertEquals(1, parsed.skippedMalformedRows)
      assertEquals("New, \"Quoted\"\nPass!", parsed.credentials[0].password)
      assertEquals("Piano 4K, famiglia \"Rossi\"", parsed.credentials[0].notes)
      assertEquals(CredentialCategory.WORK, parsed.credentials[1].category)

      // Semicolon-separated external CSV also works cleanly
      val semicolonCsv =
        "Servizio;Utente;Password;Categoria\r\nPosteID;mario.poste;Poste!99;Finanza\r\n"
      val parsedSemi = VaultCsvImporter.parseCsvBytes(semicolonCsv.toByteArray(Charsets.UTF_8))
      assertEquals(1, parsedSemi.credentials.size)
      assertEquals("PosteID", parsedSemi.credentials.first().serviceName)
      assertEquals(CredentialCategory.FINANCE, parsedSemi.credentials.first().category)

      val preview = env.csvManager.buildCsvImportPreview(parsed)
      assertEquals(1, preview.duplicateCount)
      assertEquals(1, preview.newCount)
      assertEquals(1, preview.skippedMalformedRows)

      // Must require explicit insecure-format confirmation
      assertEquals(
        CsvImportApplyResult.ConfirmationRequired,
        env.csvManager.applyCsvImport(
          items = parsed.credentials,
          mergeMode = RestoreMergeMode.ADD_OVERWRITE_DUPLICATES,
          userConfirmedInsecureFormat = false,
        ),
      )

      // Must reject if locked
      env.sessionManager.lock()
      assertEquals(
        CsvImportApplyResult.VaultLocked,
        env.csvManager.applyCsvImport(
          items = parsed.credentials,
          mergeMode = RestoreMergeMode.ADD_OVERWRITE_DUPLICATES,
          userConfirmedInsecureFormat = true,
        ),
      )

      // Unlock & confirm -> merges & encrypts into Room DB
      env.sessionManager.unlockWithKey(key)
      val applyRes =
        env.csvManager.applyCsvImport(
          items = parsed.credentials,
          mergeMode = RestoreMergeMode.ADD_OVERWRITE_DUPLICATES,
          userConfirmedInsecureFormat = true,
        )
      assertEquals(CsvImportApplyResult.Success(2), applyRes)

      val finalSnapshot = env.repository.getAllCredentialsSnapshot()
      assertEquals(2, finalSnapshot.size)
      assertEquals("New, \"Quoted\"\nPass!", finalSnapshot.first { it.serviceName == "Netflix" }.password)
      assertTrue(env.dao.rawEntities().all { it.isEncrypted })
    }

  @Test
  fun `BackupViewModel manages restore preview, merge mode choice, and CSV import confirmation flow`() =
    runTest(testDispatcher) {
      val env = createIsolatedEnv("/vm")
      val key = env.authRepo.setupInitialAuth("1234".toCharArray())
      env.sessionManager.unlockWithKey(key)
      env.repository.saveCredential(
        Credential(
          id = "vm-1",
          serviceName = "Fineco",
          username = "mario.f",
          password = "OldFinecoPassword",
          category = CredentialCategory.FINANCE,
        )
      )

      val vm =
        BackupViewModel(
          repository = env.repository,
          backupManager = env.backupManager,
          csvExportManager = env.csvManager,
        )

      val backupBytes =
        env.backupManager.createEncryptedBackupBytes(
          credentials =
            listOf(
              Credential(
                id = "ext-1",
                serviceName = "Fineco",
                username = "mario.f",
                password = "UpdatedFinecoPassword",
                category = CredentialCategory.FINANCE,
              ),
              Credential(
                id = "ext-2",
                serviceName = "Slack",
                username = "mario.slack",
                password = "SlackPassword!1",
                category = CredentialCategory.WORK,
              ),
            ),
          passphrase = "VmBackupPassword!9".toCharArray(),
        )
      val decrypted =
        env.backupManager.decryptBackupBytes(backupBytes, "VmBackupPassword!9".toCharArray())
          as BackupDecryptResult.Success

      vm.showRestorePreviewFromDecrypted(decrypted)
      val stateAfterPreview = vm.uiState.first { it.dialogMode == BackupDialogMode.RESTORE_PREVIEW }
      assertNotNull(stateAfterPreview.restorePreview)
      assertEquals(1, stateAfterPreview.restorePreview?.duplicateCount)
      assertEquals(1, stateAfterPreview.restorePreview?.newCount)
      assertEquals(RestoreMergeMode.ADD_SKIP_DUPLICATES, stateAfterPreview.restorePreview?.mergeMode)

      vm.onRestoreMergeModeSelected(RestoreMergeMode.ADD_OVERWRITE_DUPLICATES)
      vm.confirmRestoreFromPreview()

      val afterRestore = vm.uiState.first { it.dialogMode == BackupDialogMode.NONE }
      assertEquals(2, afterRestore.savedCredentialsCount)
      assertEquals(
        "UpdatedFinecoPassword",
        env.repository.getAllCredentialsSnapshot().first { it.serviceName == "Fineco" }.password,
      )

      // CSV Import ViewModel gate check
      val csvParse =
        VaultCsvImporter.parseCsvBytes(
          "Nome applicazione,Username,Password\nProton,m.proton,ProtonPass!22".toByteArray(Charsets.UTF_8)
        )
      val csvReport = env.csvManager.buildCsvImportPreview(csvParse)
      vm.showCsvImportPreview(csvReport)

      // Confirm without checkbox must set error and keep modal open
      vm.confirmCsvImport()
      val errorModalState = vm.uiState.first { it.csvImportModal?.errorRes != null }
      assertNotNull(errorModalState.csvImportModal?.errorRes)

      // Check confirmation box & import
      vm.onCsvImportConfirmChecked(true)
      vm.confirmCsvImport()

      val afterCsv = vm.uiState.first { it.csvImportModal == null }
      assertEquals(3, afterCsv.savedCredentialsCount)
    }
}
