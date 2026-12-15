package com.example.ui.screens.wallet

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.ViewWeek
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.R
import com.example.model.WalletCard
import com.example.model.WalletCategory
import com.example.model.WalletSortOrder
import com.example.ui.components.VaultSearchBar
import com.example.ui.components.VaultSubScreenTopBar
import com.example.ui.components.wallet.WalletStoreLogoBadge
import com.example.ui.components.wallet.walletCategoryIcon
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.WalletListFilter
import com.example.ui.viewmodel.WalletListUiState

@Composable
fun WalletListScreen(
  uiState: WalletListUiState,
  onSearchQueryChange: (String) -> Unit,
  onFilterSelected: (WalletListFilter) -> Unit,
  onSortOrderSelected: (WalletSortOrder) -> Unit,
  onCardClick: (String) -> Unit,
  onToggleFavorite: (String) -> Unit,
  onAddCardClick: () -> Unit,
  onBack: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val fabContentColor =
    Color(ThemeContrastChecker.bestOnColorArgb(customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL))

  Scaffold(
    containerColor = customColors.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    topBar = {
      VaultSubScreenTopBar(
        title = stringResource(R.string.wallet_title),
        onBack = onBack,
        actions = {
          val nextSort =
            if (uiState.sortOrder == WalletSortOrder.FAVORITES_FIRST) {
              WalletSortOrder.ALPHABETICAL
            } else {
              WalletSortOrder.FAVORITES_FIRST
            }
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = customColors.surface,
            border = BorderStroke(1.dp, customColors.border),
            modifier =
              Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { onSortOrderSelected(nextSort) }
                .testTag("wallet_sort_toggle"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(
                imageVector =
                  if (uiState.sortOrder == WalletSortOrder.FAVORITES_FIRST) Icons.Rounded.Star
                  else Icons.Outlined.SortByAlpha,
                contentDescription = null,
                tint = customColors.icon,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text =
                  stringResource(
                    if (uiState.sortOrder == WalletSortOrder.FAVORITES_FIRST) {
                      R.string.wallet_sort_favorites
                    } else {
                      R.string.wallet_sort_alphabetical
                    }
                  ),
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
        onClick = onAddCardClick,
        modifier =
          Modifier
            .navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
            .padding(bottom = 8.dp)
            .height(54.dp)
            .testTag("wallet_add_fab"),
        shape = RoundedCornerShape(14.dp),
        containerColor = customColors.primaryButton,
        contentColor = fabContentColor,
        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 1.dp),
        icon = {
          Icon(
            imageVector = Icons.Outlined.Add,
            contentDescription = stringResource(R.string.wallet_add_button),
          )
        },
        text = { Text(text = stringResource(R.string.wallet_add_button)) },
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
          placeholder = stringResource(R.string.wallet_search_placeholder),
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          WalletFilterChip(
            selected = uiState.filter == WalletListFilter.All,
            label = stringResource(R.string.wallet_filter_all),
            onClick = { onFilterSelected(WalletListFilter.All) },
            testTag = "wallet_filter_all",
          )
          WalletFilterChip(
            selected = uiState.filter == WalletListFilter.Favorites,
            label = stringResource(R.string.wallet_filter_favorites),
            icon = Icons.Rounded.Star,
            onClick = { onFilterSelected(WalletListFilter.Favorites) },
            testTag = "wallet_filter_favorites",
          )
          WalletCategory.entries.forEach { category ->
            WalletFilterChip(
              selected = uiState.filter == WalletListFilter.Category(category),
              label = category.italianName,
              icon = walletCategoryIcon(category),
              onClick = { onFilterSelected(WalletListFilter.Category(category)) },
              testTag = "wallet_filter_${category.name.lowercase()}",
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
          text = stringResource(R.string.wallet_cards_count, uiState.totalCardsCount),
          style = MaterialTheme.typography.labelMedium,
          color = customColors.secondaryText,
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (uiState.cards.isEmpty()) {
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
                imageVector = Icons.Outlined.CreditCard,
                contentDescription = null,
                tint = customColors.secondaryText,
                modifier = Modifier.size(44.dp),
              )
              Text(
                text =
                  stringResource(
                    if (uiState.totalCardsCount == 0) R.string.wallet_empty_title
                    else R.string.wallet_no_results_title
                  ),
                style = MaterialTheme.typography.titleMedium,
                color = customColors.primaryText,
                textAlign = TextAlign.Center,
              )
              Text(
                text =
                  stringResource(
                    if (uiState.totalCardsCount == 0) R.string.wallet_empty_subtitle
                    else R.string.wallet_no_results_subtitle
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
              items = uiState.cards,
              key = { it.id },
            ) { card ->
              WalletCardRow(
                card = card,
                onClick = { onCardClick(card.id) },
                onToggleFavorite = { onToggleFavorite(card.id) },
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
              items = uiState.cards,
              key = { it.id },
            ) { card ->
              WalletCardRow(
                card = card,
                onClick = { onCardClick(card.id) },
                onToggleFavorite = { onToggleFavorite(card.id) },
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
private fun WalletFilterChip(
  selected: Boolean,
  label: String,
  onClick: () -> Unit,
  testTag: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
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
private fun WalletCardRow(
  card: WalletCard,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val favoriteTint by
    animateColorAsState(
      targetValue =
        if (card.isFavorite) customColors.icon
        else customColors.secondaryText.copy(alpha = 0.6f),
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "wallet_favorite_tint",
    )

  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .testTag("wallet_card_${card.id}"),
    shape = RoundedCornerShape(14.dp),
    color = customColors.surface,
    border = BorderStroke(1.dp, customColors.border),
  ) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      WalletStoreLogoBadge(
        storeName = card.storeName,
        category = card.category,
        customLogoPath = card.logoPath,
        size = 46.dp,
        cornerRadius = 11.dp,
      )

      Spacer(modifier = Modifier.width(14.dp))

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = card.storeName,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
          color = customColors.primaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        val subtitle =
          listOfNotNull(
            card.cardName.takeIf { it.isNotBlank() },
            card.category.italianName,
            card.cardNumber.takeIf { it.isNotBlank() },
          ).joinToString(" • ")

        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = customColors.secondaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        if (card.hasBarcode || card.hasQrCode) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (card.hasBarcode) {
              SmallCodeTypeBadge(
                icon = Icons.Outlined.ViewWeek,
                label = card.barcodeFormat.displayName,
              )
            }
            if (card.hasQrCode) {
              SmallCodeTypeBadge(
                icon = Icons.Outlined.QrCode2,
                label = stringResource(R.string.wallet_badge_qr),
              )
            }
          }
        }
      }

      IconButton(
        onClick = onToggleFavorite,
        modifier =
          Modifier
            .minimumInteractiveComponentSize()
            .testTag("wallet_card_favorite_${card.id}"),
      ) {
        Icon(
          imageVector = if (card.isFavorite) Icons.Rounded.Star else Icons.Outlined.StarOutline,
          contentDescription = stringResource(R.string.wallet_cd_favorite),
          tint = favoriteTint,
          modifier = Modifier.size(20.dp),
        )
      }

      Icon(
        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = null,
        tint = customColors.secondaryText,
        modifier = Modifier.padding(end = 6.dp).size(20.dp),
      )
    }
  }
}

@Composable
private fun SmallCodeTypeBadge(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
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
