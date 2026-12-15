package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.icons.IconStorageManager
import com.example.data.local.CredentialDao
import com.example.data.local.CredentialEntity
import com.example.data.security.VaultCryptoEngine
import com.example.data.security.VaultGateState
import com.example.data.security.VaultPayloadCodec
import com.example.data.security.VaultSessionManager
import com.example.data.security.WrappedKeyBlob
import com.example.BuildConfig
import com.example.model.Credential
import com.example.model.CredentialCategory
import com.example.model.CustomThemePalette
import com.example.model.SavedCustomTheme
import com.example.model.SavedCustomThemeListDto
import com.example.model.ServiceIconType
import com.example.model.ThemeColorSlot
import com.example.model.ThemePreference
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

interface CredentialRepository {
  val credentials: Flow<List<Credential>>
  fun observeCredential(id: String): Flow<Credential?>
  suspend fun getCredential(id: String): Credential?
  suspend fun getAllCredentialsSnapshot(): List<Credential>
  suspend fun saveCredential(credential: Credential)
  suspend fun toggleFavorite(id: String)
  suspend fun deleteCredential(id: String)
  suspend fun replaceAllCredentials(items: List<Credential>)
  suspend fun mergeCredentials(items: List<Credential>)
  suspend fun wipeAllData()
}

interface AppPreferencesRepository {
  val themePreference: StateFlow<ThemePreference>
  val dynamicColorEnabled: StateFlow<Boolean>
  val lightPalette: StateFlow<CustomThemePalette>
  val darkPalette: StateFlow<CustomThemePalette>
  val savedCustomThemes: StateFlow<List<SavedCustomTheme>>
  val clipboardAutoClearEnabled: StateFlow<Boolean>
  val githubRepositorySlug: StateFlow<String>

  fun setThemePreference(preference: ThemePreference)
  fun setDynamicColorEnabled(enabled: Boolean)
  fun setPalette(isDark: Boolean, palette: CustomThemePalette)
  fun updatePaletteColor(isDark: Boolean, slot: ThemeColorSlot, argb: Long)
  fun resetPaletteColor(isDark: Boolean, slot: ThemeColorSlot)
  fun resetPaletteToDefault(isDark: Boolean)
  fun saveCustomTheme(name: String): SavedCustomTheme?
  fun applySavedCustomTheme(id: String): SavedCustomTheme?
  fun updateSavedCustomTheme(
    id: String,
    newName: String,
    overwriteWithCurrentColors: Boolean,
  ): SavedCustomTheme?
  fun duplicateSavedCustomTheme(id: String, copyNameFormatter: (String) -> String = { "$it (copia)" }): SavedCustomTheme?
  fun deleteSavedCustomTheme(id: String): SavedCustomTheme?
  fun importCustomTheme(
    name: String,
    light: CustomThemePalette,
    dark: CustomThemePalette,
    applyImmediately: Boolean = true,
  ): SavedCustomTheme?
  fun setClipboardAutoClearEnabled(enabled: Boolean)
  fun setGithubRepositorySlug(slug: String)
}

internal object SavedCustomThemeCodec {
  private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
  private val adapter = moshi.adapter(SavedCustomThemeListDto::class.java)

  fun encode(items: List<SavedCustomTheme>): String = adapter.toJson(SavedCustomThemeListDto(items))

  fun decode(raw: String?): List<SavedCustomTheme> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching { adapter.fromJson(raw)?.items.orEmpty() }.getOrDefault(emptyList())
  }

  fun resolveUniqueThemeName(rawName: String, existing: List<SavedCustomTheme>): String {
    val base = rawName.trim().take(com.example.model.ThemeTransferCodec.MAX_THEME_NAME_LENGTH)
    if (base.isEmpty()) return ""
    val existingNames = existing.map { it.name.trim().lowercase() }.toSet()
    if (base.lowercase() !in existingNames) return base
    var counter = 2
    while (counter < 1000) {
      val suffix = " ($counter)"
      val maxBaseLen = (com.example.model.ThemeTransferCodec.MAX_THEME_NAME_LENGTH - suffix.length).coerceAtLeast(1)
      val candidate = "${base.take(maxBaseLen)}$suffix"
      if (candidate.lowercase() !in existingNames) return candidate
      counter++
    }
    return "$base (${UUID.randomUUID().toString().take(4)})"
  }
}

interface VaultMetaStore {
  fun isDemoSeeded(): Boolean
  fun setDemoSeeded(seeded: Boolean)
  fun getLastBackupTimestamp(): Long
  fun setLastBackupTimestamp(timestampMillis: Long)
  fun isPeriodicBackupReminderEnabled(): Boolean = false
  fun setPeriodicBackupReminderEnabled(enabled: Boolean) {}
}

class SharedPrefsVaultMetaStore(context: Context) : VaultMetaStore {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences("vault_meta", Context.MODE_PRIVATE)

  override fun isDemoSeeded(): Boolean = prefs.getBoolean(KEY_DEMO_SEEDED, false)

  override fun setDemoSeeded(seeded: Boolean) {
    prefs.edit().putBoolean(KEY_DEMO_SEEDED, seeded).apply()
  }

  override fun getLastBackupTimestamp(): Long = prefs.getLong(KEY_LAST_BACKUP_TS, 0L)

  override fun setLastBackupTimestamp(timestampMillis: Long) {
    prefs.edit().putLong(KEY_LAST_BACKUP_TS, timestampMillis).apply()
  }

  override fun isPeriodicBackupReminderEnabled(): Boolean =
    prefs.getBoolean(KEY_PERIODIC_BACKUP_REMINDER, false)

  override fun setPeriodicBackupReminderEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_PERIODIC_BACKUP_REMINDER, enabled).apply()
  }

  private companion object {
    const val KEY_DEMO_SEEDED = "demo_seeded_v1"
    const val KEY_LAST_BACKUP_TS = "last_backup_ts"
    const val KEY_PERIODIC_BACKUP_REMINDER = "periodic_backup_reminder"
  }
}

class InMemoryVaultMetaStore : VaultMetaStore {
  private var demoSeeded = false
  private var lastBackupTs = 0L
  private var periodicReminderEnabled = false

  override fun isDemoSeeded(): Boolean = demoSeeded

  override fun setDemoSeeded(seeded: Boolean) {
    demoSeeded = seeded
  }

  override fun getLastBackupTimestamp(): Long = lastBackupTs

  override fun setLastBackupTimestamp(timestampMillis: Long) {
    lastBackupTs = timestampMillis
  }

  override fun isPeriodicBackupReminderEnabled(): Boolean = periodicReminderEnabled

  override fun setPeriodicBackupReminderEnabled(enabled: Boolean) {
    periodicReminderEnabled = enabled
  }
}

class RoomCredentialRepository(
  private val dao: CredentialDao,
  private val sessionManager: VaultSessionManager,
  private val metaStore: VaultMetaStore,
  private val iconStorageManager: IconStorageManager? = null,
  private val cryptoDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : CredentialRepository {
  private val writeMutex = Mutex()

  override val credentials: Flow<List<Credential>> =
    combine(dao.observeAllRaw(), sessionManager.gateState) { entities, gateState ->
      if (gateState != VaultGateState.UNLOCKED) {
        emptyList()
      } else {
        decryptAndMigrateEntities(entities)
      }
    }

  override fun observeCredential(id: String): Flow<Credential?> =
    combine(dao.observeByIdRaw(id), sessionManager.gateState) { entity, gateState ->
      if (gateState != VaultGateState.UNLOCKED || entity == null) {
        null
      } else {
        val masterKey = sessionManager.getMasterKeyCopy() ?: return@combine null
        withContext(cryptoDispatcher) {
          try {
            decryptOrMigrateSingle(entity, masterKey)
          } finally {
            VaultCryptoEngine.wipe(masterKey)
          }
        }
      }
    }

  override suspend fun getCredential(id: String): Credential? {
    val entity = dao.getByIdRaw(id) ?: return null
    val masterKey = sessionManager.getMasterKeyCopy() ?: return null
    return withContext(cryptoDispatcher) {
      try {
        decryptOrMigrateSingle(entity, masterKey)
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }
  }

  override suspend fun getAllCredentialsSnapshot(): List<Credential> {
    if (sessionManager.gateState.value != VaultGateState.UNLOCKED) return emptyList()
    return decryptAndMigrateEntities(dao.getAllRaw())
  }

  override suspend fun saveCredential(credential: Credential) {
    val masterKey = sessionManager.getMasterKeyCopy() ?: return
    withContext(cryptoDispatcher) {
      try {
        writeMutex.withLock {
          val normalized =
            if (credential.id.isBlank()) {
              credential.copy(id = UUID.randomUUID().toString())
            } else {
              credential
            }
          val previousEntity = dao.getByIdRaw(normalized.id)
          val previous = previousEntity?.let { decryptOrMigrateSingle(it, masterKey) }
          dao.upsert(encryptCredential(normalized, masterKey))
          metaStore.setDemoSeeded(true)
          if (
            previous != null &&
              previous.customIconPath.isNotBlank() &&
              previous.customIconPath != normalized.customIconPath
          ) {
            iconStorageManager?.deleteIconFile(previous.customIconPath)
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
          val current = decryptOrMigrateSingle(entity, masterKey) ?: return@withLock
          val updated = current.copy(isFavorite = !current.isFavorite)
          dao.upsert(encryptCredential(updated, masterKey))
        }
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }
  }

  override suspend fun deleteCredential(id: String) {
    val existing = getCredential(id)
    writeMutex.withLock {
      dao.deleteById(id)
    }
    if (existing != null && existing.customIconPath.isNotBlank()) {
      iconStorageManager?.deleteIconFile(existing.customIconPath)
    }
  }

  override suspend fun replaceAllCredentials(items: List<Credential>) {
    val masterKey = sessionManager.getMasterKeyCopy() ?: return
    withContext(cryptoDispatcher) {
      try {
        writeMutex.withLock {
          val existing = dao.getAllRaw().mapNotNull { decryptOrMigrateSingle(it, masterKey) }
          val encrypted =
            items.map { item ->
              val withId =
                if (item.id.isBlank()) item.copy(id = UUID.randomUUID().toString()) else item
              encryptCredential(withId, masterKey)
            }
          dao.replaceAllTransaction(encrypted)
          metaStore.setDemoSeeded(true)

          val keptPaths =
            items.mapNotNull { it.customIconPath.takeIf { p -> p.isNotBlank() } }.toSet()
          existing.forEach { old ->
            if (old.customIconPath.isNotBlank() && old.customIconPath !in keptPaths) {
              iconStorageManager?.deleteIconFile(old.customIconPath)
            }
          }
        }
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }
  }

  override suspend fun mergeCredentials(items: List<Credential>) {
    val masterKey = sessionManager.getMasterKeyCopy() ?: return
    withContext(cryptoDispatcher) {
      try {
        writeMutex.withLock {
          val encrypted = items.map { item ->
            val withId = if (item.id.isBlank()) item.copy(id = UUID.randomUUID().toString()) else item
            encryptCredential(withId, masterKey)
          }
          if (encrypted.isNotEmpty()) {
            dao.upsertAll(encrypted)
          }
          metaStore.setDemoSeeded(true)
        }
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }
  }

  override suspend fun wipeAllData() {
    writeMutex.withLock {
      val masterKey = sessionManager.getMasterKeyCopy()
      if (masterKey != null) {
        try {
          dao.getAllRaw().forEach { entity ->
            decryptOrMigrateSingle(entity, masterKey)?.customIconPath?.takeIf { it.isNotBlank() }?.let {
              iconStorageManager?.deleteIconFile(it)
            }
          }
        } finally {
          VaultCryptoEngine.wipe(masterKey)
        }
      }
      dao.deleteAll()
      metaStore.setDemoSeeded(false)
      metaStore.setLastBackupTimestamp(0L)
    }
  }


  private suspend fun decryptAndMigrateEntities(entities: List<CredentialEntity>): List<Credential> {
    val masterKey = sessionManager.getMasterKeyCopy() ?: return emptyList()
    return withContext(cryptoDispatcher) {
      try {
        entities
          .mapNotNull { entity -> decryptOrMigrateSingle(entity, masterKey) }
          .sortedBy { it.serviceName.lowercase() }
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }
  }

  private suspend fun decryptOrMigrateSingle(
    entity: CredentialEntity,
    masterKey: ByteArray,
  ): Credential? {
    if (!entity.isEncrypted) {
      val legacy = entity.toLegacyDomain()
      if (legacy.serviceName.isNotBlank() || legacy.username.isNotBlank()) {
        dao.upsert(encryptCredential(legacy, masterKey))
      }
      return legacy
    }
    if (entity.encryptedPayload.isBlank() || entity.payloadIv.isBlank()) return null
    val json =
      VaultCryptoEngine.decryptUtf8(
        wrapped = WrappedKeyBlob(ciphertextHex = entity.encryptedPayload, ivHex = entity.payloadIv),
        key = masterKey,
        aad = entity.id,
      ) ?: return null
    return VaultPayloadCodec.deserializeCredential(id = entity.id, json = json)
  }

  private fun encryptCredential(credential: Credential, masterKey: ByteArray): CredentialEntity {
    val json = VaultPayloadCodec.serializeCredential(credential)
    val encrypted = VaultCryptoEngine.encryptUtf8(plaintext = json, key = masterKey, aad = credential.id)
    return CredentialEntity(
      id = credential.id,
      encryptedPayload = encrypted.ciphertextHex,
      payloadIv = encrypted.ivHex,
      isEncrypted = true,
    )
  }
}

class InMemoryCredentialRepository(
  initialItems: List<Credential> = initialDemoCredentials(),
) : CredentialRepository {
  private val _credentials =
    MutableStateFlow(initialItems.sortedBy { it.serviceName.lowercase() })

  override val credentials: Flow<List<Credential>> = _credentials.asStateFlow()

  override fun observeCredential(id: String): Flow<Credential?> =
    _credentials.map { list -> list.find { it.id == id } }

  override suspend fun getCredential(id: String): Credential? =
    _credentials.value.find { it.id == id }

  override suspend fun getAllCredentialsSnapshot(): List<Credential> = _credentials.value

  override suspend fun saveCredential(credential: Credential) {
    val withId =
      if (credential.id.isBlank()) {
        credential.copy(id = UUID.randomUUID().toString())
      } else {
        credential
      }
    _credentials.update { current ->
      val updatedList =
        if (current.any { it.id == withId.id }) {
          current.map { if (it.id == withId.id) withId else it }
        } else {
          current + withId
        }
      updatedList.sortedBy { it.serviceName.lowercase() }
    }
  }

  override suspend fun toggleFavorite(id: String) {
    _credentials.update { current ->
      current.map { item ->
        if (item.id == id) item.copy(isFavorite = !item.isFavorite) else item
      }
    }
  }

  override suspend fun deleteCredential(id: String) {
    _credentials.update { current -> current.filterNot { it.id == id } }
  }

  override suspend fun replaceAllCredentials(items: List<Credential>) {
    _credentials.value = items.sortedBy { it.serviceName.lowercase() }
  }

  override suspend fun mergeCredentials(items: List<Credential>) {
    _credentials.update { current ->
      val byId = current.associateBy { it.id }.toMutableMap()
      items.forEach { byId[it.id] = it }
      byId.values.sortedBy { it.serviceName.lowercase() }
    }
  }

  override suspend fun wipeAllData() {
    _credentials.value = emptyList()
  }
}

private val Context.cassaforteAppearanceDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "cassaforte_appearance_prefs")

class DataStoreAppPreferencesRepository(
  private val dataStore: DataStore<Preferences>,
  private val legacyContext: Context? = null,
  ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AppPreferencesRepository {

  constructor(context: Context) : this(
    dataStore = context.applicationContext.cassaforteAppearanceDataStore,
    legacyContext = context.applicationContext,
  )

  private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
  private val persistMutex = Mutex()
  @Volatile private var hasLocalMutation = false

  private val _themePreference = MutableStateFlow(ThemePreference.SYSTEM)
  override val themePreference: StateFlow<ThemePreference> = _themePreference.asStateFlow()

  private val _dynamicColorEnabled = MutableStateFlow(false)
  override val dynamicColorEnabled: StateFlow<Boolean> = _dynamicColorEnabled.asStateFlow()

  private val _lightPalette = MutableStateFlow(CustomThemePalette.DEFAULT_LIGHT)
  override val lightPalette: StateFlow<CustomThemePalette> = _lightPalette.asStateFlow()

  private val _darkPalette = MutableStateFlow(CustomThemePalette.DEFAULT_DARK)
  override val darkPalette: StateFlow<CustomThemePalette> = _darkPalette.asStateFlow()

  private val _savedCustomThemes = MutableStateFlow<List<SavedCustomTheme>>(emptyList())
  override val savedCustomThemes: StateFlow<List<SavedCustomTheme>> =
    _savedCustomThemes.asStateFlow()

  private val _clipboardAutoClearEnabled = MutableStateFlow(true)
  override val clipboardAutoClearEnabled: StateFlow<Boolean> =
    _clipboardAutoClearEnabled.asStateFlow()

  private val _githubRepositorySlug = MutableStateFlow(BuildConfig.GITHUB_REPOSITORY.trim())
  override val githubRepositorySlug: StateFlow<String> = _githubRepositorySlug.asStateFlow()

  private val initialLoadJob: kotlinx.coroutines.Job =
    scope.launch {
      val prefs = dataStore.data.first()
      val migrated = prefs[KEY_MIGRATED_LEGACY] == true
      var loadedTheme =
        ThemePreference.entries.firstOrNull { it.name == prefs[KEY_THEME] }
          ?: ThemePreference.SYSTEM
      var loadedDynamic = prefs[KEY_DYNAMIC_COLOR] ?: false
      val loadedClipboardAutoClear = prefs[KEY_CLIPBOARD_AUTO_CLEAR] ?: true
      val loadedSavedThemes = SavedCustomThemeCodec.decode(prefs[KEY_SAVED_THEMES])
      val configuredBuildRepo = BuildConfig.GITHUB_REPOSITORY.trim()
      val loadedRepoSlug =
        if (configuredBuildRepo.isNotBlank()) configuredBuildRepo
        else prefs[KEY_GITHUB_REPO]?.trim().orEmpty()

      if (!migrated && legacyContext != null) {
        val legacyPrefs =
          legacyContext.getSharedPreferences("vault_ui_prefs", Context.MODE_PRIVATE)
        if (legacyPrefs.contains("theme_pref") || legacyPrefs.contains("dynamic_color")) {
          if (prefs[KEY_THEME] == null) {
            loadedTheme =
              ThemePreference.entries.firstOrNull {
                it.name == legacyPrefs.getString("theme_pref", ThemePreference.SYSTEM.name)
              } ?: ThemePreference.SYSTEM
          }
          if (prefs[KEY_DYNAMIC_COLOR] == null) {
            loadedDynamic = legacyPrefs.getBoolean("dynamic_color", false)
          }
        }
        persistMutex.withLock {
          dataStore.edit { mutable ->
            mutable[KEY_MIGRATED_LEGACY] = true
            if (!hasLocalMutation) {
              mutable[KEY_THEME] = loadedTheme.name
              mutable[KEY_DYNAMIC_COLOR] = loadedDynamic
              mutable[KEY_CLIPBOARD_AUTO_CLEAR] = loadedClipboardAutoClear
            }
          }
        }
      }

      if (!hasLocalMutation) {
        _themePreference.value = loadedTheme
        _dynamicColorEnabled.value = loadedDynamic
        _lightPalette.value = readPalette(prefs, isDark = false)
        _darkPalette.value = readPalette(prefs, isDark = true)
        _savedCustomThemes.value = loadedSavedThemes
        _clipboardAutoClearEnabled.value = loadedClipboardAutoClear
        _githubRepositorySlug.value = loadedRepoSlug
      }
    }

  suspend fun awaitLoaded() {
    initialLoadJob.join()
  }

  suspend fun flush() {
    initialLoadJob.join()
    persistCurrentSnapshot()
  }

  override fun setThemePreference(preference: ThemePreference) {
    hasLocalMutation = true
    _themePreference.value = preference
    schedulePersist()
  }

  override fun setDynamicColorEnabled(enabled: Boolean) {
    hasLocalMutation = true
    _dynamicColorEnabled.value = enabled
    schedulePersist()
  }

  override fun setPalette(isDark: Boolean, palette: CustomThemePalette) {
    hasLocalMutation = true
    if (isDark) {
      _darkPalette.value = palette
    } else {
      _lightPalette.value = palette
    }
    _dynamicColorEnabled.value = false
    schedulePersist()
  }

  override fun updatePaletteColor(isDark: Boolean, slot: ThemeColorSlot, argb: Long) {
    hasLocalMutation = true
    if (isDark) {
      _darkPalette.update { it.withColor(slot, argb) }
    } else {
      _lightPalette.update { it.withColor(slot, argb) }
    }
    _dynamicColorEnabled.value = false
    schedulePersist()
  }

  override fun resetPaletteColor(isDark: Boolean, slot: ThemeColorSlot) {
    val defaultArgb = CustomThemePalette.defaultFor(isDark).colorFor(slot)
    updatePaletteColor(isDark = isDark, slot = slot, argb = defaultArgb)
  }

  override fun resetPaletteToDefault(isDark: Boolean) {
    setPalette(isDark = isDark, palette = CustomThemePalette.defaultFor(isDark))
  }

  override fun saveCustomTheme(name: String): SavedCustomTheme? {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return null
    val created =
      SavedCustomTheme.create(
        id = UUID.randomUUID().toString(),
        name = cleanName,
        light = _lightPalette.value,
        dark = _darkPalette.value,
      )
    hasLocalMutation = true
    _savedCustomThemes.update { listOf(created) + it }
    schedulePersist()
    return created
  }

  override fun applySavedCustomTheme(id: String): SavedCustomTheme? {
    val match = _savedCustomThemes.value.firstOrNull { it.id == id } ?: return null
    hasLocalMutation = true
    _lightPalette.value = match.toLightCustomPalette()
    _darkPalette.value = match.toDarkCustomPalette()
    _dynamicColorEnabled.value = false
    schedulePersist()
    return match
  }

  override fun updateSavedCustomTheme(
    id: String,
    newName: String,
    overwriteWithCurrentColors: Boolean,
  ): SavedCustomTheme? {
    val cleanName = newName.trim()
    if (cleanName.isEmpty()) return null
    var updatedTheme: SavedCustomTheme? = null
    hasLocalMutation = true
    _savedCustomThemes.update { current ->
      current.map { item ->
        if (item.id == id) {
          val next =
            if (overwriteWithCurrentColors) {
              SavedCustomTheme.create(
                id = item.id,
                name = cleanName,
                light = _lightPalette.value,
                dark = _darkPalette.value,
              )
            } else {
              item.copy(name = cleanName, updatedAtMillis = System.currentTimeMillis())
            }
          updatedTheme = next
          next
        } else {
          item
        }
      }
    }
    if (updatedTheme != null) schedulePersist()
    return updatedTheme
  }

  override fun duplicateSavedCustomTheme(
    id: String,
    copyNameFormatter: (String) -> String,
  ): SavedCustomTheme? {
    val source = _savedCustomThemes.value.firstOrNull { it.id == id } ?: return null
    val copy =
      source.copy(
        id = UUID.randomUUID().toString(),
        name = copyNameFormatter(source.name).trim(),
        updatedAtMillis = System.currentTimeMillis(),
      )
    hasLocalMutation = true
    _savedCustomThemes.update { listOf(copy) + it }
    schedulePersist()
    return copy
  }

  override fun deleteSavedCustomTheme(id: String): SavedCustomTheme? {
    val target = _savedCustomThemes.value.firstOrNull { it.id == id } ?: return null
    hasLocalMutation = true
    _savedCustomThemes.update { current -> current.filterNot { it.id == id } }
    schedulePersist()
    return target
  }

  override fun importCustomTheme(
    name: String,
    light: CustomThemePalette,
    dark: CustomThemePalette,
    applyImmediately: Boolean,
  ): SavedCustomTheme? {
    val uniqueName = SavedCustomThemeCodec.resolveUniqueThemeName(name, _savedCustomThemes.value)
    if (uniqueName.isEmpty()) return null
    val created =
      SavedCustomTheme.create(
        id = UUID.randomUUID().toString(),
        name = uniqueName,
        light = light,
        dark = dark,
      )
    hasLocalMutation = true
    _savedCustomThemes.update { listOf(created) + it }
    if (applyImmediately) {
      _lightPalette.value = light
      _darkPalette.value = dark
      _dynamicColorEnabled.value = false
    }
    schedulePersist()
    return created
  }

  override fun setClipboardAutoClearEnabled(enabled: Boolean) {
    hasLocalMutation = true
    _clipboardAutoClearEnabled.value = enabled
    schedulePersist()
  }

  override fun setGithubRepositorySlug(slug: String) {
    hasLocalMutation = true
    _githubRepositorySlug.value = slug.trim()
    schedulePersist()
  }

  private fun schedulePersist() {
    scope.launch {
      initialLoadJob.join()
      persistCurrentSnapshot()
    }
  }

  private suspend fun persistCurrentSnapshot() {
    val themeSnapshot = _themePreference.value
    val dynamicSnapshot = _dynamicColorEnabled.value
    val lightSnapshot = _lightPalette.value
    val darkSnapshot = _darkPalette.value
    val savedThemesSnapshot = _savedCustomThemes.value
    val clipboardSnapshot = _clipboardAutoClearEnabled.value
    val repoSlugSnapshot = _githubRepositorySlug.value
    persistMutex.withLock {
      dataStore.edit { mutable ->
        mutable[KEY_MIGRATED_LEGACY] = true
        mutable[KEY_THEME] = themeSnapshot.name
        mutable[KEY_DYNAMIC_COLOR] = dynamicSnapshot
        mutable[KEY_CLIPBOARD_AUTO_CLEAR] = clipboardSnapshot
        mutable[KEY_SAVED_THEMES] = SavedCustomThemeCodec.encode(savedThemesSnapshot)
        mutable[KEY_GITHUB_REPO] = repoSlugSnapshot
        writePalette(mutable, isDark = false, palette = lightSnapshot)
        writePalette(mutable, isDark = true, palette = darkSnapshot)
      }
    }
  }

  private fun readPalette(prefs: Preferences, isDark: Boolean): CustomThemePalette {
    val defaults = CustomThemePalette.defaultFor(isDark)
    var result = defaults
    for (slot in ThemeColorSlot.entries) {
      val saved = prefs[paletteKey(isDark, slot)]
      if (saved != null) {
        result = result.withColor(slot, saved)
      }
    }
    return result
  }

  private fun writePalette(
    mutable: androidx.datastore.preferences.core.MutablePreferences,
    isDark: Boolean,
    palette: CustomThemePalette,
  ) {
    for (slot in ThemeColorSlot.entries) {
      mutable[paletteKey(isDark, slot)] = palette.colorFor(slot)
    }
  }

  private companion object {
    val KEY_MIGRATED_LEGACY = booleanPreferencesKey("migrated_legacy_v1")
    val KEY_THEME = stringPreferencesKey("theme_pref")
    val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val KEY_CLIPBOARD_AUTO_CLEAR = booleanPreferencesKey("clipboard_auto_clear")
    val KEY_SAVED_THEMES = stringPreferencesKey("saved_custom_themes_v1")
    val KEY_GITHUB_REPO = stringPreferencesKey("github_repo_slug_v1")

    fun paletteKey(isDark: Boolean, slot: ThemeColorSlot): Preferences.Key<Long> {
      val prefix = if (isDark) "dark_" else "light_"
      return longPreferencesKey(prefix + slot.name.lowercase())
    }
  }
}

class SharedPrefsAppPreferencesRepository(context: Context) : AppPreferencesRepository {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences("vault_ui_prefs", Context.MODE_PRIVATE)

  private val _themePreference =
    MutableStateFlow(
      ThemePreference.entries.firstOrNull {
        it.name == prefs.getString(KEY_THEME, ThemePreference.SYSTEM.name)
      } ?: ThemePreference.SYSTEM
    )
  override val themePreference: StateFlow<ThemePreference> = _themePreference.asStateFlow()

  private val _dynamicColorEnabled =
    MutableStateFlow(prefs.getBoolean(KEY_DYNAMIC_COLOR, false))
  override val dynamicColorEnabled: StateFlow<Boolean> = _dynamicColorEnabled.asStateFlow()

  private val _lightPalette = MutableStateFlow(readPalette(isDark = false))
  override val lightPalette: StateFlow<CustomThemePalette> = _lightPalette.asStateFlow()

  private val _darkPalette = MutableStateFlow(readPalette(isDark = true))
  override val darkPalette: StateFlow<CustomThemePalette> = _darkPalette.asStateFlow()

  private val _savedCustomThemes =
    MutableStateFlow(SavedCustomThemeCodec.decode(prefs.getString(KEY_SAVED_THEMES, null)))
  override val savedCustomThemes: StateFlow<List<SavedCustomTheme>> =
    _savedCustomThemes.asStateFlow()

  private val _clipboardAutoClearEnabled =
    MutableStateFlow(prefs.getBoolean(KEY_CLIPBOARD_AUTO_CLEAR, true))
  override val clipboardAutoClearEnabled: StateFlow<Boolean> =
    _clipboardAutoClearEnabled.asStateFlow()

  private val _githubRepositorySlug =
    MutableStateFlow(
      BuildConfig.GITHUB_REPOSITORY.trim().ifBlank { prefs.getString(KEY_GITHUB_REPO, "").orEmpty() }
    )
  override val githubRepositorySlug: StateFlow<String> = _githubRepositorySlug.asStateFlow()

  override fun setThemePreference(preference: ThemePreference) {
    prefs.edit().putString(KEY_THEME, preference.name).apply()
    _themePreference.value = preference
  }

  override fun setDynamicColorEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
    _dynamicColorEnabled.value = enabled
  }

  override fun setPalette(isDark: Boolean, palette: CustomThemePalette) {
    val editor = prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, false)
    val prefix = if (isDark) "dark_" else "light_"
    ThemeColorSlot.entries.forEach { slot ->
      editor.putLong(prefix + slot.name.lowercase(), palette.colorFor(slot))
    }
    editor.apply()
    if (isDark) _darkPalette.value = palette else _lightPalette.value = palette
    _dynamicColorEnabled.value = false
  }

  override fun updatePaletteColor(isDark: Boolean, slot: ThemeColorSlot, argb: Long) {
    val current = if (isDark) _darkPalette.value else _lightPalette.value
    setPalette(isDark, current.withColor(slot, argb))
  }

  override fun resetPaletteColor(isDark: Boolean, slot: ThemeColorSlot) {
    val defaultArgb = CustomThemePalette.defaultFor(isDark).colorFor(slot)
    updatePaletteColor(isDark, slot, defaultArgb)
  }

  override fun resetPaletteToDefault(isDark: Boolean) {
    setPalette(isDark, CustomThemePalette.defaultFor(isDark))
  }

  override fun saveCustomTheme(name: String): SavedCustomTheme? {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return null
    val created =
      SavedCustomTheme.create(
        id = UUID.randomUUID().toString(),
        name = cleanName,
        light = _lightPalette.value,
        dark = _darkPalette.value,
      )
    val next = listOf(created) + _savedCustomThemes.value
    _savedCustomThemes.value = next
    prefs.edit().putString(KEY_SAVED_THEMES, SavedCustomThemeCodec.encode(next)).apply()
    return created
  }

  override fun applySavedCustomTheme(id: String): SavedCustomTheme? {
    val match = _savedCustomThemes.value.firstOrNull { it.id == id } ?: return null
    setPalette(isDark = false, palette = match.toLightCustomPalette())
    setPalette(isDark = true, palette = match.toDarkCustomPalette())
    return match
  }

  override fun updateSavedCustomTheme(
    id: String,
    newName: String,
    overwriteWithCurrentColors: Boolean,
  ): SavedCustomTheme? {
    val cleanName = newName.trim()
    if (cleanName.isEmpty()) return null
    var updatedTheme: SavedCustomTheme? = null
    val next =
      _savedCustomThemes.value.map { item ->
        if (item.id == id) {
          val replaced =
            if (overwriteWithCurrentColors) {
              SavedCustomTheme.create(
                id = item.id,
                name = cleanName,
                light = _lightPalette.value,
                dark = _darkPalette.value,
              )
            } else {
              item.copy(name = cleanName, updatedAtMillis = System.currentTimeMillis())
            }
          updatedTheme = replaced
          replaced
        } else {
          item
        }
      }
    if (updatedTheme != null) {
      _savedCustomThemes.value = next
      prefs.edit().putString(KEY_SAVED_THEMES, SavedCustomThemeCodec.encode(next)).apply()
    }
    return updatedTheme
  }

  override fun duplicateSavedCustomTheme(
    id: String,
    copyNameFormatter: (String) -> String,
  ): SavedCustomTheme? {
    val source = _savedCustomThemes.value.firstOrNull { it.id == id } ?: return null
    val copy =
      source.copy(
        id = UUID.randomUUID().toString(),
        name = copyNameFormatter(source.name).trim(),
        updatedAtMillis = System.currentTimeMillis(),
      )
    val next = listOf(copy) + _savedCustomThemes.value
    _savedCustomThemes.value = next
    prefs.edit().putString(KEY_SAVED_THEMES, SavedCustomThemeCodec.encode(next)).apply()
    return copy
  }

  override fun deleteSavedCustomTheme(id: String): SavedCustomTheme? {
    val target = _savedCustomThemes.value.firstOrNull { it.id == id } ?: return null
    val next = _savedCustomThemes.value.filterNot { it.id == id }
    _savedCustomThemes.value = next
    prefs.edit().putString(KEY_SAVED_THEMES, SavedCustomThemeCodec.encode(next)).apply()
    return target
  }

  override fun importCustomTheme(
    name: String,
    light: CustomThemePalette,
    dark: CustomThemePalette,
    applyImmediately: Boolean,
  ): SavedCustomTheme? {
    val uniqueName = SavedCustomThemeCodec.resolveUniqueThemeName(name, _savedCustomThemes.value)
    if (uniqueName.isEmpty()) return null
    val created =
      SavedCustomTheme.create(
        id = UUID.randomUUID().toString(),
        name = uniqueName,
        light = light,
        dark = dark,
      )
    val next = listOf(created) + _savedCustomThemes.value
    _savedCustomThemes.value = next
    prefs.edit().putString(KEY_SAVED_THEMES, SavedCustomThemeCodec.encode(next)).apply()
    if (applyImmediately) {
      setPalette(isDark = false, palette = light)
      setPalette(isDark = true, palette = dark)
    }
    return created
  }

  override fun setClipboardAutoClearEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_CLIPBOARD_AUTO_CLEAR, enabled).apply()
    _clipboardAutoClearEnabled.value = enabled
  }

  override fun setGithubRepositorySlug(slug: String) {
    val clean = slug.trim()
    prefs.edit().putString(KEY_GITHUB_REPO, clean).apply()
    _githubRepositorySlug.value = clean
  }

  private fun readPalette(isDark: Boolean): CustomThemePalette {
    val defaults = CustomThemePalette.defaultFor(isDark)
    val prefix = if (isDark) "dark_" else "light_"
    var result = defaults
    ThemeColorSlot.entries.forEach { slot ->
      val key = prefix + slot.name.lowercase()
      if (prefs.contains(key)) {
        result = result.withColor(slot, prefs.getLong(key, defaults.colorFor(slot)))
      }
    }
    return result
  }

  private companion object {
    const val KEY_THEME = "theme_pref"
    const val KEY_DYNAMIC_COLOR = "dynamic_color"
    const val KEY_CLIPBOARD_AUTO_CLEAR = "clipboard_auto_clear"
    const val KEY_SAVED_THEMES = "saved_custom_themes_v1"
    const val KEY_GITHUB_REPO = "github_repo_slug_v1"
  }
}

class InMemoryAppPreferencesRepository(
  initialGithubRepo: String = BuildConfig.GITHUB_REPOSITORY.trim(),
) : AppPreferencesRepository {
  private val _themePreference = MutableStateFlow(ThemePreference.SYSTEM)
  override val themePreference: StateFlow<ThemePreference> = _themePreference.asStateFlow()

  private val _dynamicColorEnabled = MutableStateFlow(false)
  override val dynamicColorEnabled: StateFlow<Boolean> = _dynamicColorEnabled.asStateFlow()

  private val _lightPalette = MutableStateFlow(CustomThemePalette.DEFAULT_LIGHT)
  override val lightPalette: StateFlow<CustomThemePalette> = _lightPalette.asStateFlow()

  private val _darkPalette = MutableStateFlow(CustomThemePalette.DEFAULT_DARK)
  override val darkPalette: StateFlow<CustomThemePalette> = _darkPalette.asStateFlow()

  private val _savedCustomThemes = MutableStateFlow<List<SavedCustomTheme>>(emptyList())
  override val savedCustomThemes: StateFlow<List<SavedCustomTheme>> =
    _savedCustomThemes.asStateFlow()

  private val _clipboardAutoClearEnabled = MutableStateFlow(true)
  override val clipboardAutoClearEnabled: StateFlow<Boolean> =
    _clipboardAutoClearEnabled.asStateFlow()

  private val _githubRepositorySlug = MutableStateFlow(initialGithubRepo)
  override val githubRepositorySlug: StateFlow<String> = _githubRepositorySlug.asStateFlow()

  override fun setThemePreference(preference: ThemePreference) {
    _themePreference.value = preference
  }

  override fun setDynamicColorEnabled(enabled: Boolean) {
    _dynamicColorEnabled.value = enabled
  }

  override fun setPalette(isDark: Boolean, palette: CustomThemePalette) {
    if (isDark) _darkPalette.value = palette else _lightPalette.value = palette
    _dynamicColorEnabled.value = false
  }

  override fun updatePaletteColor(isDark: Boolean, slot: ThemeColorSlot, argb: Long) {
    if (isDark) {
      _darkPalette.update { it.withColor(slot, argb) }
    } else {
      _lightPalette.update { it.withColor(slot, argb) }
    }
    _dynamicColorEnabled.value = false
  }

  override fun resetPaletteColor(isDark: Boolean, slot: ThemeColorSlot) {
    updatePaletteColor(isDark, slot, CustomThemePalette.defaultFor(isDark).colorFor(slot))
  }

  override fun resetPaletteToDefault(isDark: Boolean) {
    setPalette(isDark, CustomThemePalette.defaultFor(isDark))
  }

  override fun saveCustomTheme(name: String): SavedCustomTheme? {
    val cleanName = name.trim()
    if (cleanName.isEmpty()) return null
    val created =
      SavedCustomTheme.create(
        id = UUID.randomUUID().toString(),
        name = cleanName,
        light = _lightPalette.value,
        dark = _darkPalette.value,
      )
    _savedCustomThemes.update { listOf(created) + it }
    return created
  }

  override fun applySavedCustomTheme(id: String): SavedCustomTheme? {
    val match = _savedCustomThemes.value.firstOrNull { it.id == id } ?: return null
    _lightPalette.value = match.toLightCustomPalette()
    _darkPalette.value = match.toDarkCustomPalette()
    _dynamicColorEnabled.value = false
    return match
  }

  override fun updateSavedCustomTheme(
    id: String,
    newName: String,
    overwriteWithCurrentColors: Boolean,
  ): SavedCustomTheme? {
    val cleanName = newName.trim()
    if (cleanName.isEmpty()) return null
    var updatedTheme: SavedCustomTheme? = null
    _savedCustomThemes.update { current ->
      current.map { item ->
        if (item.id == id) {
          val next =
            if (overwriteWithCurrentColors) {
              SavedCustomTheme.create(
                id = item.id,
                name = cleanName,
                light = _lightPalette.value,
                dark = _darkPalette.value,
              )
            } else {
              item.copy(name = cleanName, updatedAtMillis = System.currentTimeMillis())
            }
          updatedTheme = next
          next
        } else {
          item
        }
      }
    }
    return updatedTheme
  }

  override fun duplicateSavedCustomTheme(
    id: String,
    copyNameFormatter: (String) -> String,
  ): SavedCustomTheme? {
    val source = _savedCustomThemes.value.firstOrNull { it.id == id } ?: return null
    val copy =
      source.copy(
        id = UUID.randomUUID().toString(),
        name = copyNameFormatter(source.name).trim(),
        updatedAtMillis = System.currentTimeMillis(),
      )
    _savedCustomThemes.update { listOf(copy) + it }
    return copy
  }

  override fun deleteSavedCustomTheme(id: String): SavedCustomTheme? {
    val target = _savedCustomThemes.value.firstOrNull { it.id == id } ?: return null
    _savedCustomThemes.update { current -> current.filterNot { it.id == id } }
    return target
  }

  override fun importCustomTheme(
    name: String,
    light: CustomThemePalette,
    dark: CustomThemePalette,
    applyImmediately: Boolean,
  ): SavedCustomTheme? {
    val uniqueName = SavedCustomThemeCodec.resolveUniqueThemeName(name, _savedCustomThemes.value)
    if (uniqueName.isEmpty()) return null
    val created =
      SavedCustomTheme.create(
        id = UUID.randomUUID().toString(),
        name = uniqueName,
        light = light,
        dark = dark,
      )
    _savedCustomThemes.update { listOf(created) + it }
    if (applyImmediately) {
      _lightPalette.value = light
      _darkPalette.value = dark
      _dynamicColorEnabled.value = false
    }
    return created
  }

  override fun setClipboardAutoClearEnabled(enabled: Boolean) {
    _clipboardAutoClearEnabled.value = enabled
  }

  override fun setGithubRepositorySlug(slug: String) {
    _githubRepositorySlug.value = slug.trim()
  }
}

fun initialDemoCredentials(): List<Credential> =
  listOf(
    Credential(
      id = "demo-5",
      serviceName = "Amazon Italia",
      username = "luca.moretti.shop",
      email = "luca.moretti@email.it",
      password = "Amz!77qW2#dF9p",
      website = "https://www.amazon.it",
      notes = "Account Prime condiviso in famiglia.",
      category = CredentialCategory.SHOPPING,
      iconType = ServiceIconType.SHOP,
      isFavorite = false,
      updatedLabel = "21 Nov 2026",
    ),
    Credential(
      id = "demo-1",
      serviceName = "Banca Intesa",
      username = "84920174",
      email = "luca.moretti@email.it",
      password = "Vlt#84!mQ9xL2p",
      website = "https://www.intesasanpaolo.com",
      notes = "Codice titolare memorizzato per accesso rapido.",
      category = CredentialCategory.FINANCE,
      iconType = ServiceIconType.BANK,
      isFavorite = true,
      updatedLabel = "10 Dic 2026",
    ),
    Credential(
      id = "demo-2",
      serviceName = "GitHub",
      username = "lucamoretti-dev",
      email = "l.moretti@studio-arch.it",
      password = "Gh9\$kR22!nZxW7",
      website = "https://github.com",
      notes = "Account principale sviluppo progetti personali.",
      category = CredentialCategory.WORK,
      iconType = ServiceIconType.CODE,
      isFavorite = true,
      updatedLabel = "08 Dic 2026",
    ),
    Credential(
      id = "demo-3",
      serviceName = "Google Workspace",
      username = "l.moretti",
      email = "l.moretti@studio-arch.it",
      password = "Gw!54pL0@qT8mN",
      website = "https://workspace.google.com",
      notes = "Accesso posta e documenti aziendali.",
      category = CredentialCategory.WORK,
      iconType = ServiceIconType.CLOUD,
      isFavorite = false,
      updatedLabel = "04 Dic 2026",
    ),
    Credential(
      id = "demo-6",
      serviceName = "LinkedIn",
      username = "luca-moretti-arch",
      email = "luca.moretti@email.it",
      password = "Ln#62xK4!wP8rM",
      website = "https://www.linkedin.com",
      notes = "Profilo professionale.",
      category = CredentialCategory.SOCIAL,
      iconType = ServiceIconType.SOCIAL,
      isFavorite = false,
      updatedLabel = "15 Nov 2026",
    ),
    Credential(
      id = "demo-4",
      serviceName = "Poste Italiane",
      username = "luca.moretti.91",
      email = "luca.moretti@email.it",
      password = "Pt#39vB7!mC4zK",
      website = "https://www.poste.it",
      notes = "SPID e servizi postali personali.",
      category = CredentialCategory.PERSONAL,
      iconType = ServiceIconType.MAIL,
      isFavorite = false,
      updatedLabel = "29 Nov 2026",
    ),
  )
