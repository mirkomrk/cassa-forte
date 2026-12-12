package com.example

import com.example.data.InMemoryCredentialRepository
import com.example.data.InMemoryVaultMetaStore
import com.example.data.security.CsvExportResult
import com.example.data.security.CsvPayloadResult
import com.example.data.security.InMemoryAuthStorage
import com.example.data.security.VaultAuthRepository
import com.example.data.security.VaultBackupManager
import com.example.data.security.VaultCsvExportManager
import com.example.data.security.VaultCsvExporter
import com.example.data.security.VaultSessionManager
import com.example.model.Credential
import com.example.model.CredentialCategory
import com.example.ui.viewmodel.BackupViewModel
import com.example.ui.viewmodel.CsvExportScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VaultCsvExportTest {
  private val testDispatcher = UnconfinedTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  /** RFC 4180 parser for round-trip verification of encoded CSV output. */
  private fun parseRfc4180Csv(input: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    var currentRow = mutableListOf<String>()
    val field = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < input.length) {
      val ch = input[i]
      if (inQuotes) {
        if (ch == '"') {
          if (i + 1 < input.length && input[i + 1] == '"') {
            field.append('"')
            i += 2
            continue
          } else {
            inQuotes = false
          }
        } else {
          field.append(ch)
        }
      } else {
        when (ch) {
          '"' -> inQuotes = true
          ',' -> {
            currentRow.add(field.toString())
            field.clear()
          }
          '\r' -> {
            if (i + 1 < input.length && input[i + 1] == '\n') {
              i++
            }
            currentRow.add(field.toString())
            field.clear()
            rows.add(currentRow)
            currentRow = mutableListOf()
          }
          '\n' -> {
            currentRow.add(field.toString())
            field.clear()
            rows.add(currentRow)
            currentRow = mutableListOf()
          }
          else -> field.append(ch)
        }
      }
      i++
    }
    if (field.isNotEmpty() || currentRow.isNotEmpty()) {
      currentRow.add(field.toString())
      rows.add(currentRow)
    }
    return rows
  }

  @Test
  fun `CSV encoder outputs exact columns escapes commas quotes newlines UTF-8 and preserves original values`() {
    val specialCredential =
      Credential(
        id = "sp-1",
        serviceName = "Banca \"Etica\", S.p.A.",
        username = "luca,moretti",
        email = "è.accentato@esempio.it",
        password = "=Pwd\"Speciale,€🔐\nLinea2",
        website = "https://esempio.it/login?a=1&b=2",
        notes = "Prima riga\nSeconda \"riga\", con virgole e パスワード",
        category = CredentialCategory.FINANCE,
      )

    val csv = VaultCsvExporter.encodeCsv(listOf(specialCredential))
    val utf8Bytes = csv.toByteArray(Charsets.UTF_8)
    val decoded = utf8Bytes.toString(Charsets.UTF_8)
    val parsedRows = parseRfc4180Csv(decoded)

    assertEquals(2, parsedRows.size)
    assertEquals(
      listOf("Nome applicazione", "Username", "Email", "Password", "URL", "Categoria", "Note"),
      parsedRows[0],
    )
    assertEquals(
      listOf(
        specialCredential.serviceName,
        specialCredential.username,
        specialCredential.email,
        specialCredential.password,
        specialCredential.website,
        "Finanza",
        specialCredential.notes,
      ),
      parsedRows[1],
    )
  }

  @Test
  fun `VaultCsvExportManager requires unlocked vault and explicit confirmation and preserves repository records`() =
    runTest(testDispatcher) {
      val authRepo =
        VaultAuthRepository(
          storage = InMemoryAuthStorage(),
          pbkdf2Iterations = 1_000,
          cryptoDispatcher = testDispatcher,
        )
      val masterKey = authRepo.setupInitialAuth("1234".toCharArray())
      val sessionManager = VaultSessionManager(authRepo)
      val c1 =
        Credential(
          id = "id-1",
          serviceName = "Alpha",
          username = "user1",
          password = "Pass1!\"comma,",
          category = CredentialCategory.WORK,
        )
      val c2 =
        Credential(
          id = "id-2",
          serviceName = "Beta",
          username = "user2",
          password = "Pass2#utf8€",
          category = CredentialCategory.PERSONAL,
        )
      val repository = InMemoryCredentialRepository(listOf(c1, c2))
      val originalSnapshot = repository.getAllCredentialsSnapshot()

      val manager =
        VaultCsvExportManager(
          context = null,
          credentialRepository = repository,
          sessionManager = sessionManager,
          ioDispatcher = testDispatcher,
        )

      // 1. Rejected if vault is locked (even if risk confirmation is true)
      val lockedResult = manager.prepareCsvPayload(selectedIds = null, userConfirmedPlaintextRisk = true)
      assertEquals(CsvPayloadResult.Error(CsvExportResult.VaultLocked), lockedResult)

      // 2. Unlock vault, still rejected if userConfirmedPlaintextRisk is false
      sessionManager.unlockWithKey(masterKey)
      val unconfirmedResult =
        manager.prepareCsvPayload(selectedIds = null, userConfirmedPlaintextRisk = false)
      assertEquals(CsvPayloadResult.Error(CsvExportResult.ConfirmationRequired), unconfirmedResult)

      // 3. Empty selection rejected cleanly
      val emptySelection =
        manager.prepareCsvPayload(selectedIds = emptySet(), userConfirmedPlaintextRisk = true)
      assertEquals(CsvPayloadResult.Error(CsvExportResult.NoCredentialsSelected), emptySelection)

      // 4. Full export succeeds
      val fullExport = manager.prepareCsvPayload(selectedIds = null, userConfirmedPlaintextRisk = true)
      assertTrue(fullExport is CsvPayloadResult.Ready)
      val fullReady = fullExport as CsvPayloadResult.Ready
      assertEquals(2, fullReady.count)
      val fullRows = parseRfc4180Csv(fullReady.bytes.toString(Charsets.UTF_8))
      assertEquals(3, fullRows.size)
      assertEquals("Alpha", fullRows[1][0])
      assertEquals("Beta", fullRows[2][0])

      // 5. Selective export exports only selected credential
      val selectiveExport =
        manager.prepareCsvPayload(selectedIds = setOf("id-2"), userConfirmedPlaintextRisk = true)
      assertTrue(selectiveExport is CsvPayloadResult.Ready)
      val selectiveReady = selectiveExport as CsvPayloadResult.Ready
      assertEquals(1, selectiveReady.count)
      val selectiveRows = parseRfc4180Csv(selectiveReady.bytes.toString(Charsets.UTF_8))
      assertEquals(2, selectiveRows.size)
      assertEquals("Beta", selectiveRows[1][0])
      assertEquals("Pass2#utf8€", selectiveRows[1][3])

      // 6. Original repository data untouched
      assertEquals(originalSnapshot, repository.getAllCredentialsSnapshot())
    }

  @Test
  fun `BackupViewModel enforces explicit confirmation and selective credential filtering before SAF launch`() =
    runTest(testDispatcher) {
      val authRepo =
        VaultAuthRepository(
          storage = InMemoryAuthStorage(),
          pbkdf2Iterations = 1_000,
          cryptoDispatcher = testDispatcher,
        )
      val masterKey = authRepo.setupInitialAuth("1234".toCharArray())
      val sessionManager = VaultSessionManager(authRepo)
      sessionManager.unlockWithKey(masterKey)

      val creds =
        listOf(
          Credential(id = "c1", serviceName = "GitHub", username = "gh", password = "p1"),
          Credential(id = "c2", serviceName = "Poste", username = "pt", password = "p2"),
        )
      val repo = InMemoryCredentialRepository(creds)
      val metaStore = InMemoryVaultMetaStore()
      val backupManager =
        VaultBackupManager(
          context = null,
          credentialRepository = repo,
          metaStore = metaStore,
          ioDispatcher = testDispatcher,
          cryptoDispatcher = testDispatcher,
        )
      val csvManager =
        VaultCsvExportManager(
          context = null,
          credentialRepository = repo,
          sessionManager = sessionManager,
          ioDispatcher = testDispatcher,
        )

      val vm = BackupViewModel(repo, backupManager, csvManager)
      val collectJob = launch { vm.uiState.collect() }

      vm.openCsvExportModal()
      val modal1 = vm.uiState.value.csvModal
      assertNotNull(modal1)
      assertEquals(CsvExportScope.ALL, modal1?.scope)
      assertFalse(modal1!!.explicitRiskConfirmed)

      // Cannot launch SAF without explicit risk confirmation
      assertFalse(vm.prepareCsvDestinationLaunch())
      assertEquals(R.string.csv_error_confirmation_required, vm.uiState.value.csvModal?.errorRes)

      // Switch to SELECTED, deselect all -> cannot launch even if confirmed
      vm.onCsvScopeChanged(CsvExportScope.SELECTED)
      vm.onCsvDeselectAll()
      vm.onCsvRiskConfirmedChanged(true)
      assertFalse(vm.prepareCsvDestinationLaunch())
      assertEquals(R.string.csv_error_none_selected, vm.uiState.value.csvModal?.errorRes)

      // Toggle one credential -> ready to launch SAF
      vm.onCsvCredentialToggled("c2")
      assertEquals(1, vm.uiState.value.csvModal?.selectedCount)
      assertTrue(vm.prepareCsvDestinationLaunch())

      collectJob.cancel()
    }
}
