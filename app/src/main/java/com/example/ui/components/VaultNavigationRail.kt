package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultThemeColors

enum class VaultRailDestination {
  CREDENTIALS,
  WALLET,
  DOCUMENTS,
}

@Composable
fun VaultNavigationRail(
  activeDestination: VaultRailDestination,
  primaryFabTestTag: String,
  primaryFabContentDescription: String,
  onPrimaryFabClick: () -> Unit,
  onSelectCredentials: () -> Unit,
  onSelectWallet: (() -> Unit)?,
  onSelectDocuments: (() -> Unit)?,
  onOpenPasswordGenerator: (() -> Unit)? = null,
  onOpenBackup: (() -> Unit)? = null,
  onOpenSettings: (() -> Unit)? = null,
) {
  val customColors = VaultThemeColors.current
  val fabContentColor =
    Color(ThemeContrastChecker.bestOnColorArgb(customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL))

  val itemColors =
    NavigationRailItemDefaults.colors(
      selectedIconColor = customColors.selectedButtonText,
      selectedTextColor = customColors.primaryText,
      indicatorColor = customColors.selectedButton,
      unselectedIconColor = customColors.icon,
      unselectedTextColor = customColors.secondaryText,
    )

  Surface(
    color = customColors.surface,
    border = BorderStroke(1.dp, customColors.border),
    modifier = Modifier.fillMaxHeight(),
  ) {
    NavigationRail(
      containerColor = customColors.surface,
      contentColor = customColors.primaryText,
      modifier =
        Modifier
          .fillMaxHeight()
          .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
          .statusBarsPadding()
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(vertical = 10.dp),
      header = {
        FloatingActionButton(
          onClick = onPrimaryFabClick,
          shape = CircleShape,
          containerColor = customColors.primaryButton,
          contentColor = fabContentColor,
          elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
          modifier = Modifier.size(54.dp).testTag(primaryFabTestTag),
        ) {
          Icon(
            imageVector = Icons.Outlined.Add,
            contentDescription = primaryFabContentDescription,
            modifier = Modifier.size(24.dp),
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
      },
    ) {
      NavigationRailItem(
        selected = activeDestination == VaultRailDestination.CREDENTIALS,
        onClick = onSelectCredentials,
        icon = {
          Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = stringResource(R.string.nav_rail_credentials),
          )
        },
        label = {
          Text(
            text = stringResource(R.string.nav_rail_credentials),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        colors = itemColors,
        modifier = Modifier.testTag("rail_credentials_item"),
      )

      if (onSelectWallet != null) {
        NavigationRailItem(
          selected = activeDestination == VaultRailDestination.WALLET,
          onClick = onSelectWallet,
          icon = {
            Icon(
              imageVector = Icons.Outlined.Wallet,
              contentDescription = stringResource(R.string.cd_wallet),
            )
          },
          label = {
            Text(
              text = stringResource(R.string.wallet_nav_label),
              style = MaterialTheme.typography.labelSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          colors = itemColors,
          modifier =
            Modifier.testTag(
              if (activeDestination == VaultRailDestination.CREDENTIALS) "dashboard_wallet_button"
              else "rail_wallet_item",
            ),
        )
      }

      if (onSelectDocuments != null) {
        NavigationRailItem(
          selected = activeDestination == VaultRailDestination.DOCUMENTS,
          onClick = onSelectDocuments,
          icon = {
            Icon(
              imageVector = Icons.Outlined.Description,
              contentDescription = stringResource(R.string.cd_documents),
            )
          },
          label = {
            Text(
              text = stringResource(R.string.documents_nav_label),
              style = MaterialTheme.typography.labelSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          colors = itemColors,
          modifier =
            Modifier.testTag(
              if (activeDestination == VaultRailDestination.CREDENTIALS) "dashboard_documents_fab"
              else "rail_documents_item",
            ),
        )
      }

      if (onOpenPasswordGenerator != null || onOpenBackup != null || onOpenSettings != null) {
        HorizontalDivider(
          color = customColors.border,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
      }

      if (onOpenPasswordGenerator != null) {
        NavigationRailItem(
          selected = false,
          onClick = onOpenPasswordGenerator,
          icon = {
            Icon(
              imageVector = Icons.Outlined.AutoAwesome,
              contentDescription = stringResource(R.string.cd_password_generator),
            )
          },
          label = {
            Text(
              text = stringResource(R.string.nav_rail_generator),
              style = MaterialTheme.typography.labelSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          colors = itemColors,
          modifier = Modifier.testTag("top_password_generator_button"),
        )
      }

      if (onOpenBackup != null) {
        NavigationRailItem(
          selected = false,
          onClick = onOpenBackup,
          icon = {
            Icon(
              imageVector = Icons.Outlined.CloudSync,
              contentDescription = stringResource(R.string.cd_backup_quick),
            )
          },
          label = {
            Text(
              text = stringResource(R.string.nav_rail_backup),
              style = MaterialTheme.typography.labelSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          colors = itemColors,
          modifier = Modifier.testTag("top_backup_button"),
        )
      }

      if (onOpenSettings != null) {
        NavigationRailItem(
          selected = false,
          onClick = onOpenSettings,
          icon = {
            Icon(
              imageVector = Icons.Outlined.Settings,
              contentDescription = stringResource(R.string.cd_settings),
            )
          },
          label = {
            Text(
              text = stringResource(R.string.nav_rail_settings),
              style = MaterialTheme.typography.labelSmall,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          colors = itemColors,
          modifier = Modifier.testTag("top_settings_button"),
        )
      }
    }
  }
}
