package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.CredentialCard
import com.example.ui.components.VaultDashboardTopBar
import com.example.ui.components.VaultNavigationRail
import com.example.ui.components.VaultRailDestination
import com.example.ui.components.VaultSearchBar
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.DashboardFilter
import com.example.ui.viewmodel.DashboardUiState

@Composable
fun DashboardScreen(
  uiState: DashboardUiState,
  onSearchQueryChange: (String) -> Unit,
  onFilterSelected: (DashboardFilter) -> Unit,
  onCredentialClick: (String) -> Unit,
  onToggleFavorite: (String) -> Unit,
  onAddCredentialClick: () -> Unit,
  onBackupClick: () -> Unit,
  onSettingsClick: () -> Unit,
  onWalletClick: (() -> Unit)? = null,
  onDocumentsClick: (() -> Unit)? = null,
  onOpenPasswordGenerator: (() -> Unit)? = null,
) {
  val customColors = VaultThemeColors.current
  val fabContentColor =
    Color(ThemeContrastChecker.bestOnColorArgb(customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL))

  VaultAdaptiveContainer(modifier = Modifier.fillMaxSize()) { spec ->
    if (spec.useNavigationRail) {
      Row(modifier = Modifier.fillMaxSize()) {
        VaultNavigationRail(
          activeDestination = VaultRailDestination.CREDENTIALS,
          primaryFabTestTag = "dashboard_add_fab",
          primaryFabContentDescription = stringResource(R.string.cd_add_credential),
          onPrimaryFabClick = onAddCredentialClick,
          onSelectCredentials = {},
          onSelectWallet = onWalletClick,
          onSelectDocuments = onDocumentsClick,
          onOpenPasswordGenerator = onOpenPasswordGenerator,
          onOpenBackup = onBackupClick,
          onOpenSettings = onSettingsClick,
        )

        Scaffold(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          containerColor = customColors.background,
          contentWindowInsets = WindowInsets(0, 0, 0, 0),
          topBar = {
            VaultDashboardTopBar(
              onOpenBackup = onBackupClick,
              onOpenSettings = onSettingsClick,
              onOpenPasswordGenerator = onOpenPasswordGenerator,
              showActions = false,
            )
          },
        ) { innerPadding ->
          Box(
            modifier =
              Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End)),
            contentAlignment = Alignment.TopCenter,
          ) {
            LazyVerticalGrid(
              columns = GridCells.Fixed(spec.gridColumns),
              modifier = Modifier.fillMaxSize().widthIn(max = spec.wideContentMaxWidth),
              contentPadding =
                PaddingValues(
                  start = spec.horizontalPadding,
                  end = spec.horizontalPadding,
                  top = 10.dp,
                  bottom = 32.dp,
                ),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              item(key = "search_bar", span = { GridItemSpan(maxLineSpan) }) {
                VaultSearchBar(
                  query = uiState.searchQuery,
                  onQueryChange = onSearchQueryChange,
                )
              }

              item(key = "credentials_header", span = { GridItemSpan(maxLineSpan) }) {
                DashboardCredentialsHeader(
                  uiState = uiState,
                  onFilterSelected = onFilterSelected,
                )
              }

              if (uiState.credentials.isEmpty()) {
                item(key = "empty_state", span = { GridItemSpan(maxLineSpan) }) {
                  androidx.compose.animation.AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(),
                    exit = fadeOut(),
                  ) {
                    DashboardEmptyState()
                  }
                }
              } else {
                gridItems(
                  items = uiState.credentials,
                  key = { it.id },
                ) { credential ->
                  CredentialCard(
                    credential = credential,
                    onClick = { onCredentialClick(credential.id) },
                    onToggleFavorite = { onToggleFavorite(credential.id) },
                    modifier = Modifier.animateItem(),
                  )
                }
              }
            }
          }
        }
      }
    } else {
      val sideFabSize = if (spec.isUltraCompactWidth) 52.dp else 56.dp
      val centerFabSize = if (spec.isUltraCompactWidth) 60.dp else 64.dp

      Scaffold(
        containerColor = customColors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
          VaultDashboardTopBar(
            onOpenBackup = onBackupClick,
            onOpenSettings = onSettingsClick,
            onOpenPasswordGenerator = onOpenPasswordGenerator,
            showActions = true,
          )
        },
      ) { innerPadding ->
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .padding(innerPadding)
              .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
          contentAlignment = Alignment.TopCenter,
        ) {
          LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = spec.singleColumnMaxWidth),
            contentPadding =
              PaddingValues(
                start = spec.horizontalPadding,
                end = spec.horizontalPadding,
                top = 8.dp,
                bottom = 114.dp,
              ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            item(key = "search_bar") {
              VaultSearchBar(
                query = uiState.searchQuery,
                onQueryChange = onSearchQueryChange,
              )
            }

            item(key = "credentials_header") {
              DashboardCredentialsHeader(
                uiState = uiState,
                onFilterSelected = onFilterSelected,
              )
            }

            if (uiState.credentials.isEmpty()) {
              item(key = "empty_state") {
                AnimatedVisibility(
                  visible = true,
                  enter = fadeIn(),
                  exit = fadeOut(),
                ) {
                  DashboardEmptyState()
                }
              }
            } else {
              items(
                items = uiState.credentials,
                key = { it.id },
              ) { credential ->
                CredentialCard(
                  credential = credential,
                  onClick = { onCredentialClick(credential.id) },
                  onToggleFavorite = { onToggleFavorite(credential.id) },
                  modifier = Modifier.animateItem(),
                )
              }
            }
          }

          Box(
            modifier =
              Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = spec.singleColumnMaxWidth)
                .navigationBarsPadding()
                .padding(horizontal = spec.horizontalPadding, vertical = 16.dp),
          ) {
            if (onWalletClick != null) {
              val walletCd = stringResource(R.string.cd_wallet)
              Surface(
                onClick = onWalletClick,
                modifier =
                  Modifier
                    .align(Alignment.CenterStart)
                    .size(sideFabSize)
                    .semantics { contentDescription = walletCd }
                    .testTag("dashboard_wallet_button"),
                shape = CircleShape,
                color = customColors.surface,
                contentColor = customColors.icon,
                border = BorderStroke(1.dp, customColors.border),
                shadowElevation = 2.dp,
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Outlined.Wallet,
                    contentDescription = walletCd,
                    tint = customColors.icon,
                    modifier = Modifier.size(26.dp),
                  )
                }
              }
            }

            if (onDocumentsClick != null) {
              val documentsCd = stringResource(R.string.cd_documents)
              val interactionSource = remember { MutableInteractionSource() }
              val isPressed by interactionSource.collectIsPressedAsState()
              val pressScale by
                animateFloatAsState(
                  targetValue = if (isPressed) 0.93f else 1f,
                  animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                  label = "documents_fab_scale",
                )
              Surface(
                onClick = onDocumentsClick,
                interactionSource = interactionSource,
                modifier =
                  Modifier
                    .align(Alignment.Center)
                    .size(centerFabSize)
                    .scale(pressScale)
                    .semantics { contentDescription = documentsCd }
                    .testTag("dashboard_documents_fab"),
                shape = CircleShape,
                color = customColors.selectedButton,
                contentColor = customColors.selectedButtonText,
                border = BorderStroke(1.5.dp, customColors.primaryButton.copy(alpha = 0.65f)),
                shadowElevation = 5.dp,
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = documentsCd,
                    tint = customColors.selectedButtonText,
                    modifier = Modifier.size(28.dp),
                  )
                }
              }
            }

            FloatingActionButton(
              onClick = onAddCredentialClick,
              modifier =
                Modifier
                  .align(Alignment.CenterEnd)
                  .size(sideFabSize)
                  .testTag("dashboard_add_fab"),
              shape = CircleShape,
              containerColor = customColors.primaryButton,
              contentColor = fabContentColor,
              elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = stringResource(R.string.cd_add_credential),
                modifier = Modifier.size(26.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DashboardCredentialsHeader(
  uiState: DashboardUiState,
  onFilterSelected: (DashboardFilter) -> Unit,
) {
  val customColors = VaultThemeColors.current
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = stringResource(R.string.dashboard_saved_credentials),
        style = MaterialTheme.typography.titleMedium,
        color = customColors.primaryText,
      )
      Text(
        text = stringResource(R.string.dashboard_credentials_count, uiState.credentials.size),
        style = MaterialTheme.typography.labelMedium,
        color = customColors.secondaryText,
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FilterChip(
        selected = uiState.activeFilter == DashboardFilter.ALL,
        onClick = { onFilterSelected(DashboardFilter.ALL) },
        modifier = Modifier.testTag("filter_all_chip"),
        shape = RoundedCornerShape(10.dp),
        border =
          FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = uiState.activeFilter == DashboardFilter.ALL,
            borderColor = customColors.border,
            selectedBorderColor = customColors.selectedButton,
          ),
        label = {
          Text(
            text = "${stringResource(R.string.dashboard_filter_all)} (${uiState.totalCount})",
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
          )
        },
        colors =
          FilterChipDefaults.filterChipColors(
            containerColor = customColors.surface,
            labelColor = customColors.secondaryText,
            selectedContainerColor = customColors.selectedButton,
            selectedLabelColor = customColors.selectedButtonText,
          ),
      )

      FilterChip(
        selected = uiState.activeFilter == DashboardFilter.FAVORITES,
        onClick = { onFilterSelected(DashboardFilter.FAVORITES) },
        modifier = Modifier.testTag("filter_favorites_chip"),
        shape = RoundedCornerShape(10.dp),
        border =
          FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = uiState.activeFilter == DashboardFilter.FAVORITES,
            borderColor = customColors.border,
            selectedBorderColor = customColors.selectedButton,
          ),
        leadingIcon = {
          Icon(
            imageVector = Icons.Outlined.StarOutline,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
        },
        label = {
          Text(
            text = "${stringResource(R.string.dashboard_filter_favorites)} (${uiState.favoriteCount})",
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
          )
        },
        colors =
          FilterChipDefaults.filterChipColors(
            containerColor = customColors.surface,
            labelColor = customColors.secondaryText,
            iconColor = customColors.icon,
            selectedContainerColor = customColors.selectedButton,
            selectedLabelColor = customColors.selectedButtonText,
            selectedLeadingIconColor = customColors.selectedButtonText,
          ),
      )
    }
  }
}

@Composable
private fun DashboardEmptyState(modifier: Modifier = Modifier) {
  val customColors = VaultThemeColors.current

  Surface(
    modifier = modifier.fillMaxWidth().padding(top = 12.dp),
    shape = RoundedCornerShape(16.dp),
    color = customColors.surface,
    border = BorderStroke(1.dp, customColors.border),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.LockOpen,
        contentDescription = null,
        tint = customColors.icon,
        modifier = Modifier.size(28.dp),
      )
      Text(
        text = stringResource(R.string.dashboard_empty_title),
        style = MaterialTheme.typography.titleMedium,
        color = customColors.primaryText,
        textAlign = TextAlign.Center,
      )
      Text(
        text = stringResource(R.string.dashboard_empty_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = customColors.secondaryText,
        textAlign = TextAlign.Center,
      )
    }
  }
}
