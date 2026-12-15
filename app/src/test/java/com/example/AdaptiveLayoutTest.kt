package com.example

import androidx.compose.ui.unit.dp
import com.example.ui.theme.VaultHeightClass
import com.example.ui.theme.VaultWidthClass
import com.example.ui.theme.computeVaultAdaptiveSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {

  @Test
  fun ultraCompactPhone_usesCompactSpacingAndSingleColumn() {
    val spec = computeVaultAdaptiveSpec(maxWidth = 320.dp, maxHeight = 568.dp)

    assertEquals(VaultWidthClass.ULTRA_COMPACT, spec.widthClass)
    assertEquals(VaultHeightClass.MEDIUM, spec.heightClass)
    assertTrue(spec.isUltraCompactWidth)
    assertFalse(spec.isShortHeight)
    assertFalse(spec.useNavigationRail)
    assertFalse(spec.useTwoColumnLayout)
    assertFalse(spec.useExpandedSplitPane)
    assertFalse(spec.useSplitAuthLayout)
    assertEquals(1, spec.gridColumns)
    assertEquals(14.dp, spec.horizontalPadding)
    assertTrue(spec.pinButtonSize >= 48.dp)
    assertTrue(spec.dialogMaxWidth >= 280.dp)
    assertTrue(spec.patternMaxSize >= 196.dp)
  }

  @Test
  fun standardCompactPhone_keepsBottomBarAndSingleColumn() {
    val spec = computeVaultAdaptiveSpec(maxWidth = 390.dp, maxHeight = 844.dp)

    assertEquals(VaultWidthClass.COMPACT, spec.widthClass)
    assertEquals(VaultHeightClass.MEDIUM, spec.heightClass)
    assertFalse(spec.isUltraCompactWidth)
    assertFalse(spec.isShortHeight)
    assertFalse(spec.useNavigationRail)
    assertFalse(spec.useTwoColumnLayout)
    assertFalse(spec.useExpandedSplitPane)
    assertFalse(spec.useSplitAuthLayout)
    assertEquals(1, spec.gridColumns)
    assertEquals(20.dp, spec.horizontalPadding)
    assertEquals(66.dp, spec.pinButtonSize)
  }

  @Test
  fun shortLandscapePhone_enablesSplitAuthWhileKeepingMinTouchTargets() {
    val compactLandscape = computeVaultAdaptiveSpec(maxWidth = 540.dp, maxHeight = 360.dp)
    assertEquals(VaultWidthClass.COMPACT, compactLandscape.widthClass)
    assertEquals(VaultHeightClass.COMPACT, compactLandscape.heightClass)
    assertTrue(compactLandscape.isShortHeight)
    assertFalse(compactLandscape.useNavigationRail)
    assertTrue(compactLandscape.useSplitAuthLayout)
    assertTrue(compactLandscape.pinButtonSize >= 48.dp)
    assertTrue(compactLandscape.patternMaxSize >= 196.dp)

    val wideLandscape = computeVaultAdaptiveSpec(maxWidth = 640.dp, maxHeight = 360.dp)
    assertEquals(VaultWidthClass.MEDIUM, wideLandscape.widthClass)
    assertEquals(VaultHeightClass.COMPACT, wideLandscape.heightClass)
    assertTrue(wideLandscape.useNavigationRail)
    assertFalse(wideLandscape.useTwoColumnLayout)
    assertFalse(wideLandscape.useExpandedSplitPane)
    assertTrue(wideLandscape.useSplitAuthLayout)
    assertEquals(2, wideLandscape.gridColumns)
    assertTrue(wideLandscape.pinButtonSize >= 48.dp)
  }

  @Test
  fun mediumFoldableAndPortraitTablet_usesRailTwoColumnGridAndBoundedDialog() {
    val spec = computeVaultAdaptiveSpec(maxWidth = 768.dp, maxHeight = 1024.dp)

    assertEquals(VaultWidthClass.MEDIUM, spec.widthClass)
    assertEquals(VaultHeightClass.EXPANDED, spec.heightClass)
    assertTrue(spec.useNavigationRail)
    assertTrue(spec.useTwoColumnLayout)
    assertFalse(spec.useExpandedSplitPane)
    assertTrue(spec.useSplitAuthLayout)
    assertEquals(2, spec.gridColumns)
    assertEquals(540.dp, spec.dialogMaxWidth)
  }

  @Test
  fun expandedTablet_scalesToSplitPaneAndThreeColumnGridOnWideDisplays() {
    val expandedTablet = computeVaultAdaptiveSpec(maxWidth = 840.dp, maxHeight = 900.dp)
    assertEquals(VaultWidthClass.EXPANDED, expandedTablet.widthClass)
    assertEquals(VaultHeightClass.EXPANDED, expandedTablet.heightClass)
    assertTrue(expandedTablet.useNavigationRail)
    assertTrue(expandedTablet.useTwoColumnLayout)
    assertTrue(expandedTablet.useExpandedSplitPane)
    assertTrue(expandedTablet.useSplitAuthLayout)
    assertEquals(2, expandedTablet.gridColumns)
    assertEquals(540.dp, expandedTablet.dialogMaxWidth)
    assertEquals(70.dp, expandedTablet.pinButtonSize)
    assertTrue(expandedTablet.patternMaxSize <= 320.dp)

    val ultraWideTablet = computeVaultAdaptiveSpec(maxWidth = 1150.dp, maxHeight = 800.dp)
    assertEquals(VaultWidthClass.EXPANDED, ultraWideTablet.widthClass)
    assertEquals(3, ultraWideTablet.gridColumns)
    assertEquals(540.dp, ultraWideTablet.dialogMaxWidth)
    assertTrue(ultraWideTablet.useExpandedSplitPane)
  }
}
