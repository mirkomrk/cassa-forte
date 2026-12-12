package com.example.data.icons

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.res.ResourcesCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

interface IconStorageManager {
  suspend fun saveFromUri(uri: Uri): String?
  suspend fun saveFromInstalledApp(packageName: String): String?
  suspend fun saveFromIconPack(packageName: String, resId: Int): String? = null
  suspend fun deleteIconFile(path: String)
  suspend fun readIconBytes(path: String): ByteArray? = null
  suspend fun savePngBytes(bytes: ByteArray): String? = null
}

object LocalIconBitmapCache {
  private val cache = LruCache<String, ImageBitmap>(48)

  fun get(path: String): ImageBitmap? = cache.get(path)

  fun remove(path: String) {
    cache.remove(path)
  }

  suspend fun loadBitmap(path: String): ImageBitmap? {
    if (path.isBlank()) return null
    cache.get(path)?.let { return it }
    return withContext(Dispatchers.IO) {
      runCatching {
        val file = File(path)
        if (!file.exists()) return@withContext null
        val decoded = BitmapFactory.decodeFile(file.absolutePath) ?: return@withContext null
        val imageBitmap = decoded.asImageBitmap()
        cache.put(path, imageBitmap)
        imageBitmap
      }.getOrNull()
    }
  }
}

class AndroidIconStorageManager(context: Context) : IconStorageManager {
  private val appContext = context.applicationContext
  private val iconsDir: File by lazy {
    File(appContext.filesDir, "credential_icons").apply { if (!exists()) mkdirs() }
  }

  override suspend fun saveFromUri(uri: Uri): String? =
    withContext(Dispatchers.IO) {
      runCatching {
        val bitmap = decodeAndResizeUri(uri) ?: return@withContext null
        saveBitmapAsPng(bitmap)
      }.getOrNull()
    }

  override suspend fun saveFromInstalledApp(packageName: String): String? =
    withContext(Dispatchers.IO) {
      runCatching {
        val drawable = appContext.packageManager.getApplicationIcon(packageName)
        val bitmap = drawableToScaledBitmap(drawable, APP_ICON_TARGET_SIZE_PX)
        saveBitmapAsPng(bitmap)
      }.getOrNull()
    }

  override suspend fun saveFromIconPack(packageName: String, resId: Int): String? =
    withContext(Dispatchers.IO) {
      runCatching {
        val res = appContext.packageManager.getResourcesForApplication(packageName)
        val drawable = ResourcesCompat.getDrawable(res, resId, null) ?: return@withContext null
        val bitmap = drawableToScaledBitmap(drawable, APP_ICON_TARGET_SIZE_PX)
        saveBitmapAsPng(bitmap)
      }.getOrNull()
    }

  override suspend fun readIconBytes(path: String): ByteArray? {
    if (path.isBlank()) return null
    return withContext(Dispatchers.IO) {
      runCatching {
        val file = File(path)
        val iconsCanonical = iconsDir.canonicalPath + File.separator
        if (file.exists() && file.canonicalPath.startsWith(iconsCanonical) && file.length() <= 512_000L) {
          file.readBytes()
        } else {
          null
        }
      }.getOrNull()
    }
  }

  override suspend fun savePngBytes(bytes: ByteArray): String? {
    if (bytes.isEmpty() || bytes.size > 512_000) return null
    return withContext(Dispatchers.IO) {
      runCatching {
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
        val (targetW, targetH) =
          computeProportionalSize(decoded.width, decoded.height, MAX_GALLERY_ICON_SIZE_PX)
        val finalBitmap =
          if (decoded.width == targetW && decoded.height == targetH) {
            decoded
          } else {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
              if (it != decoded) decoded.recycle()
            }
          }
        saveBitmapAsPng(finalBitmap)
      }.getOrNull()
    }
  }

  override suspend fun deleteIconFile(path: String) {
    if (path.isBlank()) return
    withContext(Dispatchers.IO) {
      LocalIconBitmapCache.remove(path)
      val file = File(path)
      val iconsCanonical = iconsDir.canonicalPath + File.separator
      if (file.exists() && file.canonicalPath.startsWith(iconsCanonical)) {
        file.delete()
      }
    }
  }

  private fun decodeAndResizeUri(uri: Uri): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val decodedWithImageDecoder =
        runCatching {
          val source = ImageDecoder.createSource(appContext.contentResolver, uri)
          ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val srcW = info.size.width.coerceAtLeast(1)
            val srcH = info.size.height.coerceAtLeast(1)
            val (targetW, targetH) = computeProportionalSize(srcW, srcH, MAX_GALLERY_ICON_SIZE_PX)
            decoder.setTargetSize(targetW, targetH)
          }
        }.getOrNull()
      if (decodedWithImageDecoder != null) {
        return decodedWithImageDecoder
      }
    }
    return decodeLegacyUri(uri)
  }

  private fun decodeLegacyUri(uri: Uri): Bitmap? {
    val resolver = appContext.contentResolver
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, boundsOpts)
    }
    val srcW = boundsOpts.outWidth
    val srcH = boundsOpts.outHeight
    if (srcW <= 0 || srcH <= 0) return null

    var sampleSize = 1
    while (max(srcW / sampleSize, srcH / sampleSize) > MAX_GALLERY_ICON_SIZE_PX * 2) {
      sampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val decoded =
      resolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOpts)
      } ?: return null

    val (targetW, targetH) =
      computeProportionalSize(decoded.width, decoded.height, MAX_GALLERY_ICON_SIZE_PX)
    if (decoded.width == targetW && decoded.height == targetH) {
      return decoded
    }
    val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
    if (scaled != decoded) {
      decoded.recycle()
    }
    return scaled
  }

  private fun saveBitmapAsPng(bitmap: Bitmap): String {
    if (!iconsDir.exists()) iconsDir.mkdirs()
    val outFile = File(iconsDir, "icon_${UUID.randomUUID()}.png")
    FileOutputStream(outFile).use { out ->
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
    bitmap.recycle()
    return outFile.absolutePath
  }

  companion object {
    private const val MAX_GALLERY_ICON_SIZE_PX = 256
    private const val APP_ICON_TARGET_SIZE_PX = 192

    fun computeProportionalSize(srcWidth: Int, srcHeight: Int, maxDimension: Int): Pair<Int, Int> {
      val safeW = srcWidth.coerceAtLeast(1)
      val safeH = srcHeight.coerceAtLeast(1)
      val maxSide = max(safeW, safeH)
      if (maxSide <= maxDimension) {
        return safeW to safeH
      }
      val scale = maxDimension.toFloat() / maxSide.toFloat()
      val targetW = (safeW * scale).roundToInt().coerceAtLeast(1)
      val targetH = (safeH * scale).roundToInt().coerceAtLeast(1)
      return targetW to targetH
    }

    fun drawableToScaledBitmap(drawable: Drawable, targetMaxDimension: Int): Bitmap {
      if (drawable is BitmapDrawable && drawable.bitmap != null) {
        val src = drawable.bitmap
        val (targetW, targetH) =
          computeProportionalSize(src.width, src.height, targetMaxDimension)
        return if (src.width == targetW && src.height == targetH) {
          src.copy(Bitmap.Config.ARGB_8888, false)
        } else {
          Bitmap.createScaledBitmap(src, targetW, targetH, true)
        }
      }

      val intrinsicW = drawable.intrinsicWidth.takeIf { it > 0 } ?: targetMaxDimension
      val intrinsicH = drawable.intrinsicHeight.takeIf { it > 0 } ?: targetMaxDimension
      val scale = min(
        targetMaxDimension.toFloat() / intrinsicW.toFloat(),
        targetMaxDimension.toFloat() / intrinsicH.toFloat(),
      )
      val targetW = (intrinsicW * scale).roundToInt().coerceAtLeast(1)
      val targetH = (intrinsicH * scale).roundToInt().coerceAtLeast(1)

      val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(bitmap)
      drawable.setBounds(0, 0, canvas.width, canvas.height)
      drawable.draw(canvas)
      return bitmap
    }
  }
}
