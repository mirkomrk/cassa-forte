package com.example.ui.components.wallet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.LocalPharmacy
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.icons.LocalIconBitmapCache
import com.example.data.wallet.WalletCodeRenderer
import com.example.model.WalletCategory
import com.example.model.WalletCodeFormat
import com.example.ui.theme.VaultThemeColors

fun walletCategoryIcon(category: WalletCategory): ImageVector =
  when (category) {
    WalletCategory.SUPERMARKET -> Icons.Outlined.ShoppingCart
    WalletCategory.FUEL -> Icons.Outlined.LocalGasStation
    WalletCategory.SHOPS -> Icons.Outlined.Storefront
    WalletCategory.PHARMACY -> Icons.Outlined.LocalPharmacy
    WalletCategory.APPAREL -> Icons.Outlined.Checkroom
    WalletCategory.OTHER -> Icons.Outlined.CreditCard
  }

@Composable
fun WalletStoreLogoBadge(
  storeName: String,
  category: WalletCategory,
  customLogoPath: String,
  modifier: Modifier = Modifier,
  size: Dp = 46.dp,
  cornerRadius: Dp = 12.dp,
) {
  val customColors = VaultThemeColors.current
  val customBitmap by
    produceState<ImageBitmap?>(
      initialValue =
        if (customLogoPath.isNotBlank()) LocalIconBitmapCache.get(customLogoPath) else null,
      key1 = customLogoPath,
    ) {
      value =
        if (customLogoPath.isNotBlank()) LocalIconBitmapCache.loadBitmap(customLogoPath) else null
    }

  val loaded = customBitmap
  Box(
    modifier =
      modifier
        .size(size)
        .clip(RoundedCornerShape(cornerRadius))
        .background(customColors.background)
        .border(0.8.dp, customColors.border, RoundedCornerShape(cornerRadius)),
    contentAlignment = Alignment.Center,
  ) {
    if (loaded != null) {
      Image(
        bitmap = loaded,
        contentDescription = stringResource(R.string.wallet_cd_store_logo, storeName),
        contentScale = ContentScale.Crop,
        filterQuality = FilterQuality.High,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Icon(
        imageVector = walletCategoryIcon(category),
        contentDescription = stringResource(R.string.wallet_cd_store_logo, storeName),
        tint = customColors.icon,
        modifier = Modifier.size(size * 0.52f),
      )
    }
  }
}

@Composable
fun WalletCodeGraphicPlate(
  value: String,
  format: WalletCodeFormat,
  modifier: Modifier = Modifier,
  isFullscreen: Boolean = false,
) {
  val isSquareCode = format == WalletCodeFormat.QR_CODE
  val renderedBitmap =
    remember(value, format, isFullscreen) {
      val width =
        when {
          isSquareCode -> if (isFullscreen) 960 else 640
          else -> if (isFullscreen) 1280 else 960
        }
      val height =
        when {
          isSquareCode -> if (isFullscreen) 960 else 640
          format == WalletCodeFormat.PDF_417 -> if (isFullscreen) 440 else 320
          else -> if (isFullscreen) 420 else 300
        }
      WalletCodeRenderer.renderImageBitmap(
        rawValue = value,
        format = format,
        widthPx = width,
        heightPx = height,
      )
    }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color.White,
    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
    shadowElevation = if (isFullscreen) 0.dp else 1.dp,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(if (isFullscreen) 22.dp else 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (renderedBitmap != null) {
        if (isSquareCode) {
          Image(
            bitmap = renderedBitmap,
            contentDescription = stringResource(R.string.wallet_cd_code_graphic, format.displayName),
            contentScale = ContentScale.Fit,
            filterQuality = FilterQuality.None,
            modifier =
              Modifier
                .widthIn(max = if (isFullscreen) 320.dp else 230.dp)
                .fillMaxWidth()
                .aspectRatio(1f),
          )
        } else {
          Image(
            bitmap = renderedBitmap,
            contentDescription = stringResource(R.string.wallet_cd_code_graphic, format.displayName),
            contentScale = ContentScale.FillBounds,
            filterQuality = FilterQuality.None,
            modifier =
              Modifier
                .fillMaxWidth()
                .height(if (isFullscreen) 170.dp else 120.dp),
          )
        }

        Text(
          text = value,
          style =
            MaterialTheme.typography.titleSmall.copy(
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.SemiBold,
            ),
          color = Color.Black,
          textAlign = TextAlign.Center,
        )
        Text(
          text = format.displayName,
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFF475569),
          textAlign = TextAlign.Center,
        )
      } else {
        Text(
          text = stringResource(R.string.wallet_code_render_unavailable, format.displayName),
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xFFB91C1C),
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(vertical = 12.dp),
        )
      }
    }
  }
}
