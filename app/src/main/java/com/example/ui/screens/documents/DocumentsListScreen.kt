package com.example.ui.screens.documents

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DocumentSortOrder
import com.example.model.DocumentType
import com.example.model.VaultDocument
import com.example.ui.components.VaultSearchBar
import com.example.ui.components.VaultSubScreenTopBar
import com.example.ui.components.documents.DocumentExpiryBadge
import com.example.ui.components.documents.documentTypeIcon
import com.example.ui.components.documents.formatItalianDate
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.DocumentsListFilter
import com.example.ui.viewmodel.DocumentsListUiState

@Composable
fun DocumentsListScreen(
  uiState: DocumentsListUiState,
  onSearchQueryChange: (String) -> Unit,
  onFilterSelected: (DocumentsListFilter) -> Unit,
  onCycleSortOrder: () -> Unit,
  onDocumentClick: (String) -> Unit,
  onAddDocumentClick: () -> Unit,
  onBack: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val fabContentColor =
    Color(
      ThemeContrastChecker.bestOnColorArgb(
        customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL
      )
    )

  Scaffold(
    containerColor = customColors.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    topBar = {
      VaultSubScreenTopBar(
        title = stringResource(R.string.documents_title),
        onBack = onBack,
        actions = {
          val sortIcon =
            when (uiState.sortOrder) {
              DocumentSortOrder.NAME_ASC -> Icons.Outlined.SortByAlpha
              DocumentSortOrder.EXPIRY_ASC -> Icons.Outlined.Schedule
              DocumentSortOrder.UPDATED_DESC -> Icons.Outlined.Update
            }
          val sortLabelRes =
            when (uiState.sortOrder) {
              DocumentSortOrder.NAME_ASC -> R.string.doc_sort_name
              DocumentSortOrder.EXPIRY_ASC -> R.string.doc_sort_expiry
              DocumentSortOrder.UPDATED_DESC -> R.string.doc_sort_recent
            }
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = customColors.surface,
            border = BorderStroke(1.dp, customColors.border),
            modifier =
              Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onCycleSortOrder)
                .testTag("doc_sort_toggle"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(
                imageVector = sortIcon,
                contentDescription = null,
                tint = customColors.icon,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = stringResource(sortLabelRes),
                style = MaterialTheme.typography.labelMedium,
                color = customColors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        },
      )
    },
    floatingActionButton = {
      ExtendedFloatingActionButton(
        onClick = onAddDocumentClick,
        modifier =
          Modifier
            .navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
            .padding(bottom = 8.dp)
            .height(54.dp)
            .testTag("doc_add_fab"),
        shape = RoundedCornerShape(14.dp),
        containerColor = customColors.primaryButton,
        contentColor = fabContentColor,
        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 1.dp),
        icon = {
          Icon(
            imageVector = Icons.Outlined.Add,
            contentDescription = stringResource(R.string.doc_add_button),
          )
        },
        text = { Text(text = stringResource(R.string.doc_add_button)) },
      )
    },
  ) { innerPadding ->
    VaultAdaptiveContainer(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
    ) { spec ->
      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
      ) {
        Column(
          modifier =
            Modifier
              .fillMaxSize()
              .widthIn(max = if (spec.useNavigationRail) spec.wideContentMaxWidth else spec.singleColumnMaxWidth)
              .padding(horizontal = spec.horizontalPadding),
        ) {
          Spacer(modifier = Modifier.height(6.dp))

        VaultSearchBar(
          query = uiState.searchQuery,
          onQueryChange = onSearchQueryChange,
          placeholder = stringResource(R.string.doc_search_placeholder),
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          DocumentFilterChip(
            selected = uiState.activeFilter == DocumentsListFilter.All,
            label = "${stringResource(R.string.doc_filter_all)} (${uiState.totalCount})",
            onClick = { onFilterSelected(DocumentsListFilter.All) },
            testTag = "doc_filter_all",
          )
          DocumentFilterChip(
            selected = uiState.activeFilter == DocumentsListFilter.ExpiringSoon,
            label =
              if (uiState.expiringOrExpiredCount > 0) {
                "${stringResource(R.string.doc_filter_expiring)} (${uiState.expiringOrExpiredCount})"
              } else {
                stringResource(R.string.doc_filter_expiring)
              },
            icon = Icons.Outlined.Schedule,
            onClick = { onFilterSelected(DocumentsListFilter.ExpiringSoon) },
            testTag = "doc_filter_expiring",
          )
          DocumentType.entries.forEach { docType ->
            DocumentFilterChip(
              selected = uiState.activeFilter == DocumentsListFilter.ByType(docType),
              label = stringResource(docType.labelRes),
              icon = documentTypeIcon(docType),
              onClick = { onFilterSelected(DocumentsListFilter.ByType(docType)) },
              testTag = "doc_filter_${docType.name.lowercase()}",
            )
          }
        }

        if (uiState.expiringOrExpiredCount > 0) {
          Spacer(modifier = Modifier.height(10.dp))
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = customColors.surface,
            border = BorderStroke(1.dp, customColors.primaryButton.copy(alpha = 0.55f)),
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onFilterSelected(DocumentsListFilter.ExpiringSoon) }
                .testTag("doc_expiring_alert_banner"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = customColors.primaryButton,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.doc_expiring_banner_title),
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = customColors.primaryText,
                )
                Text(
                  text = stringResource(R.string.doc_expiring_banner_body, uiState.expiringOrExpiredCount),
                  style = MaterialTheme.typography.bodySmall,
                  color = customColors.secondaryText,
                )
              }
              Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = customColors.secondaryText,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
          text = stringResource(R.string.documents_count, uiState.totalCount),
          style = MaterialTheme.typography.labelMedium,
          color = customColors.secondaryText,
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (uiState.documents.isEmpty()) {
          Box(
            modifier = Modifier.fillMaxSize().padding(bottom = 84.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(horizontal = 24.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                tint = customColors.secondaryText,
                modifier = Modifier.size(44.dp),
              )
              Text(
                text =
                  stringResource(
                    if (uiState.totalCount == 0) R.string.doc_empty_title
                    else R.string.doc_no_results_title
                  ),
                style = MaterialTheme.typography.titleMedium,
                color = customColors.primaryText,
                textAlign = TextAlign.Center,
              )
              Text(
                text =
                  stringResource(
                    if (uiState.totalCount == 0) R.string.doc_empty_subtitle
                    else R.string.doc_no_results_subtitle
                  ),
                style = MaterialTheme.typography.bodyMedium,
                color = customColors.secondaryText,
                textAlign = TextAlign.Center,
              )
            }
          }
        } else if (spec.gridColumns > 1) {
          LazyVerticalGrid(
            columns = GridCells.Fixed(spec.gridColumns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 2.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            gridItems(
              items = uiState.documents,
              key = { it.id },
            ) { document ->
              DocumentListCard(
                document = document,
                onClick = { onDocumentClick(document.id) },
              )
            }
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 2.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(
              items = uiState.documents,
              key = { it.id },
            ) { document ->
              DocumentListCard(
                document = document,
                onClick = { onDocumentClick(document.id) },
              )
            }
          }
        }
      }
      }
    }
  }
}

@Composable
private fun DocumentFilterChip(
  selected: Boolean,
  label: String,
  onClick: () -> Unit,
  testTag: String,
  icon: ImageVector? = null,
) {
  val customColors = VaultThemeColors.current
  FilterChip(
    selected = selected,
    onClick = onClick,
    leadingIcon =
      icon?.let {
        {
          Icon(
            imageVector = it,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        }
      },
    label = {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
      )
    },
    shape = RoundedCornerShape(10.dp),
    colors =
      FilterChipDefaults.filterChipColors(
        containerColor = customColors.surface,
        labelColor = customColors.primaryText,
        iconColor = customColors.icon,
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

@Composable
private fun DocumentListCard(
  document: VaultDocument,
  onClick: () -> Unit,
) {
  val customColors = VaultThemeColors.current

  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .testTag("doc_card_${document.id}"),
    shape = RoundedCornerShape(14.dp),
    color = customColors.surface,
    border = BorderStroke(1.dp, customColors.border),
  ) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 13.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = customColors.background,
        border = BorderStroke(1.dp, customColors.border),
        modifier = Modifier.size(46.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = documentTypeIcon(document.type),
            contentDescription = null,
            tint = customColors.icon,
            modifier = Modifier.size(22.dp),
          )
        }
      }

      Spacer(modifier = Modifier.width(14.dp))

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = document.name,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
          color = customColors.primaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        val subtitleParts =
          listOfNotNull(
            document.displayTypeName,
            document.holderName.takeIf { it.isNotBlank() },
            document.expiryDateMillis?.let { formatItalianDate(it) },
          )
        Text(
          text = subtitleParts.joinToString(" • "),
          style = MaterialTheme.typography.bodySmall,
          color = customColors.secondaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        val hasBadges =
          document.expiryDateMillis != null || document.hasAnyAttachment
        if (hasBadges) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            DocumentExpiryBadge(expiryDateMillis = document.expiryDateMillis)
            if (document.hasFrontImage) {
              AttachmentPill(icon = Icons.Outlined.Image, label = "Fronte")
            }
            if (document.hasBackImage) {
              AttachmentPill(icon = Icons.Outlined.Image, label = "Retro")
            }
            if (document.hasPdf) {
              AttachmentPill(icon = Icons.Outlined.PictureAsPdf, label = "PDF")
            }
          }
        }
      }

      Spacer(modifier = Modifier.width(6.dp))

      Icon(
        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = null,
        tint = customColors.secondaryText,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

@Composable
private fun AttachmentPill(
  icon: ImageVector,
  label: String,
) {
  val customColors = VaultThemeColors.current
  Surface(
    shape = RoundedCornerShape(6.dp),
    color = customColors.background,
    border = BorderStroke(0.8.dp, customColors.border),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = customColors.secondaryText,
        modifier = Modifier.size(12.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = customColors.secondaryText,
      )
    }
  }
}
