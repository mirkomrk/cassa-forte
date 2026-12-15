package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.security.PasswordGeneratorConfig
import com.example.data.security.PasswordGeneratorEngine
import com.example.data.security.PasswordStrengthLevel
import com.example.data.security.VaultClipboardHelper
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultMonoTextStyle
import com.example.ui.theme.VaultThemeColors
import kotlin.math.roundToInt

@Composable
fun PasswordStrengthBar(
  password: String,
  modifier: Modifier = Modifier,
) {
  val customColors = VaultThemeColors.current
  val strength = remember(password) { PasswordGeneratorEngine.evaluateStrength(password) }
  val levelLabel =
    when (strength.level) {
      PasswordStrengthLevel.WEAK -> stringResource(R.string.pwgen_strength_weak)
      PasswordStrengthLevel.FAIR -> stringResource(R.string.pwgen_strength_fair)
      PasswordStrengthLevel.STRONG -> stringResource(R.string.pwgen_strength_strong)
      PasswordStrengthLevel.VERY_STRONG -> stringResource(R.string.pwgen_strength_very_strong)
    }
  val barColor =
    when (strength.level) {
      PasswordStrengthLevel.WEAK -> MaterialTheme.colorScheme.error
      PasswordStrengthLevel.FAIR -> customColors.secondary
      PasswordStrengthLevel.STRONG,
      PasswordStrengthLevel.VERY_STRONG -> customColors.primaryButton
    }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    LinearProgressIndicator(
      progress = { strength.progress },
      color = barColor,
      trackColor = customColors.border,
      modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
    )
    Text(
      text = stringResource(R.string.pwgen_strength_label, levelLabel, strength.entropyBits),
      style = MaterialTheme.typography.labelSmall,
      color = customColors.secondaryText,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PasswordGeneratorDialog(
  clipboardAutoClearEnabled: Boolean,
  onDismiss: () -> Unit,
  onUsePassword: ((String) -> Unit)? = null,
  onCreateCredentialWithPassword: ((String) -> Unit)? = null,
) {
  val customColors = VaultThemeColors.current
  val context = LocalContext.current
  var config by remember { mutableStateOf(PasswordGeneratorConfig()) }
  var generatedPassword by remember { mutableStateOf(PasswordGeneratorEngine.generate(config)) }
  var showCopiedBadge by remember { mutableStateOf(false) }

  fun regenerate(nextConfig: PasswordGeneratorConfig) {
    val sanitized = nextConfig.sanitized()
    config = sanitized
    generatedPassword = PasswordGeneratorEngine.generate(sanitized)
    showCopiedBadge = false
  }

  val primaryTextColor =
    Color(ThemeContrastChecker.bestOnColorArgb(customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL))

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        securePolicy = VaultScreenSecurity.dialogSecurePolicy,
        usePlatformDefaultWidth = false,
      ),
  ) {
    VaultAdaptiveContainer { spec ->
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = customColors.surface,
        border = BorderStroke(1.dp, customColors.border),
        modifier =
          Modifier
            .widthIn(max = spec.dialogMaxWidth)
            .heightIn(max = (spec.maxHeight * 0.92f).coerceAtLeast(320.dp))
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = if (spec.isUltraCompactWidth) 12.dp else 18.dp, vertical = 12.dp),
      ) {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(if (spec.isUltraCompactWidth) 16.dp else 20.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.pwgen_title),
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
              color = customColors.primaryText,
            )
            Text(
              text = stringResource(R.string.pwgen_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = customColors.secondaryText,
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("pwgen_close_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Close,
              contentDescription = stringResource(R.string.doc_viewer_close),
              tint = customColors.icon,
            )
          }
        }

        // Password display card
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = customColors.background,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = generatedPassword,
              style = VaultMonoTextStyle.copy(color = customColors.primaryText),
              modifier = Modifier.fillMaxWidth().testTag("pwgen_output_text"),
            )

            PasswordStrengthBar(password = generatedPassword)

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = { regenerate(config) },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, customColors.border),
                modifier = Modifier.weight(1f).height(48.dp).testTag("pwgen_regenerate_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Refresh,
                  contentDescription = null,
                  tint = customColors.icon,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.pwgen_regenerate),
                  color = customColors.primaryText,
                  maxLines = 1,
                )
              }

              OutlinedButton(
                onClick = {
                  VaultClipboardHelper.copySensitive(
                    context = context,
                    label = "generated_password",
                    text = generatedPassword,
                    autoClearEnabled = clipboardAutoClearEnabled,
                  )
                  showCopiedBadge = true
                },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, customColors.border),
                modifier = Modifier.weight(1f).height(48.dp).testTag("pwgen_copy_button"),
              ) {
                Icon(
                  imageVector = if (showCopiedBadge) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                  contentDescription = null,
                  tint = customColors.icon,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.pwgen_copy),
                  color = customColors.primaryText,
                  maxLines = 1,
                )
              }
            }

            if (showCopiedBadge) {
              Text(
                text = stringResource(R.string.pwgen_copied),
                style = MaterialTheme.typography.labelSmall,
                color = customColors.secondaryText,
              )
            }
          }
        }

        // Length control
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(R.string.pwgen_length_label, config.length),
              style = MaterialTheme.typography.titleSmall,
              color = customColors.primaryText,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = {
                  if (config.length > PasswordGeneratorEngine.MIN_LENGTH) {
                    regenerate(config.copy(length = config.length - 1))
                  }
                },
                enabled = config.length > PasswordGeneratorEngine.MIN_LENGTH,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("pwgen_length_minus"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Remove,
                  contentDescription = null,
                  tint = customColors.icon,
                )
              }
              IconButton(
                onClick = {
                  if (config.length < PasswordGeneratorEngine.MAX_LENGTH) {
                    regenerate(config.copy(length = config.length + 1))
                  }
                },
                enabled = config.length < PasswordGeneratorEngine.MAX_LENGTH,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("pwgen_length_plus"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Add,
                  contentDescription = null,
                  tint = customColors.icon,
                )
              }
            }
          }
          Slider(
            value = config.length.toFloat(),
            onValueChange = { raw ->
              val rounded = raw.roundToInt().coerceIn(
                PasswordGeneratorEngine.MIN_LENGTH,
                PasswordGeneratorEngine.MAX_LENGTH,
              )
              if (rounded != config.length) {
                regenerate(config.copy(length = rounded))
              }
            },
            valueRange =
              PasswordGeneratorEngine.MIN_LENGTH.toFloat()..PasswordGeneratorEngine.MAX_LENGTH.toFloat(),
            colors =
              SliderDefaults.colors(
                thumbColor = customColors.primaryButton,
                activeTrackColor = customColors.primaryButton,
                inactiveTrackColor = customColors.border,
              ),
            modifier = Modifier.fillMaxWidth().testTag("pwgen_length_slider"),
          )
        }

        // Character pool options
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val canToggleOff = config.activePoolsCount > 1
          GeneratorOptionChip(
            label = stringResource(R.string.pwgen_uppercase),
            selected = config.includeUppercase,
            onClick = {
              if (!config.includeUppercase || canToggleOff) {
                regenerate(config.copy(includeUppercase = !config.includeUppercase))
              }
            },
            testTag = "pwgen_opt_uppercase",
          )
          GeneratorOptionChip(
            label = stringResource(R.string.pwgen_lowercase),
            selected = config.includeLowercase,
            onClick = {
              if (!config.includeLowercase || canToggleOff) {
                regenerate(config.copy(includeLowercase = !config.includeLowercase))
              }
            },
            testTag = "pwgen_opt_lowercase",
          )
          GeneratorOptionChip(
            label = stringResource(R.string.pwgen_digits),
            selected = config.includeDigits,
            onClick = {
              if (!config.includeDigits || canToggleOff) {
                regenerate(config.copy(includeDigits = !config.includeDigits))
              }
            },
            testTag = "pwgen_opt_digits",
          )
          GeneratorOptionChip(
            label = stringResource(R.string.pwgen_symbols),
            selected = config.includeSymbols,
            onClick = {
              if (!config.includeSymbols || canToggleOff) {
                regenerate(config.copy(includeSymbols = !config.includeSymbols))
              }
            },
            testTag = "pwgen_opt_symbols",
          )
        }

        HorizontalDivider(color = customColors.border)

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.pwgen_exclude_ambiguous),
            style = MaterialTheme.typography.bodySmall,
            color = customColors.primaryText,
            modifier = Modifier.weight(1f),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Switch(
            checked = config.excludeAmbiguous,
            onCheckedChange = { exclude ->
              regenerate(config.copy(excludeAmbiguous = exclude))
            },
            modifier = Modifier.testTag("pwgen_opt_ambiguous"),
          )
        }

        // Primary CTA button
        if (onUsePassword != null) {
          Button(
            onClick = { onUsePassword(generatedPassword) },
            shape = RoundedCornerShape(12.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = customColors.primaryButton,
                contentColor = primaryTextColor,
              ),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pwgen_use_button"),
          ) {
            Text(
              text = stringResource(R.string.pwgen_use_password),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        } else if (onCreateCredentialWithPassword != null) {
          Button(
            onClick = { onCreateCredentialWithPassword(generatedPassword) },
            shape = RoundedCornerShape(12.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = customColors.primaryButton,
                contentColor = primaryTextColor,
              ),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pwgen_create_credential_button"),
          ) {
            Text(
              text = stringResource(R.string.pwgen_create_credential),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
    }
  }
}

@Composable
private fun GeneratorOptionChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  val customColors = VaultThemeColors.current
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
      )
    },
    leadingIcon =
      if (selected) {
        {
          Icon(
            imageVector = Icons.Outlined.Check,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        }
      } else null,
    shape = RoundedCornerShape(10.dp),
    colors =
      FilterChipDefaults.filterChipColors(
        containerColor = customColors.background,
        labelColor = customColors.primaryText,
        selectedContainerColor = customColors.selectedButton,
        selectedLabelColor = customColors.selectedButtonText,
        selectedLeadingIconColor = customColors.selectedButtonText,
      ),
    border =
      FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = selected,
        borderColor = customColors.border,
        selectedBorderColor = customColors.primaryButton,
      ),
    modifier = Modifier.testTag(testTag),
  )
}
