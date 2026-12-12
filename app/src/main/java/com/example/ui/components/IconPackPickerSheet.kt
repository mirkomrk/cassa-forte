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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.icons.IconPackEntry
import com.example.data.icons.IconPackInfo
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultThemeColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconPackPickerSheet(
  packs: List<IconPackInfo>,
  isLoadingPacks: Boolean,
  selectedPack: IconPackInfo?,
  packEntries: List<IconPackEntry>,
  isLoadingEntries: Boolean,
  onSelectPack: (IconPackInfo) -> Unit,
  onBackToPacks: () -> Unit,
  loadEntryBitmap: suspend (IconPackEntry) -> ImageBitmap?,
  onConfirmIconSelected: (IconPackInfo, IconPackEntry) -> Unit,
  onDismiss: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var query by remember(selectedPack?.packageName) { mutableStateOf("") }
  var previewEntry by remember(selectedPack?.packageName) { mutableStateOf<IconPackEntry?>(null) }

  val onPrimaryColor =
    Color(
      ThemeContrastChecker.bestOnColorArgb(
        customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL
      )
    )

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
          .heightIn(min = 340.dp, max = 580.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (selectedPack == null) {
        Text(
          text = stringResource(R.string.icon_pack_sheet_title),
          style = MaterialTheme.typography.titleLarge,
          color = customColors.primaryText,
        )

        IconPackSearchField(
          query = query,
          onQueryChange = { query = it },
          placeholder = stringResource(R.string.icon_pack_search_placeholder),
          testTag = "icon_pack_search_input",
        )

        val filteredPacks =
          remember(packs, query) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
              packs
            } else {
              packs.filter {
                it.label.contains(trimmed, ignoreCase = true) ||
                  it.packageName.contains(trimmed, ignoreCase = true)
              }
            }
          }

        when {
          isLoadingPacks -> {
            IconPackLoadingBox(label = stringResource(R.string.icon_pack_loading))
          }
          filteredPacks.isEmpty() -> {
            Box(
              modifier = Modifier.fillMaxWidth().height(220.dp).padding(horizontal = 12.dp),
              contentAlignment = Alignment.Center,
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Category,
                  contentDescription = null,
                  tint = customColors.icon,
                  modifier = Modifier.size(32.dp),
                )
                Text(
                  text = stringResource(R.string.icon_pack_empty),
                  style = MaterialTheme.typography.titleSmall,
                  color = customColors.primaryText,
                  textAlign = TextAlign.Center,
                )
                Text(
                  text = stringResource(R.string.icon_pack_empty_hint),
                  style = MaterialTheme.typography.bodySmall,
                  color = customColors.secondaryText,
                  textAlign = TextAlign.Center,
                )
              }
            }
          }
          else -> {
            LazyColumn(
              modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
              contentPadding = PaddingValues(bottom = 20.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              items(filteredPacks, key = { it.packageName }) { pack ->
                Surface(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(12.dp))
                      .clickable { onSelectPack(pack) }
                      .testTag("icon_pack_item_${pack.packageName}"),
                  shape = RoundedCornerShape(12.dp),
                  color = customColors.background,
                  border = BorderStroke(1.dp, customColors.border),
                ) {
                  Row(
                    modifier =
                      Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Box(
                      modifier =
                        Modifier
                          .size(42.dp)
                          .clip(RoundedCornerShape(10.dp))
                          .background(customColors.surface)
                          .border(0.8.dp, customColors.border, RoundedCornerShape(10.dp))
                          .padding(4.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      if (pack.icon != null) {
                        Image(
                          bitmap = pack.icon,
                          contentDescription = pack.label,
                          contentScale = ContentScale.Fit,
                          filterQuality = FilterQuality.High,
                          modifier = Modifier.fillMaxSize(),
                        )
                      } else {
                        Icon(
                          imageVector = Icons.Outlined.Category,
                          contentDescription = pack.label,
                          tint = customColors.icon,
                        )
                      }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = pack.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = customColors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = pack.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = customColors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                      shape = RoundedCornerShape(8.dp),
                      color = customColors.surface,
                      border = BorderStroke(0.8.dp, customColors.border),
                    ) {
                      Text(
                        text =
                          stringResource(
                            if (pack.isCompatible) R.string.icon_pack_compatible_badge
                            else R.string.icon_pack_limited_badge
                          ),
                        style = MaterialTheme.typography.labelSmall,
                        color = customColors.secondaryText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onBackToPacks,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("icon_pack_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
              contentDescription = stringResource(R.string.icon_pack_back_to_packs),
              tint = customColors.icon,
            )
          }
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = selectedPack.label,
            style = MaterialTheme.typography.titleLarge,
            color = customColors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
        }

        IconPackSearchField(
          query = query,
          onQueryChange = { query = it },
          placeholder = stringResource(R.string.icon_pack_icons_search_placeholder),
          testTag = "icon_pack_entries_search_input",
        )

        val filteredEntries =
          remember(packEntries, query) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
              packEntries
            } else {
              packEntries.filter {
                it.displayName.contains(trimmed, ignoreCase = true) ||
                  it.drawableName.contains(trimmed, ignoreCase = true)
              }
            }
          }

        when {
          isLoadingEntries -> {
            IconPackLoadingBox(label = stringResource(R.string.icon_pack_entries_loading))
          }
          filteredEntries.isEmpty() -> {
            Box(
              modifier = Modifier.fillMaxWidth().height(200.dp).padding(horizontal = 12.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text =
                  stringResource(
                    if (packEntries.isEmpty() && !selectedPack.isCompatible) {
                      R.string.icon_pack_entries_incompatible
                    } else {
                      R.string.icon_pack_entries_empty
                    }
                  ),
                style = MaterialTheme.typography.bodyMedium,
                color = customColors.secondaryText,
                textAlign = TextAlign.Center,
              )
            }
          }
          else -> {
            LazyVerticalGrid(
              columns = GridCells.Adaptive(minSize = 76.dp),
              modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
              contentPadding = PaddingValues(bottom = 12.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              items(
                items = filteredEntries,
                key = { "${it.packageName}:${it.resId}" },
              ) { entry ->
                val isSelected =
                  previewEntry?.packageName == entry.packageName &&
                    previewEntry?.resId == entry.resId
                IconPackEntryTile(
                  entry = entry,
                  selected = isSelected,
                  loadBitmap = loadEntryBitmap,
                  onClick = { previewEntry = entry },
                )
              }
            }
          }
        }

        AnimatedVisibility(visible = previewEntry != null) {
          val chosen = previewEntry
          if (chosen != null) {
            val previewBitmap by
              produceState<ImageBitmap?>(
                initialValue = null,
                key1 = chosen.packageName,
                key2 = chosen.resId,
              ) {
                value = loadEntryBitmap(chosen)
              }

            Surface(
              shape = RoundedCornerShape(14.dp),
              color = customColors.background,
              border = BorderStroke(1.dp, customColors.border),
              modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(48.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .background(customColors.surface)
                      .border(0.8.dp, customColors.border, RoundedCornerShape(12.dp))
                      .padding(6.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  if (previewBitmap != null) {
                    Image(
                      bitmap = previewBitmap!!,
                      contentDescription = chosen.displayName,
                      contentScale = ContentScale.Fit,
                      filterQuality = FilterQuality.High,
                      modifier = Modifier.fillMaxSize(),
                    )
                  } else {
                    Icon(
                      imageVector = Icons.Outlined.Category,
                      contentDescription = chosen.displayName,
                      tint = customColors.icon,
                    )
                  }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = chosen.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = customColors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = selectedPack.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = customColors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Button(
                  onClick = { onConfirmIconSelected(selectedPack, chosen) },
                  shape = RoundedCornerShape(10.dp),
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = customColors.primaryButton,
                      contentColor = onPrimaryColor,
                    ),
                  modifier = Modifier.heightIn(min = 48.dp).testTag("icon_pack_apply_button"),
                ) {
                  Text(
                    text = stringResource(R.string.icon_pack_preview_apply),
                    style = MaterialTheme.typography.labelLarge,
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

@Composable
private fun IconPackEntryTile(
  entry: IconPackEntry,
  selected: Boolean,
  loadBitmap: suspend (IconPackEntry) -> ImageBitmap?,
  onClick: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val bitmap by
    produceState<ImageBitmap?>(
      initialValue = null,
      key1 = entry.packageName,
      key2 = entry.resId,
    ) {
      value = loadBitmap(entry)
    }

  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onClick)
        .testTag("icon_pack_entry_${entry.drawableName}"),
    shape = RoundedCornerShape(12.dp),
    color = if (selected) customColors.selectedButton else customColors.background,
    border =
      BorderStroke(
        width = if (selected) 1.5.dp else 1.dp,
        color = if (selected) customColors.selectedButton else customColors.border,
      ),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier.size(38.dp),
        contentAlignment = Alignment.Center,
      ) {
        if (bitmap != null) {
          Image(
            bitmap = bitmap!!,
            contentDescription = entry.displayName,
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.High,
            modifier = Modifier.fillMaxSize(),
          )
        } else {
          Icon(
            imageVector = Icons.Outlined.Category,
            contentDescription = entry.displayName,
            tint = if (selected) customColors.selectedButtonText else customColors.icon,
            modifier = Modifier.size(22.dp),
          )
        }
      }
      Text(
        text = entry.displayName,
        style = MaterialTheme.typography.labelSmall,
        color = if (selected) customColors.selectedButtonText else customColors.secondaryText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun IconPackSearchField(
  query: String,
  onQueryChange: (String) -> Unit,
  placeholder: String,
  testTag: String,
) {
  val customColors = VaultThemeColors.current
  OutlinedTextField(
    value = query,
    onValueChange = onQueryChange,
    modifier = Modifier.fillMaxWidth().testTag(testTag),
    placeholder = { Text(placeholder) },
    leadingIcon = {
      Icon(Icons.Outlined.Search, contentDescription = null, tint = customColors.icon)
    },
    trailingIcon = {
      if (query.isNotEmpty()) {
        IconButton(
          onClick = { onQueryChange("") },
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
}

@Composable
private fun IconPackLoadingBox(label: String) {
  val customColors = VaultThemeColors.current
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
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = customColors.secondaryText,
      )
    }
  }
}
