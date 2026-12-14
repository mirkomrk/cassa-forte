package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.InMemoryCredentialRepository
import com.example.data.InMemoryVaultMetaStore
import com.example.data.local.PrivateBackupServerDao
import com.example.data.local.PrivateBackupServerEntity
import com.example.data.local.VaultDatabase
import com.example.data.remote.InMemoryPrivateServerRepository
import com.example.data.remote.OkHttpWebDavBackupClient
import com.example.data.remote.PrivateServerUrlValidation
import com.example.data.remote.PrivateServerUrlValidator
import com.example.data.remote.RemoteBackupResult
import com.example.data.remote.RemoteBackupTransport
import com.example.data.remote.RoomPrivateServerRepository
import com.example.data.security.InMemoryAuthStorage
import com.example.data.security.PassthroughKeySealProvider
import com.example.data.security.RestoreMergeMode
import com.example.data.security.VaultAuthRepository
import com.example.data.security.VaultBackupManager
import com.example.data.security.VaultSessionManager
import com.example.model.Credential
import com.example.model.CredentialCategory
import com.example.model.PrivateBackupServer
import com.example.model.PrivateServerType
import com.example.model.RemoteBackupFileItem
import com.example.ui.viewmodel.BackupDialogMode
import com.example.ui.viewmodel.BackupViewModel
import com.example.ui.viewmodel.ServerTestStatus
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
import org.robolectric.annotation.Config
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrivateServerBackupTest {
  private val testDispatcher = UnconfinedTestDispatcher()

  private class InMemoryPrivateServerDao : PrivateBackupServerDao {
    private val rows = MutableStateFlow<Map<String, PrivateBackupServerEntity>>(emptyMap())

    fun rawEntities(): List<PrivateBackupServerEntity> = rows.value.values.toList()

    override fun observeAllRaw(): Flow<List<PrivateBackupServerEntity>> = rows.map { it.values.toList() }

    override suspend fun getAllRaw(): List<PrivateBackupServerEntity> = rows.value.values.toList()

    override fun observeByIdRaw(id: String): Flow<PrivateBackupServerEntity?> = rows.map { it[id] }

    override suspend fun getByIdRaw(id: String): PrivateBackupServerEntity? = rows.value[id]

    override suspend fun count(): Int = rows.value.size

    override suspend fun upsert(entity: PrivateBackupServerEntity) {
      rows.update { it + (entity.id to entity) }
    }

    override suspend fun deleteById(id: String) {
      rows.update { it - id }
    }

    override suspend fun deleteAll() {
      rows.value = emptyMap()
    }
  }

  private class FakeWebDavTransport : RemoteBackupTransport {
    val storedFiles = linkedMapOf<String, ByteArray>()
    var nextTestResult: RemoteBackupResult<Unit> = RemoteBackupResult.Success(Unit)

    override suspend fun testConnection(server: PrivateBackupServer): RemoteBackupResult<Unit> =
      nextTestResult

    override suspend fun uploadBackup(
      server: PrivateBackupServer,
      fileName: String,
      bytes: ByteArray,
    ): RemoteBackupResult<String> {
      val safe = PrivateServerUrlValidator.sanitizeVaultFileName(fileName)
      storedFiles[safe] = bytes
      return RemoteBackupResult.Success(safe)
    }

    override suspend fun listRemoteBackups(
      server: PrivateBackupServer,
    ): RemoteBackupResult<List<RemoteBackupFileItem>> {
      val list =
        storedFiles.entries.map { (name, bytes) ->
          RemoteBackupFileItem(
            fileName = name,
            sizeBytes = bytes.size.toLong(),
            lastModifiedRaw = "Sun, 13 Dec 2026 10:00:00 GMT",
          )
        }
      return RemoteBackupResult.Success(list)
    }

    override suspend fun downloadBackup(
      server: PrivateBackupServer,
      fileName: String,
    ): RemoteBackupResult<ByteArray> {
      val data = storedFiles[fileName] ?: return RemoteBackupResult.NotFound()
      return RemoteBackupResult.Success(data)
    }
  }

  private class LocalLoopbackWebDavStub : AutoCloseable {
    private val running = AtomicBoolean(true)
    private val socket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
    val port: Int = socket.localPort
    val uploadedFiles = ConcurrentHashMap<String, ByteArray>()
    val methodsObserved = CopyOnWriteArrayList<String>()
    val authHeadersObserved = CopyOnWriteArrayList<String>()
    var forceRedirectPath: String? = null

    private val thread =
      Thread {
        while (running.get()) {
          val client = runCatching { socket.accept() }.getOrNull() ?: break
          runCatching {
            client.use { conn ->
              val input = BufferedInputStream(conn.getInputStream())
              val headerBytes = ByteArrayOutputStream()
              var matchedEnd = false
              var prev4 = 0
              while (!matchedEnd) {
                val b = input.read()
                if (b == -1) break
                headerBytes.write(b)
                prev4 = (prev4 shl 8) or (b and 0xFF)
                if (prev4 == 0x0D0A0D0A) {
                  matchedEnd = true
                }
              }
              val headerText = headerBytes.toString(Charsets.UTF_8.name())
              val lines = headerText.split("\r\n").filter { it.isNotEmpty() }
              val requestLine = lines.firstOrNull().orEmpty().split(" ")
              val method = requestLine.getOrNull(0).orEmpty()
              val path = requestLine.getOrNull(1).orEmpty()
              methodsObserved += "$method $path"

              var contentLength = 0
              var depth = "0"
              for (line in lines.drop(1)) {
                val colon = line.indexOf(':')
                if (colon > 0) {
                  val k = line.substring(0, colon).trim().lowercase()
                  val v = line.substring(colon + 1).trim()
                  when (k) {
                    "content-length" -> contentLength = v.toIntOrNull() ?: 0
                    "depth" -> depth = v
                    "authorization" -> authHeadersObserved += v
                  }
                }
              }

              val body = ByteArray(contentLength)
              var off = 0
              while (off < contentLength) {
                val r = input.read(body, off, contentLength - off)
                if (r == -1) break
                off += r
              }

              val out = conn.getOutputStream()
              if (forceRedirectPath != null && path == forceRedirectPath) {
                val resp =
                  "HTTP/1.1 302 Found\r\nLocation: https://evil.example.com/\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                out.write(resp.toByteArray(Charsets.UTF_8))
                out.flush()
                return@use
              }

              when (method) {
                "PROPFIND" -> {
                  val xml =
                    if (depth == "0") {
                      """<?xml version="1.0" encoding="utf-8"?><d:multistatus xmlns:d="DAV:"><d:response><d:href>$path</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response></d:multistatus>"""
                    } else {
                      val fileEntries =
                        uploadedFiles.entries.joinToString("") { (filePath, fileBytes) ->
                          """<d:response><d:href>$filePath</d:href><d:propstat><d:prop><d:getcontentlength>${fileBytes.size}</d:getcontentlength><d:getlastmodified>Sun, 13 Dec 2026 11:00:00 GMT</d:getlastmodified><d:resourcetype/></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>"""
                        }
                      """<?xml version="1.0" encoding="utf-8"?><d:multistatus xmlns:d="DAV:"><d:response><d:href>$path</d:href><d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response><d:response><d:href>${path}readme.txt</d:href><d:propstat><d:prop><d:getcontentlength>12</d:getcontentlength><d:resourcetype/></d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>$fileEntries</d:multistatus>"""
                    }
                  val xmlBytes = xml.toByteArray(Charsets.UTF_8)
                  val headers =
                    "HTTP/1.1 207 Multi-Status\r\nContent-Type: application/xml; charset=utf-8\r\nContent-Length: ${xmlBytes.size}\r\nConnection: close\r\n\r\n"
                  out.write(headers.toByteArray(Charsets.UTF_8))
                  out.write(xmlBytes)
                  out.flush()
                }
                "MKCOL" -> {
                  val codeLine = if (path.endsWith("/SubFolder/")) "HTTP/1.1 201 Created" else "HTTP/1.1 405 Method Not Allowed"
                  out.write("$codeLine\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.UTF_8))
                  out.flush()
                }
                "PUT" -> {
                  uploadedFiles[path] = body
                  out.write("HTTP/1.1 201 Created\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.UTF_8))
                  out.flush()
                }
                "GET" -> {
                  val data = uploadedFiles[path]
                  if (data == null) {
                    out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.UTF_8))
                  } else {
                    val headers =
                      "HTTP/1.1 200 OK\r\nContent-Type: application/octet-stream\r\nContent-Length: ${data.size}\r\nConnection: close\r\n\r\n"
                    out.write(headers.toByteArray(Charsets.UTF_8))
                    out.write(data)
                  }
                  out.flush()
                }
                else -> {
                  out.write("HTTP/1.1 400 Bad Request\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray(Charsets.UTF_8))
                  out.flush()
                }
              }
            }
          }
        }
      }.apply {
        isDaemon = true
        start()
      }

    override fun close() {
      running.set(false)
      runCatching { socket.close() }
      runCatching { thread.join(500) }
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

  private suspend fun createUnlockedSession(): VaultSessionManager {
    val auth =
      VaultAuthRepository(
        storage = InMemoryAuthStorage(),
        keySealProvider = PassthroughKeySealProvider(),
        pbkdf2Iterations = 1_000,
        cryptoDispatcher = testDispatcher,
      )
    val mk = auth.setupInitialAuth("123456".toCharArray())
    val session = VaultSessionManager(auth)
    session.unlockWithKey(mk)
    return session
  }

  @Test
  fun urlValidator_enforcesHttpsForPublicHosts_allowsLanHttp_andSanitizesPaths() {
    val publicHttps = PrivateServerUrlValidator.validateAndNormalize("https://cloud.example.com/")
    assertTrue(publicHttps is PrivateServerUrlValidation.Valid)
    assertFalse((publicHttps as PrivateServerUrlValidation.Valid).isCleartextLan)

    val publicHttp = PrivateServerUrlValidator.validateAndNormalize("http://cloud.example.com")
    assertEquals(PrivateServerUrlValidation.PublicHttpNotAllowed, publicHttp)

    val lan192 = PrivateServerUrlValidator.validateAndNormalize("http://192.168.1.45:5005/webdav/")
    assertTrue(lan192 is PrivateServerUrlValidation.Valid)
    assertTrue((lan192 as PrivateServerUrlValidation.Valid).isCleartextLan)
    assertEquals("http://192.168.1.45:5005/webdav", lan192.normalizedBaseUrl)

    assertTrue(PrivateServerUrlValidator.validateAndNormalize("http://10.0.0.8") is PrivateServerUrlValidation.Valid)
    assertTrue(PrivateServerUrlValidator.validateAndNormalize("http://172.16.10.5") is PrivateServerUrlValidation.Valid)
    assertTrue(PrivateServerUrlValidator.validateAndNormalize("http://100.64.2.10:8080") is PrivateServerUrlValidation.Valid)
    assertTrue(PrivateServerUrlValidator.validateAndNormalize("http://synology.local:5005") is PrivateServerUrlValidation.Valid)
    assertTrue(PrivateServerUrlValidator.validateAndNormalize("http://casaos") is PrivateServerUrlValidation.Valid)

    val embeddedCreds = PrivateServerUrlValidator.validateAndNormalize("https://mario:secret@cloud.example.com")
    assertEquals(PrivateServerUrlValidation.EmbeddedCredentialsNotAllowed, embeddedCreds)

    val nextcloudServer =
      PrivateBackupServer(
        id = "srv-1",
        name = "Nextcloud Casa",
        type = PrivateServerType.NEXTCLOUD,
        serverUrl = "https://cloud.example.com/remote.php/dav/files/mario/",
        username = "mario",
        password = "app-password",
        remoteFolder = "../Backups/../../Cassa Forte",
      )
    assertEquals(
      "https://cloud.example.com/remote.php/dav/files/mario/",
      PrivateServerUrlValidator.buildDavRootUrl(nextcloudServer),
    )
    assertEquals(
      "https://cloud.example.com/remote.php/dav/files/mario/Backups/Cassa%20Forte/",
      PrivateServerUrlValidator.buildTargetFolderUrl(nextcloudServer),
    )
  }

  @Test
  fun roomPrivateServerRepository_encryptsAtRest_andClearsWhenVaultLocked() = runTest {
    val session = createUnlockedSession()
    val dao = InMemoryPrivateServerDao()
    val repo = RoomPrivateServerRepository(dao = dao, sessionManager = session, cryptoDispatcher = testDispatcher)

    val saved =
      repo.saveServer(
        PrivateBackupServer(
          id = "nc-1",
          name = "Home Nextcloud",
          type = PrivateServerType.NEXTCLOUD,
          serverUrl = "https://nc.casa.local",
          username = "alice",
          password = "super-secret-app-token",
          remoteFolder = "VaultBackups",
        )
      )

    val raw = dao.rawEntities().single()
    assertTrue(raw.isEncrypted)
    assertTrue(raw.encryptedPayload.isNotBlank())
    assertTrue(raw.payloadIv.isNotBlank())
    assertFalse(raw.encryptedPayload.contains("super-secret-app-token"))
    assertFalse(raw.encryptedPayload.contains("nc.casa.local"))

    val unlockedList = repo.servers.first()
    assertEquals(1, unlockedList.size)
    assertEquals("super-secret-app-token", unlockedList.first().password)
    assertEquals(saved.id, unlockedList.first().id)

    session.lock()
    assertTrue(repo.servers.first().isEmpty())
    assertNull(repo.getServer(saved.id))
  }

  @Test
  fun databaseMigration_5_to_6_preservesExistingData_andCreatesPrivateServersTable() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "migration_5_6_test.db"
    context.deleteDatabase(dbName)

    val openHelper =
      FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(context)
          .name(dbName)
          .callback(
            object : SupportSQLiteOpenHelper.Callback(5) {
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
                    `encryptedPayload` TEXT NOT NULL DEFAULT '',
                    `payloadIv` TEXT NOT NULL DEFAULT '',
                    `isEncrypted` INTEGER NOT NULL DEFAULT 1,
                    PRIMARY KEY(`id`)
                  )
                  """.trimIndent()
                )
                db.execSQL(
                  """
                  CREATE TABLE IF NOT EXISTS `vault_documents` (
                    `id` TEXT NOT NULL,
                    `encryptedPayload` TEXT NOT NULL DEFAULT '',
                    `payloadIv` TEXT NOT NULL DEFAULT '',
                    `isEncrypted` INTEGER NOT NULL DEFAULT 1,
                    PRIMARY KEY(`id`)
                  )
                  """.trimIndent()
                )
                db.execSQL(
                  "INSERT INTO credentials VALUES ('c-1', '', '', 0, 'GitHub', 'dev', '', 'enc', '', '', 'WORK', 'CODE', 'BUILTIN', '', '', 1, 'Oggi')"
                )
                db.execSQL(
                  "INSERT INTO wallet_cards (id, encryptedPayload, payloadIv, isEncrypted) VALUES ('w-1', 'abc', 'def', 1)"
                )
                db.execSQL(
                  "INSERT INTO vault_documents (id, encryptedPayload, payloadIv, isEncrypted) VALUES ('d-1', 'ghi', 'jkl', 1)"
                )
              }

              override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            }
          )
          .build()
      )
    openHelper.writableDatabase.close()

    val migratedDb =
      Room.databaseBuilder(context, VaultDatabase::class.java, dbName)
        .addMigrations(VaultDatabase.MIGRATION_5_6)
        .allowMainThreadQueries()
        .build()

    val sqlDb = migratedDb.openHelper.writableDatabase
    sqlDb.query("SELECT id FROM credentials").use { cursor ->
      assertEquals(1, cursor.count)
      assertTrue(cursor.moveToFirst())
      assertEquals("c-1", cursor.getString(0))
    }
    sqlDb.query("SELECT id FROM wallet_cards").use { cursor -> assertEquals(1, cursor.count) }
    sqlDb.query("SELECT id FROM vault_documents").use { cursor -> assertEquals(1, cursor.count) }
    sqlDb.execSQL(
      "INSERT INTO private_backup_servers (id, encryptedPayload, payloadIv, isEncrypted) VALUES ('s-1', 'cipher', 'iv', 1)"
    )
    sqlDb.query("SELECT id FROM private_backup_servers").use { cursor ->
      assertEquals(1, cursor.count)
      assertTrue(cursor.moveToFirst())
      assertEquals("s-1", cursor.getString(0))
    }

    migratedDb.close()
    context.deleteDatabase(dbName)
  }

  @Test
  fun okHttpWebDavClient_performsTestUploadListDownload_blocksRedirects_andRejectsXxe() = runTest {
    val xxeRejected =
      OkHttpWebDavBackupClient.parsePropfindVaultFiles(
        """<?xml version="1.0"?><!DOCTYPE foo [<!ENTITY xxe SYSTEM "file:///etc/passwd">]><d:multistatus xmlns:d="DAV:"><d:response><d:href>/a.vault</d:href></d:response></d:multistatus>"""
      )
    assertNull(xxeRejected)

    LocalLoopbackWebDavStub().use { serverStub ->
      val client = OkHttpWebDavBackupClient(ioDispatcher = testDispatcher)
      val server =
        PrivateBackupServer(
          id = "nc-local",
          name = "Local Nextcloud",
          type = PrivateServerType.NEXTCLOUD,
          serverUrl = "http://127.0.0.1:${serverStub.port}",
          username = "mario",
          password = "token-123",
          remoteFolder = "CassaForte/SubFolder",
        )

      val testRes = client.testConnection(server)
      assertTrue(testRes is RemoteBackupResult.Success)
      assertTrue(serverStub.authHeadersObserved.any { it.startsWith("Basic ") })

      val payload = "{\"format\":\"CASSAFORTE_VAULT_V2\"}".toByteArray(Charsets.UTF_8)
      val uploadRes = client.uploadBackup(server, "my_backup.vault", payload)
      assertTrue(uploadRes is RemoteBackupResult.Success)
      assertEquals("my_backup.vault", (uploadRes as RemoteBackupResult.Success).data)
      assertTrue(
        serverStub.methodsObserved.contains(
          "MKCOL /remote.php/dav/files/mario/CassaForte/SubFolder/"
        )
      )

      val listRes = client.listRemoteBackups(server)
      assertTrue(listRes is RemoteBackupResult.Success)
      val files = (listRes as RemoteBackupResult.Success).data
      assertEquals(listOf("my_backup.vault"), files.map { it.fileName })

      val downloadRes = client.downloadBackup(server, "my_backup.vault")
      assertTrue(downloadRes is RemoteBackupResult.Success)
      assertArrayEquals(payload, (downloadRes as RemoteBackupResult.Success).data)

      serverStub.forceRedirectPath = "/remote.php/dav/files/mario/"
      val redirectRes = client.testConnection(server)
      assertEquals(RemoteBackupResult.RedirectBlocked, redirectRes)
    }
  }

  @Test
  fun backupViewModel_serverBackup_newExistingAndRemoteRestore_workEndToEnd() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val credRepo =
      InMemoryCredentialRepository(
        listOf(
          Credential(
            id = "cred-1",
            serviceName = "Nextcloud",
            username = "mario",
            password = "VaultPassword#99",
            category = CredentialCategory.WORK,
          )
        )
      )
    val metaStore = InMemoryVaultMetaStore()
    val backupManager =
      VaultBackupManager(
        context = context,
        credentialRepository = credRepo,
        metaStore = metaStore,
        pbkdf2Iterations = 1_000,
        ioDispatcher = testDispatcher,
        cryptoDispatcher = testDispatcher,
      )
    val serverRepo = InMemoryPrivateServerRepository()
    val transport = FakeWebDavTransport()
    val viewModel =
      BackupViewModel(
        repository = credRepo,
        backupManager = backupManager,
        metaStore = metaStore,
        privateServerRepository = serverRepo,
        remoteBackupTransport = transport,
        clock = { 1_765_620_000_000L },
      )

    val collector = launch(testDispatcher) { viewModel.uiState.collect {} }

    // 1. Add, validate, test, and save server
    viewModel.openAddServerModal()
    viewModel.onServerNameChange("NAS Casa")
    viewModel.onServerTypeSelected(PrivateServerType.WEBDAV)
    viewModel.onServerUrlChange("http://192.168.1.50:5005/webdav")
    assertTrue(viewModel.uiState.value.serverEditorModal?.isCleartextLanNotice == true)
    viewModel.onServerUsernameChange("mario")
    viewModel.onServerPasswordChange("nas-pass")
    viewModel.onServerFolderChange("Backups")

    viewModel.testServerEditorConnection()
    assertEquals(ServerTestStatus.SUCCESS, viewModel.uiState.value.serverEditorModal?.testStatus)

    viewModel.saveServerEditor()
    assertNull(viewModel.uiState.value.serverEditorModal)
    val savedServer = viewModel.uiState.value.privateServers.single()
    assertEquals("NAS Casa", savedServer.name)

    // 2. Upload newly created encrypted backup to server
    viewModel.startCreateAndUploadToServer(savedServer.id)
    assertEquals(BackupDialogMode.EXPORT_PASSPHRASE, viewModel.uiState.value.dialogMode)
    assertTrue(viewModel.uiState.value.isExportingToServer)
    viewModel.onPassphraseChange("BackupPass123!")
    viewModel.onConfirmPassphraseChange("BackupPass123!")
    viewModel.submitDialog()

    assertEquals(BackupDialogMode.NONE, viewModel.uiState.value.dialogMode)
    assertEquals(1, transport.storedFiles.size)
    val uploadedFileName = transport.storedFiles.keys.first()
    assertEquals(uploadedFileName, viewModel.uiState.value.privateServers.single().lastUploadedFileName)

    // 3. Upload an existing .vault file from storage + reject invalid file
    val tempVaultFile = File(context.cacheDir, "existing_copy.vault")
    val existingBytes =
      backupManager.createEncryptedBackupBytes(credRepo.getAllCredentialsSnapshot(), "BackupPass123!".toCharArray())
    tempVaultFile.writeBytes(existingBytes)
    viewModel.onExistingVaultFilePickedForServer(savedServer.id, Uri.fromFile(tempVaultFile))
    assertTrue(transport.storedFiles.containsKey("existing_copy.vault"))

    val invalidFile = File(context.cacheDir, "not_a_vault.txt")
    invalidFile.writeText("plaintext garbage")
    viewModel.onExistingVaultFilePickedForServer(savedServer.id, Uri.fromFile(invalidFile))
    assertEquals(R.string.server_error_invalid_vault_file, viewModel.uiState.value.snackbarMessageRes)
    tempVaultFile.delete()
    invalidFile.delete()

    // 4. Wipe local credentials and restore directly from server
    credRepo.replaceAllCredentials(emptyList())
    assertTrue(credRepo.getAllCredentialsSnapshot().isEmpty())

    viewModel.openRemoteServerBackups(savedServer)
    assertEquals(2, viewModel.uiState.value.remoteFilesModal?.files?.size)
    viewModel.selectRemoteBackupForRestore("existing_copy.vault")
    assertEquals(BackupDialogMode.RESTORE_PASSPHRASE, viewModel.uiState.value.dialogMode)

    viewModel.onPassphraseChange("BackupPass123!")
    viewModel.submitDialog()
    assertEquals(BackupDialogMode.RESTORE_PREVIEW, viewModel.uiState.value.dialogMode)

    viewModel.onRestoreMergeModeSelected(RestoreMergeMode.REPLACE_ALL)
    viewModel.confirmRestoreFromPreview()

    val restored = credRepo.getAllCredentialsSnapshot()
    assertEquals(1, restored.size)
    assertEquals("Nextcloud", restored.first().serviceName)
    assertEquals("VaultPassword#99", restored.first().password)

    collector.cancel()
  }
}
