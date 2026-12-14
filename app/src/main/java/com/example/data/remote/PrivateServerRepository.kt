package com.example.data.remote

import com.example.data.local.PrivateBackupServerDao
import com.example.data.local.PrivateBackupServerEntity
import com.example.data.security.VaultCryptoEngine
import com.example.data.security.VaultGateState
import com.example.data.security.VaultSessionManager
import com.example.data.security.WrappedKeyBlob
import com.example.model.PrivateBackupServer
import com.example.model.PrivateServerType
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

interface PrivateServerRepository {
  val servers: Flow<List<PrivateBackupServer>>
  suspend fun getServer(id: String): PrivateBackupServer?
  suspend fun getAllServersSnapshot(): List<PrivateBackupServer>
  suspend fun saveServer(server: PrivateBackupServer): PrivateBackupServer
  suspend fun markUploadSuccess(id: String, fileName: String, uploadedAtMillis: Long)
  suspend fun deleteServer(id: String)
  suspend fun wipeAllServers()
}

@JsonClass(generateAdapter = true)
internal data class PrivateServerPayloadDto(
  val name: String,
  val type: String = PrivateServerType.NEXTCLOUD.name,
  val serverUrl: String,
  val username: String = "",
  val password: String = "",
  val remoteFolder: String = "CassaForte",
  val lastUploadedAtMillis: Long = 0L,
  val lastUploadedFileName: String = "",
  val createdAtMillis: Long = 0L,
  val updatedAtMillis: Long = 0L,
)

internal object PrivateServerPayloadCodec {
  private val moshi: Moshi = Moshi.Builder().build()
  private val adapter = moshi.adapter(PrivateServerPayloadDto::class.java)

  fun serialize(server: PrivateBackupServer): String =
    adapter.toJson(
      PrivateServerPayloadDto(
        name = server.name,
        type = server.type.name,
        serverUrl = server.serverUrl,
        username = server.username,
        password = server.password,
        remoteFolder = server.remoteFolder,
        lastUploadedAtMillis = server.lastUploadedAtMillis,
        lastUploadedFileName = server.lastUploadedFileName,
        createdAtMillis = server.createdAtMillis,
        updatedAtMillis = server.updatedAtMillis,
      )
    )

  fun deserialize(id: String, json: String): PrivateBackupServer? {
    val dto = runCatching { adapter.fromJson(json) }.getOrNull() ?: return null
    val parsedType =
      PrivateServerType.entries.firstOrNull { it.name == dto.type } ?: PrivateServerType.NEXTCLOUD
    return PrivateBackupServer(
      id = id,
      name = dto.name,
      type = parsedType,
      serverUrl = dto.serverUrl,
      username = dto.username,
      password = dto.password,
      remoteFolder = dto.remoteFolder,
      lastUploadedAtMillis = dto.lastUploadedAtMillis,
      lastUploadedFileName = dto.lastUploadedFileName,
      createdAtMillis = dto.createdAtMillis,
      updatedAtMillis = dto.updatedAtMillis,
    )
  }
}

class RoomPrivateServerRepository(
  private val dao: PrivateBackupServerDao,
  private val sessionManager: VaultSessionManager,
  private val cryptoDispatcher: CoroutineDispatcher = Dispatchers.Default,
  private val clock: () -> Long = { System.currentTimeMillis() },
) : PrivateServerRepository {
  private val writeMutex = Mutex()

  override val servers: Flow<List<PrivateBackupServer>> =
    combine(dao.observeAllRaw(), sessionManager.gateState) { entities, gateState ->
      if (gateState != VaultGateState.UNLOCKED) {
        emptyList()
      } else {
        decryptEntities(entities)
      }
    }

  override suspend fun getServer(id: String): PrivateBackupServer? {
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

  override suspend fun getAllServersSnapshot(): List<PrivateBackupServer> {
    if (sessionManager.gateState.value != VaultGateState.UNLOCKED) return emptyList()
    return decryptEntities(dao.getAllRaw())
  }

  override suspend fun saveServer(server: PrivateBackupServer): PrivateBackupServer {
    val now = clock()
    val normalizedId = server.id.ifBlank { UUID.randomUUID().toString() }
    val existing = getServer(normalizedId)
    val prepared =
      server.copy(
        id = normalizedId,
        name = server.name.trim(),
        serverUrl = server.serverUrl.trim().trimEnd('/'),
        username = server.username.trim(),
        remoteFolder = PrivateServerUrlValidator.sanitizeRemoteFolder(server.remoteFolder),
        lastUploadedAtMillis =
          if (server.lastUploadedAtMillis > 0L) server.lastUploadedAtMillis
          else existing?.lastUploadedAtMillis ?: 0L,
        lastUploadedFileName =
          server.lastUploadedFileName.ifBlank { existing?.lastUploadedFileName.orEmpty() },
        createdAtMillis = existing?.createdAtMillis?.takeIf { it > 0L } ?: now,
        updatedAtMillis = now,
      )

    val masterKey = sessionManager.getMasterKeyCopy() ?: return prepared
    withContext(cryptoDispatcher) {
      try {
        writeMutex.withLock {
          dao.upsert(encryptServer(prepared, masterKey))
        }
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }
    return prepared
  }

  override suspend fun markUploadSuccess(id: String, fileName: String, uploadedAtMillis: Long) {
    val masterKey = sessionManager.getMasterKeyCopy() ?: return
    withContext(cryptoDispatcher) {
      try {
        writeMutex.withLock {
          val entity = dao.getByIdRaw(id) ?: return@withLock
          val current = decryptSingle(entity, masterKey) ?: return@withLock
          val updated =
            current.copy(
              lastUploadedAtMillis = uploadedAtMillis,
              lastUploadedFileName = fileName,
              updatedAtMillis = uploadedAtMillis,
            )
          dao.upsert(encryptServer(updated, masterKey))
        }
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }
  }

  override suspend fun deleteServer(id: String) {
    writeMutex.withLock {
      dao.deleteById(id)
    }
  }

  override suspend fun wipeAllServers() {
    writeMutex.withLock {
      dao.deleteAll()
    }
  }

  private suspend fun decryptEntities(
    entities: List<PrivateBackupServerEntity>,
  ): List<PrivateBackupServer> {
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

  private fun decryptSingle(
    entity: PrivateBackupServerEntity,
    masterKey: ByteArray,
  ): PrivateBackupServer? {
    if (!entity.isEncrypted || entity.encryptedPayload.isBlank() || entity.payloadIv.isBlank()) {
      return null
    }
    val json =
      VaultCryptoEngine.decryptUtf8(
        wrapped = WrappedKeyBlob(ciphertextHex = entity.encryptedPayload, ivHex = entity.payloadIv),
        key = masterKey,
        aad = "$AAD_PREFIX${entity.id}",
      ) ?: return null
    return PrivateServerPayloadCodec.deserialize(id = entity.id, json = json)
  }

  private fun encryptServer(
    server: PrivateBackupServer,
    masterKey: ByteArray,
  ): PrivateBackupServerEntity {
    val json = PrivateServerPayloadCodec.serialize(server)
    val encrypted =
      VaultCryptoEngine.encryptUtf8(
        plaintext = json,
        key = masterKey,
        aad = "$AAD_PREFIX${server.id}",
      )
    return PrivateBackupServerEntity(
      id = server.id,
      encryptedPayload = encrypted.ciphertextHex,
      payloadIv = encrypted.ivHex,
      isEncrypted = true,
    )
  }

  private companion object {
    const val AAD_PREFIX = "private_server:"
  }
}

class InMemoryPrivateServerRepository(
  initialItems: List<PrivateBackupServer> = emptyList(),
  private val clock: () -> Long = { System.currentTimeMillis() },
) : PrivateServerRepository {
  private val _servers = MutableStateFlow(initialItems.sortedBy { it.name.lowercase() })
  override val servers: Flow<List<PrivateBackupServer>> = _servers.asStateFlow()

  override suspend fun getServer(id: String): PrivateBackupServer? =
    _servers.value.firstOrNull { it.id == id }

  override suspend fun getAllServersSnapshot(): List<PrivateBackupServer> = _servers.value

  override suspend fun saveServer(server: PrivateBackupServer): PrivateBackupServer {
    val now = clock()
    val id = server.id.ifBlank { UUID.randomUUID().toString() }
    val existing = _servers.value.firstOrNull { it.id == id }
    val prepared =
      server.copy(
        id = id,
        name = server.name.trim(),
        serverUrl = server.serverUrl.trim().trimEnd('/'),
        username = server.username.trim(),
        remoteFolder = PrivateServerUrlValidator.sanitizeRemoteFolder(server.remoteFolder),
        lastUploadedAtMillis =
          if (server.lastUploadedAtMillis > 0L) server.lastUploadedAtMillis
          else existing?.lastUploadedAtMillis ?: 0L,
        lastUploadedFileName =
          server.lastUploadedFileName.ifBlank { existing?.lastUploadedFileName.orEmpty() },
        createdAtMillis = existing?.createdAtMillis?.takeIf { it > 0L } ?: now,
        updatedAtMillis = now,
      )
    _servers.update { current ->
      val next =
        if (current.any { it.id == id }) current.map { if (it.id == id) prepared else it }
        else current + prepared
      next.sortedBy { it.name.lowercase() }
    }
    return prepared
  }

  override suspend fun markUploadSuccess(id: String, fileName: String, uploadedAtMillis: Long) {
    _servers.update { current ->
      current.map { item ->
        if (item.id == id) {
          item.copy(
            lastUploadedAtMillis = uploadedAtMillis,
            lastUploadedFileName = fileName,
            updatedAtMillis = uploadedAtMillis,
          )
        } else {
          item
        }
      }
    }
  }

  override suspend fun deleteServer(id: String) {
    _servers.update { current -> current.filterNot { it.id == id } }
  }

  override suspend fun wipeAllServers() {
    _servers.value = emptyList()
  }
}
