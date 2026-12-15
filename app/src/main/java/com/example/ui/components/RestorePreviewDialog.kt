package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.security.RestoreMergeMode
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.CsvImportModalState
import com.example.ui.viewmodel.RestorePreviewUiState

@Composable
fun VaultRestorePreviewDialog(
  state: RestorePreviewUiState,
  onMergeModeSelected: (RestoreMergeMode) -> Unit,
  onConfirmRestore: () -> Unit,
  onDismiss: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val onPrimary =
    Color(ThemeContrastChecker.bestOnColorArgb(customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL))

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
            .padding(horizontal = if (spec.isUltraCompactWidth) 12.dp else 18.dp, vertical = 12.dp)
            .testTag("restore_preview_dialog"),
      ) {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(if (spec.isUltraCompactWidth) 16.dp else 22.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        Text(
          text = stringResource(R.string.restore_preview_title),
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
          color = customColors.primaryText,
        )

        if (state.integrityVerified) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = customColors.background,
            border = BorderStroke(1.dp, customColors.border),
            modifier = Modifier.fillMaxWidth().testTag("restore_integrity_badge"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.VerifiedUser,
                contentDescription = null,
                tint = customColors.primaryButton,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.restore_integrity_verified_badge),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = customColors.primaryText,
              )
            }
          }
        }

        // Metadata summary card
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = customColors.background,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = stringResource(R.string.restore_meta_date, state.exportedAtFormatted),
              style = MaterialTheme.typography.labelMedium,
              color = customColors.secondaryText,
            )
            Text(
              text =
                stringResource(
                  R.string.restore_meta_counts,
                  state.items.size,
                  state.customIconsCount,
                ),
              style = MaterialTheme.typography.titleSmall,
              color = customColors.primaryText,
            )
            if (state.walletItems.isNotEmpty()) {
              Text(
                text =
                  stringResource(
                    R.string.restore_meta_wallet_counts,
                    state.walletItems.size,
                    state.walletNewCount,
                    state.walletDuplicateCount,
                  ),
                style = MaterialTheme.typography.titleSmall,
                color = customColors.primaryText,
              )
            }
            if (state.documentItems.isNotEmpty()) {
              Text(
                text =
                  stringResource(
                    R.string.restore_meta_documents_counts,
                    state.documentItems.size,
                    state.documentNewCount,
                    state.documentDuplicateCount,
                  ),
                style = MaterialTheme.typography.titleSmall,
                color = customColors.primaryText,
              )
            }
            if (state.categoriesSummary.isNotEmpty()) {
              Text(
                text =
                  stringResource(
                    R.string.restore_meta_categories,
                    state.categoriesSummary.joinToString(", "),
                  ),
                style = MaterialTheme.typography.bodySmall,
                color = customColors.secondaryText,
              )
            }
            Text(
              text =
                if (state.duplicateCount > 0) {
                  stringResource(
                    R.string.restore_duplicates_found,
                    state.duplicateCount,
                    state.newCount,
                  )
                } else {
                  stringResource(R.string.restore_no_duplicates, state.newCount)
                },
              style = MaterialTheme.typography.labelLarge,
              color = customColors.primaryButton,
            )
          }
        }

        // Content preview list
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = customColors.background,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 170.dp)) {
            items(state.items) { item ->
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = item.credential.serviceName,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = customColors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${item.credential.username} • ${item.credential.category.italianName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = customColors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                if (item.hasCustomIcon) {
                  Icon(
                    imageVector = Icons.Outlined.Image,
                    contentDescription = stringResource(R.string.restore_badge_has_icon),
                    tint = customColors.icon,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                }
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color =
                    if (item.isDuplicate) customColors.surface
                    else customColors.selectedButton,
                  border = BorderStroke(1.dp, customColors.border),
                ) {
                  Text(
                    text =
                      stringResource(
                        if (item.isDuplicate) R.string.restore_badge_duplicate
                        else R.string.restore_badge_new,
                      ),
                    style = MaterialTheme.typography.labelSmall,
                    color =
                      if (item.isDuplicate) customColors.secondaryText
                      else customColors.selectedButtonText,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                  )
                }
              }
              HorizontalDivider(color = customColors.border)
            }
            items(state.walletItems) { walletItem ->
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = walletItem.card.storeName,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = customColors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text =
                      listOfNotNull(
                        walletItem.card.cardName.takeIf { it.isNotBlank() },
                        "Wallet • ${walletItem.card.category.italianName}",
                      ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = customColors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                if (walletItem.hasCustomLogo) {
                  Icon(
                    imageVector = Icons.Outlined.Image,
                    contentDescription = stringResource(R.string.restore_badge_has_icon),
                    tint = customColors.icon,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                }
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color =
                    if (walletItem.isDuplicate) customColors.surface
                    else customColors.selectedButton,
                  border = BorderStroke(1.dp, customColors.border),
                ) {
                  Text(
                    text =
                      stringResource(
                        if (walletItem.isDuplicate) R.string.restore_badge_duplicate
                        else R.string.restore_badge_new,
                      ),
                    style = MaterialTheme.typography.labelSmall,
                    color =
                      if (walletItem.isDuplicate) customColors.secondaryText
                      else customColors.selectedButtonText,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                  )
                }
              }
              HorizontalDivider(color = customColors.border)
            }
            items(state.documentItems) { docItem ->
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = docItem.document.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = customColors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text =
                      listOfNotNull(
                        "Documenti",
                        docItem.document.displayTypeName,
                        docItem.document.holderName.takeIf { it.isNotBlank() },
                      ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = customColors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                if (docItem.hasAttachments) {
                  Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = stringResource(R.string.restore_badge_has_attachment),
                    tint = customColors.icon,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                }
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color =
                    if (docItem.isDuplicate) customColors.surface
                    else customColors.selectedButton,
                  border = BorderStroke(1.dp, customColors.border),
                ) {
                  Text(
                    text =
                      stringResource(
                        if (docItem.isDuplicate) R.string.restore_badge_duplicate
                        else R.string.restore_badge_new,
                      ),
                    style = MaterialTheme.typography.labelSmall,
                    color =
                      if (docItem.isDuplicate) customColors.secondaryText
                      else customColors.selectedButtonText,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                  )
                }
              }
              HorizontalDivider(color = customColors.border)
            }
          }
        }

        // Restore Merge Mode options
        MergeModeSelector(
          selectedMode = state.mergeMode,
          onModeSelected = onMergeModeSelected,
          testTagPrefix = "restore_mode",
        )

        state.errorRes?.let { errRes ->
          Text(
            text = stringResource(errRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onDismiss,
            enabled = !state.isBusy,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, customColors.border),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = customColors.primaryText),
            modifier = Modifier.height(48.dp),
          ) {
            Text(stringResource(R.string.add_cancel_button))
          }
          Button(
            onClick = onConfirmRestore,
            enabled = !state.isBusy,
            shape = RoundedCornerShape(12.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = customColors.primaryButton,
                contentColor = onPrimary,
              ),
            modifier = Modifier.weight(1f).height(48.dp).testTag("restore_confirm_button"),
          ) {
            Text(
              text = stringResource(R.string.restore_confirm_button),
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
fun CsvImportPreviewDialog(
  state: CsvImportModalState,
  onMergeModeSelected: (RestoreMergeMode) -> Unit,
  onConfirmChecked: (Boolean) -> Unit,
  onConfirmImport: () -> Unit,
  onDismiss: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val onPrimary =
    Color(ThemeContrastChecker.bestOnColorArgb(customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL))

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
            .padding(horizontal = if (spec.isUltraCompactWidth) 12.dp else 18.dp, vertical = 12.dp)
            .testTag("csv_import_preview_dialog"),
      ) {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(if (spec.isUltraCompactWidth) 16.dp else 22.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        Text(
          text = stringResource(R.string.csv_import_preview_title),
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
          color = customColors.primaryText,
        )

        // Insecure CSV format warning
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("csv_import_insecure_banner"),
        ) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Icon(
              imageVector = Icons.Outlined.WarningAmber,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Text(
                text = stringResource(R.string.csv_import_insecure_warning_title),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
              Text(
                text = stringResource(R.string.csv_import_insecure_warning_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }

        // Counts & duplicates
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = customColors.background,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text =
                if (state.duplicateCount > 0) {
                  stringResource(
                    R.string.restore_duplicates_found,
                    state.duplicateCount,
                    state.newCount,
                  )
                } else {
                  stringResource(R.string.restore_no_duplicates, state.newCount)
                },
              style = MaterialTheme.typography.labelLarge,
              color = customColors.primaryText,
            )
            if (state.skippedMalformedRows > 0) {
              Text(
                text = stringResource(R.string.csv_import_skipped_rows, state.skippedMalformedRows),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
          }
        }

        // Preview rows
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = customColors.background,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 150.dp)) {
            items(state.items) { item ->
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = item.credential.serviceName,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = customColors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${item.credential.username} • ${item.credential.category.italianName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = customColors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color =
                    if (item.isDuplicate) customColors.surface
                    else customColors.selectedButton,
                  border = BorderStroke(1.dp, customColors.border),
                ) {
                  Text(
                    text =
                      stringResource(
                        if (item.isDuplicate) R.string.restore_badge_duplicate
                        else R.string.restore_badge_new,
                      ),
                    style = MaterialTheme.typography.labelSmall,
                    color =
                      if (item.isDuplicate) customColors.secondaryText
                      else customColors.selectedButtonText,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                  )
                }
              }
              HorizontalDivider(color = customColors.border)
            }
          }
        }

        MergeModeSelector(
          selectedMode = state.mergeMode,
          onModeSelected = onMergeModeSelected,
          testTagPrefix = "csv_import_mode",
        )

        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .clip(RoundedCornerShape(12.dp))
              .clickable { onConfirmChecked(!state.explicitInsecureConfirmed) }
              .padding(horizontal = 4.dp, vertical = 4.dp)
              .testTag("csv_import_confirm_row"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Checkbox(
            checked = state.explicitInsecureConfirmed,
            onCheckedChange = onConfirmChecked,
            colors =
              CheckboxDefaults.colors(
                checkedColor = customColors.primaryButton,
                checkmarkColor = onPrimary,
                uncheckedColor = customColors.secondaryText,
              ),
            modifier = Modifier.testTag("csv_import_confirm_checkbox"),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.csv_import_confirm_checkbox),
            style = MaterialTheme.typography.bodySmall,
            color = customColors.primaryText,
          )
        }

        state.errorRes?.let { errRes ->
          Text(
            text = stringResource(errRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onDismiss,
            enabled = !state.isBusy,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, customColors.border),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = customColors.primaryText),
            modifier = Modifier.height(48.dp),
          ) {
            Text(stringResource(R.string.add_cancel_button))
          }
          Button(
            onClick = onConfirmImport,
            enabled = !state.isBusy && state.explicitInsecureConfirmed,
            shape = RoundedCornerShape(12.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = customColors.primaryButton,
                contentColor = onPrimary,
              ),
            modifier = Modifier.weight(1f).height(48.dp).testTag("csv_import_confirm_button"),
          ) {
            Text(
              text = stringResource(R.string.csv_import_confirm_button),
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
private fun MergeModeSelector(
  selectedMode: RestoreMergeMode,
  onModeSelected: (RestoreMergeMode) -> Unit,
  testTagPrefix: String,
) {
  val customColors = VaultThemeColors.current
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(
      text = stringResource(R.string.restore_mode_label),
      style = MaterialTheme.typography.labelLarge,
      color = customColors.primaryText,
    )
    val options =
      listOf(
        Triple(
          RestoreMergeMode.ADD_SKIP_DUPLICATES,
          R.string.restore_mode_add_skip,
          R.string.restore_mode_add_skip_desc,
        ),
        Triple(
          RestoreMergeMode.ADD_OVERWRITE_DUPLICATES,
          R.string.restore_mode_add_overwrite,
          R.string.restore_mode_add_overwrite_desc,
        ),
        Triple(
          RestoreMergeMode.REPLACE_ALL,
          R.string.restore_mode_replace,
          R.string.restore_mode_replace_desc,
        ),
      )
    options.forEach { (mode, titleRes, descRes) ->
      val isSelected = selectedMode == mode
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) customColors.selectedButton else customColors.background,
        border =
          BorderStroke(
            width = 1.dp,
            color = if (isSelected) customColors.primaryButton else customColors.border,
          ),
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onModeSelected(mode) }
            .testTag("${testTagPrefix}_${mode.name}"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          RadioButton(
            selected = isSelected,
            onClick = { onModeSelected(mode) },
            colors =
              RadioButtonDefaults.colors(
                selectedColor =
                  if (isSelected) customColors.selectedButtonText else customColors.primaryButton,
                unselectedColor = customColors.secondaryText,
              ),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(titleRes),
              style = MaterialTheme.typography.titleSmall,
              color = if (isSelected) customColors.selectedButtonText else customColors.primaryText,
            )
            Text(
              text = stringResource(descRes),
              style = MaterialTheme.typography.bodySmall,
              color =
                if (isSelected) customColors.selectedButtonText.copy(alpha = 0.85f)
                else customColors.secondaryText,
            )
          }
        }
      }
    }
  }
}
