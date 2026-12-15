package com.example.data.documents

import com.example.data.local.VaultDocumentDao
import com.example.data.local.VaultDocumentEntity
import com.example.data.security.VaultCryptoEngine
import com.example.data.security.VaultGateState
import com.example.data.security.VaultSessionManager
import com.example.data.security.WrappedKeyBlob
import com.example.model.DocumentType
import com.example.model.VaultDocument
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

interface DocumentRepository {
  val documents: Flow<List<VaultDocument>>
  fun observeDocument(id: String): Flow<VaultDocument?>
  suspend fun getDocument(id: String): VaultDocument?
  suspend fun getAllDocumentsSnapshot(): List<VaultDocument>
  suspend fun saveDocument(document: VaultDocument)
  suspend fun deleteDocument(id: String)
  suspend fun replaceAllDocuments(items: List<VaultDocument>)
  suspend fun mergeDocuments(items: List<VaultDocument>)
  suspend fun wipeAllDocuments()
}

@JsonClass(generateAdapter = true)
internal data class VaultDocumentPayloadDto(
  val name: String,
  val type: String = DocumentType.IDENTITY_CARD.name,
  val customTypeName: String = "",
  val holderName: String = "",
  val documentNumber: String = "",
  val issueDateMillis: Long? = null,
  val expiryDateMillis: Long? = null,
  val issuingAuthority: String = "",
  val frontImagePath: String = "",
  val backImagePath: String = "",
  val pdfPath: String = "",
  val pdfFileName: String = "",
  val notes: String = "",
  val notifyOneMonthBefore: Boolean = false,
  val createdAtMillis: Long = 0L,
  val updatedAtMillis: Long = 0L,
)

internal object DocumentPayloadCodec {
  private val moshi: Moshi = Moshi.Builder().build()
  private val adapter = moshi.adapter(VaultDocumentPayloadDto::class.java)

  fun serialize(document: VaultDocument): String =
    adapter.toJson(
      VaultDocumentPayloadDto(
        name = document.name,
        type = document.type.name,
        customTypeName = document.customTypeName,
        holderName = document.holderName,
        documentNumber = document.documentNumber,
        issueDateMillis = document.issueDateMillis,
        expiryDateMillis = document.expiryDateMillis,
        issuingAuthority = document.issuingAuthority,
        frontImagePath = document.frontImagePath,
        backImagePath = document.backImagePath,
        pdfPath = document.pdfPath,
        pdfFileName = document.pdfFileName,
        notes = document.notes,
        notifyOneMonthBefore = document.notifyOneMonthBefore,
        createdAtMillis = document.createdAtMillis,
        updatedAtMillis = document.updatedAtMillis,
      )
    )

  fun deserialize(id: String, json: String): VaultDocument? {
    val dto = runCatching { adapter.fromJson(json) }.getOrNull() ?: return null
    val parsedType =
      DocumentType.entries.firstOrNull { it.name == dto.type } ?: DocumentType.CUSTOM
    return VaultDocument(
      id = id,
      name = dto.name,
      type = parsedType,
      customTypeName = dto.customTypeName,
      holderName = dto.holderName,
      documentNumber = dto.documentNumber,
      issueDateMillis = dto.issueDateMillis,
      expiryDateMillis = dto.expiryDateMillis,
      issuingAuthority = dto.issuingAuthority,
      frontImagePath = dto.frontImagePath,
      backImagePath = dto.backImagePath,
      pdfPath = dto.pdfPath,
      pdfFileName = dto.pdfFileName,
      notes = dto.notes,
      notifyOneMonthBefore = dto.notifyOneMonthBefore,
      createdAtMillis = dto.createdAtMillis,
      updatedAtMillis = dto.updatedAtMillis,
    )
  }
}

class RoomDocumentRepository(
  private val dao: VaultDocumentDao,
  private val sessionManager: VaultSessionManager,
  private val fileStorage: DocumentFileStorage? = null,
  private val cryptoDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : DocumentRepository {
  private val writeMutex = Mutex()

  override val documents: Flow<List<VaultDocument>> =
    combine(dao.observeAllRaw(), sessionManager.gateState) { entities, gateState ->
      if (gateState != VaultGateState.UNLOCKED) {
        emptyList()
      } else {
        decryptEntities(entities)
      }
    }

  override fun observeDocument(id: String): Flow<VaultDocument?> =
    combine(dao.observeByIdRaw(id), sessionManager.gateState) { entity, gateState ->
      if (gateState != VaultGateState.UNLOCKED || entity == null) {
        null
      } else {
        val masterKey = sessionManager.getMasterKeyCopy() ?: return@combine null
        withContext(cryptoDispatcher) {
          try {
            decryptSingle(entity, masterKey)
          } finally {
            VaultCryptoEngine.wipe(masterKey)
          }
        }
      }
    }

  override suspend fun getDocument(id: String): VaultDocument? {
    if (sessionManager.gateState.value != VaultGateState.UNLOCKED) return null
    val entity = dao.getByIdRaw(id) ?: return null
    val masterKey = sessionManager.getMasterKeyCopy() ?: return null
    return withContext(cryptoDispatcher) {
      try {
        decryptSingle(entity, masterKey)
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }
  }

  override suspend fun getAllDocumentsSnapshot(): List<VaultDocument> {
    if (sessionManager.gateState.value != VaultGateState.UNLOCKED) return emptyList()
    return decryptEntities(dao.getAllRaw())
  }

  override suspend fun saveDocument(document: VaultDocument) {
    val masterKey = sessionManager.getMasterKeyCopy() ?: return
    withContext(cryptoDispatcher) {
      try {
        writeMutex.withLock {
          val normalized =
            if (document.id.isBlank()) document.copy(id = UUID.randomUUID().toString())
            else document
          val previous = dao.getByIdRaw(normalized.id)?.let { decryptSingle(it, masterKey) }
          dao.upsert(encryptDocument(normalized, masterKey))
          if (previous != null) {
            val kept =
              setOf(
                normalized.frontImagePath,
                normalized.backImagePath,
                normalized.pdfPath,
              ).filter { it.isNotBlank() }.toSet()
            listOf(previous.frontImagePath, previous.backImagePath, previous.pdfPath)
              .filter { it.isNotBlank() && it !in kept }
              .forEach { stalePath ->
                fileStorage?.deleteAttachment(stalePath)
              }
          }
        }
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }
  }

  override suspend fun deleteDocument(id: String) {
    val existing = getDocument(id)
    writeMutex.withLock {
      dao.deleteById(id)
    }
    if (existing != null) {
      listOf(existing.frontImagePath, existing.backImagePath, existing.pdfPath)
        .filter { it.isNotBlank() }
        .forEach { fileStorage?.deleteAttachment(it) }
    }
  }

  override suspend fun replaceAllDocuments(items: List<VaultDocument>) {
    val masterKey = sessionManager.getMasterKeyCopy() ?: return
    withContext(cryptoDispatcher) {
      try {
        writeMutex.withLock {
          val existing = dao.getAllRaw().mapNotNull { decryptSingle(it, masterKey) }
          val encrypted =
            items.map { item ->
              val withId =
                if (item.id.isBlank()) item.copy(id = UUID.randomUUID().toString()) else item
              encryptDocument(withId, masterKey)
            }
          dao.replaceAllTransaction(encrypted)
          val kept =
            items
              .flatMap { listOf(it.frontImagePath, it.backImagePath, it.pdfPath) }
              .filter { it.isNotBlank() }
              .toSet()
          existing
            .flatMap { listOf(it.frontImagePath, it.backImagePath, it.pdfPath) }
            .filter { it.isNotBlank() && it !in kept }
            .forEach { fileStorage?.deleteAttachment(it) }
        }
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }
  }

  override suspend fun mergeDocuments(items: List<VaultDocument>) {
    val masterKey = sessionManager.getMasterKeyCopy() ?: return
    withContext(cryptoDispatcher) {
      try {
        writeMutex.withLock {
          val existingById =
            dao.getAllRaw().mapNotNull { decryptSingle(it, masterKey) }.associateBy { it.id }
          val encrypted =
            items.map { item ->
              val withId =
                if (item.id.isBlank()) item.copy(id = UUID.randomUUID().toString()) else item
              encryptDocument(withId, masterKey)
            }
          if (encrypted.isNotEmpty()) {
            dao.upsertAll(encrypted)
            items.forEach { incoming ->
              val prev = existingById[incoming.id] ?: return@forEach
              val kept =
                setOf(incoming.frontImagePath, incoming.backImagePath, incoming.pdfPath)
                  .filter { it.isNotBlank() }
                  .toSet()
              listOf(prev.frontImagePath, prev.backImagePath, prev.pdfPath)
                .filter { it.isNotBlank() && it !in kept }
                .forEach { fileStorage?.deleteAttachment(it) }
            }
          }
        }
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }
  }

  override suspend fun wipeAllDocuments() {
    writeMutex.withLock {
      fileStorage?.wipeAllAttachments()
      dao.deleteAll()
    }
  }

  private suspend fun decryptEntities(entities: List<VaultDocumentEntity>): List<VaultDocument> {
    val masterKey = sessionManager.getMasterKeyCopy() ?: return emptyList()
    return withContext(cryptoDispatcher) {
      try {
        entities
          .mapNotNull { decryptSingle(it, masterKey) }
          .sortedBy { it.name.lowercase() }
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }
  }

  private fun decryptSingle(entity: VaultDocumentEntity, masterKey: ByteArray): VaultDocument? {
    if (!entity.isEncrypted || entity.encryptedPayload.isBlank() || entity.payloadIv.isBlank()) {
      return null
    }
    val json =
      VaultCryptoEngine.decryptUtf8(
        wrapped = WrappedKeyBlob(ciphertextHex = entity.encryptedPayload, ivHex = entity.payloadIv),
        key = masterKey,
        aad = "$AAD_PREFIX${entity.id}",
      ) ?: return null
    return DocumentPayloadCodec.deserialize(id = entity.id, json = json)
  }

  private fun encryptDocument(document: VaultDocument, masterKey: ByteArray): VaultDocumentEntity {
    val json = DocumentPayloadCodec.serialize(document)
    val encrypted =
      VaultCryptoEngine.encryptUtf8(
        plaintext = json,
        key = masterKey,
        aad = "$AAD_PREFIX${document.id}",
      )
    return VaultDocumentEntity(
      id = document.id,
      encryptedPayload = encrypted.ciphertextHex,
      payloadIv = encrypted.ivHex,
      isEncrypted = true,
    )
  }

  private companion object {
    const val AAD_PREFIX = "document:"
  }
}

class InMemoryDocumentRepository(
  initialItems: List<VaultDocument> = emptyList(),
) : DocumentRepository {
  private val _documents = MutableStateFlow(initialItems.sortedBy { it.name.lowercase() })
  override val documents: Flow<List<VaultDocument>> = _documents.asStateFlow()

  override fun observeDocument(id: String): Flow<VaultDocument?> =
    _documents.map { list -> list.firstOrNull { it.id == id } }

  override suspend fun getDocument(id: String): VaultDocument? =
    _documents.value.firstOrNull { it.id == id }

  override suspend fun getAllDocumentsSnapshot(): List<VaultDocument> = _documents.value

  override suspend fun saveDocument(document: VaultDocument) {
    val withId = if (document.id.isBlank()) document.copy(id = UUID.randomUUID().toString()) else document
    _documents.update { current ->
      val next =
        if (current.any { it.id == withId.id }) {
          current.map { if (it.id == withId.id) withId else it }
        } else {
          current + withId
        }
      next.sortedBy { it.name.lowercase() }
    }
  }

  override suspend fun deleteDocument(id: String) {
    _documents.update { current -> current.filterNot { it.id == id } }
  }

  override suspend fun replaceAllDocuments(items: List<VaultDocument>) {
    _documents.value = items.sortedBy { it.name.lowercase() }
  }

  override suspend fun mergeDocuments(items: List<VaultDocument>) {
    _documents.update { current ->
      val byId = current.associateBy { it.id }.toMutableMap()
      items.forEach { byId[it.id] = it }
      byId.values.sortedBy { it.name.lowercase() }
    }
  }

  override suspend fun wipeAllDocuments() {
    _documents.value = emptyList()
  }
}
