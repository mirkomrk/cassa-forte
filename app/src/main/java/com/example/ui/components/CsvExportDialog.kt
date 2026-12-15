package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.CsvExportModalState
import com.example.ui.viewmodel.CsvExportScope

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CsvExportDialog(
  modalState: CsvExportModalState,
  onScopeChanged: (CsvExportScope) -> Unit,
  onToggleCredential: (String) -> Unit,
  onSelectAll: () -> Unit,
  onDeselectAll: () -> Unit,
  onRiskConfirmedChanged: (Boolean) -> Unit,
  onChooseDestination: () -> Unit,
  onDismiss: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val onPrimary =
    Color(ThemeContrastChecker.bestOnColorArgb(customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL))
  val checkboxColors =
    CheckboxDefaults.colors(
      checkedColor = customColors.primaryButton,
      checkmarkColor = onPrimary,
      uncheckedColor = customColors.secondaryText,
    )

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
            .testTag("csv_export_dialog"),
      ) {
        val completedCount = modalState.completedCount
        if (completedCount != null) {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(if (spec.isUltraCompactWidth) 18.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = customColors.background,
              border = BorderStroke(1.dp, customColors.border),
              modifier = Modifier.size(56.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = customColors.primaryButton,
                modifier = Modifier.padding(14.dp),
              )
            }
            Text(
              text = stringResource(R.string.csv_export_success_title),
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
              color = customColors.primaryText,
              textAlign = TextAlign.Center,
            )
            Text(
              text = stringResource(R.string.csv_export_success_body, completedCount),
              style = MaterialTheme.typography.bodyMedium,
              color = customColors.secondaryText,
              textAlign = TextAlign.Center,
            )
            Button(
              onClick = onDismiss,
              shape = RoundedCornerShape(12.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = customColors.primaryButton,
                  contentColor = onPrimary,
                ),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("csv_export_done_button"),
            ) {
              Text(stringResource(R.string.csv_export_done_button))
            }
          }
          return@Surface
        }

        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(if (spec.isUltraCompactWidth) 16.dp else 22.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.TableView,
            contentDescription = null,
            tint = customColors.icon,
          )
          Text(
            text = stringResource(R.string.csv_dialog_title),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = customColors.primaryText,
          )
        }

        // Scope selector: All vs Selected
        val scopeOptions =
          listOf(
            CsvExportScope.ALL to
              stringResource(R.string.csv_dialog_scope_all, modalState.options.size),
            CsvExportScope.SELECTED to
              stringResource(
                R.string.csv_dialog_scope_selected,
                modalState.options.count { it.isSelected },
              ),
          )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          scopeOptions.forEachIndexed { index, (scope, label) ->
            SegmentedButton(
              selected = modalState.scope == scope,
              onClick = { onScopeChanged(scope) },
              shape = SegmentedButtonDefaults.itemShape(index = index, count = scopeOptions.size),
              colors =
                SegmentedButtonDefaults.colors(
                  activeContainerColor = customColors.selectedButton,
                  activeContentColor = customColors.selectedButtonText,
                  inactiveContainerColor = customColors.background,
                  inactiveContentColor = customColors.secondaryText,
                  activeBorderColor = customColors.border,
                  inactiveBorderColor = customColors.border,
                ),
              modifier =
                Modifier.testTag(
                  if (scope == CsvExportScope.ALL) "csv_scope_all" else "csv_scope_selected",
                ),
            ) {
              Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }

        // Selective credential checklist
        AnimatedVisibility(visible = modalState.scope == CsvExportScope.SELECTED) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = customColors.background,
            border = BorderStroke(1.dp, customColors.border),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                TextButton(
                  onClick = onSelectAll,
                  modifier = Modifier.testTag("csv_select_all"),
                ) {
                  Text(
                    text = stringResource(R.string.csv_dialog_select_all),
                    color = customColors.primaryButton,
                  )
                }
                TextButton(
                  onClick = onDeselectAll,
                  modifier = Modifier.testTag("csv_deselect_all"),
                ) {
                  Text(
                    text = stringResource(R.string.csv_dialog_deselect_all),
                    color = customColors.secondaryText,
                  )
                }
              }
              HorizontalDivider(color = customColors.border)
              LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp),
              ) {
                items(modalState.options, key = { it.id }) { option ->
                  Row(
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onToggleCredential(option.id) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("csv_option_${option.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Checkbox(
                      checked = option.isSelected,
                      onCheckedChange = { onToggleCredential(option.id) },
                      colors = checkboxColors,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = option.serviceName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = customColors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = option.username,
                        style = MaterialTheme.typography.bodySmall,
                        color = customColors.secondaryText,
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

        // Plaintext password security warning
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("csv_plaintext_warning_banner"),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Outlined.WarningAmber,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = stringResource(R.string.csv_dialog_warning_title),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
              Text(
                text = stringResource(R.string.csv_dialog_warning_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }

        // Explicit confirmation checkbox
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .clip(RoundedCornerShape(12.dp))
              .clickable { onRiskConfirmedChanged(!modalState.explicitRiskConfirmed) }
              .padding(horizontal = 4.dp, vertical = 4.dp)
              .testTag("csv_risk_confirm_row"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Checkbox(
            checked = modalState.explicitRiskConfirmed,
            onCheckedChange = onRiskConfirmedChanged,
            colors = checkboxColors,
            modifier = Modifier.testTag("csv_risk_confirm_checkbox"),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.csv_dialog_confirm_checkbox),
            style = MaterialTheme.typography.bodySmall,
            color = customColors.primaryText,
          )
        }

        AnimatedVisibility(visible = modalState.errorRes != null) {
          modalState.errorRes?.let { errRes ->
            Text(
              text = stringResource(errRes),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
              modifier = Modifier.testTag("csv_dialog_error"),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onDismiss,
            enabled = !modalState.isBusy,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, customColors.border),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = customColors.primaryText),
            modifier = Modifier.height(48.dp),
          ) {
            Text(stringResource(R.string.add_cancel_button))
          }
            Button(
              onClick = onChooseDestination,
              enabled =
                !modalState.isBusy &&
                  modalState.explicitRiskConfirmed &&
                  modalState.selectedCount > 0,
              shape = RoundedCornerShape(12.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = customColors.primaryButton,
                  contentColor = onPrimary,
                ),
              modifier =
                Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("csv_choose_destination_button"),
            ) {
              Text(
                text = stringResource(R.string.csv_dialog_choose_destination),
                textAlign = TextAlign.Center,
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
