package com.example.data.security

import android.content.Context
import android.net.Uri
import com.example.data.CredentialRepository
import com.example.model.Credential
import com.example.model.CredentialCategory
import com.example.model.CredentialIconSource
import com.example.model.ServiceIconType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object VaultCsvExporter {
  val HEADERS: List<String> =
    listOf(
      "Nome applicazione",
      "Username",
      "Email",
      "Password",
      "URL",
      "Categoria",
      "Note",
    )

  fun escapeField(value: String): String {
    val needsQuotes =
      value.indexOf(',') >= 0 ||
        value.indexOf('"') >= 0 ||
        value.indexOf('\n') >= 0 ||
        value.indexOf('\r') >= 0
    if (!needsQuotes) return value
    return buildString(value.length + 4) {
      append('"')
      for (ch in value) {
        if (ch == '"') {
          append("\"\"")
        } else {
          append(ch)
        }
      }
      append('"')
    }
  }

  fun encodeCsv(credentials: List<Credential>): String =
    buildString {
      append(HEADERS.joinToString(separator = ",") { escapeField(it) })
      append("\r\n")
      credentials.forEach { cred ->
        val row =
          listOf(
            cred.serviceName,
            cred.username,
            cred.email,
            cred.password,
            cred.website,
            cred.category.italianName,
            cred.notes,
          )
        append(row.joinToString(separator = ",") { escapeField(it) })
        append("\r\n")
      }
    }
}

data class CsvImportParseResult(
  val credentials: List<Credential>,
  val skippedMalformedRows: Int,
)

data class CsvImportPreviewItem(
  val credential: Credential,
  val isDuplicate: Boolean,
)

data class CsvImportPreviewReport(
  val items: List<CsvImportPreviewItem>,
  val skippedMalformedRows: Int,
  val duplicateCount: Int,
  val newCount: Int,
)

sealed interface CsvImportParseUriResult {
  data class Success(val parseResult: CsvImportParseResult) : CsvImportParseUriResult
  data object VaultLocked : CsvImportParseUriResult
  data object EmptyOrInvalid : CsvImportParseUriResult
  data object IoFailure : CsvImportParseUriResult
}

sealed interface CsvImportApplyResult {
  data class Success(val importedCount: Int) : CsvImportApplyResult
  data object VaultLocked : CsvImportApplyResult
  data object ConfirmationRequired : CsvImportApplyResult
  data object EmptyOrInvalid : CsvImportApplyResult
  data object IoFailure : CsvImportApplyResult
}

object VaultCsvImporter {
  private const val MAX_CSV_BYTES = 10 * 1024 * 1024 // 10 MB safety limit

  fun parseCsvBytes(bytes: ByteArray): CsvImportParseResult {
    if (bytes.isEmpty() || bytes.size > MAX_CSV_BYTES) {
      return CsvImportParseResult(emptyList(), skippedMalformedRows = 0)
    }
    var text = bytes.toString(Charsets.UTF_8)
    if (text.startsWith("\uFEFF")) {
      text = text.substring(1)
    }
    if (text.isBlank()) {
      return CsvImportParseResult(emptyList(), skippedMalformedRows = 0)
    }

    val firstLine = text.lineSequence().firstOrNull().orEmpty()
    val delimiter =
      if (firstLine.contains(',') || !firstLine.contains(';')) ',' else ';'

    val rawRows = parseDelimitedRows(text, delimiter)
      .filter { row -> row.any { it.isNotBlank() } }
    if (rawRows.isEmpty()) {
      return CsvImportParseResult(emptyList(), skippedMalformedRows = 0)
    }

    val headerRow = rawRows.first().map { it.trim().lowercase(Locale.ROOT) }
    val hasRecognizedHeader =
      headerRow.any {
        it.contains("nome") ||
          it.contains("service") ||
          it.contains("title") ||
          it.contains("username") ||
          it.contains("password") ||
          it.contains("utente")
      }

    val dataRows: List<List<String>>
    val idxService: Int
    val idxUsername: Int
    val idxEmail: Int
    val idxPassword: Int
    val idxUrl: Int
    val idxCategory: Int
    val idxNotes: Int

    if (hasRecognizedHeader) {
      dataRows = rawRows.drop(1)
      idxService = findCol(headerRow, "nome applicazione", "applicazione", "servizio", "service", "title", "name")
      idxUsername = findCol(headerRow, "username", "utente", "user", "login")
      idxEmail = findCol(headerRow, "email", "e-mail", "mail")
      idxPassword = findCol(headerRow, "password", "pass", "pwd")
      idxUrl = findCol(headerRow, "url", "sito", "website", "uri", "link")
      idxCategory = findCol(headerRow, "categoria", "category", "gruppo", "group")
      idxNotes = findCol(headerRow, "note", "notes", "commento", "descrizione")
    } else {
      dataRows = rawRows
      idxService = 0
      idxUsername = 1
      idxEmail = 2
      idxPassword = 3
      idxUrl = 4
      idxCategory = 5
      idxNotes = 6
    }

    val dateLabel = SimpleDateFormat("dd MMM yyyy", Locale.ITALIAN).format(Date())
    val parsed = mutableListOf<Credential>()
    var skipped = 0

    for (row in dataRows) {
      val service = row.getOrNull(idxService)?.trim().orEmpty()
      val username = row.getOrNull(idxUsername)?.trim().orEmpty()
      val password = row.getOrNull(idxPassword).orEmpty()
      if (service.isBlank() || username.isBlank() || password.isEmpty()) {
        skipped++
        continue
      }
      val email = row.getOrNull(idxEmail)?.trim().orEmpty()
      val url = row.getOrNull(idxUrl)?.trim().orEmpty()
      val categoryRaw = row.getOrNull(idxCategory)?.trim().orEmpty()
      val notes = row.getOrNull(idxNotes).orEmpty()

      val category = parseCategory(categoryRaw)
      parsed.add(
        Credential(
          id = UUID.randomUUID().toString(),
          serviceName = service,
          username = username,
          email = email,
          password = password,
          website = url,
          notes = notes,
          category = category,
          iconType = defaultIconForCategory(category),
          iconSource = CredentialIconSource.BUILTIN,
          customIconPath = "",
          iconLabel = "",
          isFavorite = false,
          updatedLabel = dateLabel,
        )
      )
    }

    return CsvImportParseResult(credentials = parsed, skippedMalformedRows = skipped)
  }

  private fun parseDelimitedRows(input: String, delimiter: Char): List<List<String>> {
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
          delimiter -> {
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

  private fun findCol(headers: List<String>, vararg candidates: String): Int {
    candidates.forEach { candidate ->
      val exact = headers.indexOfFirst { it == candidate }
      if (exact >= 0) return exact
    }
    candidates.forEach { candidate ->
      val partial = headers.indexOfFirst { it.contains(candidate) }
      if (partial >= 0) return partial
    }
    return -1
  }

  private fun parseCategory(raw: String): CredentialCategory {
    if (raw.isBlank()) return CredentialCategory.PERSONAL
    return CredentialCategory.entries.firstOrNull {
      it.name.equals(raw, ignoreCase = true) || it.italianName.equals(raw, ignoreCase = true)
    } ?: CredentialCategory.PERSONAL
  }

  private fun defaultIconForCategory(category: CredentialCategory): ServiceIconType =
    when (category) {
      CredentialCategory.FINANCE -> ServiceIconType.BANK
      CredentialCategory.WORK -> ServiceIconType.CODE
      CredentialCategory.SOCIAL -> ServiceIconType.SOCIAL
      CredentialCategory.SHOPPING -> ServiceIconType.SHOP
      CredentialCategory.PERSONAL -> ServiceIconType.KEY
      CredentialCategory.OTHER -> ServiceIconType.CLOUD
    }
}

sealed interface CsvExportResult {
  data class Success(val count: Int) : CsvExportResult
  data object VaultLocked : CsvExportResult
  data object ConfirmationRequired : CsvExportResult
  data object NoCredentialsSelected : CsvExportResult
  data object IoFailure : CsvExportResult
}

sealed interface CsvPayloadResult {
  data class Ready(val bytes: ByteArray, val count: Int) : CsvPayloadResult
  data class Error(val error: CsvExportResult) : CsvPayloadResult
}

class VaultCsvExportManager(
  private val context: Context?,
  private val credentialRepository: CredentialRepository,
  private val sessionManager: VaultSessionManager,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
  suspend fun prepareCsvPayload(
    selectedIds: Set<String>?,
    userConfirmedPlaintextRisk: Boolean,
  ): CsvPayloadResult {
    if (!userConfirmedPlaintextRisk) {
      return CsvPayloadResult.Error(CsvExportResult.ConfirmationRequired)
    }
    if (sessionManager.gateState.value != VaultGateState.UNLOCKED) {
      return CsvPayloadResult.Error(CsvExportResult.VaultLocked)
    }
    val sessionKey = sessionManager.getMasterKeyCopy()
      ?: return CsvPayloadResult.Error(CsvExportResult.VaultLocked)
    VaultCryptoEngine.wipe(sessionKey)

    val snapshot = credentialRepository.getAllCredentialsSnapshot()
    val filtered =
      if (selectedIds == null) {
        snapshot
      } else {
        snapshot.filter { it.id in selectedIds }
      }.sortedBy { it.serviceName.lowercase() }

    if (filtered.isEmpty()) {
      return CsvPayloadResult.Error(CsvExportResult.NoCredentialsSelected)
    }

    val csvBytes = VaultCsvExporter.encodeCsv(filtered).toByteArray(Charsets.UTF_8)
    return CsvPayloadResult.Ready(bytes = csvBytes, count = filtered.size)
  }

  suspend fun exportToUri(
    uri: Uri,
    selectedIds: Set<String>?,
    userConfirmedPlaintextRisk: Boolean,
  ): CsvExportResult {
    val payload =
      when (val prepared = prepareCsvPayload(selectedIds, userConfirmedPlaintextRisk)) {
        is CsvPayloadResult.Error -> return prepared.error
        is CsvPayloadResult.Ready -> prepared
      }

    val resolver = context?.applicationContext?.contentResolver ?: return CsvExportResult.IoFailure
    val written =
      withContext(ioDispatcher) {
        runCatching {
          resolver.openOutputStream(uri)?.use { stream ->
            stream.write(payload.bytes)
            stream.flush()
          } ?: error("Null OutputStream")
          true
        }.getOrDefault(false)
      }
    VaultCryptoEngine.wipe(payload.bytes)

    return if (written) {
      CsvExportResult.Success(payload.count)
    } else {
      CsvExportResult.IoFailure
    }
  }

  suspend fun parseCsvFromUri(uri: Uri): CsvImportParseUriResult {
    if (sessionManager.gateState.value != VaultGateState.UNLOCKED) {
      return CsvImportParseUriResult.VaultLocked
    }
    val resolver = context?.applicationContext?.contentResolver ?: return CsvImportParseUriResult.IoFailure
    val bytes =
      withContext(ioDispatcher) {
        runCatching {
          resolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()
      } ?: return CsvImportParseUriResult.IoFailure

    val parsed = VaultCsvImporter.parseCsvBytes(bytes)
    VaultCryptoEngine.wipe(bytes)
    return if (parsed.credentials.isEmpty()) {
      CsvImportParseUriResult.EmptyOrInvalid
    } else {
      CsvImportParseUriResult.Success(parsed)
    }
  }

  suspend fun buildCsvImportPreview(parseResult: CsvImportParseResult): CsvImportPreviewReport {
    val existing = credentialRepository.getAllCredentialsSnapshot()
    val items =
      parseResult.credentials.map { cred ->
        CsvImportPreviewItem(
          credential = cred,
          isDuplicate = CredentialDuplicateResolver.isDuplicate(cred, existing),
        )
      }
    val dupCount = items.count { it.isDuplicate }
    return CsvImportPreviewReport(
      items = items,
      skippedMalformedRows = parseResult.skippedMalformedRows,
      duplicateCount = dupCount,
      newCount = items.size - dupCount,
    )
  }

  suspend fun applyCsvImport(
    items: List<Credential>,
    mergeMode: RestoreMergeMode,
    userConfirmedInsecureFormat: Boolean,
  ): CsvImportApplyResult {
    if (!userConfirmedInsecureFormat) {
      return CsvImportApplyResult.ConfirmationRequired
    }
    if (sessionManager.gateState.value != VaultGateState.UNLOCKED) {
      return CsvImportApplyResult.VaultLocked
    }
    val sessionKey = sessionManager.getMasterKeyCopy()
      ?: return CsvImportApplyResult.VaultLocked
    VaultCryptoEngine.wipe(sessionKey)

    if (items.isEmpty()) {
      return CsvImportApplyResult.EmptyOrInvalid
    }

    return try {
      val existing = credentialRepository.getAllCredentialsSnapshot()
      val resolved = mutableListOf<Credential>()
      for (item in items) {
        val matched = CredentialDuplicateResolver.findMatchingExisting(item, existing)
        if (mergeMode == RestoreMergeMode.ADD_SKIP_DUPLICATES && matched != null) {
          continue
        }
        val targetId =
          when {
            mergeMode == RestoreMergeMode.ADD_OVERWRITE_DUPLICATES && matched != null -> matched.id
            else -> item.id
          }
        resolved.add(item.copy(id = targetId))
      }

      when (mergeMode) {
        RestoreMergeMode.REPLACE_ALL -> credentialRepository.replaceAllCredentials(resolved)
        RestoreMergeMode.ADD_SKIP_DUPLICATES,
        RestoreMergeMode.ADD_OVERWRITE_DUPLICATES -> credentialRepository.mergeCredentials(resolved)
      }
      CsvImportApplyResult.Success(resolved.size)
    } catch (_: Throwable) {
      CsvImportApplyResult.IoFailure
    }
  }
}
