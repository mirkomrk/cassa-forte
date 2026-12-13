package com.example

import android.net.Uri
import com.example.data.InMemoryVaultMetaStore
import com.example.data.RoomCredentialRepository
import com.example.data.icons.IconStorageManager
import com.example.data.local.CredentialDao
import com.example.data.local.CredentialEntity
import com.example.data.local.WalletCardDao
import com.example.data.local.WalletCardEntity
import com.example.data.security.BackupDecryptResult
import com.example.data.security.BackupOperationResult
import com.example.data.security.EncryptedBackupEnvelope
import com.example.data.security.InMemoryAuthStorage
import com.example.data.security.PassthroughKeySealProvider
import com.example.data.security.RestoreMergeMode
import com.example.data.security.VaultAuthRepository
import com.example.data.security.VaultBackupManager
import com.example.data.security.VaultSessionManager
import com.example.data.wallet.InMemoryWalletRepository
import com.example.data.wallet.RoomWalletRepository
import com.example.data.wallet.WalletCodeRenderer
import com.example.data.wallet.WalletCodeValidationResult
import com.example.model.Credential
import com.example.model.CredentialCategory
import com.example.model.ServiceIconType
import com.example.model.WalletCard
import com.example.model.WalletCategory
import com.example.model.WalletCodeFormat
import com.example.model.WalletDisplayCodePreference
import com.example.model.WalletSortOrder
import com.example.ui.viewmodel.AddEditWalletCardViewModel
import com.example.ui.viewmodel.WalletListFilter
import com.example.ui.viewmodel.WalletListViewModel
import com.google.zxing.common.BitMatrix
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class WalletFeatureTest {
  private val testDispatcher = UnconfinedTestDispatcher()

  private class InMemoryWalletDao : WalletCardDao {
    private val rows = MutableStateFlow<Map<String, WalletCardEntity>>(emptyMap())

    fun rawEntities(): List<WalletCardEntity> = rows.value.values.toList()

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

  private class InMemoryCredentialDao : CredentialDao {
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

  private class InMemoryIconStorage(private val prefix: String) : IconStorageManager {
    val files = linkedMapOf<String, ByteArray>()

    override suspend fun saveFromUri(uri: Uri): String? = null

    override suspend fun saveFromInstalledApp(packageName: String): String? = null

    override suspend fun deleteIconFile(path: String) {
      files.remove(path)
    }

    override suspend fun readIconBytes(path: String): ByteArray? = files[path]?.copyOf()

    override suspend fun savePngBytes(bytes: ByteArray): String? {
      if (bytes.isEmpty()) return null
      val path = "$prefix/${UUID.randomUUID()}.png"
      files[path] = bytes.copyOf()
      return path
    }
  }

  private data class TestEnv(
    val walletDao: InMemoryWalletDao,
    val credDao: InMemoryCredentialDao,
    val icons: InMemoryIconStorage,
    val authRepo: VaultAuthRepository,
    val sessionManager: VaultSessionManager,
    val walletRepo: RoomWalletRepository,
    val credRepo: RoomCredentialRepository,
    val backupManager: VaultBackupManager,
  )

  private fun createEnv(prefix: String = "test"): TestEnv {
    val walletDao = InMemoryWalletDao()
    val credDao = InMemoryCredentialDao()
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
    val walletRepo =
      RoomWalletRepository(
        dao = walletDao,
        sessionManager = sessionManager,
        iconStorageManager = icons,
        cryptoDispatcher = testDispatcher,
      )
    val credRepo =
      RoomCredentialRepository(
        dao = credDao,
        sessionManager = sessionManager,
        metaStore = metaStore,
        iconStorageManager = icons,
        cryptoDispatcher = testDispatcher,
      )
    val backupManager =
      VaultBackupManager(
        context = null,
        credentialRepository = credRepo,
        metaStore = metaStore,
        iconStorageManager = icons,
        pbkdf2Iterations = 1_000,
        ioDispatcher = testDispatcher,
        cryptoDispatcher = testDispatcher,
        walletRepository = walletRepo,
      )
    return TestEnv(walletDao, credDao, icons, authRepo, sessionManager, walletRepo, credRepo, backupManager)
  }

  private fun BitMatrix.toArgbPixels(): IntArray {
    val pixels = IntArray(width * height)
    for (y in 0 until height) {
      val rowOffset = y * width
      for (x in 0 until width) {
        pixels[rowOffset + x] = if (get(x, y)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
      }
    }
    return pixels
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
  fun roomWalletRepository_encryptsAtRest_andRespectsLockState() = runTest {
    val env = createEnv("enc")
    val mk = env.authRepo.setupInitialAuth("1234".toCharArray())
    env.sessionManager.unlockWithKey(mk)

    val logoPath = env.icons.savePngBytes(byteArrayOf(1, 2, 3, 4))!!
    val card =
      WalletCard(
        id = "card-1",
        storeName = "Esselunga",
        cardName = "Fidaty Oro",
        category = WalletCategory.SUPERMARKET,
        cardNumber = "0400123456789",
        barcodeValue = "0012345678905",
        barcodeFormat = WalletCodeFormat.EAN_13,
        qrCodeValue = "ESSELUNGA:FIDATY:0012345678905",
        logoPath = logoPath,
        notes = "Cassa veloce",
        isFavorite = true,
      )
    env.walletRepo.saveCard(card)

    val raw = env.walletDao.rawEntities().single()
    assertFalse(raw.encryptedPayload.contains("Esselunga"))
    assertFalse(raw.encryptedPayload.contains("0400123456789"))
    assertFalse(raw.encryptedPayload.contains("0012345678905"))
    assertFalse(raw.encryptedPayload.contains("Cassa veloce"))

    val loaded = env.walletRepo.cards.first().single()
    assertEquals("Esselunga", loaded.storeName)
    assertEquals("0012345678905", loaded.barcodeValue)

    env.sessionManager.lock()
    assertTrue(env.walletRepo.cards.first().isEmpty())

    val keyAgain = (env.authRepo.verifyPinAndUnwrap("1234".toCharArray()) as com.example.data.security.AuthUnlockResult.Success).masterKey
    env.sessionManager.unlockWithKey(keyAgain)
    assertEquals(1, env.walletRepo.cards.first().size)

    env.walletRepo.deleteCard("card-1")
    assertTrue(env.walletRepo.cards.first().isEmpty())
    assertFalse(env.icons.files.containsKey(logoPath))
  }

  @Test
  fun walletListViewModel_filtersSearchesAndSortsCorrectly() = runTest {
    val cards =
      listOf(
        WalletCard(
          id = "1",
          storeName = "Zara",
          cardName = "Club",
          category = WalletCategory.APPAREL,
          cardNumber = "999111",
          isFavorite = false,
        ),
        WalletCard(
          id = "2",
          storeName = "Esselunga",
          cardName = "Fidaty",
          category = WalletCategory.SUPERMARKET,
          cardNumber = "0400123",
          isFavorite = false,
        ),
        WalletCard(
          id = "3",
          storeName = "Q8",
          cardName = "StarQ8",
          category = WalletCategory.FUEL,
          cardNumber = "777888",
          isFavorite = true,
        ),
      )
    val repo = InMemoryWalletRepository(cards)
    val vm = WalletListViewModel(repo)
    val collectJob = launch(testDispatcher) { vm.uiState.collect {} }

    // Default FAVORITES_FIRST: Q8 first, then alphabetical Esselunga, Zara
    assertEquals(listOf("3", "2", "1"), vm.uiState.value.cards.map { it.id })

    // ALPHABETICAL sort: Esselunga, Q8, Zara
    vm.onSortOrderSelected(WalletSortOrder.ALPHABETICAL)
    assertEquals(listOf("2", "3", "1"), vm.uiState.value.cards.map { it.id })

    // Filter by category FUEL
    vm.onFilterSelected(WalletListFilter.Category(WalletCategory.FUEL))
    assertEquals(listOf("3"), vm.uiState.value.cards.map { it.id })

    // Filter favorites
    vm.onFilterSelected(WalletListFilter.Favorites)
    assertEquals(listOf("3"), vm.uiState.value.cards.map { it.id })

    // Search by card number across all
    vm.onFilterSelected(WalletListFilter.All)
    vm.onSearchQueryChange("0400123")
    assertEquals(listOf("2"), vm.uiState.value.cards.map { it.id })

    collectJob.cancel()
  }

  @Test
  fun addEditWalletViewModel_preservesExactLeadingZerosAndValidatesFormats() = runTest {
    val repo = InMemoryWalletRepository()
    val vm = AddEditWalletCardViewModel(repository = repo)

    vm.onStoreNameChange("Conad")
    vm.onBarcodeFormatSelected(WalletCodeFormat.EAN_13)
    vm.onBarcodeValueChange("0012345678905")
    vm.onQrCodeValueChange("CONAD-QR-001")

    var saved = false
    vm.saveCard { saved = true }
    assertTrue(saved)

    val stored = repo.getAllCardsSnapshot().single()
    assertEquals("0012345678905", stored.barcodeValue)
    assertEquals(WalletCodeFormat.EAN_13, stored.barcodeFormat)
    assertEquals("CONAD-QR-001", stored.qrCodeValue)
  }

  @Test
  fun zxingRendererAndDecoder_roundTripAllSupportedFormatsVerbatims() {
    val samples =
      listOf(
        WalletCodeFormat.QR_CODE to "https://cassaforte.local/loyalty/001234",
        WalletCodeFormat.EAN_8 to "96385074",
        WalletCodeFormat.EAN_13 to "8001234567897",
        WalletCodeFormat.UPC_A to "036000291452",
        WalletCodeFormat.UPC_E to "04252614",
        WalletCodeFormat.CODE_128 to "0098123456789",
        WalletCodeFormat.CODE_39 to "FIDELITY-42",
        WalletCodeFormat.PDF_417 to "CARD:PDF417:00445566",
      )

    samples.forEach { (format, value) ->
      assertEquals(
        "Validation failed for $format / $value",
        WalletCodeValidationResult.Valid,
        WalletCodeRenderer.validateCode(value, format),
      )
      val w = if (format == WalletCodeFormat.QR_CODE) 480 else 640
      val h = if (format == WalletCodeFormat.QR_CODE) 480 else 240
      val matrix = WalletCodeRenderer.encodeBitMatrix(value, format, w, h)
      assertNotNull("Expected matrix for $format", matrix)
      val decoded =
        WalletCodeRenderer.decodeFromPixelsZxing(
          pixels = matrix!!.toArgbPixels(),
          width = matrix.width,
          height = matrix.height,
        )
      assertNotNull("Expected round-trip decode for $format", decoded)
      assertEquals("Format mismatch for $format", format, decoded!!.format)
      assertEquals("Value mismatch for $format", value, decoded.rawValue)
    }

    // Leading-zero EAN-13 fidelity check (exact 13-digit preservation)
    val leadingZeroEan13 = "0012345678905"
    val eanMatrix = WalletCodeRenderer.encodeBitMatrix(leadingZeroEan13, WalletCodeFormat.EAN_13, 640, 240)!!
    val eanDecoded =
      WalletCodeRenderer.decodeFromPixelsZxing(
        pixels = eanMatrix.toArgbPixels(),
        width = eanMatrix.width,
        height = eanMatrix.height,
        possibleFormats = listOf(WalletCodeFormat.EAN_13),
      )
    assertNotNull(eanDecoded)
    assertEquals(WalletCodeFormat.EAN_13, eanDecoded!!.format)
    assertEquals(leadingZeroEan13, eanDecoded.rawValue)

    assertTrue(
      WalletCodeRenderer.validateCode("123", WalletCodeFormat.EAN_13) is WalletCodeValidationResult.Invalid
    )
  }

  @Test
  fun backupAndRestore_preservesWalletCardsLogos_andKeepsV2Compatibility() = runTest {
    val srcEnv = createEnv("src")
    val srcMk = srcEnv.authRepo.setupInitialAuth("1234".toCharArray())
    srcEnv.sessionManager.unlockWithKey(srcMk)

    val logoBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 10, 20, 30)
    val logoPath = srcEnv.icons.savePngBytes(logoBytes)!!
    val cred =
      Credential(
        id = "c1",
        serviceName = "Mail",
        username = "user@mail.it",
        password = "pw",
        category = CredentialCategory.PERSONAL,
        iconType = ServiceIconType.MAIL,
      )
    val walletCard =
      WalletCard(
        id = "w1",
        storeName = "Coop",
        cardName = "SocioCoop",
        category = WalletCategory.SUPERMARKET,
        cardNumber = "2000123456789",
        barcodeValue = "0012345678905",
        barcodeFormat = WalletCodeFormat.EAN_13,
        qrCodeValue = "COOP:0012345678905",
        logoPath = logoPath,
        notes = "Punti socio",
        isFavorite = true,
      )

    srcEnv.credRepo.saveCredential(cred)
    srcEnv.walletRepo.saveCard(walletCard)

    val backupBytes =
      srcEnv.backupManager.createEncryptedBackupBytes(
        credentials = srcEnv.credRepo.getAllCredentialsSnapshot(),
        passphrase = "backup-password-123".toCharArray(),
        walletCards = srcEnv.walletRepo.getAllCardsSnapshot(),
      )

    // Restore into a fresh vault
    val dstEnv = createEnv("dst")
    val dstMk = dstEnv.authRepo.setupInitialAuth("5678".toCharArray())
    dstEnv.sessionManager.unlockWithKey(dstMk)

    val decrypted =
      dstEnv.backupManager.decryptBackupBytes(backupBytes, "backup-password-123".toCharArray())
        as BackupDecryptResult.Success
    assertEquals(1, decrypted.entries.size)
    assertEquals(1, decrypted.walletEntries.size)
    assertTrue(decrypted.walletEntries.single().hasCustomLogo)

    val applyRes =
      dstEnv.backupManager.applyBackupRestore(
        entries = decrypted.entries,
        mergeMode = RestoreMergeMode.REPLACE_ALL,
        walletEntries = decrypted.walletEntries,
      )
    assertEquals(BackupOperationResult.Success(2), applyRes)

    val restoredCard = dstEnv.walletRepo.getAllCardsSnapshot().single()
    assertEquals("Coop", restoredCard.storeName)
    assertEquals("0012345678905", restoredCard.barcodeValue)
    assertEquals("COOP:0012345678905", restoredCard.qrCodeValue)
    assertTrue(restoredCard.logoPath.isNotBlank())
    assertArrayEquals(logoBytes, dstEnv.icons.readIconBytes(restoredCard.logoPath))

    // Restoring a legacy v2 credential-only backup should not wipe existing Wallet cards
    val v2OnlyBytes =
      srcEnv.backupManager.createEncryptedBackupBytes(
        credentials = listOf(cred.copy(id = "c2", serviceName = "Bank")),
        passphrase = "backup-password-123".toCharArray(),
      )
    val v2Decrypted =
      dstEnv.backupManager.decryptBackupBytes(v2OnlyBytes, "backup-password-123".toCharArray())
        as BackupDecryptResult.Success
    assertTrue(v2Decrypted.walletEntries.isEmpty())
    dstEnv.backupManager.applyBackupRestore(v2Decrypted.entries, RestoreMergeMode.REPLACE_ALL)
    assertEquals(1, dstEnv.walletRepo.getAllCardsSnapshot().size)
  }
}
