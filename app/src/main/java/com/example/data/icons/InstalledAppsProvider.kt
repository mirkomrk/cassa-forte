package com.example.data.icons

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledAppInfo(
  val packageName: String,
  val appName: String,
  val icon: ImageBitmap?,
)

interface InstalledAppsProvider {
  suspend fun loadLaunchableApps(): List<InstalledAppInfo>
}

class AndroidInstalledAppsProvider(context: Context) : InstalledAppsProvider {
  private val appContext = context.applicationContext

  override suspend fun loadLaunchableApps(): List<InstalledAppInfo> =
    withContext(Dispatchers.IO) {
      val pm = appContext.packageManager
      val mainIntent =
        Intent(Intent.ACTION_MAIN).apply {
          addCategory(Intent.CATEGORY_LAUNCHER)
        }
      val resolved =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          pm.queryIntentActivities(mainIntent, 0)
        }

      resolved
        .asSequence()
        .mapNotNull { info ->
          val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
          if (pkg == appContext.packageName) return@mapNotNull null
          val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
          val iconBitmap =
            runCatching {
              val drawable = info.loadIcon(pm)
              val bmp = AndroidIconStorageManager.drawableToScaledBitmap(drawable, 96)
              bmp.asImageBitmap()
            }.getOrNull()
          InstalledAppInfo(
            packageName = pkg,
            appName = label,
            icon = iconBitmap,
          )
        }
        .distinctBy { it.packageName }
        .sortedBy { it.appName.lowercase() }
        .toList()
    }
}
