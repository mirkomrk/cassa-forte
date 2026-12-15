package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.CustomThemePalette
import com.example.model.ThemeColorSlot
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultThemeColors
import kotlin.math.roundToInt

@Composable
fun ColorPickerDialog(
  slot: ThemeColorSlot,
  initialArgb: Long,
  defaultSlotArgb: Long,
  currentPalette: CustomThemePalette,
  onApply: (Long) -> Unit,
  onResetSingle: () -> Unit,
  onDismiss: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val initialHsv = remember(initialArgb) { argbToHsv(initialArgb) }

  var hue by remember(initialArgb) { mutableFloatStateOf(initialHsv[0]) }
  var saturation by remember(initialArgb) { mutableFloatStateOf(initialHsv[1]) }
  var value by remember(initialArgb) { mutableFloatStateOf(initialHsv[2]) }
  var selectedArgb by remember(initialArgb) { mutableLongStateOf(initialArgb) }
  var hexText by remember(initialArgb) { mutableStateOf(ThemeContrastChecker.formatHex(initialArgb)) }
  var hexError by remember(initialArgb) { mutableStateOf(false) }

  val contrastWarning =
    remember(selectedArgb, currentPalette, slot) {
      ThemeContrastChecker.warningForSlot(slot, selectedArgb, currentPalette)
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        securePolicy = VaultScreenSecurity.dialogSecurePolicy,
      ),
  ) {
    VaultAdaptiveContainer { spec ->
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = customColors.surface,
        border = BorderStroke(1.dp, customColors.border),
        modifier =
          Modifier
            .widthIn(max = spec.dialogMaxWidth)
            .heightIn(max = (spec.maxHeight * 0.92f).coerceAtLeast(320.dp))
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = if (spec.isUltraCompactWidth) 12.dp else 18.dp, vertical = 12.dp)
            .testTag("color_picker_dialog"),
      ) {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(if (spec.isUltraCompactWidth) 16.dp else 20.dp),
          verticalArrangement = Arrangement.spacedBy(if (spec.isShortHeight) 10.dp else 14.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.color_picker_title),
              style = MaterialTheme.typography.titleLarge,
              color = customColors.primaryText,
            )
            Text(
              text = stringResource(slot.labelRes),
              style = MaterialTheme.typography.bodySmall,
              color = customColors.secondaryText,
            )
          }

          // 2D Saturation / Value palette
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = stringResource(R.string.color_picker_sv_label),
              style = MaterialTheme.typography.labelMedium,
              color = customColors.secondaryText,
            )
            Box(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .height(if (spec.isShortHeight) 130.dp else 172.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .border(1.dp, customColors.border, RoundedCornerShape(12.dp))
                .pointerInput(Unit) {
                  detectTapGestures { offset ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    saturation = (offset.x / w).coerceIn(0f, 1f)
                    value = (1f - offset.y / h).coerceIn(0f, 1f)
                    selectedArgb = hsvToArgb(hue, saturation, value)
                    hexText = ThemeContrastChecker.formatHex(selectedArgb)
                    hexError = false
                  }
                }
                .pointerInput(Unit) {
                  detectDragGestures { change, _ ->
                    change.consume()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    saturation = (change.position.x / w).coerceIn(0f, 1f)
                    value = (1f - change.position.y / h).coerceIn(0f, 1f)
                    selectedArgb = hsvToArgb(hue, saturation, value)
                    hexText = ThemeContrastChecker.formatHex(selectedArgb)
                    hexError = false
                  }
                }
                .testTag("color_picker_sv_canvas"),
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val hueColor = Color(hsvToArgb(hue, 1f, 1f))
              drawRect(
                brush = Brush.horizontalGradient(listOf(Color.White, hueColor)),
              )
              drawRect(
                brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)),
              )
              val selectorX = saturation * size.width
              val selectorY = (1f - value) * size.height
              drawCircle(
                color = Color.White,
                radius = 9.dp.toPx(),
                center = Offset(selectorX, selectorY),
                style = Stroke(width = 2.5.dp.toPx()),
              )
              drawCircle(
                color = Color.Black.copy(alpha = 0.65f),
                radius = 10.dp.toPx(),
                center = Offset(selectorX, selectorY),
                style = Stroke(width = 1.dp.toPx()),
              )
            }
          }
        }

        // Hue Spectrum Slider
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = stringResource(R.string.color_picker_hue_label),
            style = MaterialTheme.typography.labelMedium,
            color = customColors.secondaryText,
          )
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(28.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, customColors.border, RoundedCornerShape(14.dp))
                .pointerInput(Unit) {
                  detectTapGestures { offset ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    hue = ((offset.x / w).coerceIn(0f, 1f)) * 360f
                    selectedArgb = hsvToArgb(hue, saturation, value)
                    hexText = ThemeContrastChecker.formatHex(selectedArgb)
                    hexError = false
                  }
                }
                .pointerInput(Unit) {
                  detectDragGestures { change, _ ->
                    change.consume()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    hue = ((change.position.x / w).coerceIn(0f, 1f)) * 360f
                    selectedArgb = hsvToArgb(hue, saturation, value)
                    hexText = ThemeContrastChecker.formatHex(selectedArgb)
                    hexError = false
                  }
                }
                .testTag("color_picker_hue_bar"),
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val spectrum =
                listOf(
                  Color(0xFFFF0000),
                  Color(0xFFFFFF00),
                  Color(0xFF00FF00),
                  Color(0xFF00FFFF),
                  Color(0xFF0000FF),
                  Color(0xFFFF00FF),
                  Color(0xFFFF0000),
                )
              drawRoundRect(
                brush = Brush.horizontalGradient(spectrum),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
              )
              val thumbX = (hue / 360f).coerceIn(0f, 1f) * size.width
              drawCircle(
                color = Color.White,
                radius = 10.dp.toPx(),
                center = Offset(thumbX.coerceIn(10.dp.toPx(), size.width - 10.dp.toPx()), size.height / 2f),
                style = Stroke(width = 3.dp.toPx()),
              )
            }
          }
        }

        // Swatch Preview + Manual HEX input
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Color(selectedArgb))
                .border(1.5.dp, customColors.border, CircleShape),
          )
          OutlinedTextField(
            value = hexText,
            onValueChange = { raw ->
              val formatted = if (raw.startsWith("#")) raw.take(7) else "#${raw.take(6)}"
              hexText = formatted.uppercase()
              val parsed = ThemeContrastChecker.parseHexOrNull(formatted)
              if (parsed != null) {
                hexError = false
                selectedArgb = parsed
                val hsv = argbToHsv(parsed)
                hue = hsv[0]
                saturation = hsv[1]
                value = hsv[2]
              } else {
                hexError = true
              }
            },
            label = { Text(stringResource(R.string.color_picker_hex_label)) },
            singleLine = true,
            isError = hexError,
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).testTag("color_picker_hex_input"),
          )
        }

        if (hexError) {
          Text(
            text = stringResource(R.string.color_picker_hex_invalid),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error,
          )
        }

        // Accessibility / WCAG Contrast Warning (non-blocking)
        if (contrastWarning != null) {
          val pairLabel = stringResource(contrastWarning.pairLabelRes)
          val suggestedHex = ThemeContrastChecker.formatHex(contrastWarning.suggestedArgb)
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().testTag("color_picker_contrast_warning"),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.WarningAmber,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text =
                    stringResource(
                      R.string.custom_theme_contrast_warning_title,
                      contrastWarning.contrastRatio,
                    ),
                  style = MaterialTheme.typography.labelLarge,
                  color = customColors.primaryText,
                )
              }
              Text(
                text =
                  stringResource(
                    R.string.custom_theme_contrast_warning_body,
                    pairLabel,
                    suggestedHex,
                  ),
                style = MaterialTheme.typography.bodySmall,
                color = customColors.secondaryText,
              )
              TextButton(
                onClick = {
                  val suggested = contrastWarning.suggestedArgb
                  selectedArgb = suggested
                  val hsv = argbToHsv(suggested)
                  hue = hsv[0]
                  saturation = hsv[1]
                  value = hsv[2]
                  hexText = ThemeContrastChecker.formatHex(suggested)
                  hexError = false
                },
                modifier = Modifier.testTag("color_picker_apply_suggestion"),
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(14.dp)
                      .clip(CircleShape)
                      .background(Color(contrastWarning.suggestedArgb))
                      .border(1.dp, customColors.border, CircleShape),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.custom_theme_apply_suggestion))
              }
            }
          }
        }

        // Single-slot reset + Cancel / Apply
        if (selectedArgb != defaultSlotArgb) {
          TextButton(
            onClick = {
              onResetSingle()
              onDismiss()
            },
            modifier = Modifier.align(Alignment.Start).testTag("color_picker_reset_single"),
          ) {
            Icon(
              imageVector = Icons.Outlined.RestartAlt,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.color_picker_reset_single))
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("color_picker_cancel"),
          ) {
            Text(stringResource(R.string.add_cancel_button), color = customColors.secondaryText)
          }
          Spacer(modifier = Modifier.width(8.dp))
            Button(
              onClick = {
                onApply(selectedArgb)
                onDismiss()
              },
              shape = RoundedCornerShape(12.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = customColors.primaryButton,
                  contentColor = Color(ThemeContrastChecker.bestOnColorArgb(selectedArgb.takeIf { slot == ThemeColorSlot.PRIMARY_BUTTON } ?: currentPalette.primaryButtonArgb)),
                ),
              modifier = Modifier.height(48.dp).testTag("color_picker_apply"),
            ) {
              Text(stringResource(R.string.color_picker_apply))
            }
          }
        }
      }
    }
  }
}

private fun hsvToArgb(h: Float, s: Float, v: Float): Long {
  val hue = ((h % 360f) + 360f) % 360f
  val sat = s.coerceIn(0f, 1f)
  val value = v.coerceIn(0f, 1f)
  val c = value * sat
  val x = c * (1f - kotlin.math.abs((hue / 60f) % 2f - 1f))
  val m = value - c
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

private fun argbToHsv(argb: Long): FloatArray {
  val r = ((argb shr 16) and 0xFFL).toFloat() / 255f
  val g = ((argb shr 8) and 0xFFL).toFloat() / 255f
  val b = (argb and 0xFFL).toFloat() / 255f

  val maxC = maxOf(r, g, b)
  val minC = minOf(r, g, b)
  val delta = maxC - minC

  val h =
    when {
      delta == 0f -> 0f
      maxC == r -> 60f * (((g - b) / delta + (if (g < b) 6f else 0f)))
      maxC == g -> 60f * (((b - r) / delta + 2f))
      else -> 60f * (((r - g) / delta + 4f))
    }
  val s = if (maxC == 0f) 0f else delta / maxC
  return floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), maxC.coerceIn(0f, 1f))
}
