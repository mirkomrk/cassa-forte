package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CustomThemePalette
import com.example.model.SavedCustomTheme
import com.example.model.ThemeColorSlot
import com.example.model.ThemePreference
import com.example.model.ThemePreset
import com.example.model.ThemePresets
import com.example.ui.theme.ContrastWarning
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultThemeColors
import com.example.ui.theme.toVaultCustomColors
import com.example.ui.viewmodel.SavedThemeDialogState

@Composable
fun ThemeCustomizationSection(
  themePreference: ThemePreference,
  dynamicColorEnabled: Boolean,
  editingDarkPalette: Boolean,
  editedPalette: CustomThemePalette,
  savedCustomThemes: List<SavedCustomTheme>,
  activeSavedThemeId: String?,
  contrastWarnings: List<ContrastWarning>,
  onThemeSelected: (ThemePreference) -> Unit,
  onDynamicColorChanged: (Boolean) -> Unit,
  onEditingDarkPaletteChanged: (Boolean) -> Unit,
  onApplyPreset: (ThemePreset) -> Unit,
  onOpenColorPicker: (ThemeColorSlot) -> Unit,
  onApplyContrastSuggestion: (ContrastWarning) -> Unit,
  onOpenSaveCustomTheme: () -> Unit,
  onApplySavedTheme: (String) -> Unit,
  onEditSavedTheme: (SavedCustomTheme) -> Unit,
  onDuplicateSavedTheme: (SavedCustomTheme) -> Unit,
  onDeleteSavedTheme: (SavedCustomTheme) -> Unit,
  onResetFullPalette: () -> Unit,
  onApplyCurrentTheme: () -> Unit = {},
  onExportCurrentTheme: () -> Unit = {},
  onImportTheme: () -> Unit = {},
  onExportSavedTheme: (SavedCustomTheme) -> Unit = {},
) {
  val customColors = VaultThemeColors.current

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = customColors.surface,
    border = BorderStroke(1.dp, customColors.border),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Base theme mode: Sistema / Chiaro / Scuro
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(R.string.settings_theme_mode),
          style = MaterialTheme.typography.titleSmall,
          color = customColors.primaryText,
        )

        val themeOptions =
          listOf(
            ThemePreference.SYSTEM to stringResource(R.string.settings_theme_system),
            ThemePreference.LIGHT to stringResource(R.string.settings_theme_light),
            ThemePreference.DARK to stringResource(R.string.settings_theme_dark),
          )

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          themeOptions.forEachIndexed { index, (pref, label) ->
            val selected = themePreference == pref
            SegmentedButton(
              selected = selected,
              onClick = { onThemeSelected(pref) },
              shape = SegmentedButtonDefaults.itemShape(index = index, count = themeOptions.size),
              colors =
                SegmentedButtonDefaults.colors(
                  activeContainerColor = customColors.selectedButton,
                  activeContentColor = customColors.selectedButtonText,
                  inactiveContainerColor = customColors.surface,
                  inactiveContentColor = customColors.secondaryText,
                  activeBorderColor = customColors.border,
                  inactiveBorderColor = customColors.border,
                ),
              modifier = Modifier.testTag("settings_theme_${pref.name}"),
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        HorizontalDivider(color = customColors.border)
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.ColorLens,
            contentDescription = null,
            tint = customColors.icon,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.settings_dynamic_color),
              style = MaterialTheme.typography.titleSmall,
              color = customColors.primaryText,
            )
            Text(
              text = stringResource(R.string.settings_dynamic_color_desc),
              style = MaterialTheme.typography.bodySmall,
              color = customColors.secondaryText,
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Switch(
            checked = dynamicColorEnabled,
            onCheckedChange = onDynamicColorChanged,
            modifier = Modifier.testTag("settings_dynamic_color_switch"),
          )
        }
      }

      HorizontalDivider(color = customColors.border)

      // Independent Light / Dark palette editing switcher
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(R.string.custom_theme_editing_target),
          style = MaterialTheme.typography.titleSmall,
          color = customColors.primaryText,
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          val targets =
            listOf(
              false to stringResource(R.string.custom_theme_target_light),
              true to stringResource(R.string.custom_theme_target_dark),
            )
          targets.forEachIndexed { index, (isDark, label) ->
            SegmentedButton(
              selected = editingDarkPalette == isDark,
              onClick = { onEditingDarkPaletteChanged(isDark) },
              shape = SegmentedButtonDefaults.itemShape(index = index, count = targets.size),
              colors =
                SegmentedButtonDefaults.colors(
                  activeContainerColor = customColors.selectedButton,
                  activeContentColor = customColors.selectedButtonText,
                  inactiveContainerColor = customColors.surface,
                  inactiveContentColor = customColors.secondaryText,
                  activeBorderColor = customColors.border,
                  inactiveBorderColor = customColors.border,
                ),
              modifier = Modifier.testTag("custom_theme_target_${if (isDark) "dark" else "light"}"),
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      // Live real-time theme preview
      LiveThemePreviewCard(palette = editedPalette)

      // Editable preset palettes
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(R.string.custom_theme_presets_label),
          style = MaterialTheme.typography.labelLarge,
          color = customColors.secondaryText,
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ThemePresets.ALL.forEach { preset ->
            val previewPalette =
              if (editingDarkPalette) preset.darkPalette else preset.lightPalette
            val isSelected = editedPalette == previewPalette
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = if (isSelected) customColors.selectedButton else customColors.background,
              border = BorderStroke(1.dp, customColors.border),
              modifier =
                Modifier
                  .heightIn(min = 48.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .clickable { onApplyPreset(preset) }
                  .testTag("custom_theme_preset_${preset.id}"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                  ColorDot(color = Color(previewPalette.backgroundArgb), border = customColors.border)
                  ColorDot(color = Color(previewPalette.primaryButtonArgb), border = customColors.border)
                  ColorDot(color = Color(previewPalette.selectedButtonArgb), border = customColors.border)
                }
                Text(
                  text = stringResource(preset.nameRes),
                  style = MaterialTheme.typography.labelMedium,
                  color =
                    if (isSelected) customColors.selectedButtonText else customColors.primaryText,
                )
              }
            }
          }
        }
      }

      // Contrast warnings summary (non-blocking)
      if (contrastWarnings.isNotEmpty()) {
        val topWarning = contrastWarnings.first()
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth().testTag("custom_theme_contrast_summary"),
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
                    topWarning.contrastRatio,
                  ),
                style = MaterialTheme.typography.labelLarge,
                color = customColors.primaryText,
              )
            }
            Text(
              text =
                stringResource(
                  R.string.custom_theme_contrast_warning_body,
                  stringResource(topWarning.pairLabelRes),
                  ThemeContrastChecker.formatHex(topWarning.suggestedArgb),
                ),
              style = MaterialTheme.typography.bodySmall,
              color = customColors.secondaryText,
            )
            TextButton(
              onClick = { onApplyContrastSuggestion(topWarning) },
              modifier = Modifier.testTag("custom_theme_apply_top_suggestion"),
            ) {
              Text(stringResource(R.string.custom_theme_apply_suggestion))
            }
          }
        }
      }

      HorizontalDivider(color = customColors.border)

      // All 10 customizable color slots
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = stringResource(R.string.custom_theme_colors_title),
          style = MaterialTheme.typography.titleSmall,
          color = customColors.primaryText,
          modifier = Modifier.padding(bottom = 4.dp),
        )

        ThemeColorSlot.entries.forEachIndexed { index, slot ->
          val slotArgb = editedPalette.colorFor(slot)
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onOpenColorPicker(slot) }
                .padding(horizontal = 4.dp, vertical = 10.dp)
                .testTag("color_slot_${slot.name.lowercase()}"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier =
                Modifier
                  .size(26.dp)
                  .clip(CircleShape)
                  .background(Color(slotArgb))
                  .border(1.dp, customColors.border, CircleShape),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
              text = stringResource(slot.labelRes),
              style = MaterialTheme.typography.bodyMedium,
              color = customColors.primaryText,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = ThemeContrastChecker.formatHex(slotArgb),
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
              color = customColors.secondaryText,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
              imageVector = Icons.Outlined.Edit,
              contentDescription = null,
              tint = customColors.icon,
              modifier = Modifier.size(18.dp),
            )
          }
          if (index < ThemeColorSlot.entries.lastIndex) {
            HorizontalDivider(color = customColors.border.copy(alpha = 0.65f))
          }
        }
      }

      // Save & Apply current custom theme buttons
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onOpenSaveCustomTheme,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = customColors.primaryButton,
              contentColor = Color(ThemeContrastChecker.bestOnColorArgb(editedPalette.primaryButtonArgb)),
            ),
          modifier =
            Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("custom_theme_save_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.BookmarkAdd,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.custom_theme_save_button),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        OutlinedButton(
          onClick = onApplyCurrentTheme,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
          border = BorderStroke(1.dp, customColors.border),
          modifier =
            Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("custom_theme_apply_current_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Check,
            contentDescription = null,
            tint = customColors.icon,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.custom_theme_apply_button),
            color = customColors.primaryText,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      // Deposit (Export) current theme & Import theme from file
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onExportCurrentTheme,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
          border = BorderStroke(1.dp, customColors.border),
          modifier =
            Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("custom_theme_export_current_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.FileUpload,
            contentDescription = null,
            tint = customColors.icon,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.custom_theme_export_current_button),
            color = customColors.primaryText,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        OutlinedButton(
          onClick = onImportTheme,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
          border = BorderStroke(1.dp, customColors.border),
          modifier =
            Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("custom_theme_import_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.FileDownload,
            contentDescription = null,
            tint = customColors.icon,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.custom_theme_import_button),
            color = customColors.primaryText,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      HorizontalDivider(color = customColors.border)

      // Saved user themes list (persistent)
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = stringResource(R.string.custom_theme_saved_section_title),
          style = MaterialTheme.typography.titleSmall,
          color = customColors.primaryText,
        )

        if (savedCustomThemes.isEmpty()) {
          Text(
            text = stringResource(R.string.custom_theme_saved_empty),
            style = MaterialTheme.typography.bodySmall,
            color = customColors.secondaryText,
            modifier = Modifier.testTag("custom_theme_saved_empty"),
          )
        } else {
          savedCustomThemes.forEach { savedTheme ->
            val isActive = activeSavedThemeId == savedTheme.id
            val previewPalette =
              if (editingDarkPalette) savedTheme.toDarkCustomPalette()
              else savedTheme.toLightCustomPalette()
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = customColors.background,
              border =
                BorderStroke(
                  width = if (isActive) 1.5.dp else 1.dp,
                  color = if (isActive) customColors.selectedButton else customColors.border,
                ),
              modifier = Modifier.fillMaxWidth().testTag("saved_theme_card_${savedTheme.id}"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ColorDot(Color(previewPalette.backgroundArgb), customColors.border)
                    ColorDot(Color(previewPalette.surfaceArgb), customColors.border)
                    ColorDot(Color(previewPalette.primaryButtonArgb), customColors.border)
                    ColorDot(Color(previewPalette.selectedButtonArgb), customColors.border)
                    ColorDot(Color(previewPalette.primaryTextArgb), customColors.border)
                  }
                  Text(
                    text = savedTheme.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = customColors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  if (isActive) {
                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = customColors.selectedButton,
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        Icon(
                          imageVector = Icons.Outlined.Check,
                          contentDescription = null,
                          tint = customColors.selectedButtonText,
                          modifier = Modifier.size(12.dp),
                        )
                        Text(
                          text = stringResource(R.string.custom_theme_active_badge),
                          style = MaterialTheme.typography.labelSmall,
                          color = customColors.selectedButtonText,
                        )
                      }
                    }
                  }
                }

                if (isActive) {
                  OutlinedButton(
                    onClick = { onApplySavedTheme(savedTheme.id) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, customColors.selectedButton),
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("saved_theme_apply_${savedTheme.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Check,
                      contentDescription = null,
                      tint = customColors.icon,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = stringResource(R.string.custom_theme_apply_button),
                      color = customColors.primaryText,
                      style = MaterialTheme.typography.labelLarge,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                } else {
                  Button(
                    onClick = { onApplySavedTheme(savedTheme.id) },
                    shape = RoundedCornerShape(10.dp),
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = customColors.primaryButton,
                        contentColor =
                          Color(ThemeContrastChecker.bestOnColorArgb(editedPalette.primaryButtonArgb)),
                      ),
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("saved_theme_apply_${savedTheme.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Check,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = stringResource(R.string.custom_theme_apply_button),
                      style = MaterialTheme.typography.labelLarge,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  IconButton(
                    onClick = { onEditSavedTheme(savedTheme) },
                    modifier = Modifier.size(48.dp).testTag("saved_theme_edit_${savedTheme.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Edit,
                      contentDescription = stringResource(R.string.custom_theme_edit_button),
                      tint = customColors.icon,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                  IconButton(
                    onClick = { onDuplicateSavedTheme(savedTheme) },
                    modifier = Modifier.size(48.dp).testTag("saved_theme_duplicate_${savedTheme.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.ContentCopy,
                      contentDescription = stringResource(R.string.custom_theme_duplicate_button),
                      tint = customColors.icon,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                  IconButton(
                    onClick = { onExportSavedTheme(savedTheme) },
                    modifier = Modifier.size(48.dp).testTag("saved_theme_export_${savedTheme.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.FileUpload,
                      contentDescription = stringResource(R.string.custom_theme_export_saved_button),
                      tint = customColors.icon,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                  IconButton(
                    onClick = { onDeleteSavedTheme(savedTheme) },
                    modifier = Modifier.size(48.dp).testTag("saved_theme_delete_${savedTheme.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.DeleteOutline,
                      contentDescription = stringResource(R.string.custom_theme_delete_button),
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      HorizontalDivider(color = customColors.border)

      // Restore original theme button
      OutlinedButton(
        onClick = onResetFullPalette,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, customColors.border),
        modifier =
          Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("custom_theme_reset_all_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.RestartAlt,
          contentDescription = null,
          tint = customColors.icon,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.custom_theme_reset_all),
          color = customColors.primaryText,
        )
      }
    }
  }
}

@Composable
fun SavedThemeDialogHost(
  dialogState: SavedThemeDialogState?,
  onNameChanged: (String) -> Unit,
  onOverwriteColorsChanged: (Boolean) -> Unit,
  onConfirmSaveOrEdit: () -> Unit,
  onConfirmDelete: () -> Unit,
  onDismiss: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  when (dialogState) {
    null -> Unit
    is SavedThemeDialogState.Create -> {
      AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(securePolicy = VaultScreenSecurity.dialogSecurePolicy),
        containerColor = customColors.surface,
        title = {
          Text(
            text = stringResource(R.string.custom_theme_save_dialog_title),
            color = customColors.primaryText,
          )
        },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = dialogState.nameInput,
              onValueChange = onNameChanged,
              singleLine = true,
              label = { Text(stringResource(R.string.custom_theme_name_label)) },
              placeholder = { Text(stringResource(R.string.custom_theme_name_placeholder)) },
              isError = dialogState.showNameError,
              supportingText =
                if (dialogState.showNameError) {
                  { Text(stringResource(R.string.custom_theme_name_error)) }
                } else null,
              modifier = Modifier.fillMaxWidth().testTag("saved_theme_name_input"),
            )
          }
        },
        confirmButton = {
          Button(
            onClick = onConfirmSaveOrEdit,
            modifier = Modifier.testTag("saved_theme_dialog_confirm"),
          ) {
            Text(stringResource(R.string.custom_theme_save_confirm))
          }
        },
        dismissButton = {
          TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.add_cancel_button))
          }
        },
      )
    }
    is SavedThemeDialogState.Edit -> {
      AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(securePolicy = VaultScreenSecurity.dialogSecurePolicy),
        containerColor = customColors.surface,
        title = {
          Text(
            text = stringResource(R.string.custom_theme_edit_dialog_title),
            color = customColors.primaryText,
          )
        },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = dialogState.nameInput,
              onValueChange = onNameChanged,
              singleLine = true,
              label = { Text(stringResource(R.string.custom_theme_name_label)) },
              isError = dialogState.showNameError,
              supportingText =
                if (dialogState.showNameError) {
                  { Text(stringResource(R.string.custom_theme_name_error)) }
                } else null,
              modifier = Modifier.fillMaxWidth().testTag("saved_theme_edit_name_input"),
            )
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { onOverwriteColorsChanged(!dialogState.overwriteWithCurrentColors) }
                  .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = dialogState.overwriteWithCurrentColors,
                onCheckedChange = onOverwriteColorsChanged,
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = stringResource(R.string.custom_theme_update_colors_checkbox),
                style = MaterialTheme.typography.bodySmall,
                color = customColors.primaryText,
              )
            }
          }
        },
        confirmButton = {
          Button(
            onClick = onConfirmSaveOrEdit,
            modifier = Modifier.testTag("saved_theme_edit_confirm"),
          ) {
            Text(stringResource(R.string.custom_theme_save_confirm))
          }
        },
        dismissButton = {
          TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.add_cancel_button))
          }
        },
      )
    }
    is SavedThemeDialogState.ConfirmDelete -> {
      AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(securePolicy = VaultScreenSecurity.dialogSecurePolicy),
        containerColor = customColors.surface,
        title = {
          Text(
            text = stringResource(R.string.custom_theme_delete_dialog_title),
            color = customColors.primaryText,
          )
        },
        text = {
          Text(
            text = stringResource(R.string.custom_theme_delete_dialog_body, dialogState.theme.name),
            color = customColors.secondaryText,
          )
        },
        confirmButton = {
          Button(
            onClick = onConfirmDelete,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.testTag("saved_theme_delete_confirm"),
          ) {
            Text(stringResource(R.string.custom_theme_delete_button))
          }
        },
        dismissButton = {
          TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.add_cancel_button))
          }
        },
      )
    }
  }
}

@Composable
private fun LiveThemePreviewCard(palette: CustomThemePalette) {
  val previewColors = palette.toVaultCustomColors()
  val primaryBtnOn = Color(ThemeContrastChecker.bestOnColorArgb(palette.primaryButtonArgb))

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = stringResource(R.string.custom_theme_preview_title),
      style = MaterialTheme.typography.labelLarge,
      color = VaultThemeColors.current.secondaryText,
    )
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = previewColors.background,
      border = BorderStroke(1.dp, previewColors.border),
      modifier = Modifier.fillMaxWidth().testTag("custom_theme_live_preview"),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Sample minimalist search bar
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = previewColors.surface,
          border = BorderStroke(1.dp, previewColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Search,
              contentDescription = null,
              tint = previewColors.icon,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = stringResource(R.string.custom_theme_preview_input_hint),
              style = MaterialTheme.typography.bodySmall,
              color = previewColors.secondaryText,
            )
          }
        }

        // Sample credential row card
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = previewColors.surface,
          border = BorderStroke(1.dp, previewColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.AccountBalance,
              contentDescription = null,
              tint = previewColors.icon,
              modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.custom_theme_preview_service),
                style = MaterialTheme.typography.titleSmall,
                color = previewColors.primaryText,
              )
              Text(
                text = stringResource(R.string.custom_theme_preview_user),
                style = MaterialTheme.typography.bodySmall,
                color = previewColors.secondaryText,
              )
            }
          }
        }

        // Sample primary & selected buttons
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = previewColors.primaryButton,
            modifier = Modifier.weight(1f),
          ) {
            Box(
              modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = stringResource(R.string.custom_theme_preview_primary_btn),
                style = MaterialTheme.typography.labelMedium,
                color = primaryBtnOn,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = previewColors.selectedButton,
            border = BorderStroke(1.dp, previewColors.border),
          ) {
            Box(
              modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = stringResource(R.string.custom_theme_preview_selected_btn),
                style = MaterialTheme.typography.labelMedium,
                color = previewColors.selectedButtonText,
                maxLines = 1,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ColorDot(color: Color, border: Color) {
  Box(
    modifier =
      Modifier
        .size(12.dp)
        .clip(CircleShape)
        .background(color)
        .border(0.75.dp, border, CircleShape),
  )
}
