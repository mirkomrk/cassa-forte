package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultThemeColors

@Composable
fun PinIndicatorRow(
  pinLength: Int,
  modifier: Modifier = Modifier,
  minDots: Int = 4,
  isError: Boolean = false,
) {
  val customColors = VaultThemeColors.current
  val totalDots = maxOf(minDots, pinLength)

  Row(
    modifier = modifier.padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    repeat(totalDots) { index ->
      val filled = index < pinLength
      val dotSize by
        animateDpAsState(
          targetValue = if (filled) 15.dp else 13.dp,
          animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
          label = "pinDotSize",
        )
      val dotColor by
        animateColorAsState(
          targetValue =
            when {
              isError -> MaterialTheme.colorScheme.error
              filled -> customColors.primaryButton
              else -> customColors.surface
            },
          label = "pinDotColor",
        )
      val borderColor =
        when {
          isError -> MaterialTheme.colorScheme.error
          filled -> customColors.primaryButton
          else -> customColors.border
        }

      Box(
        modifier = Modifier.size(18.dp),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier
              .size(dotSize)
              .clip(CircleShape)
              .background(dotColor)
              .border(width = 1.5.dp, color = borderColor, shape = CircleShape),
        )
      }
    }
  }
}

@Composable
fun PinKeypad(
  onDigitClick: (Char) -> Unit,
  onBackspaceClick: () -> Unit,
  onConfirmClick: () -> Unit,
  canConfirm: Boolean,
  canBackspace: Boolean,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  buttonSize: Dp = 66.dp,
  rowSpacing: Dp = 14.dp,
  columnSpacing: Dp = 22.dp,
) {
  val rows =
    listOf(
      listOf('1', '2', '3'),
      listOf('4', '5', '6'),
      listOf('7', '8', '9'),
    )

  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(rowSpacing),
  ) {
    rows.forEach { rowDigits ->
      Row(
        horizontalArrangement = Arrangement.spacedBy(columnSpacing),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        rowDigits.forEach { digit ->
          DigitKeyButton(
            digit = digit,
            enabled = enabled,
            size = buttonSize,
            onClick = { onDigitClick(digit) },
          )
        }
      }
    }

    Row(
      horizontalArrangement = Arrangement.spacedBy(columnSpacing),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ActionKeyButton(
        icon = Icons.AutoMirrored.Outlined.Backspace,
        contentDescription = stringResource(R.string.cd_backspace),
        enabled = enabled && canBackspace,
        highlighted = false,
        size = buttonSize,
        testTag = "pin_key_backspace",
        onClick = onBackspaceClick,
      )

      DigitKeyButton(
        digit = '0',
        enabled = enabled,
        size = buttonSize,
        onClick = { onDigitClick('0') },
      )

      ActionKeyButton(
        icon = Icons.Outlined.Check,
        contentDescription = stringResource(R.string.cd_confirm_pin),
        enabled = enabled && canConfirm,
        highlighted = enabled && canConfirm,
        size = buttonSize,
        testTag = "pin_key_confirm",
        onClick = onConfirmClick,
      )
    }
  }
}

@Composable
private fun DigitKeyButton(
  digit: Char,
  enabled: Boolean,
  size: Dp,
  onClick: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val interactionSource = remember { MutableInteractionSource() }

  Surface(
    shape = CircleShape,
    color = if (enabled) customColors.surface else customColors.background,
    border =
      BorderStroke(
        width = 1.dp,
        color = customColors.border.copy(alpha = if (enabled) 1f else 0.4f),
      ),
    modifier =
      Modifier
        .size(size)
        .clip(CircleShape)
        .clickable(
          enabled = enabled,
          role = Role.Button,
          interactionSource = interactionSource,
          indication = ripple(bounded = true),
          onClick = onClick,
        )
        .testTag("pin_key_$digit"),
  ) {
    Box(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = digit.toString(),
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium),
        color =
          if (enabled) customColors.primaryText
          else customColors.secondaryText.copy(alpha = 0.4f),
      )
    }
  }
}

@Composable
private fun ActionKeyButton(
  icon: ImageVector,
  contentDescription: String,
  enabled: Boolean,
  highlighted: Boolean,
  size: Dp,
  testTag: String,
  onClick: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val onPrimary =
    Color(ThemeContrastChecker.bestOnColorArgb(customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL))
  val interactionSource = remember { MutableInteractionSource() }

  val containerColor =
    when {
      highlighted && enabled -> customColors.primaryButton
      enabled -> customColors.surface
      else -> customColors.background
    }
  val contentColor =
    when {
      highlighted && enabled -> onPrimary
      enabled -> customColors.icon
      else -> customColors.secondaryText.copy(alpha = 0.35f)
    }

  Surface(
    shape = CircleShape,
    color = containerColor,
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (highlighted && enabled) customColors.primaryButton
          else customColors.border.copy(alpha = if (enabled) 1f else 0.4f),
      ),
    modifier =
      Modifier
        .size(size)
        .clip(CircleShape)
        .clickable(
          enabled = enabled,
          role = Role.Button,
          interactionSource = interactionSource,
          indication = ripple(bounded = true),
          onClick = onClick,
        )
        .testTag(testTag),
  ) {
    Box(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = contentColor,
        modifier = Modifier.size(24.dp),
      )
    }
  }
}
