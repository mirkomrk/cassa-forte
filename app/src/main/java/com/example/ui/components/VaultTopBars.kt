package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.VaultThemeColors

@Composable
fun VaultDashboardTopBar(
  onOpenBackup: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
  onOpenWallet: (() -> Unit)? = null,
) {
  val customColors = VaultThemeColors.current

  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .padding(horizontal = 18.dp, vertical = 14.dp),
  ) {
    val showWalletLabel = maxWidth >= 320.dp

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Image(
          painter = painterResource(R.drawable.ic_safe_logo),
          contentDescription = stringResource(R.string.cd_vault_shield),
          modifier = Modifier.size(40.dp).clip(CircleShape),
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column {
          Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = customColors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = stringResource(R.string.dashboard_subtitle),
            style = MaterialTheme.typography.labelMedium,
            color = customColors.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(modifier = Modifier.width(6.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        if (onOpenWallet != null) {
          val walletCd = stringResource(R.string.cd_wallet)
          if (showWalletLabel) {
            Box(
              modifier =
                Modifier
                  .heightIn(min = 48.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .clickable(
                    role = Role.Button,
                    onClick = onOpenWallet,
                  )
                  .semantics { contentDescription = walletCd }
                  .testTag("top_wallet_button"),
              contentAlignment = Alignment.Center,
            ) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = customColors.surface,
                border = BorderStroke(1.dp, customColors.border),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Wallet,
                    contentDescription = null,
                    tint = customColors.icon,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = stringResource(R.string.wallet_nav_label),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = customColors.primaryText,
                    maxLines = 1,
                  )
                }
              }
            }
          } else {
            IconButton(
              onClick = onOpenWallet,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("top_wallet_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Wallet,
                contentDescription = walletCd,
                tint = customColors.icon,
              )
            }
          }
        }

        IconButton(
          onClick = onOpenBackup,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("top_backup_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.CloudSync,
            contentDescription = stringResource(R.string.cd_backup_quick),
            tint = customColors.icon,
          )
        }

        IconButton(
          onClick = onOpenSettings,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("top_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Settings,
            contentDescription = stringResource(R.string.cd_settings),
            tint = customColors.icon,
          )
        }
      }
    }
  }
}

@Composable
fun VaultSubScreenTopBar(
  title: String,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  actions: @Composable RowScope.() -> Unit = {},
) {
  val customColors = VaultThemeColors.current

  Surface(
    color = customColors.background,
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("top_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
          contentDescription = stringResource(R.string.cd_back),
          tint = customColors.icon,
        )
      }

      Spacer(modifier = Modifier.width(6.dp))

      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = customColors.primaryText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        content = actions,
      )
    }
  }
}
