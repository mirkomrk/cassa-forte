package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudUpload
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.CredentialCard
import com.example.ui.components.VaultDashboardTopBar
import com.example.ui.components.VaultSearchBar
import com.example.ui.theme.ThemeContrastChecker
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
) {
  val customColors = VaultThemeColors.current
  val fabContentColor =
    Color(ThemeContrastChecker.bestOnColorArgb(customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL))

  Scaffold(
    containerColor = customColors.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    topBar = {
      VaultDashboardTopBar(
        onOpenBackup = onBackupClick,
        onOpenSettings = onSettingsClick,
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 600.dp),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item(key = "search_bar") {
          VaultSearchBar(
            query = uiState.searchQuery,
            onQueryChange = onSearchQueryChange,
          )
        }

        item(key = "quick_backup_card") {
          QuickBackupCard(onClick = onBackupClick)
        }

        item(key = "credentials_header") {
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

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

      Row(
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (onWalletClick != null) {
          val walletCd = stringResource(R.string.cd_wallet)
          Surface(
            onClick = onWalletClick,
            modifier =
              Modifier
                .heightIn(min = 56.dp)
                .semantics { contentDescription = walletCd }
                .testTag("dashboard_wallet_button"),
            shape = CircleShape,
            color = customColors.surface,
            contentColor = customColors.primaryText,
            border = BorderStroke(1.dp, customColors.border),
            shadowElevation = 2.dp,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Wallet,
                contentDescription = null,
                tint = customColors.icon,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = stringResource(R.string.wallet_nav_label),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = customColors.primaryText,
              )
            }
          }
        } else {
          Spacer(modifier = Modifier.size(1.dp))
        }

        FloatingActionButton(
          onClick = onAddCredentialClick,
          modifier = Modifier.size(56.dp).testTag("dashboard_add_fab"),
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

@Composable
private fun QuickBackupCard(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val customColors = VaultThemeColors.current

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .testTag("dashboard_quick_backup_card"),
    shape = RoundedCornerShape(14.dp),
    color = customColors.surface,
    border = BorderStroke(1.dp, customColors.border),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Outlined.CloudUpload,
        contentDescription = null,
        tint = customColors.icon,
        modifier = Modifier.size(22.dp),
      )

      Spacer(modifier = Modifier.width(14.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.dashboard_quick_backup_title),
          style = MaterialTheme.typography.titleSmall,
          color = customColors.primaryText,
        )
        Text(
          text = stringResource(R.string.dashboard_quick_backup_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = customColors.secondaryText,
        )
      }

      Icon(
        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = null,
        tint = customColors.secondaryText,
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
