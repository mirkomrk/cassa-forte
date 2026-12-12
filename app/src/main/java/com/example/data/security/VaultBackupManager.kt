package com.example.data.security

import android.content.Context
import android.net.Uri
import com.example.data.CredentialRepository
import com.example.data.VaultMetaStore
import com.example.data.icons.IconStorageManager
import com.example.data.security.VaultCryptoEngine.hexToByteArray
import com.example.data.security.VaultCryptoEngine.toHexString
import com.example.model.Credential
import com.example.model.CredentialCategory
import com.example.model.CredentialIconSource
import com.example.model.ServiceIconType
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
data class BackupPayload(
  val version: Int = 2,
  val appName: String = "CASSA FORTE",
  val backupId: String = "",
  val exportedAtMillis: Long,
  val credentialsCount: Int = 0,
  val customIconsCount: Int = 0,
  val categoriesSummary: List<String> = emptyList(),
  val payloadSha256Hex: String = "",
  val credentials: List<BackupCredentialRecord>,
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

data class BackupPreviewItem(
  val credential: Credential,
  val hasCustomIcon: Boolean,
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
  ) : BackupDecryptResult {
    val credentials: List<Credential>
      get() = entries.map { it.credential }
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

class VaultBackupManager(
  private val context: Context?,
  private val credentialRepository: CredentialRepository,
  private val metaStore: VaultMetaStore,
  private val iconStorageManager: IconStorageManager? = null,
  private val pbkdf2Iterations: Int = VaultCryptoEngine.DEFAULT_PBKDF2_ITERATIONS,
  private val clock: () -> Long = { System.currentTimeMillis() },
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val cryptoDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
  private val moshi: Moshi = Moshi.Builder().build()
  private val payloadAdapter = moshi.adapter(BackupPayload::class.java)
  private val envelopeAdapter = moshi.adapter(EncryptedBackupEnvelope::class.java)
  private val recordsListAdapter =
    moshi.adapter<List<BackupCredentialRecord>>(
      Types.newParameterizedType(List::class.java, BackupCredentialRecord::class.java)
    )

  private val _lastBackupTimestamp = MutableStateFlow(metaStore.getLastBackupTimestamp())
  val lastBackupTimestamp: StateFlow<Long> = _lastBackupTimestamp.asStateFlow()

  fun refreshLastBackupTimestamp() {
    _lastBackupTimestamp.value = metaStore.getLastBackupTimestamp()
  }

  suspend fun createEncryptedBackupBytes(
    credentials: List<Credential>,
    passphrase: CharArray,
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

        val customIconsCount = records.count { it.iconPngHex.isNotBlank() }
        val categoriesSummary =
          credentials.map { it.category.italianName }.distinct().sorted()
        val digestHex = computeRecordsSha256Hex(records)

        val payloadJson =
          payloadAdapter.toJson(
            BackupPayload(
              version = 2,
              appName = "CASSA FORTE",
              backupId = UUID.randomUUID().toString(),
              exportedAtMillis = clock(),
              credentialsCount = records.size,
              customIconsCount = customIconsCount,
              categoriesSummary = categoriesSummary,
              payloadSha256Hex = digestHex,
              credentials = records,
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

        val categories =
          payload.categoriesSummary.ifEmpty {
            entries.map { it.credential.category.italianName }.distinct().sorted()
          }

        BackupDecryptResult.Success(
          entries = entries,
          appName = payload.appName.ifBlank { "CASSA FORTE" },
          backupId = payload.backupId,
          formatVersion = payload.version,
          exportedAtMillis = payload.exportedAtMillis,
          customIconsCount = entries.count { it.hasCustomIcon },
          categoriesSummary = categories,
          integrityVerified = true,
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
    val dupCount = previewItems.count { it.isDuplicate }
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
    )
  }

  suspend fun applyBackupRestore(
    entries: List<RestoredBackupEntry>,
    mergeMode: RestoreMergeMode,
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

      when (mergeMode) {
        RestoreMergeMode.REPLACE_ALL -> credentialRepository.replaceAllCredentials(itemsToPersist)
        RestoreMergeMode.ADD_SKIP_DUPLICATES,
        RestoreMergeMode.ADD_OVERWRITE_DUPLICATES -> credentialRepository.mergeCredentials(itemsToPersist)
      }
      BackupOperationResult.Success(itemsToPersist.size)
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
    if (snapshot.isEmpty()) {
      VaultCryptoEngine.wipe(passphrase)
      return BackupOperationResult.EmptyVault
    }
    val encryptedBytes = createEncryptedBackupBytes(snapshot, passphrase)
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
    return BackupOperationResult.Success(snapshot.size)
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
      is BackupDecryptResult.Success -> applyBackupRestore(decrypted.entries, mode)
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
