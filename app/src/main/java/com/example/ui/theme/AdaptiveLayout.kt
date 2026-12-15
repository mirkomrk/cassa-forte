package com.example.ui.theme

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Container-based Material 3 adaptive breakpoints computed strictly from available
 * layout constraints (`maxWidth`, `maxHeight`) rather than full-screen `LocalConfiguration`.
 */
enum class VaultWidthClass {
  /** Very narrow displays (`< 360.dp`) or compact split-screen panes. */
  ULTRA_COMPACT,

  /** Standard smartphones in portrait (`360.dp .. 599.dp`). */
  COMPACT,

  /** Foldables, small tablets, or landscape phones (`600.dp .. 839.dp`). */
  MEDIUM,

  /** Large tablets, unfolded devices, or desktop windows (`>= 840.dp`). */
  EXPANDED,
}

enum class VaultHeightClass {
  /** Landscape phones or short multi-window panes (`< 520.dp`). */
  COMPACT,

  /** Standard vertical screens (`520.dp .. 879.dp`). */
  MEDIUM,

  /** Tall tablets and desktop windows (`>= 880.dp`). */
  EXPANDED,
}

@Immutable
data class VaultAdaptiveSpec(
  val widthClass: VaultWidthClass,
  val heightClass: VaultHeightClass,
  val maxWidth: Dp,
  val maxHeight: Dp,
  val isUltraCompactWidth: Boolean,
  val isShortHeight: Boolean,
  val useNavigationRail: Boolean,
  val useTwoColumnLayout: Boolean,
  val useExpandedSplitPane: Boolean,
  val useSplitAuthLayout: Boolean,
  val gridColumns: Int,
  val horizontalPadding: Dp,
  val verticalPadding: Dp,
  val sectionSpacing: Dp,
  val singleColumnMaxWidth: Dp,
  val wideContentMaxWidth: Dp,
  val dialogMaxWidth: Dp,
  val pinButtonSize: Dp,
  val pinRowSpacing: Dp,
  val pinColumnSpacing: Dp,
  val patternMaxSize: Dp,
)

fun computeVaultAdaptiveSpec(maxWidth: Dp, maxHeight: Dp): VaultAdaptiveSpec {
  val widthClass =
    when {
      maxWidth < 360.dp -> VaultWidthClass.ULTRA_COMPACT
      maxWidth < 600.dp -> VaultWidthClass.COMPACT
      maxWidth < 840.dp -> VaultWidthClass.MEDIUM
      else -> VaultWidthClass.EXPANDED
    }

  val heightClass =
    when {
      maxHeight < 520.dp -> VaultHeightClass.COMPACT
      maxHeight < 880.dp -> VaultHeightClass.MEDIUM
      else -> VaultHeightClass.EXPANDED
    }

  val isUltraCompact = widthClass == VaultWidthClass.ULTRA_COMPACT
  val isShortHeight = heightClass == VaultHeightClass.COMPACT

  val useNavigationRail = maxWidth >= 600.dp
  val useTwoColumnLayout = maxWidth >= 720.dp
  val useExpandedSplitPane = maxWidth >= 840.dp
  val useSplitAuthLayout = maxWidth >= 600.dp || (isShortHeight && maxWidth >= 500.dp)

  val gridColumns =
    when {
      maxWidth >= 1100.dp -> 3
      maxWidth >= 600.dp -> 2
      else -> 1
    }

  val horizontalPadding =
    when (widthClass) {
      VaultWidthClass.ULTRA_COMPACT -> 14.dp
      VaultWidthClass.COMPACT -> 20.dp
      VaultWidthClass.MEDIUM -> 24.dp
      VaultWidthClass.EXPANDED -> 28.dp
    }

  val verticalPadding =
    when {
      isShortHeight || isUltraCompact -> 10.dp
      widthClass == VaultWidthClass.COMPACT -> 12.dp
      else -> 16.dp
    }

  val sectionSpacing =
    when {
      isShortHeight || isUltraCompact -> 12.dp
      widthClass == VaultWidthClass.COMPACT -> 14.dp
      else -> 16.dp
    }

  val singleColumnMaxWidth =
    when (widthClass) {
      VaultWidthClass.ULTRA_COMPACT,
      VaultWidthClass.COMPACT -> 600.dp
      VaultWidthClass.MEDIUM -> 680.dp
      VaultWidthClass.EXPANDED -> 720.dp
    }

  val wideContentMaxWidth =
    when {
      maxWidth >= 1200.dp -> 1160.dp
      else -> 1080.dp
    }

  val dialogMaxWidth =
    if (maxWidth >= 600.dp) 540.dp
    else (maxWidth - 28.dp).coerceAtLeast(280.dp)

  // Ensure PIN buttons keep >= 48.dp interactive target size on every display format
  val pinButtonSize =
    when {
      isShortHeight && maxHeight < 400.dp -> 50.dp
      isShortHeight -> 56.dp
      isUltraCompact -> 58.dp
      widthClass == VaultWidthClass.EXPANDED && maxHeight >= 760.dp -> 70.dp
      else -> 66.dp
    }

  val pinRowSpacing =
    when {
      isShortHeight -> 10.dp
      isUltraCompact -> 10.dp
      widthClass == VaultWidthClass.EXPANDED -> 16.dp
      else -> 14.dp
    }

  val pinColumnSpacing =
    when {
      isShortHeight -> 14.dp
      isUltraCompact -> 14.dp
      widthClass == VaultWidthClass.EXPANDED -> 26.dp
      else -> 22.dp
    }

  // Pattern grid scales smoothly between small phones, landscape mode, and tablets
  val maxAvailablePatternWidth =
    if (useSplitAuthLayout) (maxWidth * 0.42f) - 32.dp
    else maxWidth - (horizontalPadding * 2f)
  val maxAvailablePatternHeight =
    if (useSplitAuthLayout) maxHeight - 84.dp
    else (maxHeight * 0.44f)
  val rawPattern = minOf(maxAvailablePatternWidth, maxAvailablePatternHeight)
  val patternMaxSize =
    rawPattern.coerceIn(196.dp, if (widthClass == VaultWidthClass.EXPANDED) 320.dp else 288.dp)

  return VaultAdaptiveSpec(
    widthClass = widthClass,
    heightClass = heightClass,
    maxWidth = maxWidth,
    maxHeight = maxHeight,
    isUltraCompactWidth = isUltraCompact,
    isShortHeight = isShortHeight,
    useNavigationRail = useNavigationRail,
    useTwoColumnLayout = useTwoColumnLayout,
    useExpandedSplitPane = useExpandedSplitPane,
    useSplitAuthLayout = useSplitAuthLayout,
    gridColumns = gridColumns,
    horizontalPadding = horizontalPadding,
    verticalPadding = verticalPadding,
    sectionSpacing = sectionSpacing,
    singleColumnMaxWidth = singleColumnMaxWidth,
    wideContentMaxWidth = wideContentMaxWidth,
    dialogMaxWidth = dialogMaxWidth,
    pinButtonSize = pinButtonSize,
    pinRowSpacing = pinRowSpacing,
    pinColumnSpacing = pinColumnSpacing,
    patternMaxSize = patternMaxSize,
  )
}

@Composable
fun VaultAdaptiveContainer(
  modifier: Modifier = Modifier,
  content: @Composable BoxWithConstraintsScope.(VaultAdaptiveSpec) -> Unit,
) {
  BoxWithConstraints(modifier = modifier) {
    val spec = remember(maxWidth, maxHeight) { computeVaultAdaptiveSpec(maxWidth, maxHeight) }
    content(spec)
  }
}
