package com.example.ui.theme

import androidx.annotation.StringRes
import com.example.R
import com.example.model.CustomThemePalette
import com.example.model.ThemeColorSlot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class ContrastWarning(
  val slotToFix: ThemeColorSlot,
  @StringRes val pairLabelRes: Int,
  val contrastRatio: Float,
  val suggestedArgb: Long,
)

object ThemeContrastChecker {
  const val MIN_TEXT_CONTRAST = 4.5f
  const val MIN_SECONDARY_CONTRAST = 4.0f
  const val MIN_ICON_CONTRAST = 3.0f

  fun relativeLuminance(argb: Long): Double {
    val r = ((argb shr 16) and 0xFFL) / 255.0
    val g = ((argb shr 8) and 0xFFL) / 255.0
    val b = (argb and 0xFFL) / 255.0

    fun linearize(channel: Double): Double =
      if (channel <= 0.03928) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)

    return 0.2126 * linearize(r) + 0.7152 * linearize(g) + 0.0722 * linearize(b)
  }

  fun contrastRatio(foregroundArgb: Long, backgroundArgb: Long): Float {
    val l1 = relativeLuminance(foregroundArgb)
    val l2 = relativeLuminance(backgroundArgb)
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return ((lighter + 0.05) / (darker + 0.05)).toFloat()
  }

  fun bestOnColorArgb(backgroundArgb: Long): Long {
    val whiteRatio = contrastRatio(0xFFFFFFFFL, backgroundArgb)
    val darkRatio = contrastRatio(0xFF111827L, backgroundArgb)
    return if (whiteRatio >= darkRatio) 0xFFFFFFFFL else 0xFF111827L
  }

  fun suggestAccessibleForeground(
    foregroundArgb: Long,
    backgroundArgb: Long,
    targetRatio: Float = 4.6f,
  ): Long {
    if (contrastRatio(foregroundArgb, backgroundArgb) >= targetRatio) return foregroundArgb

    val hsl = argbToHsl(foregroundArgb)
    val bgLum = relativeLuminance(backgroundArgb)
    val darkenFirst = bgLum > 0.35

    fun searchDirection(darken: Boolean): Long? {
      val steps = 40
      for (i in 1..steps) {
        val candidateL =
          if (darken) {
            (hsl[2] * (1f - i / steps.toFloat())).coerceIn(0f, 1f)
          } else {
            (hsl[2] + (1f - hsl[2]) * (i / steps.toFloat())).coerceIn(0f, 1f)
          }
        val candidate = hslToArgb(hsl[0], hsl[1], candidateL)
        if (contrastRatio(candidate, backgroundArgb) >= targetRatio) {
          return candidate
        }
      }
      return null
    }

    return searchDirection(darkenFirst)
      ?: searchDirection(!darkenFirst)
      ?: bestOnColorArgb(backgroundArgb)
  }

  fun auditPalette(palette: CustomThemePalette): List<ContrastWarning> {
    val warnings = mutableListOf<ContrastWarning>()

    fun check(
      slot: ThemeColorSlot,
      fg: Long,
      bg: Long,
      minRatio: Float,
      @StringRes labelRes: Int,
    ) {
      val ratio = contrastRatio(fg, bg)
      if (ratio < minRatio) {
        warnings.add(
          ContrastWarning(
            slotToFix = slot,
            pairLabelRes = labelRes,
            contrastRatio = ratio,
            suggestedArgb = suggestAccessibleForeground(fg, bg, max(minRatio + 0.2f, 4.6f)),
          )
        )
      }
    }

    check(
      slot = ThemeColorSlot.PRIMARY_TEXT,
      fg = palette.primaryTextArgb,
      bg = palette.backgroundArgb,
      minRatio = MIN_TEXT_CONTRAST,
      labelRes = R.string.color_pair_primary_text_bg,
    )
    check(
      slot = ThemeColorSlot.PRIMARY_TEXT,
      fg = palette.primaryTextArgb,
      bg = palette.surfaceArgb,
      minRatio = MIN_TEXT_CONTRAST,
      labelRes = R.string.color_pair_primary_text_surface,
    )
    check(
      slot = ThemeColorSlot.SECONDARY_TEXT,
      fg = palette.secondaryTextArgb,
      bg = palette.backgroundArgb,
      minRatio = MIN_SECONDARY_CONTRAST,
      labelRes = R.string.color_pair_secondary_text_bg,
    )
    check(
      slot = ThemeColorSlot.SECONDARY_TEXT,
      fg = palette.secondaryTextArgb,
      bg = palette.surfaceArgb,
      minRatio = MIN_SECONDARY_CONTRAST,
      labelRes = R.string.color_pair_secondary_text_surface,
    )
    check(
      slot = ThemeColorSlot.SELECTED_BUTTON_TEXT,
      fg = palette.selectedButtonTextArgb,
      bg = palette.selectedButtonArgb,
      minRatio = MIN_TEXT_CONTRAST,
      labelRes = R.string.color_pair_selected_btn,
    )
    check(
      slot = ThemeColorSlot.ICON,
      fg = palette.iconArgb,
      bg = palette.surfaceArgb,
      minRatio = MIN_ICON_CONTRAST,
      labelRes = R.string.color_pair_icon_bg,
    )

    return warnings
  }

  fun warningForSlot(slot: ThemeColorSlot, candidateArgb: Long, palette: CustomThemePalette): ContrastWarning? {
    val updated = palette.withColor(slot, candidateArgb)
    return when (slot) {
      ThemeColorSlot.BACKGROUND,
      ThemeColorSlot.SURFACE -> auditPalette(updated).firstOrNull()
      else -> auditPalette(updated).firstOrNull { it.slotToFix == slot }
    }
  }

  fun formatHex(argb: Long): String {
    val rgb = argb and 0x00FFFFFFL
    return String.format("#%06X", rgb)
  }

  fun parseHexOrNull(input: String): Long? {
    val clean = input.trim().removePrefix("#")
    if (clean.length != 6) return null
    val rgb = clean.toLongOrNull(16) ?: return null
    return 0xFF000000L or rgb
  }

  fun argbToHsl(argb: Long): FloatArray {
    val r = ((argb shr 16) and 0xFFL).toFloat() / 255f
    val g = ((argb shr 8) and 0xFFL).toFloat() / 255f
    val b = (argb and 0xFFL).toFloat() / 255f

    val maxC = maxOf(r, g, b)
    val minC = minOf(r, g, b)
    val delta = maxC - minC
    val l = (maxC + minC) / 2f

    if (delta == 0f) return floatArrayOf(0f, 0f, l)

    val s = if (l < 0.5f) delta / (maxC + minC) else delta / (2f - maxC - minC)
    val h =
      when (maxC) {
        r -> ((g - b) / delta + (if (g < b) 6f else 0f)) * 60f
        g -> ((b - r) / delta + 2f) * 60f
        else -> ((r - g) / delta + 4f) * 60f
      }
    return floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
  }

  fun hslToArgb(h: Float, s: Float, l: Float): Long {
    val hue = ((h % 360f) + 360f) % 360f
    val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
    val x = c * (1f - kotlin.math.abs((hue / 60f) % 2f - 1f))
    val m = l - c / 2f

    val (r1, g1, b1) =
      when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
      }

    val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255).toLong()
    val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255).toLong()
    val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255).toLong()
    return 0xFF000000L or (r shl 16) or (g shl 8) or b
  }

  fun blendArgb(fg: Long, bg: Long, alpha: Float): Long {
    val a = alpha.coerceIn(0f, 1f)
    val fr = ((fg shr 16) and 0xFFL).toFloat()
    val fgC = ((fg shr 8) and 0xFFL).toFloat()
    val fb = (fg and 0xFFL).toFloat()
    val br = ((bg shr 16) and 0xFFL).toFloat()
    val bgC = ((bg shr 8) and 0xFFL).toFloat()
    val bb = (bg and 0xFFL).toFloat()

    val r = (fr * a + br * (1f - a)).roundToInt().coerceIn(0, 255).toLong()
    val g = (fgC * a + bgC * (1f - a)).roundToInt().coerceIn(0, 255).toLong()
    val b = (fb * a + bb * (1f - a)).roundToInt().coerceIn(0, 255).toLong()
    return 0xFF000000L or (r shl 16) or (g shl 8) or b
  }
}
