package com.example.model

import androidx.annotation.StringRes
import com.example.R
import com.example.ui.theme.ThemeContrastChecker
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

enum class ThemeColorSlot(@StringRes val labelRes: Int) {
  PRIMARY_BUTTON(R.string.color_slot_primary_button),
  SECONDARY(R.string.color_slot_secondary),
  PRIMARY_TEXT(R.string.color_slot_primary_text),
  SECONDARY_TEXT(R.string.color_slot_secondary_text),
  SELECTED_BUTTON(R.string.color_slot_selected_button),
  SELECTED_BUTTON_TEXT(R.string.color_slot_selected_button_text),
  BORDER(R.string.color_slot_border),
  ICON(R.string.color_slot_icon),
  BACKGROUND(R.string.color_slot_background),
  SURFACE(R.string.color_slot_surface),
}

data class CustomThemePalette(
  val primaryButtonArgb: Long,
  val secondaryArgb: Long,
  val primaryTextArgb: Long,
  val secondaryTextArgb: Long,
  val selectedButtonArgb: Long,
  val selectedButtonTextArgb: Long,
  val borderArgb: Long,
  val iconArgb: Long,
  val backgroundArgb: Long,
  val surfaceArgb: Long,
) {
  fun colorFor(slot: ThemeColorSlot): Long =
    when (slot) {
      ThemeColorSlot.PRIMARY_BUTTON -> primaryButtonArgb
      ThemeColorSlot.SECONDARY -> secondaryArgb
      ThemeColorSlot.PRIMARY_TEXT -> primaryTextArgb
      ThemeColorSlot.SECONDARY_TEXT -> secondaryTextArgb
      ThemeColorSlot.SELECTED_BUTTON -> selectedButtonArgb
      ThemeColorSlot.SELECTED_BUTTON_TEXT -> selectedButtonTextArgb
      ThemeColorSlot.BORDER -> borderArgb
      ThemeColorSlot.ICON -> iconArgb
      ThemeColorSlot.BACKGROUND -> backgroundArgb
      ThemeColorSlot.SURFACE -> surfaceArgb
    }

  fun withColor(slot: ThemeColorSlot, argb: Long): CustomThemePalette =
    when (slot) {
      ThemeColorSlot.PRIMARY_BUTTON -> copy(primaryButtonArgb = argb)
      ThemeColorSlot.SECONDARY -> copy(secondaryArgb = argb)
      ThemeColorSlot.PRIMARY_TEXT -> copy(primaryTextArgb = argb)
      ThemeColorSlot.SECONDARY_TEXT -> copy(secondaryTextArgb = argb)
      ThemeColorSlot.SELECTED_BUTTON -> copy(selectedButtonArgb = argb)
      ThemeColorSlot.SELECTED_BUTTON_TEXT -> copy(selectedButtonTextArgb = argb)
      ThemeColorSlot.BORDER -> copy(borderArgb = argb)
      ThemeColorSlot.ICON -> copy(iconArgb = argb)
      ThemeColorSlot.BACKGROUND -> copy(backgroundArgb = argb)
      ThemeColorSlot.SURFACE -> copy(surfaceArgb = argb)
    }

  companion object {
    val DEFAULT_LIGHT =
      CustomThemePalette(
        primaryButtonArgb = 0xFF111827,
        secondaryArgb = 0xFF4B5563,
        primaryTextArgb = 0xFF111827,
        secondaryTextArgb = 0xFF525866,
        selectedButtonArgb = 0xFF111827,
        selectedButtonTextArgb = 0xFFFFFFFF,
        borderArgb = 0xFFD8DEE6,
        iconArgb = 0xFF1F2937,
        backgroundArgb = 0xFFF8F9FB,
        surfaceArgb = 0xFFFFFFFF,
      )

    val DEFAULT_DARK =
      CustomThemePalette(
        primaryButtonArgb = 0xFFF3F4F6,
        secondaryArgb = 0xFF9CA3AF,
        primaryTextArgb = 0xFFF9FAFB,
        secondaryTextArgb = 0xFF9CA3AF,
        selectedButtonArgb = 0xFFE5E7EB,
        selectedButtonTextArgb = 0xFF111827,
        borderArgb = 0xFF2A303C,
        iconArgb = 0xFFE5E7EB,
        backgroundArgb = 0xFF0B0D11,
        surfaceArgb = 0xFF141820,
      )

    fun defaultFor(isDark: Boolean): CustomThemePalette =
      if (isDark) DEFAULT_DARK else DEFAULT_LIGHT
  }
}

data class ThemePreset(
  val id: String,
  @StringRes val nameRes: Int,
  val lightPalette: CustomThemePalette,
  val darkPalette: CustomThemePalette,
)

object ThemePresets {
  val ALL: List<ThemePreset> =
    listOf(
      ThemePreset(
        id = "minimal",
        nameRes = R.string.custom_theme_preset_original,
        lightPalette = CustomThemePalette.DEFAULT_LIGHT,
        darkPalette = CustomThemePalette.DEFAULT_DARK,
      ),
      ThemePreset(
        id = "navy",
        nameRes = R.string.custom_theme_preset_navy,
        lightPalette =
          CustomThemePalette(
            primaryButtonArgb = 0xFF1E3A5F,
            secondaryArgb = 0xFF475569,
            primaryTextArgb = 0xFF0F172A,
            secondaryTextArgb = 0xFF475569,
            selectedButtonArgb = 0xFF1E3A5F,
            selectedButtonTextArgb = 0xFFFFFFFF,
            borderArgb = 0xFFCBD5E1,
            iconArgb = 0xFF1E3A5F,
            backgroundArgb = 0xFFF4F7FB,
            surfaceArgb = 0xFFFFFFFF,
          ),
        darkPalette =
          CustomThemePalette(
            primaryButtonArgb = 0xFF93C5FD,
            secondaryArgb = 0xFF94A3B8,
            primaryTextArgb = 0xFFF1F5F9,
            secondaryTextArgb = 0xFF94A3B8,
            selectedButtonArgb = 0xFF60A5FA,
            selectedButtonTextArgb = 0xFF0B1120,
            borderArgb = 0xFF263348,
            iconArgb = 0xFFBFDBFE,
            backgroundArgb = 0xFF0B111C,
            surfaceArgb = 0xFF131C2B,
          ),
      ),
      ThemePreset(
        id = "sage",
        nameRes = R.string.custom_theme_preset_sage,
        lightPalette =
          CustomThemePalette(
            primaryButtonArgb = 0xFF1F4E43,
            secondaryArgb = 0xFF4B635C,
            primaryTextArgb = 0xFF11221D,
            secondaryTextArgb = 0xFF4B635C,
            selectedButtonArgb = 0xFF1F4E43,
            selectedButtonTextArgb = 0xFFFFFFFF,
            borderArgb = 0xFFD0DDD8,
            iconArgb = 0xFF1F4E43,
            backgroundArgb = 0xFFF4F8F6,
            surfaceArgb = 0xFFFFFFFF,
          ),
        darkPalette =
          CustomThemePalette(
            primaryButtonArgb = 0xFF99F6E4,
            secondaryArgb = 0xFF8CA59E,
            primaryTextArgb = 0xFFECFDF5,
            secondaryTextArgb = 0xFF9BB4AC,
            selectedButtonArgb = 0xFF5EEAD4,
            selectedButtonTextArgb = 0xFF08221D,
            borderArgb = 0xFF233832,
            iconArgb = 0xFFCCFBF1,
            backgroundArgb = 0xFF0A1210,
            surfaceArgb = 0xFF121E1B,
          ),
      ),
      ThemePreset(
        id = "sand",
        nameRes = R.string.custom_theme_preset_sand,
        lightPalette =
          CustomThemePalette(
            primaryButtonArgb = 0xFF4A3728,
            secondaryArgb = 0xFF6D5A4B,
            primaryTextArgb = 0xFF231A13,
            secondaryTextArgb = 0xFF665649,
            selectedButtonArgb = 0xFF4A3728,
            selectedButtonTextArgb = 0xFFFFFFFF,
            borderArgb = 0xFFE2D8CE,
            iconArgb = 0xFF4A3728,
            backgroundArgb = 0xFFFAF7F2,
            surfaceArgb = 0xFFFFFFFF,
          ),
        darkPalette =
          CustomThemePalette(
            primaryButtonArgb = 0xFFEAD2B5,
            secondaryArgb = 0xFFA89888,
            primaryTextArgb = 0xFFFAF6F0,
            secondaryTextArgb = 0xFFB5A798,
            selectedButtonArgb = 0xFFD6B28B,
            selectedButtonTextArgb = 0xFF1F160E,
            borderArgb = 0xFF332A22,
            iconArgb = 0xFFEAD2B5,
            backgroundArgb = 0xFF120F0C,
            surfaceArgb = 0xFF1C1713,
          ),
      ),
    )
}

@JsonClass(generateAdapter = true)
data class SavedPaletteArgb(
  val primaryButtonArgb: Long,
  val secondaryArgb: Long,
  val primaryTextArgb: Long,
  val secondaryTextArgb: Long,
  val selectedButtonArgb: Long,
  val selectedButtonTextArgb: Long,
  val borderArgb: Long,
  val iconArgb: Long,
  val backgroundArgb: Long,
  val surfaceArgb: Long,
) {
  fun toPalette(): CustomThemePalette =
    CustomThemePalette(
      primaryButtonArgb = primaryButtonArgb,
      secondaryArgb = secondaryArgb,
      primaryTextArgb = primaryTextArgb,
      secondaryTextArgb = secondaryTextArgb,
      selectedButtonArgb = selectedButtonArgb,
      selectedButtonTextArgb = selectedButtonTextArgb,
      borderArgb = borderArgb,
      iconArgb = iconArgb,
      backgroundArgb = backgroundArgb,
      surfaceArgb = surfaceArgb,
    )

  companion object {
    fun fromPalette(palette: CustomThemePalette): SavedPaletteArgb =
      SavedPaletteArgb(
        primaryButtonArgb = palette.primaryButtonArgb,
        secondaryArgb = palette.secondaryArgb,
        primaryTextArgb = palette.primaryTextArgb,
        secondaryTextArgb = palette.secondaryTextArgb,
        selectedButtonArgb = palette.selectedButtonArgb,
        selectedButtonTextArgb = palette.selectedButtonTextArgb,
        borderArgb = palette.borderArgb,
        iconArgb = palette.iconArgb,
        backgroundArgb = palette.backgroundArgb,
        surfaceArgb = palette.surfaceArgb,
      )
  }
}

@JsonClass(generateAdapter = true)
data class SavedCustomTheme(
  val id: String,
  val name: String,
  val lightPalette: SavedPaletteArgb,
  val darkPalette: SavedPaletteArgb,
  val updatedAtMillis: Long,
) {
  fun toLightCustomPalette(): CustomThemePalette = lightPalette.toPalette()

  fun toDarkCustomPalette(): CustomThemePalette = darkPalette.toPalette()

  companion object {
    fun create(
      id: String,
      name: String,
      light: CustomThemePalette,
      dark: CustomThemePalette,
      updatedAtMillis: Long = System.currentTimeMillis(),
    ): SavedCustomTheme =
      SavedCustomTheme(
        id = id,
        name = name.trim(),
        lightPalette = SavedPaletteArgb.fromPalette(light),
        darkPalette = SavedPaletteArgb.fromPalette(dark),
        updatedAtMillis = updatedAtMillis,
      )
  }
}

@JsonClass(generateAdapter = true)
data class SavedCustomThemeListDto(
  val items: List<SavedCustomTheme> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ExportedThemePaletteHex(
  val primaryButton: String,
  val secondary: String,
  val primaryText: String,
  val secondaryText: String,
  val selectedButton: String,
  val selectedButtonText: String,
  val border: String,
  val icon: String,
  val background: String,
  val surface: String,
) {
  fun toPaletteOrNull(): CustomThemePalette? {
    val pb = ThemeContrastChecker.parseHexOrNull(primaryButton) ?: return null
    val sec = ThemeContrastChecker.parseHexOrNull(secondary) ?: return null
    val pt = ThemeContrastChecker.parseHexOrNull(primaryText) ?: return null
    val st = ThemeContrastChecker.parseHexOrNull(secondaryText) ?: return null
    val sb = ThemeContrastChecker.parseHexOrNull(selectedButton) ?: return null
    val sbt = ThemeContrastChecker.parseHexOrNull(selectedButtonText) ?: return null
    val br = ThemeContrastChecker.parseHexOrNull(border) ?: return null
    val ic = ThemeContrastChecker.parseHexOrNull(icon) ?: return null
    val bg = ThemeContrastChecker.parseHexOrNull(background) ?: return null
    val sf = ThemeContrastChecker.parseHexOrNull(surface) ?: return null
    return CustomThemePalette(
      primaryButtonArgb = pb,
      secondaryArgb = sec,
      primaryTextArgb = pt,
      secondaryTextArgb = st,
      selectedButtonArgb = sb,
      selectedButtonTextArgb = sbt,
      borderArgb = br,
      iconArgb = ic,
      backgroundArgb = bg,
      surfaceArgb = sf,
    )
  }

  companion object {
    fun fromPalette(palette: CustomThemePalette): ExportedThemePaletteHex =
      ExportedThemePaletteHex(
        primaryButton = ThemeContrastChecker.formatHex(palette.primaryButtonArgb),
        secondary = ThemeContrastChecker.formatHex(palette.secondaryArgb),
        primaryText = ThemeContrastChecker.formatHex(palette.primaryTextArgb),
        secondaryText = ThemeContrastChecker.formatHex(palette.secondaryTextArgb),
        selectedButton = ThemeContrastChecker.formatHex(palette.selectedButtonArgb),
        selectedButtonText = ThemeContrastChecker.formatHex(palette.selectedButtonTextArgb),
        border = ThemeContrastChecker.formatHex(palette.borderArgb),
        icon = ThemeContrastChecker.formatHex(palette.iconArgb),
        background = ThemeContrastChecker.formatHex(palette.backgroundArgb),
        surface = ThemeContrastChecker.formatHex(palette.surfaceArgb),
      )
  }
}

@JsonClass(generateAdapter = true)
data class ExportedCustomThemePackage(
  val format: String = ThemeTransferCodec.THEME_FORMAT_V1,
  val version: Int = ThemeTransferCodec.THEME_VERSION_V1,
  val name: String,
  val exportedAtMillis: Long = System.currentTimeMillis(),
  val light: ExportedThemePaletteHex,
  val dark: ExportedThemePaletteHex,
)

data class ImportedCustomThemeData(
  val name: String,
  val lightPalette: CustomThemePalette,
  val darkPalette: CustomThemePalette,
)

object ThemeTransferCodec {
  const val THEME_FORMAT_V1 = "CASSAFORTE_THEME_V1"
  const val THEME_VERSION_V1 = 1
  const val MAX_THEME_JSON_BYTES = 64 * 1024
  const val MAX_THEME_NAME_LENGTH = 60

  private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
  private val adapter = moshi.adapter(ExportedCustomThemePackage::class.java).indent("  ")

  fun encodeExportPackage(
    name: String,
    light: CustomThemePalette,
    dark: CustomThemePalette,
    exportedAtMillis: Long = System.currentTimeMillis(),
  ): String {
    val cleanName = name.trim().ifBlank { "Tema Cassa Forte" }.take(MAX_THEME_NAME_LENGTH)
    return adapter.toJson(
      ExportedCustomThemePackage(
        format = THEME_FORMAT_V1,
        version = THEME_VERSION_V1,
        name = cleanName,
        exportedAtMillis = exportedAtMillis,
        light = ExportedThemePaletteHex.fromPalette(light),
        dark = ExportedThemePaletteHex.fromPalette(dark),
      )
    )
  }

  fun decodeImportPackage(json: String): ImportedCustomThemeData? {
    if (json.isBlank()) return null
    if (json.toByteArray(Charsets.UTF_8).size > MAX_THEME_JSON_BYTES) return null
    val pkg = runCatching { adapter.fromJson(json) }.getOrNull() ?: return null
    if (pkg.format != THEME_FORMAT_V1 || pkg.version != THEME_VERSION_V1) return null
    val cleanName = pkg.name.trim().take(MAX_THEME_NAME_LENGTH)
    if (cleanName.isEmpty()) return null
    val light = pkg.light.toPaletteOrNull() ?: return null
    val dark = pkg.dark.toPaletteOrNull() ?: return null
    return ImportedCustomThemeData(
      name = cleanName,
      lightPalette = light,
      darkPalette = dark,
    )
  }

  fun suggestedFileName(name: String): String {
    val slug =
      name
        .trim()
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(40)
        .ifEmpty { "tema_cassaforte" }
    return "$slug.cassafortetheme.json"
  }
}
