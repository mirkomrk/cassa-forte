package com.example.data.security

import android.content.Context
import android.net.Uri
import com.example.data.CredentialRepository
import com.example.data.VaultMetaStore
import com.example.data.icons.IconStorageManager
import com.example.data.security.VaultCryptoEngine.hexToByteArray
import com.example.data.security.VaultCryptoEngine.toHexString
import com.example.data.wallet.WalletRepository
import com.example.model.Credential
import com.example.model.CredentialCategory
import com.example.model.CredentialIconSource
import com.example.model.ServiceIconType
import com.example.model.WalletCard
import com.example.model.WalletCategory
import com.example.model.WalletCodeFormat
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.UUID

enum class RestoreMergeMode {
  ADD_SKIP_DUPLICATES,
  ADD_OVERWRITE_DUPLICATES,
  REPLACE_ALL,
}

@JsonClass(generateAdapter = true)
data class BackupCredentialRecord(
  val id: String,
  val serviceName: String,
  val username: String,
  val email: String = "",
  val password: String,
  val website: String = "",
  val notes: String = "",
  val category: String = CredentialCategory.PERSONAL.name,
  val iconType: String = ServiceIconType.KEY.name,
  val iconSource: String = CredentialIconSource.BUILTIN.name,
  val iconLabel: String = "",
  val iconPngHex: String = "",
  val isFavorite: Boolean = false,
  val updatedLabel: String = "Oggi",
)

@JsonClass(generateAdapter = true)
data class BackupWalletCardRecord(
  val id: String,
  val storeName: String,
  val cardName: String = "",
  val category: String = WalletCategory.SUPERMARKET.name,
  val cardNumber: String = "",
  val barcodeValue: String = "",
  val barcodeFormat: String = WalletCodeFormat.EAN_13.name,
  val qrCodeValue: String = "",
  val notes: String = "",
  val isFavorite: Boolean = false,
  val logoPngHex: String = "",
  val updatedAtMillis: Long = 0L,
  val updatedLabel: String = "Oggi",
)

@JsonClass(generateAdapter = true)
data class BackupPayload(
  val version: Int = 2,
  val appName: String = "CASSA FORTE",
  val backupId: String = "",
  val exportedAtMillis: Long,
  val credentialsCount: Int = 0,
  val customIconsCount: Int = 0,
  val categoriesSummary: List<String> = emptyList(),
  val payloadSha256Hex: String = "",
  val credentials: List<BackupCredentialRecord> = emptyList(),
  val walletCardsCount: Int = 0,
  val walletPayloadSha256Hex: String = "",
  val walletCards: List<BackupWalletCardRecord> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class EncryptedBackupEnvelope(
  val format: String = VaultBackupManager.BACKUP_FORMAT_V2,
  val kdf: String = VaultBackupManager.KDF_PBKDF2_SHA256,
  val iterations: Int,
  val saltHex: String,
  val ivHex: String,
  val ciphertextHex: String,
)

data class RestoredBackupEntry(
  val credential: Credential,
  val hasCustomIcon: Boolean,
  val iconPngBytes: ByteArray?,
)

data class RestoredWalletCardEntry(
  val card: WalletCard,
  val hasCustomLogo: Boolean,
  val logoPngBytes: ByteArray?,
)

data class BackupPreviewItem(
  val credential: Credential,
  val hasCustomIcon: Boolean,
  val isDuplicate: Boolean,
)

data class BackupWalletPreviewItem(
  val card: WalletCard,
  val hasCustomLogo: Boolean,
  val isDuplicate: Boolean,
)

data class BackupPreviewReport(
  val appName: String,
  val backupId: String,
  val formatVersion: Int,
  val exportedAtMillis: Long,
  val customIconsCount: Int,
  val categoriesSummary: List<String>,
  val integrityVerified: Boolean,
  val items: List<BackupPreviewItem>,
  val duplicateCount: Int,
  val newCount: Int,
  val entries: List<RestoredBackupEntry>,
  val walletItems: List<BackupWalletPreviewItem> = emptyList(),
  val walletEntries: List<RestoredWalletCardEntry> = emptyList(),
  val walletDuplicateCount: Int = 0,
  val walletNewCount: Int = 0,
)

sealed interface BackupDecryptResult {
  data class Success(
    val entries: List<RestoredBackupEntry>,
    val appName: String = "CASSA FORTE",
    val backupId: String = "",
    val formatVersion: Int = 2,
    val exportedAtMillis: Long,
    val customIconsCount: Int = entries.count { it.hasCustomIcon },
    val categoriesSummary: List<String> = emptyList(),
    val integrityVerified: Boolean = true,
    val walletEntries: List<RestoredWalletCardEntry> = emptyList(),
  ) : BackupDecryptResult {
    val credentials: List<Credential>
      get() = entries.map { it.credential }

    val walletCards: List<WalletCard>
      get() = walletEntries.map { it.card }
  }

  data object InvalidFormat : BackupDecryptResult
  data object WrongPasswordOrCorrupted : BackupDecryptResult
  data object IntegrityCheckFailed : BackupDecryptResult
}

sealed interface BackupOperationResult {
  data class Success(val count: Int) : BackupOperationResult
  data object EmptyVault : BackupOperationResult
  data object WrongPasswordOrCorrupted : BackupOperationResult
  data object InvalidFormat : BackupOperationResult
  data object IntegrityCheckFailed : BackupOperationResult
  data object IoFailure : BackupOperationResult
}

internal object CredentialDuplicateResolver {
  fun findMatchingExisting(incoming: Credential, existing: List<Credential>): Credential? =
    existing.firstOrNull { it.id == incoming.id }
      ?: existing.firstOrNull {
        it.serviceName.trim().equals(incoming.serviceName.trim(), ignoreCase = true) &&
          it.username.trim().equals(incoming.username.trim(), ignoreCase = true)
      }

  fun isDuplicate(incoming: Credential, existing: List<Credential>): Boolean =
    findMatchingExisting(incoming, existing) != null
}

internal object WalletCardDuplicateResolver {
  fun findMatchingExisting(incoming: WalletCard, existing: List<WalletCard>): WalletCard? =
    existing.firstOrNull { it.id == incoming.id }
      ?: existing.firstOrNull { current ->
        current.storeName.trim().equals(incoming.storeName.trim(), ignoreCase = true) &&
          (
            current.cardName.trim().equals(incoming.cardName.trim(), ignoreCase = true) ||
              (incoming.barcodeValue.isNotBlank() && current.barcodeValue == incoming.barcodeValue) ||
              (incoming.qrCodeValue.isNotBlank() && current.qrCodeValue == incoming.qrCodeValue)
          )
      }

  fun isDuplicate(incoming: WalletCard, existing: List<WalletCard>): Boolean =
    findMatchingExisting(incoming, existing) != null
}

class VaultBackupManager(
  private val context: Context?,
  private val credentialRepository: CredentialRepository,
  private val metaStore: VaultMetaStore,
  private val iconStorageManager: IconStorageManager? = null,
  private val pbkdf2Iterations: Int = VaultCryptoEngine.DEFAULT_PBKDF2_ITERATIONS,
  private val clock: () -> Long = { System.currentTimeMillis() },
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val cryptoDispatcher: CoroutineDispatcher = Dispatchers.Default,
  private val walletRepository: WalletRepository? = null,
) {
  private val moshi: Moshi = Moshi.Builder().build()
  private val payloadAdapter = moshi.adapter(BackupPayload::class.java)
  private val envelopeAdapter = moshi.adapter(EncryptedBackupEnvelope::class.java)
  private val recordsListAdapter =
    moshi.adapter<List<BackupCredentialRecord>>(
      Types.newParameterizedType(List::class.java, BackupCredentialRecord::class.java)
    )
  private val walletRecordsListAdapter =
    moshi.adapter<List<BackupWalletCardRecord>>(
      Types.newParameterizedType(List::class.java, BackupWalletCardRecord::class.java)
    )

  private val _lastBackupTimestamp = MutableStateFlow(metaStore.getLastBackupTimestamp())
  val lastBackupTimestamp: StateFlow<Long> = _lastBackupTimestamp.asStateFlow()

  fun refreshLastBackupTimestamp() {
    _lastBackupTimestamp.value = metaStore.getLastBackupTimestamp()
  }

  suspend fun createEncryptedBackupBytes(
    credentials: List<Credential>,
    passphrase: CharArray,
    walletCards: List<WalletCard> = emptyList(),
  ): ByteArray =
    withContext(cryptoDispatcher) {
      val salt = VaultCryptoEngine.generateSalt()
      val key = VaultCryptoEngine.deriveKeyFromSecret(passphrase, salt, pbkdf2Iterations)
      VaultCryptoEngine.wipe(passphrase)
      try {
        val records =
          credentials.map { cred ->
            val iconHex =
              if (
                cred.iconSource != CredentialIconSource.BUILTIN &&
                  cred.customIconPath.isNotBlank()
              ) {
                iconStorageManager?.readIconBytes(cred.customIconPath)?.toHexString().orEmpty()
              } else {
                ""
              }
            BackupCredentialRecord(
              id = cred.id,
              serviceName = cred.serviceName,
              username = cred.username,
              email = cred.email,
              password = cred.password,
              website = cred.website,
              notes = cred.notes,
              category = cred.category.name,
              iconType = cred.iconType.name,
              iconSource = cred.iconSource.name,
              iconLabel = cred.iconLabel,
              iconPngHex = iconHex,
              isFavorite = cred.isFavorite,
              updatedLabel = cred.updatedLabel,
            )
          }

        val walletRecords =
          walletCards.map { card ->
            val logoHex =
              if (card.logoPath.isNotBlank()) {
                iconStorageManager?.readIconBytes(card.logoPath)?.toHexString().orEmpty()
              } else {
                ""
              }
            BackupWalletCardRecord(
              id = card.id,
              storeName = card.storeName,
              cardName = card.cardName,
              category = card.category.name,
              cardNumber = card.cardNumber,
              barcodeValue = card.barcodeValue,
              barcodeFormat = card.barcodeFormat.name,
              qrCodeValue = card.qrCodeValue,
              notes = card.notes,
              isFavorite = card.isFavorite,
              logoPngHex = logoHex,
              updatedAtMillis = card.updatedAtMillis,
              updatedLabel = card.updatedLabel,
            )
          }

        val customIconsCount =
          records.count { it.iconPngHex.isNotBlank() } +
            walletRecords.count { it.logoPngHex.isNotBlank() }
        val categoriesSummary =
          (credentials.map { it.category.italianName } +
            walletCards.map { "Wallet: ${it.category.italianName}" })
            .distinct()
            .sorted()
        val digestHex = computeRecordsSha256Hex(records)
        val walletDigestHex =
          if (walletRecords.isEmpty()) "" else computeWalletRecordsSha256Hex(walletRecords)
        val payloadVersion = if (walletRecords.isEmpty()) 2 else 3

        val payloadJson =
          payloadAdapter.toJson(
            BackupPayload(
              version = payloadVersion,
              appName = "CASSA FORTE",
              backupId = UUID.randomUUID().toString(),
              exportedAtMillis = clock(),
              credentialsCount = records.size,
              customIconsCount = customIconsCount,
              categoriesSummary = categoriesSummary,
              payloadSha256Hex = digestHex,
              credentials = records,
              walletCardsCount = walletRecords.size,
              walletPayloadSha256Hex = walletDigestHex,
              walletCards = walletRecords,
            )
          )
        val aad = buildV2Aad(BACKUP_FORMAT_V2, KDF_PBKDF2_SHA256, pbkdf2Iterations)
        val encrypted =
          VaultCryptoEngine.encryptUtf8(
            plaintext = payloadJson,
            key = key,
            aad = aad,
          )
        val envelopeJson =
          envelopeAdapter.toJson(
            EncryptedBackupEnvelope(
              format = BACKUP_FORMAT_V2,
              kdf = KDF_PBKDF2_SHA256,
              iterations = pbkdf2Iterations,
              saltHex = salt.toHexString(),
              ivHex = encrypted.ivHex,
              ciphertextHex = encrypted.ciphertextHex,
            )
          )
        envelopeJson.toByteArray(Charsets.UTF_8)
      } finally {
        VaultCryptoEngine.wipe(key, salt)
      }
    }

  suspend fun decryptBackupBytes(
    bytes: ByteArray,
    passphrase: CharArray,
  ): BackupDecryptResult =
    withContext(cryptoDispatcher) {
      val envelope =
        runCatching { envelopeAdapter.fromJson(bytes.toString(Charsets.UTF_8)) }.getOrNull()
      if (
        envelope == null ||
          (envelope.format != BACKUP_FORMAT_V2 && envelope.format != BACKUP_FORMAT_V1) ||
          envelope.kdf != KDF_PBKDF2_SHA256 ||
          envelope.iterations !in 1_000..2_000_000
      ) {
        VaultCryptoEngine.wipe(passphrase)
        return@withContext BackupDecryptResult.InvalidFormat
      }

      val salt =
        runCatching { envelope.saltHex.hexToByteArray() }.getOrNull() ?: run {
          VaultCryptoEngine.wipe(passphrase)
          return@withContext BackupDecryptResult.InvalidFormat
        }

      val key = VaultCryptoEngine.deriveKeyFromSecret(passphrase, salt, envelope.iterations)
      VaultCryptoEngine.wipe(passphrase)
      try {
        val aad =
          if (envelope.format == BACKUP_FORMAT_V1) {
            BACKUP_FORMAT_V1
          } else {
            buildV2Aad(envelope.format, envelope.kdf, envelope.iterations)
          }
        val decryptedJson =
          VaultCryptoEngine.decryptUtf8(
            wrapped = WrappedKeyBlob(ciphertextHex = envelope.ciphertextHex, ivHex = envelope.ivHex),
            key = key,
            aad = aad,
          ) ?: return@withContext BackupDecryptResult.WrongPasswordOrCorrupted

        val payload =
          runCatching { payloadAdapter.fromJson(decryptedJson) }.getOrNull()
            ?: return@withContext BackupDecryptResult.InvalidFormat

        if (payload.version >= 2 || payload.payloadSha256Hex.isNotBlank()) {
          val expectedHash = computeRecordsSha256Hex(payload.credentials)
          val providedBytes = runCatching { payload.payloadSha256Hex.hexToByteArray() }.getOrNull()
          val expectedBytes = expectedHash.hexToByteArray()
          if (
            providedBytes == null ||
              !MessageDigest.isEqual(providedBytes, expectedBytes) ||
              (payload.credentialsCount > 0 && payload.credentialsCount != payload.credentials.size)
          ) {
            return@withContext BackupDecryptResult.IntegrityCheckFailed
          }
        }

        if (
          payload.version >= 3 ||
            payload.walletPayloadSha256Hex.isNotBlank() ||
            payload.walletCards.isNotEmpty() ||
            payload.walletCardsCount > 0
        ) {
          if (payload.walletCardsCount != payload.walletCards.size) {
            return@withContext BackupDecryptResult.IntegrityCheckFailed
          }
          if (payload.walletCards.isNotEmpty() || payload.walletPayloadSha256Hex.isNotBlank()) {
            val expectedWalletHash = computeWalletRecordsSha256Hex(payload.walletCards)
            val providedWalletBytes =
              runCatching { payload.walletPayloadSha256Hex.hexToByteArray() }.getOrNull()
            val expectedWalletBytes = expectedWalletHash.hexToByteArray()
            if (
              providedWalletBytes == null ||
                !MessageDigest.isEqual(providedWalletBytes, expectedWalletBytes)
            ) {
              return@withContext BackupDecryptResult.IntegrityCheckFailed
            }
          }
        }

        val entries =
          payload.credentials.map { rec ->
            val pngBytes =
              if (rec.iconPngHex.isNotBlank()) {
                runCatching { rec.iconPngHex.hexToByteArray() }.getOrNull()
                  ?.takeIf { it.isNotEmpty() }
              } else {
                null
              }
            val parsedSource =
              CredentialIconSource.entries.firstOrNull { it.name == rec.iconSource }
                ?: CredentialIconSource.BUILTIN
            val effectiveSource =
              if (pngBytes != null && parsedSource != CredentialIconSource.BUILTIN) {
                parsedSource
              } else {
                CredentialIconSource.BUILTIN
              }
            val credential =
              Credential(
                id = rec.id.ifBlank { UUID.randomUUID().toString() },
                serviceName = rec.serviceName,
                username = rec.username,
                email = rec.email,
                password = rec.password,
                website = rec.website,
                notes = rec.notes,
                category =
                  CredentialCategory.entries.firstOrNull { it.name == rec.category }
                    ?: CredentialCategory.PERSONAL,
                iconType =
                  ServiceIconType.entries.firstOrNull { it.name == rec.iconType }
                    ?: ServiceIconType.KEY,
                iconSource = effectiveSource,
                customIconPath = "",
                iconLabel = if (effectiveSource != CredentialIconSource.BUILTIN) rec.iconLabel else "",
                isFavorite = rec.isFavorite,
                updatedLabel = rec.updatedLabel,
              )
            RestoredBackupEntry(
              credential = credential,
              hasCustomIcon = pngBytes != null && effectiveSource != CredentialIconSource.BUILTIN,
              iconPngBytes = pngBytes,
            )
          }

        val walletEntries =
          payload.walletCards.map { rec ->
            val logoBytes =
              if (rec.logoPngHex.isNotBlank()) {
                runCatching { rec.logoPngHex.hexToByteArray() }.getOrNull()
                  ?.takeIf { it.isNotEmpty() }
              } else {
                null
              }
            val card =
              WalletCard(
                id = rec.id.ifBlank { UUID.randomUUID().toString() },
                storeName = rec.storeName,
                cardName = rec.cardName,
                category =
                  WalletCategory.entries.firstOrNull { it.name == rec.category }
                    ?: WalletCategory.OTHER,
                cardNumber = rec.cardNumber,
                barcodeValue = rec.barcodeValue,
                barcodeFormat =
                  WalletCodeFormat.entries.firstOrNull { it.name == rec.barcodeFormat && !it.isQr }
                    ?: WalletCodeFormat.EAN_13,
                qrCodeValue = rec.qrCodeValue,
                logoPath = "",
                notes = rec.notes,
                isFavorite = rec.isFavorite,
                updatedAtMillis = rec.updatedAtMillis,
                updatedLabel = rec.updatedLabel.ifBlank { "Oggi" },
              )
            RestoredWalletCardEntry(
              card = card,
              hasCustomLogo = logoBytes != null,
              logoPngBytes = logoBytes,
            )
          }

        val categories =
          payload.categoriesSummary.ifEmpty {
            (entries.map { it.credential.category.italianName } +
              walletEntries.map { "Wallet: ${it.card.category.italianName}" })
              .distinct()
              .sorted()
          }

        BackupDecryptResult.Success(
          entries = entries,
          appName = payload.appName.ifBlank { "CASSA FORTE" },
          backupId = payload.backupId,
          formatVersion = payload.version,
          exportedAtMillis = payload.exportedAtMillis,
          customIconsCount =
            entries.count { it.hasCustomIcon } + walletEntries.count { it.hasCustomLogo },
          categoriesSummary = categories,
          integrityVerified = true,
          walletEntries = walletEntries,
        )
      } finally {
        VaultCryptoEngine.wipe(key, salt)
      }
    }

  suspend fun buildPreviewReport(decrypted: BackupDecryptResult.Success): BackupPreviewReport {
    val existing = credentialRepository.getAllCredentialsSnapshot()
    val previewItems =
      decrypted.entries.map { entry ->
        BackupPreviewItem(
          credential = entry.credential,
          hasCustomIcon = entry.hasCustomIcon,
          isDuplicate = CredentialDuplicateResolver.isDuplicate(entry.credential, existing),
        )
      }
    val existingCards = walletRepository?.getAllCardsSnapshot().orEmpty()
    val walletPreviewItems =
      decrypted.walletEntries.map { entry ->
        BackupWalletPreviewItem(
          card = entry.card,
          hasCustomLogo = entry.hasCustomLogo,
          isDuplicate = WalletCardDuplicateResolver.isDuplicate(entry.card, existingCards),
        )
      }
    val dupCount = previewItems.count { it.isDuplicate }
    val walletDupCount = walletPreviewItems.count { it.isDuplicate }
    return BackupPreviewReport(
      appName = decrypted.appName,
      backupId = decrypted.backupId,
      formatVersion = decrypted.formatVersion,
      exportedAtMillis = decrypted.exportedAtMillis,
      customIconsCount = decrypted.customIconsCount,
      categoriesSummary = decrypted.categoriesSummary,
      integrityVerified = decrypted.integrityVerified,
      items = previewItems,
      duplicateCount = dupCount,
      newCount = previewItems.size - dupCount,
      entries = decrypted.entries,
      walletItems = walletPreviewItems,
      walletEntries = decrypted.walletEntries,
      walletDuplicateCount = walletDupCount,
      walletNewCount = walletPreviewItems.size - walletDupCount,
    )
  }

  suspend fun applyBackupRestore(
    entries: List<RestoredBackupEntry>,
    mergeMode: RestoreMergeMode,
    walletEntries: List<RestoredWalletCardEntry> = emptyList(),
  ): BackupOperationResult {
    val newlyCreatedIcons = mutableListOf<String>()
    return try {
      val existing = credentialRepository.getAllCredentialsSnapshot()
      val itemsToPersist = mutableListOf<Credential>()

      for (entry in entries) {
        val matched = CredentialDuplicateResolver.findMatchingExisting(entry.credential, existing)
        if (mergeMode == RestoreMergeMode.ADD_SKIP_DUPLICATES && matched != null) {
          continue
        }

        val resolvedId =
          when {
            mergeMode == RestoreMergeMode.ADD_OVERWRITE_DUPLICATES && matched != null -> matched.id
            else -> entry.credential.id
          }

        var iconPath = ""
        var finalSource = entry.credential.iconSource
        val pngBytes = entry.iconPngBytes
        if (pngBytes != null && entry.hasCustomIcon && iconStorageManager != null) {
          val savedPath = iconStorageManager.savePngBytes(pngBytes)
          if (savedPath != null) {
            newlyCreatedIcons.add(savedPath)
            iconPath = savedPath
          } else {
            finalSource = CredentialIconSource.BUILTIN
          }
        } else if (finalSource != CredentialIconSource.BUILTIN) {
          finalSource = CredentialIconSource.BUILTIN
        }

        itemsToPersist.add(
          entry.credential.copy(
            id = resolvedId,
            iconSource = finalSource,
            customIconPath = iconPath,
            iconLabel = if (iconPath.isNotBlank()) entry.credential.iconLabel else "",
          )
        )
      }

      if (entries.isNotEmpty() || mergeMode == RestoreMergeMode.REPLACE_ALL) {
        when (mergeMode) {
          RestoreMergeMode.REPLACE_ALL -> credentialRepository.replaceAllCredentials(itemsToPersist)
          RestoreMergeMode.ADD_SKIP_DUPLICATES,
          RestoreMergeMode.ADD_OVERWRITE_DUPLICATES -> credentialRepository.mergeCredentials(itemsToPersist)
        }
      }

      val walletRepo = walletRepository
      val cardsToPersist = mutableListOf<WalletCard>()
      if (walletRepo != null && walletEntries.isNotEmpty()) {
        val existingCards = walletRepo.getAllCardsSnapshot()
        for (entry in walletEntries) {
          val matched = WalletCardDuplicateResolver.findMatchingExisting(entry.card, existingCards)
          if (mergeMode == RestoreMergeMode.ADD_SKIP_DUPLICATES && matched != null) {
            continue
          }

          val resolvedId =
            when {
              mergeMode == RestoreMergeMode.ADD_OVERWRITE_DUPLICATES && matched != null -> matched.id
              else -> entry.card.id
            }

          var logoPath = ""
          val logoBytes = entry.logoPngBytes
          if (logoBytes != null && entry.hasCustomLogo && iconStorageManager != null) {
            val savedPath = iconStorageManager.savePngBytes(logoBytes)
            if (savedPath != null) {
              newlyCreatedIcons.add(savedPath)
              logoPath = savedPath
            }
          }

          cardsToPersist.add(
            entry.card.copy(
              id = resolvedId,
              logoPath = logoPath,
            )
          )
        }

        when (mergeMode) {
          RestoreMergeMode.REPLACE_ALL -> walletRepo.replaceAllCards(cardsToPersist)
          RestoreMergeMode.ADD_SKIP_DUPLICATES,
          RestoreMergeMode.ADD_OVERWRITE_DUPLICATES -> walletRepo.mergeCards(cardsToPersist)
        }
      }

      BackupOperationResult.Success(itemsToPersist.size + cardsToPersist.size)
    } catch (_: Throwable) {
      newlyCreatedIcons.forEach { runCatching { iconStorageManager?.deleteIconFile(it) } }
      BackupOperationResult.IoFailure
    }
  }

  suspend fun exportBackupToUri(uri: Uri, passphrase: CharArray): BackupOperationResult {
    val resolver = context?.applicationContext?.contentResolver ?: run {
      VaultCryptoEngine.wipe(passphrase)
      return BackupOperationResult.IoFailure
    }
    val snapshot = credentialRepository.getAllCredentialsSnapshot()
    val walletSnapshot = walletRepository?.getAllCardsSnapshot().orEmpty()
    if (snapshot.isEmpty() && walletSnapshot.isEmpty()) {
      VaultCryptoEngine.wipe(passphrase)
      return BackupOperationResult.EmptyVault
    }
    val encryptedBytes = createEncryptedBackupBytes(snapshot, passphrase, walletSnapshot)
    val written =
      withContext(ioDispatcher) {
        runCatching {
          resolver.openOutputStream(uri)?.use { stream ->
            stream.write(encryptedBytes)
            stream.flush()
          } ?: error("Null OutputStream")
          true
        }.getOrDefault(false)
      }
    if (!written) return BackupOperationResult.IoFailure
    val now = clock()
    metaStore.setLastBackupTimestamp(now)
    _lastBackupTimestamp.value = now
    return BackupOperationResult.Success(snapshot.size + walletSnapshot.size)
  }

  suspend fun decryptBackupFromUri(uri: Uri, passphrase: CharArray): BackupDecryptResult {
    val resolver = context?.applicationContext?.contentResolver ?: run {
      VaultCryptoEngine.wipe(passphrase)
      return BackupDecryptResult.InvalidFormat
    }
    val bytes =
      withContext(ioDispatcher) {
        runCatching {
          resolver.openInputStream(uri)?.use { stream ->
            val raw = stream.readBytes()
            if (raw.size > MAX_BACKUP_BYTES) null else raw
          }
        }.getOrNull()
      }
    if (bytes == null || bytes.isEmpty()) {
      VaultCryptoEngine.wipe(passphrase)
      return BackupDecryptResult.InvalidFormat
    }
    return decryptBackupBytes(bytes, passphrase)
  }

  suspend fun restoreBackupFromUri(
    uri: Uri,
    passphrase: CharArray,
    replaceExisting: Boolean,
  ): BackupOperationResult {
    val mode =
      if (replaceExisting) RestoreMergeMode.REPLACE_ALL
      else RestoreMergeMode.ADD_OVERWRITE_DUPLICATES
    return when (val decrypted = decryptBackupFromUri(uri, passphrase)) {
      is BackupDecryptResult.Success ->
        applyBackupRestore(decrypted.entries, mode, decrypted.walletEntries)
      BackupDecryptResult.InvalidFormat -> BackupOperationResult.InvalidFormat
      BackupDecryptResult.IntegrityCheckFailed -> BackupOperationResult.IntegrityCheckFailed
      BackupDecryptResult.WrongPasswordOrCorrupted -> BackupOperationResult.WrongPasswordOrCorrupted
    }
  }

  private fun computeRecordsSha256Hex(records: List<BackupCredentialRecord>): String {
    val canonicalJson = recordsListAdapter.toJson(records).toByteArray(Charsets.UTF_8)
    val digest = MessageDigest.getInstance("SHA-256").digest(canonicalJson)
    return digest.toHexString()
  }

  private fun computeWalletRecordsSha256Hex(records: List<BackupWalletCardRecord>): String {
    val canonicalJson = walletRecordsListAdapter.toJson(records).toByteArray(Charsets.UTF_8)
    val digest = MessageDigest.getInstance("SHA-256").digest(canonicalJson)
    return digest.toHexString()
  }

  private fun buildV2Aad(format: String, kdf: String, iterations: Int): String =
    "$format|$kdf|$iterations"

  companion object {
    const val BACKUP_FORMAT_V1 = "VAULT_BACKUP_V1"
    const val BACKUP_FORMAT_V2 = "CASSAFORTE_VAULT_V2"
    const val KDF_PBKDF2_SHA256 = "PBKDF2WithHmacSHA256"
    const val MIN_PASSPHRASE_LENGTH = 8
    private const val MAX_BACKUP_BYTES = 25 * 1024 * 1024 // 25 MB safety cap
  }
}
