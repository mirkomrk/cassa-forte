package com.example

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.data.DataStoreAppPreferencesRepository
import com.example.data.InMemoryAppPreferencesRepository
import com.example.data.security.VaultAuthRepository
import com.example.data.security.VaultSessionManager
import com.example.model.CustomThemePalette
import com.example.model.ThemeColorSlot
import com.example.model.ThemePreference
import com.example.model.ThemePresets
import com.example.model.ThemeTransferCodec
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.toMaterialColorScheme
import com.example.ui.viewmodel.SettingsViewModel
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class VaultThemeCustomizationTest {

  @get:Rule val tempFolder = TemporaryFolder()

  private val testDispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun `DataStoreAppPreferencesRepository persists light and dark palettes independently across restarts`() =
    runTest(testDispatcher) {
      val prefsFile = File(tempFolder.root, "cassaforte_appearance_test.preferences_pb")

      val scope1 = CoroutineScope(SupervisorJob() + testDispatcher)
      val dataStore1 =
        PreferenceDataStoreFactory.create(
          scope = scope1,
          produceFile = { prefsFile },
        )
      val repo1 = DataStoreAppPreferencesRepository(dataStore = dataStore1, ioDispatcher = testDispatcher)
      repo1.awaitLoaded()

      repo1.setThemePreference(ThemePreference.DARK)
      repo1.setDynamicColorEnabled(false)

      // Customize all 10 slots for Light palette
      val customLight =
        CustomThemePalette(
          primaryButtonArgb = 0xFF1A2B3C,
          secondaryArgb = 0xFF2B3C4D,
          primaryTextArgb = 0xFF0A0B0C,
          secondaryTextArgb = 0xFF3C4D5E,
          selectedButtonArgb = 0xFF4D5E6F,
          selectedButtonTextArgb = 0xFFFFFFFF,
          borderArgb = 0xFFBAC0C8,
          iconArgb = 0xFF1E293B,
          backgroundArgb = 0xFFF2F4F8,
          surfaceArgb = 0xFFFEFEFE,
        )
      repo1.setPalette(isDark = false, palette = customLight)

      // Customize Dark palette independently on a subset of slots
      repo1.updatePaletteColor(isDark = true, slot = ThemeColorSlot.BACKGROUND, argb = 0xFF050608)
      repo1.updatePaletteColor(isDark = true, slot = ThemeColorSlot.PRIMARY_BUTTON, argb = 0xFF60A5FA)
      repo1.flush()
      scope1.cancel()

      // Re-open on a fresh repository + DataStore instance pointing at the same file
      val scope2 = CoroutineScope(SupervisorJob() + testDispatcher)
      val dataStore2 =
        PreferenceDataStoreFactory.create(
          scope = scope2,
          produceFile = { prefsFile },
        )
      val repo2 = DataStoreAppPreferencesRepository(dataStore = dataStore2, ioDispatcher = testDispatcher)
      repo2.awaitLoaded()

      assertEquals(ThemePreference.DARK, repo2.themePreference.value)
      assertFalse(repo2.dynamicColorEnabled.value)
      assertEquals(customLight, repo2.lightPalette.value)
      assertEquals(0xFF050608L, repo2.darkPalette.value.backgroundArgb)
      assertEquals(0xFF60A5FAL, repo2.darkPalette.value.primaryButtonArgb)
      // Untouched dark slots retain DEFAULT_DARK values
      assertEquals(
        CustomThemePalette.DEFAULT_DARK.surfaceArgb,
        repo2.darkPalette.value.surfaceArgb,
      )
      scope2.cancel()
    }

  @Test
  fun `ThemeContrastChecker detects low contrast and suggests accessible color without blocking`() {
    val defaultAudit = ThemeContrastChecker.auditPalette(CustomThemePalette.DEFAULT_LIGHT)
    assertTrue("Default light palette should pass contrast checks", defaultAudit.isEmpty())

    val defaultDarkAudit = ThemeContrastChecker.auditPalette(CustomThemePalette.DEFAULT_DARK)
    assertTrue("Default dark palette should pass contrast checks", defaultDarkAudit.isEmpty())

    // Intentionally set very light gray text on white background -> low contrast warning
    val lowContrastPalette =
      CustomThemePalette.DEFAULT_LIGHT.withColor(ThemeColorSlot.PRIMARY_TEXT, 0xFFCCCCCCL)
    val warning =
      ThemeContrastChecker.warningForSlot(
        slot = ThemeColorSlot.PRIMARY_TEXT,
        candidateArgb = 0xFFCCCCCCL,
        palette = lowContrastPalette,
      )
    assertNotNull(warning)
    assertTrue(warning!!.contrastRatio < ThemeContrastChecker.MIN_TEXT_CONTRAST)

    val suggestedRatio =
      ThemeContrastChecker.contrastRatio(warning.suggestedArgb, lowContrastPalette.backgroundArgb)
    assertTrue(
      "Suggested color must restore accessible contrast, was $suggestedRatio",
      suggestedRatio >= ThemeContrastChecker.MIN_TEXT_CONTRAST,
    )
  }

  @Test
  fun `ThemeContrastChecker HEX and HSL helpers roundtrip cleanly`() {
    assertEquals("#1E3A5F", ThemeContrastChecker.formatHex(0xFF1E3A5FL))
    assertEquals(0xFF1E3A5FL, ThemeContrastChecker.parseHexOrNull("#1e3a5f"))
    assertEquals(0xFF1E3A5FL, ThemeContrastChecker.parseHexOrNull("1E3A5F"))
    assertNull(ThemeContrastChecker.parseHexOrNull("#12345"))
    assertNull(ThemeContrastChecker.parseHexOrNull("ZZZZZZ"))

    val original = 0xFF2E6F5EL
    val hsl = ThemeContrastChecker.argbToHsl(original)
    val roundtripped = ThemeContrastChecker.hslToArgb(hsl[0], hsl[1], hsl[2])
    val rDiff = kotlin.math.abs(((original shr 16) and 0xFF) - ((roundtripped shr 16) and 0xFF))
    val gDiff = kotlin.math.abs(((original shr 8) and 0xFF) - ((roundtripped shr 8) and 0xFF))
    val bDiff = kotlin.math.abs((original and 0xFF) - (roundtripped and 0xFF))
    assertTrue(rDiff <= 2 && gDiff <= 2 && bDiff <= 2)
  }

  @Test
  fun `SettingsViewModel edits light and dark palettes independently, emits warnings, and resets`() =
    runTest(testDispatcher) {
      val prefsRepo = InMemoryAppPreferencesRepository()
      prefsRepo.setDynamicColorEnabled(true)

      val authRepo = VaultAuthRepository(storage = com.example.data.security.InMemoryAuthStorage(), pbkdf2Iterations = 1_000)
      val sessionManager = VaultSessionManager(authRepository = authRepo)
      val viewModel = SettingsViewModel(prefsRepo, authRepo, sessionManager)

      // Start in Light editing mode
      viewModel.onEditingDarkPaletteChanged(false)
      val navyPreset = ThemePresets.ALL.first { it.id == "navy" }
      viewModel.onApplyPreset(navyPreset)
      advanceUntilIdle()

      // Applying a custom palette disables Android dynamic color so customizations take effect immediately
      assertFalse(prefsRepo.dynamicColorEnabled.value)
      assertEquals(navyPreset.lightPalette, prefsRepo.lightPalette.value)
      assertEquals(CustomThemePalette.DEFAULT_DARK, prefsRepo.darkPalette.value)

      // Allow user to deliberately pick a low-contrast color; warning is emitted cleanly
      viewModel.onUpdatePaletteColor(ThemeColorSlot.PRIMARY_TEXT, 0xFFEAEAEAL)
      advanceUntilIdle()
      assertEquals(0xFFEAEAEAL, prefsRepo.lightPalette.value.primaryTextArgb)

      val currentState = viewModel.uiState.first { it.lightPalette.primaryTextArgb == 0xFFEAEAEAL }
      assertTrue(currentState.contrastWarnings.any { it.slotToFix == ThemeColorSlot.PRIMARY_TEXT })

      // Apply suggested accessible color
      val textWarning =
        currentState.contrastWarnings.first { it.slotToFix == ThemeColorSlot.PRIMARY_TEXT }
      viewModel.onApplyContrastSuggestion(textWarning)
      advanceUntilIdle()
      assertTrue(
        ThemeContrastChecker.contrastRatio(
          prefsRepo.lightPalette.value.primaryTextArgb,
          prefsRepo.lightPalette.value.backgroundArgb,
        ) >= ThemeContrastChecker.MIN_TEXT_CONTRAST,
      )

      // Switch to Dark mode editing and customize independently
      viewModel.onEditingDarkPaletteChanged(true)
      viewModel.onUpdatePaletteColor(ThemeColorSlot.SURFACE, 0xFF1B2432L)
      advanceUntilIdle()
      assertEquals(0xFF1B2432L, prefsRepo.darkPalette.value.surfaceArgb)

      // Reset single color back to default dark
      viewModel.onResetSinglePaletteColor(ThemeColorSlot.SURFACE)
      advanceUntilIdle()
      assertEquals(CustomThemePalette.DEFAULT_DARK.surfaceArgb, prefsRepo.darkPalette.value.surfaceArgb)

      // Full reset restores both Light & Dark defaults
      viewModel.onResetFullPalette()
      advanceUntilIdle()
      assertEquals(CustomThemePalette.DEFAULT_LIGHT, prefsRepo.lightPalette.value)
      assertEquals(CustomThemePalette.DEFAULT_DARK, prefsRepo.darkPalette.value)
    }

  @Test
  fun `CustomThemePalette maps cleanly to Material3 ColorScheme`() {
    val preset = ThemePresets.ALL.first { it.id == "sage" }
    val lightScheme = preset.lightPalette.toMaterialColorScheme(isDark = false)
    val darkScheme = preset.darkPalette.toMaterialColorScheme(isDark = true)

    assertEquals(preset.lightPalette.primaryButtonArgb, lightScheme.primary.toArgbLong())
    assertEquals(preset.lightPalette.backgroundArgb, lightScheme.background.toArgbLong())
    assertEquals(preset.darkPalette.surfaceArgb, darkScheme.surface.toArgbLong())
    assertEquals(preset.darkPalette.borderArgb, darkScheme.outline.toArgbLong())
  }

  @Test
  fun `SavedCustomThemes persist across DataStore restarts and preserve light dark system mode separation`() =
    runTest(testDispatcher) {
      val prefsFile = File(tempFolder.root, "cassaforte_saved_themes_test.preferences_pb")
      val scope1 = CoroutineScope(SupervisorJob() + testDispatcher)
      val dataStore1 =
        PreferenceDataStoreFactory.create(scope = scope1, produceFile = { prefsFile })
      val repo1 =
        DataStoreAppPreferencesRepository(dataStore = dataStore1, ioDispatcher = testDispatcher)
      repo1.awaitLoaded()

      val customLight =
        CustomThemePalette(
          primaryButtonArgb = 0xFF102030,
          secondaryArgb = 0xFF203040,
          primaryTextArgb = 0xFF050505,
          secondaryTextArgb = 0xFF445566,
          selectedButtonArgb = 0xFF1A3A5A,
          selectedButtonTextArgb = 0xFFFFFFFF,
          borderArgb = 0xFFCCDDEE,
          iconArgb = 0xFF112233,
          backgroundArgb = 0xFFF5F7FA,
          surfaceArgb = 0xFFFFFFFF,
        )
      val customDark =
        CustomThemePalette(
          primaryButtonArgb = 0xFF90CAF9,
          secondaryArgb = 0xFF78909C,
          primaryTextArgb = 0xFFECEFF1,
          secondaryTextArgb = 0xFFB0BEC5,
          selectedButtonArgb = 0xFF64B5F6,
          selectedButtonTextArgb = 0xFF0A1929,
          borderArgb = 0xFF263238,
          iconArgb = 0xFFCFD8DC,
          backgroundArgb = 0xFF0A0E14,
          surfaceArgb = 0xFF131A24,
        )

      repo1.setThemePreference(ThemePreference.SYSTEM)
      repo1.setPalette(isDark = false, palette = customLight)
      repo1.setPalette(isDark = true, palette = customDark)

      val saved = repo1.saveCustomTheme("Notte Artica")
      assertNotNull(saved)
      repo1.resetPaletteToDefault(isDark = false)
      repo1.resetPaletteToDefault(isDark = true)
      repo1.flush()
      scope1.cancel()

      // Reopen DataStore on fresh repository instance simulating app restart
      val scope2 = CoroutineScope(SupervisorJob() + testDispatcher)
      val dataStore2 =
        PreferenceDataStoreFactory.create(scope = scope2, produceFile = { prefsFile })
      val repo2 =
        DataStoreAppPreferencesRepository(dataStore = dataStore2, ioDispatcher = testDispatcher)
      repo2.awaitLoaded()

      assertEquals(1, repo2.savedCustomThemes.value.size)
      val reloaded = repo2.savedCustomThemes.value.first()
      assertEquals("Notte Artica", reloaded.name)
      assertEquals(customLight, reloaded.toLightCustomPalette())
      assertEquals(customDark, reloaded.toDarkCustomPalette())

      // Apply saved theme: applies both palettes immediately while keeping ThemePreference.SYSTEM intact
      repo2.applySavedCustomTheme(reloaded.id)
      assertEquals(ThemePreference.SYSTEM, repo2.themePreference.value)
      assertEquals(customLight, repo2.lightPalette.value)
      assertEquals(customDark, repo2.darkPalette.value)
      scope2.cancel()
    }

  @Test
  fun `SettingsViewModel supports save apply edit duplicate and delete of custom themes`() =
    runTest(testDispatcher) {
      val prefsRepo = InMemoryAppPreferencesRepository()
      val authRepo =
        VaultAuthRepository(
          storage = com.example.data.security.InMemoryAuthStorage(),
          pbkdf2Iterations = 1_000,
        )
      val sessionManager = VaultSessionManager(authRepository = authRepo)
      val viewModel = SettingsViewModel(prefsRepo, authRepo, sessionManager)

      viewModel.onThemeSelected(ThemePreference.LIGHT)
      viewModel.onUpdatePaletteColor(ThemeColorSlot.BACKGROUND, 0xFFF0F4F8L)
      viewModel.openSaveCustomThemeDialog()
      viewModel.onSavedThemeNameChanged("Oceano Chiaro")
      viewModel.confirmSavedThemeDialog()
      advanceUntilIdle()

      assertEquals(1, prefsRepo.savedCustomThemes.value.size)
      val firstTheme = prefsRepo.savedCustomThemes.value.first()
      assertEquals("Oceano Chiaro", firstTheme.name)

      // Duplicate theme
      viewModel.duplicateSavedCustomTheme(firstTheme.id)
      advanceUntilIdle()
      assertEquals(2, prefsRepo.savedCustomThemes.value.size)

      // Edit name without overwriting colors
      viewModel.openEditSavedCustomThemeDialog(firstTheme)
      viewModel.onSavedThemeNameChanged("Oceano Rivisto")
      viewModel.onSavedThemeOverwriteColorsChanged(false)
      viewModel.confirmSavedThemeDialog()
      advanceUntilIdle()
      assertTrue(prefsRepo.savedCustomThemes.value.any { it.name == "Oceano Rivisto" })

      // Delete with confirmation
      val toDelete = prefsRepo.savedCustomThemes.value.first { it.name == "Oceano Rivisto" }
      viewModel.requestDeleteSavedCustomTheme(toDelete)
      viewModel.confirmDeleteSavedCustomTheme()
      advanceUntilIdle()
      assertEquals(1, prefsRepo.savedCustomThemes.value.size)
      assertEquals(ThemePreference.LIGHT, prefsRepo.themePreference.value)
    }

  @Test
  fun `ThemeTransferCodec roundtrips export and import json and rejects invalid payloads`() {
    val light = ThemePresets.ALL.first { it.id == "navy" }.lightPalette
    val dark = ThemePresets.ALL.first { it.id == "navy" }.darkPalette
    val json = ThemeTransferCodec.encodeExportPackage("Blu Notte", light, dark, exportedAtMillis = 123456789L)

    val decoded = ThemeTransferCodec.decodeImportPackage(json)
    assertNotNull(decoded)
    assertEquals("Blu Notte", decoded!!.name)
    assertEquals(light, decoded.lightPalette)
    assertEquals(dark, decoded.darkPalette)
    assertEquals("blu_notte.cassafortetheme.json", ThemeTransferCodec.suggestedFileName("Blu Notte!"))

    // Reject wrong format, wrong version, invalid hex, blank name, oversized JSON
    assertNull(ThemeTransferCodec.decodeImportPackage(""))
    assertNull(ThemeTransferCodec.decodeImportPackage(json.replace("CASSAFORTE_THEME_V1", "OTHER_FORMAT")))
    assertNull(ThemeTransferCodec.decodeImportPackage(json.replace("\"version\": 1", "\"version\": 99")))
    assertNull(ThemeTransferCodec.decodeImportPackage(json.replace(ThemeContrastChecker.formatHex(light.backgroundArgb), "#ZZZZZZ")))
    assertNull(ThemeTransferCodec.decodeImportPackage(json.replace("\"name\": \"Blu Notte\"", "\"name\": \"   \"")))
    val oversized = json + " ".repeat(ThemeTransferCodec.MAX_THEME_JSON_BYTES + 16)
    assertNull(ThemeTransferCodec.decodeImportPackage(oversized))
  }

  @Test
  fun `InMemoryAppPreferencesRepository and SettingsViewModel export active or saved theme and import with duplicate disambiguation`() =
    runTest(testDispatcher) {
      val prefsRepo = InMemoryAppPreferencesRepository()
      val authRepo =
        VaultAuthRepository(
          storage = com.example.data.security.InMemoryAuthStorage(),
          pbkdf2Iterations = 1_000,
        )
      val sessionManager = VaultSessionManager(authRepository = authRepo)
      val viewModel = SettingsViewModel(prefsRepo, authRepo, sessionManager)

      val sage = ThemePresets.ALL.first { it.id == "sage" }
      prefsRepo.setDynamicColorEnabled(false)
      prefsRepo.setPalette(isDark = false, palette = sage.lightPalette)
      prefsRepo.setPalette(isDark = true, palette = sage.darkPalette)

      val (activeFile, activeJson) = viewModel.exportActiveThemePackage("Tema Salvia")
      assertEquals("tema_salvia.cassafortetheme.json", activeFile)
      val parsedActive = ThemeTransferCodec.decodeImportPackage(activeJson)
      assertNotNull(parsedActive)
      assertEquals(sage.lightPalette, parsedActive!!.lightPalette)
      assertEquals(sage.darkPalette, parsedActive.darkPalette)

      // Reset current theme and import activeJson back via ViewModel
      prefsRepo.resetPaletteToDefault(isDark = false)
      prefsRepo.resetPaletteToDefault(isDark = true)
      viewModel.importCustomThemeFromJson(activeJson)
      advanceUntilIdle()

      assertEquals(1, prefsRepo.savedCustomThemes.value.size)
      assertEquals("Tema Salvia", prefsRepo.savedCustomThemes.value.first().name)
      assertEquals(sage.lightPalette, prefsRepo.lightPalette.value)
      assertEquals(sage.darkPalette, prefsRepo.darkPalette.value)

      // Importing again with the same name auto-disambiguates case-insensitively
      viewModel.importCustomThemeFromJson(activeJson.replace("Tema Salvia", "tema salvia"))
      advanceUntilIdle()
      assertEquals(2, prefsRepo.savedCustomThemes.value.size)
      assertTrue(prefsRepo.savedCustomThemes.value.any { it.name == "tema salvia (2)" })

      // Export specific saved theme by ID
      val savedId = prefsRepo.savedCustomThemes.value.first().id
      val savedExport = viewModel.exportSavedThemePackage(savedId)
      assertNotNull(savedExport)
      assertTrue(savedExport!!.first.endsWith(".cassafortetheme.json"))
      assertNotNull(ThemeTransferCodec.decodeImportPackage(savedExport.second))
    }

  @Test
  fun `SettingsViewModel applyCurrentCustomTheme and applySavedCustomTheme disable dynamic colors and apply palettes`() =
    runTest(testDispatcher) {
      val prefsRepo = InMemoryAppPreferencesRepository()
      val authRepo =
        VaultAuthRepository(
          storage = com.example.data.security.InMemoryAuthStorage(),
          pbkdf2Iterations = 1_000,
        )
      val sessionManager = VaultSessionManager(authRepository = authRepo)
      val viewModel = SettingsViewModel(prefsRepo, authRepo, sessionManager)

      val navy = ThemePresets.ALL.first { it.id == "navy" }
      prefsRepo.setPalette(isDark = false, palette = navy.lightPalette)
      prefsRepo.setPalette(isDark = true, palette = navy.darkPalette)
      val saved = prefsRepo.saveCustomTheme("Blu Navy")!!

      // Enable dynamic colors so custom theme is temporarily overridden
      prefsRepo.setDynamicColorEnabled(true)
      assertTrue(prefsRepo.dynamicColorEnabled.value)

      // Tapping "Applica tema" on current generated theme disables dynamic color and emits snackbar
      viewModel.applyCurrentCustomTheme()
      advanceUntilIdle()
      assertFalse(prefsRepo.dynamicColorEnabled.value)
      assertEquals(navy.lightPalette, prefsRepo.lightPalette.value)
      assertEquals(navy.darkPalette, prefsRepo.darkPalette.value)
      assertEquals(
        R.string.custom_theme_current_applied_snackbar,
        viewModel.uiState.first { it.snackbarMessageRes != null }.snackbarMessageRes,
      )
      viewModel.consumeSnackbar()

      // Switch to different palettes + dynamic color ON, then apply saved theme
      prefsRepo.resetPaletteToDefault(isDark = false)
      prefsRepo.setDynamicColorEnabled(true)
      viewModel.applySavedCustomTheme(saved.id)
      advanceUntilIdle()

      assertFalse(prefsRepo.dynamicColorEnabled.value)
      assertEquals(navy.lightPalette, prefsRepo.lightPalette.value)
      assertEquals(navy.darkPalette, prefsRepo.darkPalette.value)
      val state = viewModel.uiState.first { it.snackbarMessageRes != null }
      assertEquals(R.string.custom_theme_applied_snackbar, state.snackbarMessageRes)
      assertEquals("Blu Navy", state.snackbarMessageArg)
    }

  private fun androidx.compose.ui.graphics.Color.toArgbLong(): Long {
    val a = (alpha * 255f + 0.5f).toInt().coerceIn(0, 255).toLong()
    val r = (red * 255f + 0.5f).toInt().coerceIn(0, 255).toLong()
    val g = (green * 255f + 0.5f).toInt().coerceIn(0, 255).toLong()
    val b = (blue * 255f + 0.5f).toInt().coerceIn(0, 255).toLong()
    return (a shl 24) or (r shl 16) or (g shl 8) or b
  }
}
