package com.example.data.wallet

import com.example.data.icons.IconStorageManager
import com.example.data.local.WalletCardDao
import com.example.data.local.WalletCardEntity
import com.example.data.security.VaultCryptoEngine
import com.example.data.security.VaultGateState
import com.example.data.security.VaultSessionManager
import com.example.data.security.WrappedKeyBlob
import com.example.model.WalletCard
import com.example.model.WalletCategory
import com.example.model.WalletCodeFormat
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

interface WalletRepository {
  val cards: Flow<List<WalletCard>>
  fun observeCard(id: String): Flow<WalletCard?>
  suspend fun getCard(id: String): WalletCard?
  suspend fun getAllCardsSnapshot(): List<WalletCard>
  suspend fun saveCard(card: WalletCard)
  suspend fun toggleFavorite(id: String)
  suspend fun deleteCard(id: String)
  suspend fun replaceAllCards(items: List<WalletCard>)
  suspend fun mergeCards(items: List<WalletCard>)
  suspend fun wipeAllCards()
}

@JsonClass(generateAdapter = true)
internal data class WalletCardPayloadDto(
  val storeName: String,
  val cardName: String = "",
  val category: String = WalletCategory.SUPERMARKET.name,
  val cardNumber: String = "",
  val barcodeValue: String = "",
  val barcodeFormat: String = WalletCodeFormat.EAN_13.name,
  val qrCodeValue: String = "",
  val logoPath: String = "",
  val notes: String = "",
  val isFavorite: Boolean = false,
  val updatedAtMillis: Long = 0L,
  val updatedLabel: String = "Oggi",
)

internal object WalletPayloadCodec {
  private val moshi: Moshi = Moshi.Builder().build()
  private val adapter = moshi.adapter(WalletCardPayloadDto::class.java)

  fun serialize(card: WalletCard): String =
    adapter.toJson(
      WalletCardPayloadDto(
        storeName = card.storeName,
        cardName = card.cardName,
        category = card.category.name,
        cardNumber = card.cardNumber,
        barcodeValue = card.barcodeValue,
        barcodeFormat = card.barcodeFormat.name,
        qrCodeValue = card.qrCodeValue,
        logoPath = card.logoPath,
        notes = card.notes,
        isFavorite = card.isFavorite,
        updatedAtMillis = card.updatedAtMillis,
        updatedLabel = card.updatedLabel,
      )
    )

  fun deserialize(id: String, json: String): WalletCard? {
    val dto = runCatching { adapter.fromJson(json) }.getOrNull() ?: return null
    val parsedCategory =
      WalletCategory.entries.firstOrNull { it.name == dto.category } ?: WalletCategory.OTHER
    val parsedFormat =
      WalletCodeFormat.entries.firstOrNull { it.name == dto.barcodeFormat && !it.isQr }
        ?: WalletCodeFormat.CODE_128
    return WalletCard(
      id = id,
      storeName = dto.storeName,
      cardName = dto.cardName,
      category = parsedCategory,
      cardNumber = dto.cardNumber,
      barcodeValue = dto.barcodeValue,
      barcodeFormat = parsedFormat,
      qrCodeValue = dto.qrCodeValue,
      logoPath = dto.logoPath,
      notes = dto.notes,
      isFavorite = dto.isFavorite,
      updatedAtMillis = dto.updatedAtMillis,
      updatedLabel = dto.updatedLabel.ifBlank { "Oggi" },
    )
  }
}

class RoomWalletRepository(
  private val dao: WalletCardDao,
  private val sessionManager: VaultSessionManager,
  private val iconStorageManager: IconStorageManager? = null,
  private val cryptoDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : WalletRepository {
  private val writeMutex = Mutex()

  override val cards: Flow<List<WalletCard>> =
    combine(dao.observeAllRaw(), sessionManager.gateState) { entities, gateState ->
      if (gateState != VaultGateState.UNLOCKED) {
        emptyList()
      } else {
        decryptEntities(entities)
      }
    }

  override fun observeCard(id: String): Flow<WalletCard?> =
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

  override suspend fun getCard(id: String): WalletCard? {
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

  override suspend fun getAllCardsSnapshot(): List<WalletCard> {
    if (sessionManager.gateState.value != VaultGateState.UNLOCKED) return emptyList()
    return decryptEntities(dao.getAllRaw())
  }

  override suspend fun saveCard(card: WalletCard) {
    val masterKey = sessionManager.getMasterKeyCopy() ?: return
    withContext(cryptoDispatcher) {
      try {
        writeMutex.withLock {
          val normalized =
            if (card.id.isBlank()) card.copy(id = UUID.randomUUID().toString()) else card
          val previous =
            dao.getByIdRaw(normalized.id)?.let { decryptSingle(it, masterKey) }
          dao.upsert(encryptCard(normalized, masterKey))
          if (
            previous != null &&
              previous.logoPath.isNotBlank() &&
              previous.logoPath != normalized.logoPath
          ) {
            iconStorageManager?.deleteIconFile(previous.logoPath)
          }
        }
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }
  }

  override suspend fun toggleFavorite(id: String) {
    val masterKey = sessionManager.getMasterKeyCopy() ?: return
    withContext(cryptoDispatcher) {
      try {
        writeMutex.withLock {
          val entity = dao.getByIdRaw(id) ?: return@withLock
          val current = decryptSingle(entity, masterKey) ?: return@withLock
          val updated = current.copy(isFavorite = !current.isFavorite)
          dao.upsert(encryptCard(updated, masterKey))
        }
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }
  }

  override suspend fun deleteCard(id: String) {
    val existing = getCard(id)
    writeMutex.withLock {
      dao.deleteById(id)
    }
    if (existing != null && existing.logoPath.isNotBlank()) {
      iconStorageManager?.deleteIconFile(existing.logoPath)
    }
  }

  override suspend fun replaceAllCards(items: List<WalletCard>) {
    val masterKey = sessionManager.getMasterKeyCopy() ?: return
    withContext(cryptoDispatcher) {
      try {
        writeMutex.withLock {
          val existing = dao.getAllRaw().mapNotNull { decryptSingle(it, masterKey) }
          val encrypted =
            items.map { item ->
              val withId = if (item.id.isBlank()) item.copy(id = UUID.randomUUID().toString()) else item
              encryptCard(withId, masterKey)
            }
          dao.replaceAllTransaction(encrypted)
          val keptLogos = items.mapNotNull { it.logoPath.takeIf { p -> p.isNotBlank() } }.toSet()
          existing.forEach { old ->
            if (old.logoPath.isNotBlank() && old.logoPath !in keptLogos) {
              iconStorageManager?.deleteIconFile(old.logoPath)
            }
          }
        }
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }
  }

  override suspend fun mergeCards(items: List<WalletCard>) {
    val masterKey = sessionManager.getMasterKeyCopy() ?: return
    withContext(cryptoDispatcher) {
      try {
        writeMutex.withLock {
          val encrypted =
            items.map { item ->
              val withId = if (item.id.isBlank()) item.copy(id = UUID.randomUUID().toString()) else item
              encryptCard(withId, masterKey)
            }
          if (encrypted.isNotEmpty()) {
            dao.upsertAll(encrypted)
          }
        }
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }
  }

  override suspend fun wipeAllCards() {
    writeMutex.withLock {
      val masterKey = sessionManager.getMasterKeyCopy()
      if (masterKey != null) {
        try {
          dao.getAllRaw().forEach { entity ->
            decryptSingle(entity, masterKey)?.logoPath?.takeIf { it.isNotBlank() }?.let {
              iconStorageManager?.deleteIconFile(it)
            }
          }
        } finally {
          VaultCryptoEngine.wipe(masterKey)
        }
      }
      dao.deleteAll()
    }
  }

  private suspend fun decryptEntities(entities: List<WalletCardEntity>): List<WalletCard> {
    val masterKey = sessionManager.getMasterKeyCopy() ?: return emptyList()
    return withContext(cryptoDispatcher) {
      try {
        entities
          .mapNotNull { entity -> decryptSingle(entity, masterKey) }
          .sortedBy { it.storeName.lowercase() }
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }
  }

  private fun decryptSingle(entity: WalletCardEntity, masterKey: ByteArray): WalletCard? {
    if (!entity.isEncrypted || entity.encryptedPayload.isBlank() || entity.payloadIv.isBlank()) {
      return null
    }
    val json =
      VaultCryptoEngine.decryptUtf8(
        wrapped = WrappedKeyBlob(ciphertextHex = entity.encryptedPayload, ivHex = entity.payloadIv),
        key = masterKey,
        aad = "$AAD_PREFIX${entity.id}",
      ) ?: return null
    return WalletPayloadCodec.deserialize(id = entity.id, json = json)
  }

  private fun encryptCard(card: WalletCard, masterKey: ByteArray): WalletCardEntity {
    val json = WalletPayloadCodec.serialize(card)
    val encrypted =
      VaultCryptoEngine.encryptUtf8(
        plaintext = json,
        key = masterKey,
        aad = "$AAD_PREFIX${card.id}",
      )
    return WalletCardEntity(
      id = card.id,
      encryptedPayload = encrypted.ciphertextHex,
      payloadIv = encrypted.ivHex,
      isEncrypted = true,
    )
  }

  private companion object {
    const val AAD_PREFIX = "wallet:"
  }
}

class InMemoryWalletRepository(
  initialItems: List<WalletCard> = emptyList(),
) : WalletRepository {
  private val _cards = MutableStateFlow(initialItems.sortedBy { it.storeName.lowercase() })
  override val cards: Flow<List<WalletCard>> = _cards.asStateFlow()

  override fun observeCard(id: String): Flow<WalletCard?> =
    _cards.map { list -> list.firstOrNull { it.id == id } }

  override suspend fun getCard(id: String): WalletCard? =
    _cards.value.firstOrNull { it.id == id }

  override suspend fun getAllCardsSnapshot(): List<WalletCard> = _cards.value

  override suspend fun saveCard(card: WalletCard) {
    val withId = if (card.id.isBlank()) card.copy(id = UUID.randomUUID().toString()) else card
    _cards.update { current ->
      val next =
        if (current.any { it.id == withId.id }) {
          current.map { if (it.id == withId.id) withId else it }
        } else {
          current + withId
        }
      next.sortedBy { it.storeName.lowercase() }
    }
  }

  override suspend fun toggleFavorite(id: String) {
    _cards.update { current ->
      current.map { item -> if (item.id == id) item.copy(isFavorite = !item.isFavorite) else item }
    }
  }

  override suspend fun deleteCard(id: String) {
    _cards.update { current -> current.filterNot { it.id == id } }
  }

  override suspend fun replaceAllCards(items: List<WalletCard>) {
    _cards.value = items.sortedBy { it.storeName.lowercase() }
  }

  override suspend fun mergeCards(items: List<WalletCard>) {
    _cards.update { current ->
      val byId = current.associateBy { it.id }.toMutableMap()
      items.forEach { byId[it.id] = it }
      byId.values.sortedBy { it.storeName.lowercase() }
    }
  }

  override suspend fun wipeAllCards() {
    _cards.value = emptyList()
  }
}
