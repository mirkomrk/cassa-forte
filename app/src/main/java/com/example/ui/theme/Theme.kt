package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.model.CustomThemePalette
import com.example.model.ThemePreference

@Immutable
data class VaultCustomColors(
  val primaryButton: Color,
  val secondary: Color,
  val primaryText: Color,
  val secondaryText: Color,
  val selectedButton: Color,
  val selectedButtonText: Color,
  val border: Color,
  val icon: Color,
  val background: Color,
  val surface: Color,
)

val LocalVaultCustomColors =
  staticCompositionLocalOf {
    CustomThemePalette.DEFAULT_LIGHT.toVaultCustomColors()
  }

object VaultThemeColors {
  val current: VaultCustomColors
    @Composable
    @ReadOnlyComposable
    get() = LocalVaultCustomColors.current
}

fun CustomThemePalette.toVaultCustomColors(): VaultCustomColors =
  VaultCustomColors(
    primaryButton = Color(primaryButtonArgb),
    secondary = Color(secondaryArgb),
    primaryText = Color(primaryTextArgb),
    secondaryText = Color(secondaryTextArgb),
    selectedButton = Color(selectedButtonArgb),
    selectedButtonText = Color(selectedButtonTextArgb),
    border = Color(borderArgb),
    icon = Color(iconArgb),
    background = Color(backgroundArgb),
    surface = Color(surfaceArgb),
  )

fun CustomThemePalette.toMaterialColorScheme(isDark: Boolean): ColorScheme {
  val primary = Color(primaryButtonArgb)
  val onPrimary = Color(ThemeContrastChecker.bestOnColorArgb(primaryButtonArgb))
  val secondary = Color(secondaryArgb)
  val onSecondary = Color(ThemeContrastChecker.bestOnColorArgb(secondaryArgb))
  val primaryContainer = Color(selectedButtonArgb)
  val onPrimaryContainer = Color(selectedButtonTextArgb)
  val secondaryContainer = Color(ThemeContrastChecker.blendArgb(secondaryArgb, surfaceArgb, 0.14f))
  val onSecondaryContainer = Color(primaryTextArgb)
  val tertiary = Color(secondaryArgb)
  val onTertiary = Color(ThemeContrastChecker.bestOnColorArgb(secondaryArgb))
  val tertiaryContainer = Color(ThemeContrastChecker.blendArgb(primaryTextArgb, surfaceArgb, 0.08f))
  val onTertiaryContainer = Color(primaryTextArgb)
  val background = Color(backgroundArgb)
  val onBackground = Color(primaryTextArgb)
  val surface = Color(surfaceArgb)
  val onSurface = Color(primaryTextArgb)
  val surfaceVariant = Color(ThemeContrastChecker.blendArgb(primaryTextArgb, surfaceArgb, 0.05f))
  val onSurfaceVariant = Color(secondaryTextArgb)
  val surfaceContainerLow = Color(ThemeContrastChecker.blendArgb(surfaceArgb, backgroundArgb, 0.65f))
  val surfaceContainer = Color(surfaceArgb)
  val surfaceContainerHigh =
    Color(ThemeContrastChecker.blendArgb(primaryTextArgb, surfaceArgb, 0.07f))
  val outline = Color(borderArgb)
  val outlineVariant = Color(borderArgb)

  return if (isDark) {
    darkColorScheme(
      primary = primary,
      onPrimary = onPrimary,
      primaryContainer = primaryContainer,
      onPrimaryContainer = onPrimaryContainer,
      secondary = secondary,
      onSecondary = onSecondary,
      secondaryContainer = secondaryContainer,
      onSecondaryContainer = onSecondaryContainer,
      tertiary = tertiary,
      onTertiary = onTertiary,
      tertiaryContainer = tertiaryContainer,
      onTertiaryContainer = onTertiaryContainer,
      background = background,
      onBackground = onBackground,
      surface = surface,
      onSurface = onSurface,
      surfaceVariant = surfaceVariant,
      onSurfaceVariant = onSurfaceVariant,
      surfaceContainerLowest = background,
      surfaceContainerLow = surfaceContainerLow,
      surfaceContainer = surfaceContainer,
      surfaceContainerHigh = surfaceContainerHigh,
      surfaceContainerHighest = surfaceContainerHigh,
      outline = outline,
      outlineVariant = outlineVariant,
      error = VaultErrorDark,
      onError = VaultOnErrorDark,
      errorContainer = VaultErrorContainerDark,
      onErrorContainer = VaultOnErrorContainerDark,
    )
  } else {
    lightColorScheme(
      primary = primary,
      onPrimary = onPrimary,
      primaryContainer = primaryContainer,
      onPrimaryContainer = onPrimaryContainer,
      secondary = secondary,
      onSecondary = onSecondary,
      secondaryContainer = secondaryContainer,
      onSecondaryContainer = onSecondaryContainer,
      tertiary = tertiary,
      onTertiary = onTertiary,
      tertiaryContainer = tertiaryContainer,
      onTertiaryContainer = onTertiaryContainer,
      background = background,
      onBackground = onBackground,
      surface = surface,
      onSurface = onSurface,
      surfaceVariant = surfaceVariant,
      onSurfaceVariant = onSurfaceVariant,
      surfaceContainerLowest = background,
      surfaceContainerLow = surfaceContainerLow,
      surfaceContainer = surfaceContainer,
      surfaceContainerHigh = surfaceContainerHigh,
      surfaceContainerHighest = surfaceContainerHigh,
      outline = outline,
      outlineVariant = outlineVariant,
      error = VaultErrorLight,
      onError = VaultOnErrorLight,
      errorContainer = VaultErrorContainerLight,
      onErrorContainer = VaultOnErrorContainerLight,
    )
  }
}

private fun ColorScheme.toVaultCustomColorsFromScheme(): VaultCustomColors =
  VaultCustomColors(
    primaryButton = primary,
    secondary = secondary,
    primaryText = onBackground,
    secondaryText = onSurfaceVariant,
    selectedButton = primaryContainer,
    selectedButtonText = onPrimaryContainer,
    border = outlineVariant,
    icon = onSurface,
    background = background,
    surface = surface,
  )

@Composable
fun VaultTheme(
  themePreference: ThemePreference = ThemePreference.SYSTEM,
  dynamicColor: Boolean = false,
  lightPalette: CustomThemePalette = CustomThemePalette.DEFAULT_LIGHT,
  darkPalette: CustomThemePalette = CustomThemePalette.DEFAULT_DARK,
  content: @Composable () -> Unit,
) {
  val systemDark = isSystemInDarkTheme()
  val darkTheme =
    when (themePreference) {
      ThemePreference.SYSTEM -> systemDark
      ThemePreference.LIGHT -> false
      ThemePreference.DARK -> true
    }

  val activePalette = if (darkTheme) darkPalette else lightPalette

  val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
  val colorScheme =
    if (useDynamic) {
      val context = LocalContext.current
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
      activePalette.toMaterialColorScheme(isDark = darkTheme)
    }

  val customColors =
    if (useDynamic) {
      colorScheme.toVaultCustomColorsFromScheme()
    } else {
      activePalette.toVaultCustomColors()
    }

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        val lightSystemBars =
          ThemeContrastChecker.relativeLuminance(
            if (useDynamic) colorScheme.background.value.toLong() else activePalette.backgroundArgb
          ) > 0.45
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = lightSystemBars
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = lightSystemBars
      }
    }
  }

  CompositionLocalProvider(LocalVaultCustomColors provides customColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = VaultTypography,
      shapes = VaultShapes,
      content = content,
    )
  }
}
