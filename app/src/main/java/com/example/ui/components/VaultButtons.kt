package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultThemeColors

@Composable
fun VaultPrimaryButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  enabled: Boolean = true,
) {
  val customColors = VaultThemeColors.current
  val onPrimary = Color(ThemeContrastChecker.bestOnColorArgb(customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL))

  Button(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
    shape = RoundedCornerShape(12.dp),
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
    colors =
      ButtonDefaults.buttonColors(
        containerColor = customColors.primaryButton,
        contentColor = onPrimary,
      ),
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
    }
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge,
    )
  }
}

@Composable
fun VaultTonalButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
) {
  val customColors = VaultThemeColors.current

  OutlinedButton(
    onClick = onClick,
    modifier = modifier.fillMaxWidth().heightIn(min = 50.dp),
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, customColors.border),
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
    colors =
      ButtonDefaults.outlinedButtonColors(
        containerColor = customColors.surface,
        contentColor = customColors.primaryText,
      ),
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = customColors.icon,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
    }
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge,
    )
  }
}
