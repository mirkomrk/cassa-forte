package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.icons.LocalIconBitmapCache
import com.example.model.CredentialIconSource
import com.example.model.ServiceIconType
import com.example.ui.theme.VaultThemeColors

fun serviceIconVector(type: ServiceIconType): ImageVector =
  when (type) {
    ServiceIconType.BANK -> Icons.Outlined.AccountBalance
    ServiceIconType.CLOUD -> Icons.Outlined.Cloud
    ServiceIconType.CODE -> Icons.Outlined.Code
    ServiceIconType.MAIL -> Icons.Outlined.Mail
    ServiceIconType.SHOP -> Icons.Outlined.ShoppingBag
    ServiceIconType.SOCIAL -> Icons.Outlined.Public
    ServiceIconType.WORK -> Icons.Outlined.Badge
    ServiceIconType.KEY -> Icons.Outlined.Key
  }

fun serviceIconItalianName(type: ServiceIconType): String =
  when (type) {
    ServiceIconType.BANK -> "Banca"
    ServiceIconType.CLOUD -> "Cloud"
    ServiceIconType.CODE -> "Sviluppo"
    ServiceIconType.MAIL -> "Posta"
    ServiceIconType.SHOP -> "Acquisti"
    ServiceIconType.SOCIAL -> "Social"
    ServiceIconType.WORK -> "Lavoro"
    ServiceIconType.KEY -> "Chiave"
  }

@Composable
fun ServiceIconBadge(
  iconType: ServiceIconType,
  serviceName: String,
  modifier: Modifier = Modifier,
  iconSource: CredentialIconSource = CredentialIconSource.BUILTIN,
  customIconPath: String = "",
  size: Dp = 44.dp,
  cornerRadius: Dp = 11.dp,
) {
  val customColors = VaultThemeColors.current

  val customBitmap by
    produceState<ImageBitmap?>(
      initialValue =
        if (iconSource != CredentialIconSource.BUILTIN && customIconPath.isNotBlank()) {
          LocalIconBitmapCache.get(customIconPath)
        } else {
          null
        },
      key1 = iconSource,
      key2 = customIconPath,
    ) {
      value =
        if (iconSource != CredentialIconSource.BUILTIN && customIconPath.isNotBlank()) {
          LocalIconBitmapCache.loadBitmap(customIconPath)
        } else {
          null
        }
    }

  val loadedBitmap = customBitmap
  if (loadedBitmap != null) {
    when (iconSource) {
      CredentialIconSource.GALLERY_IMAGE -> {
        Box(
          modifier =
            modifier
              .size(size)
              .clip(RoundedCornerShape(cornerRadius))
              .background(customColors.background)
              .border(0.8.dp, customColors.border, RoundedCornerShape(cornerRadius)),
          contentAlignment = Alignment.Center,
        ) {
          Image(
            bitmap = loadedBitmap,
            contentDescription = stringResource(R.string.cd_service_icon, serviceName),
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.High,
            modifier = Modifier.fillMaxSize(),
          )
        }
        return
      }
      CredentialIconSource.INSTALLED_APP,
      CredentialIconSource.ICON_PACK -> {
        Box(
          modifier =
            modifier
              .size(size)
              .clip(RoundedCornerShape(cornerRadius))
              .background(customColors.background)
              .border(0.8.dp, customColors.border, RoundedCornerShape(cornerRadius))
              .padding(4.dp),
          contentAlignment = Alignment.Center,
        ) {
          Image(
            bitmap = loadedBitmap,
            contentDescription = stringResource(R.string.cd_service_icon, serviceName),
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.High,
            modifier = Modifier.fillMaxSize(),
          )
        }
        return
      }
      CredentialIconSource.BUILTIN -> Unit
    }
  }

  Box(
    modifier =
      modifier
        .size(size)
        .clip(RoundedCornerShape(cornerRadius))
        .background(customColors.background)
        .border(0.8.dp, customColors.border, RoundedCornerShape(cornerRadius)),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = serviceIconVector(iconType),
      contentDescription = stringResource(R.string.cd_service_icon, serviceName),
      tint = customColors.icon,
      modifier = Modifier.size(size * 0.5f),
    )
  }
}
