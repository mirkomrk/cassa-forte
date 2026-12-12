package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.Credential
import com.example.ui.theme.VaultThemeColors

@Composable
fun CredentialCard(
  credential: Credential,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val customColors = VaultThemeColors.current
  val favoriteTint by
    animateColorAsState(
      targetValue =
        if (credential.isFavorite) {
          customColors.icon
        } else {
          customColors.secondaryText.copy(alpha = 0.6f)
        },
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "favorite_tint",
    )

  val categoryLabel = stringResource(credential.category.labelRes)

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .testTag("credential_card_${credential.id}"),
    shape = RoundedCornerShape(14.dp),
    color = customColors.surface,
    border = BorderStroke(1.dp, customColors.border),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ServiceIconBadge(
        iconType = credential.iconType,
        serviceName = credential.serviceName,
        iconSource = credential.iconSource,
        customIconPath = credential.customIconPath,
        size = 44.dp,
        cornerRadius = 11.dp,
      )

      Spacer(modifier = Modifier.width(14.dp))

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.Center,
      ) {
        Text(
          text = credential.serviceName,
          style = MaterialTheme.typography.titleMedium,
          color = customColors.primaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
          text = "${credential.username} • $categoryLabel",
          style = MaterialTheme.typography.bodySmall,
          color = customColors.secondaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      IconButton(
        onClick = onToggleFavorite,
        modifier =
          Modifier
            .minimumInteractiveComponentSize()
            .testTag("credential_favorite_${credential.id}"),
      ) {
        Icon(
          imageVector =
            if (credential.isFavorite) Icons.Rounded.Star else Icons.Outlined.StarOutline,
          contentDescription = stringResource(R.string.cd_favorite_toggle),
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
