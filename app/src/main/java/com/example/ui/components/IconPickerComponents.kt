package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.icons.InstalledAppInfo
import com.example.model.CredentialIconSource
import com.example.model.ServiceIconType
import com.example.ui.theme.VaultThemeColors

@Composable
fun CredentialIconSelectorSection(
  serviceName: String,
  iconType: ServiceIconType,
  iconSource: CredentialIconSource,
  customIconPath: String,
  iconLabel: String,
  onSelectBuiltin: (ServiceIconType) -> Unit,
  onOpenIconPacksPicker: () -> Unit,
  onOpenInstalledAppsPicker: () -> Unit,
  onRemoveCustomIcon: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val customColors = VaultThemeColors.current

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = stringResource(R.string.icon_source_section_title),
      style = MaterialTheme.typography.labelLarge,
      color = customColors.secondaryText,
    )

    Surface(
      shape = RoundedCornerShape(16.dp),
      color = customColors.surface,
      border = BorderStroke(1.dp, customColors.border),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ServiceIconBadge(
            iconType = iconType,
            serviceName = serviceName.ifBlank { "Cassa Forte" },
            iconSource = iconSource,
            customIconPath = customIconPath,
            size = 56.dp,
            cornerRadius = 14.dp,
            modifier = Modifier.testTag("icon_selector_preview"),
          )

          Spacer(modifier = Modifier.width(14.dp))

          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val statusText =
              when (iconSource) {
                CredentialIconSource.BUILTIN ->
                  stringResource(R.string.icon_current_builtin, serviceIconItalianName(iconType))
                CredentialIconSource.GALLERY_IMAGE ->
                  stringResource(R.string.icon_current_gallery)
                CredentialIconSource.INSTALLED_APP ->
                  stringResource(
                    R.string.icon_current_app,
                    iconLabel.ifBlank { stringResource(R.string.icon_source_installed_app) },
                  )
                CredentialIconSource.ICON_PACK ->
                  stringResource(
                    R.string.icon_current_icon_pack,
                    iconLabel.ifBlank { stringResource(R.string.icon_source_icon_pack) },
                  )
              }
            Text(
              text = statusText,
              style = MaterialTheme.typography.titleSmall,
              color = customColors.primaryText,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (iconSource != CredentialIconSource.BUILTIN) {
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                  onClick =
                    if (iconSource == CredentialIconSource.INSTALLED_APP) {
                      onOpenInstalledAppsPicker
                    } else {
                      onOpenIconPacksPicker
                    },
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                  modifier = Modifier.testTag("icon_replace_button"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.SwapHoriz,
                    contentDescription = null,
                    tint = customColors.icon,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = stringResource(R.string.icon_replace_button),
                    style = MaterialTheme.typography.labelMedium,
                    color = customColors.primaryText,
                  )
                }

                TextButton(
                  onClick = onRemoveCustomIcon,
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                  modifier = Modifier.testTag("icon_remove_button"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = stringResource(R.string.icon_remove_button),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                  )
                }
              }
            }
          }
        }

        // Three source selection buttons: Predefinita, Pacchetti icone, App installata
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconSourceOptionChip(
            label = stringResource(R.string.icon_source_builtin),
            icon = Icons.Outlined.GridView,
            selected = iconSource == CredentialIconSource.BUILTIN,
            onClick = { onSelectBuiltin(iconType) },
            testTag = "icon_source_builtin_button",
            modifier = Modifier.weight(1f),
          )
          IconSourceOptionChip(
            label = stringResource(R.string.icon_source_icon_pack),
            icon = Icons.Outlined.Category,
            selected = iconSource == CredentialIconSource.ICON_PACK,
            onClick = onOpenIconPacksPicker,
            testTag = "icon_source_icon_pack_button",
            modifier = Modifier.weight(1f),
          )
          IconSourceOptionChip(
            label = stringResource(R.string.icon_source_installed_app),
            icon = Icons.Outlined.Apps,
            selected = iconSource == CredentialIconSource.INSTALLED_APP,
            onClick = onOpenInstalledAppsPicker,
            testTag = "icon_source_app_button",
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    // Built-in icon strip
    AnimatedVisibility(visible = iconSource == CredentialIconSource.BUILTIN) {
      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 2.dp),
      ) {
        items(ServiceIconType.entries) { itemType ->
          val selected = iconSource == CredentialIconSource.BUILTIN && iconType == itemType
          Surface(
            modifier =
              Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSelectBuiltin(itemType) }
                .testTag("icon_picker_${itemType.name}"),
            shape = RoundedCornerShape(12.dp),
            color = if (selected) customColors.selectedButton else customColors.surface,
            border =
              BorderStroke(
                width = 1.dp,
                color = if (selected) customColors.selectedButton else customColors.border,
              ),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = serviceIconVector(itemType),
                contentDescription = serviceIconItalianName(itemType),
                tint = if (selected) customColors.selectedButtonText else customColors.icon,
                modifier = Modifier.size(22.dp),
              )
              Text(
                text = serviceIconItalianName(itemType),
                style = MaterialTheme.typography.labelSmall,
                color =
                  if (selected) customColors.selectedButtonText else customColors.secondaryText,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun IconSourceOptionChip(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  val customColors = VaultThemeColors.current

  Surface(
    modifier =
      modifier
        .heightIn(min = 50.dp)
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onClick)
        .testTag(testTag),
    shape = RoundedCornerShape(12.dp),
    color = if (selected) customColors.selectedButton else customColors.background,
    border =
      BorderStroke(
        width = 1.dp,
        color = if (selected) customColors.selectedButton else customColors.border,
      ),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) customColors.selectedButtonText else customColors.icon,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (selected) customColors.selectedButtonText else customColors.secondaryText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstalledAppsPickerSheet(
  apps: List<InstalledAppInfo>,
  isLoading: Boolean,
  onAppSelected: (InstalledAppInfo) -> Unit,
  onDismiss: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var query by remember { mutableStateOf("") }
  val filteredApps =
    remember(apps, query) {
      val trimmed = query.trim()
      if (trimmed.isEmpty()) {
        apps
      } else {
        apps.filter {
          it.appName.contains(trimmed, ignoreCase = true) ||
            it.packageName.contains(trimmed, ignoreCase = true)
        }
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    containerColor = customColors.surface,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .heightIn(min = 320.dp, max = 540.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = stringResource(R.string.icon_picker_sheet_title),
        style = MaterialTheme.typography.titleLarge,
        color = customColors.primaryText,
      )

      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        modifier = Modifier.fillMaxWidth().testTag("installed_apps_search_input"),
        placeholder = { Text(stringResource(R.string.icon_picker_search_placeholder)) },
        leadingIcon = {
          Icon(Icons.Outlined.Search, contentDescription = null, tint = customColors.icon)
        },
        trailingIcon = {
          if (query.isNotEmpty()) {
            IconButton(
              onClick = { query = "" },
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Icon(
                Icons.Outlined.Close,
                contentDescription = stringResource(R.string.cd_search_clear),
                tint = customColors.icon,
              )
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = customColors.primaryButton,
            unfocusedBorderColor = customColors.border,
            focusedContainerColor = customColors.background,
            unfocusedContainerColor = customColors.background,
            focusedTextColor = customColors.primaryText,
            unfocusedTextColor = customColors.primaryText,
          ),
      )

      when {
        isLoading -> {
          Box(
            modifier = Modifier.fillMaxWidth().height(220.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              CircularProgressIndicator(color = customColors.primaryButton)
              Text(
                text = stringResource(R.string.icon_picker_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = customColors.secondaryText,
              )
            }
          }
        }
        filteredApps.isEmpty() -> {
          Box(
            modifier = Modifier.fillMaxWidth().height(200.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = stringResource(R.string.icon_picker_empty),
              style = MaterialTheme.typography.bodyMedium,
              color = customColors.secondaryText,
            )
          }
        }
        else -> {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            contentPadding = PaddingValues(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(filteredApps, key = { it.packageName }) { app ->
              Surface(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onAppSelected(app) }
                    .testTag("installed_app_item_${app.packageName}"),
                shape = RoundedCornerShape(12.dp),
                color = customColors.background,
                border = BorderStroke(1.dp, customColors.border),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Box(
                    modifier =
                      Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(customColors.surface)
                        .border(0.8.dp, customColors.border, RoundedCornerShape(10.dp))
                        .padding(4.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (app.icon != null) {
                      Image(
                        bitmap = app.icon,
                        contentDescription = app.appName,
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.High,
                        modifier = Modifier.fillMaxSize(),
                      )
                    } else {
                      Icon(
                        imageVector = Icons.Outlined.Apps,
                        contentDescription = app.appName,
                        tint = customColors.icon,
                      )
                    }
                  }

                  Spacer(modifier = Modifier.width(12.dp))

                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = app.appName,
                      style = MaterialTheme.typography.titleSmall,
                      color = customColors.primaryText,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = app.packageName,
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
    }
  }
}
