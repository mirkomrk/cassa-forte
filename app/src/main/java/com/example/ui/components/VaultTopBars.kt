package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Settings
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
  onOpenPasswordGenerator: (() -> Unit)? = null,
  showActions: Boolean = true,
) {
  val customColors = VaultThemeColors.current

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .statusBarsPadding()
        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
        .padding(horizontal = 18.dp, vertical = 14.dp),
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

      Spacer(modifier = Modifier.width(12.dp))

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

    if (showActions) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (onOpenPasswordGenerator != null) {
          IconButton(
            onClick = onOpenPasswordGenerator,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("top_password_generator_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.AutoAwesome,
              contentDescription = stringResource(R.string.cd_password_generator),
              tint = customColors.icon,
            )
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
          .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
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
