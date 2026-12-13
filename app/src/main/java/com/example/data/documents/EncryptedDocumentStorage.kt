package com.example.data.documents

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.data.security.VaultCryptoEngine
import com.example.data.security.VaultGateState
import com.example.data.security.VaultSessionManager
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

data class PdfImportResult(
  val attachmentId: String,
  val displayName: String,
)

data class PdfRenderPageResult(
  val bitmap: ImageBitmap,
  val pageCount: Int,
)

interface DocumentFileStorage {
  suspend fun saveImageFromUri(uri: Uri): String?
  suspend fun saveImageFromBytes(rawImageBytes: ByteArray): String?
  suspend fun savePdfFromUri(uri: Uri): PdfImportResult?
  suspend fun saveEncryptedRawAttachment(rawBytes: ByteArray, isPdf: Boolean): String?
  suspend fun readDecryptedBytes(attachmentId: String): ByteArray?
  suspend fun readDecryptedBytesWithKey(attachmentId: String, masterKey: ByteArray): ByteArray?
  suspend fun decodeImageBitmap(attachmentId: String, maxDimensionPx: Int = 1800): ImageBitmap?
  suspend fun getPdfPageCount(attachmentId: String): Int
  suspend fun renderPdfPage(
    attachmentId: String,
    pageIndex: Int,
    targetWidthPx: Int = 1400,
  ): PdfRenderPageResult?
  suspend fun deleteAttachment(attachmentId: String)
  suspend fun wipeAllAttachments()
  fun clearMemoryCache()
}

object DocumentDecryptedMemoryCache {
  private val cache = LruCache<String, ImageBitmap>(24)

  fun get(key: String): ImageBitmap? = cache.get(key)

  fun put(key: String, bitmap: ImageBitmap) {
    cache.put(key, bitmap)
  }

  fun removeByAttachmentPrefix(attachmentId: String) {
    if (attachmentId.isBlank()) return
    val prefix = "$attachmentId:"
    cache.snapshot().keys.forEach { key ->
      if (key.startsWith(prefix)) {
        cache.remove(key)
      }
    }
  }

  fun clear() {
    cache.evictAll()
  }
}

class EncryptedDocumentFileStorage(
  context: Context,
  private val sessionManager: VaultSessionManager,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : DocumentFileStorage {
  private val appContext = context.applicationContext
  private val docsDir: File by lazy {
    File(appContext.filesDir, "vault_documents_enc").apply { if (!exists()) mkdirs() }
  }
  private val pdfTempDir: File by lazy {
    File(appContext.cacheDir, "doc_pdf_tmp").apply { if (!exists()) mkdirs() }
  }

  override suspend fun saveImageFromUri(uri: Uri): String? =
    withContext(ioDispatcher) {
      val masterKey = sessionManager.getMasterKeyCopy() ?: return@withContext null
      try {
        val bitmap = decodeAndResizeUri(uri) ?: return@withContext null
        val encodedBytes =
          try {
            compressBitmap(bitmap)
          } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
          }
        if (encodedBytes.isEmpty() || encodedBytes.size > MAX_IMAGE_BYTES) {
          VaultCryptoEngine.wipe(encodedBytes)
          return@withContext null
        }
        try {
          writeEncryptedAttachment(encodedBytes, masterKey)
        } finally {
          VaultCryptoEngine.wipe(encodedBytes)
        }
      } catch (_: Throwable) {
        null
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }

  override suspend fun saveImageFromBytes(rawImageBytes: ByteArray): String? =
    withContext(ioDispatcher) {
      if (rawImageBytes.isEmpty() || rawImageBytes.size > MAX_INPUT_READ_BYTES) {
        return@withContext null
      }
      val masterKey = sessionManager.getMasterKeyCopy() ?: return@withContext null
      try {
        val bitmap = decodeAndResizeBytes(rawImageBytes) ?: return@withContext null
        val encodedBytes =
          try {
            compressBitmap(bitmap)
          } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
          }
        if (encodedBytes.isEmpty() || encodedBytes.size > MAX_IMAGE_BYTES) {
          VaultCryptoEngine.wipe(encodedBytes)
          return@withContext null
        }
        try {
          writeEncryptedAttachment(encodedBytes, masterKey)
        } finally {
          VaultCryptoEngine.wipe(encodedBytes)
        }
      } catch (_: Throwable) {
        null
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }

  override suspend fun savePdfFromUri(uri: Uri): PdfImportResult? =
    withContext(ioDispatcher) {
      val masterKey = sessionManager.getMasterKeyCopy() ?: return@withContext null
      var rawBytes: ByteArray? = null
      try {
        rawBytes = readBoundedBytes(uri, MAX_PDF_BYTES) ?: return@withContext null
        if (!looksLikePdf(rawBytes)) {
          return@withContext null
        }
        val attachmentId = writeEncryptedAttachment(rawBytes, masterKey) ?: return@withContext null
        val displayName = resolvePdfDisplayName(uri)
        PdfImportResult(attachmentId = attachmentId, displayName = displayName)
      } catch (_: Throwable) {
        null
      } finally {
        rawBytes?.let { VaultCryptoEngine.wipe(it) }
        VaultCryptoEngine.wipe(masterKey)
      }
    }

  override suspend fun saveEncryptedRawAttachment(rawBytes: ByteArray, isPdf: Boolean): String? =
    withContext(ioDispatcher) {
      val maxAllowed = if (isPdf) MAX_PDF_BYTES else MAX_IMAGE_BYTES
      if (rawBytes.isEmpty() || rawBytes.size > maxAllowed) return@withContext null
      if (isPdf && !looksLikePdf(rawBytes)) return@withContext null
      val masterKey = sessionManager.getMasterKeyCopy() ?: return@withContext null
      try {
        writeEncryptedAttachment(rawBytes, masterKey)
      } catch (_: Throwable) {
        null
      } finally {
        VaultCryptoEngine.wipe(masterKey)
      }
    }

  override suspend fun readDecryptedBytes(attachmentId: String): ByteArray? {
    if (sessionManager.gateState.value != VaultGateState.UNLOCKED) return null
    val masterKey = sessionManager.getMasterKeyCopy() ?: return null
    return try {
      readDecryptedBytesWithKey(attachmentId, masterKey)
    } finally {
      VaultCryptoEngine.wipe(masterKey)
    }
  }

  override suspend fun readDecryptedBytesWithKey(
    attachmentId: String,
    masterKey: ByteArray,
  ): ByteArray? =
    withContext(ioDispatcher) {
      val target = resolveSafeFile(attachmentId) ?: return@withContext null
      if (!target.exists() || target.length() > MAX_ENCRYPTED_FILE_BYTES) return@withContext null
      val encryptedBytes = runCatching { target.readBytes() }.getOrNull() ?: return@withContext null
      VaultCryptoEngine.decryptRawBytes(
        packed = encryptedBytes,
        key = masterKey,
        aad = attachmentAad(attachmentId),
      )
    }

  override suspend fun decodeImageBitmap(
    attachmentId: String,
    maxDimensionPx: Int,
  ): ImageBitmap? {
    if (attachmentId.isBlank()) return null
    if (sessionManager.gateState.value != VaultGateState.UNLOCKED) return null
    val cacheKey = "$attachmentId:$maxDimensionPx"
    DocumentDecryptedMemoryCache.get(cacheKey)?.let { return it }

    val bytes = readDecryptedBytes(attachmentId) ?: return null
    return withContext(ioDispatcher) {
      try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val srcW = bounds.outWidth
        val srcH = bounds.outHeight
        if (srcW <= 0 || srcH <= 0) return@withContext null

        var sampleSize = 1
        while (max(srcW / sampleSize, srcH / sampleSize) > maxDimensionPx * 2) {
          sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@withContext null
        val (targetW, targetH) = computeProportionalSize(decoded.width, decoded.height, maxDimensionPx)
        val finalBitmap =
          if (decoded.width == targetW && decoded.height == targetH) {
            decoded
          } else {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
              if (it != decoded) decoded.recycle()
            }
          }
        val imageBitmap = finalBitmap.asImageBitmap()
        DocumentDecryptedMemoryCache.put(cacheKey, imageBitmap)
        imageBitmap
      } catch (_: Throwable) {
        null
      } finally {
        VaultCryptoEngine.wipe(bytes)
      }
    }
  }

  override suspend fun getPdfPageCount(attachmentId: String): Int {
    if (attachmentId.isBlank()) return 0
    val pdfBytes = readDecryptedBytes(attachmentId) ?: return 0
    return withContext(ioDispatcher) {
      var tempFile: File? = null
      var pfd: ParcelFileDescriptor? = null
      var renderer: PdfRenderer? = null
      try {
        if (!pdfTempDir.exists()) pdfTempDir.mkdirs()
        tempFile = File(pdfTempDir, "cnt_${UUID.randomUUID()}.tmp")
        FileOutputStream(tempFile).use { it.write(pdfBytes) }
        pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
        renderer = PdfRenderer(pfd)
        renderer.pageCount
      } catch (_: Throwable) {
        0
      } finally {
        VaultCryptoEngine.wipe(pdfBytes)
        runCatching { renderer?.close() }
        runCatching { pfd?.close() }
        runCatching { tempFile?.delete() }
      }
    }
  }

  override suspend fun renderPdfPage(
    attachmentId: String,
    pageIndex: Int,
    targetWidthPx: Int,
  ): PdfRenderPageResult? {
    if (attachmentId.isBlank() || pageIndex < 0) return null
    if (sessionManager.gateState.value != VaultGateState.UNLOCKED) return null
    val cacheKey = "${attachmentId}:pdf:$pageIndex:$targetWidthPx"
    val pdfBytes = readDecryptedBytes(attachmentId) ?: return null
    return withContext(ioDispatcher) {
      var tempFile: File? = null
      var pfd: ParcelFileDescriptor? = null
      var renderer: PdfRenderer? = null
      try {
        if (!pdfTempDir.exists()) pdfTempDir.mkdirs()
        tempFile = File(pdfTempDir, "rnd_${UUID.randomUUID()}.tmp")
        FileOutputStream(tempFile).use { it.write(pdfBytes) }
        pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
        renderer = PdfRenderer(pfd)
        val count = renderer.pageCount
        if (count <= 0 || pageIndex >= count) return@withContext null

        DocumentDecryptedMemoryCache.get(cacheKey)?.let { cached ->
          return@withContext PdfRenderPageResult(bitmap = cached, pageCount = count)
        }

        renderer.openPage(pageIndex).use { page ->
          val safeW = targetWidthPx.coerceIn(320, 2200)
          val ratio = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
          val outW = safeW
          val outH = (outW * ratio).roundToInt().coerceIn(320, 3200)
          val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
          bitmap.eraseColor(Color.WHITE)
          page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
          val img = bitmap.asImageBitmap()
          DocumentDecryptedMemoryCache.put(cacheKey, img)
          PdfRenderPageResult(bitmap = img, pageCount = count)
        }
      } catch (_: Throwable) {
        null
      } finally {
        VaultCryptoEngine.wipe(pdfBytes)
        runCatching { renderer?.close() }
        runCatching { pfd?.close() }
        runCatching { tempFile?.delete() }
      }
    }
  }

  override suspend fun deleteAttachment(attachmentId: String) {
    if (attachmentId.isBlank()) return
    withContext(ioDispatcher) {
      DocumentDecryptedMemoryCache.removeByAttachmentPrefix(attachmentId)
      resolveSafeFile(attachmentId)?.let { file ->
        if (file.exists()) {
          file.delete()
        }
      }
    }
  }

  override suspend fun wipeAllAttachments() {
    withContext(ioDispatcher) {
      DocumentDecryptedMemoryCache.clear()
      if (docsDir.exists()) {
        docsDir.listFiles()?.forEach { runCatching { it.delete() } }
      }
      cleanTempPdfFiles()
    }
  }

  override fun clearMemoryCache() {
    DocumentDecryptedMemoryCache.clear()
    cleanTempPdfFiles()
  }

  private fun cleanTempPdfFiles() {
    if (pdfTempDir.exists()) {
      pdfTempDir.listFiles()?.forEach { runCatching { it.delete() } }
    }
  }

  private fun writeEncryptedAttachment(plaintext: ByteArray, masterKey: ByteArray): String? {
    if (!docsDir.exists()) docsDir.mkdirs()
    val attachmentId = "doc_${UUID.randomUUID()}"
    val targetFile = resolveSafeFile(attachmentId) ?: return null
    val encrypted =
      VaultCryptoEngine.encryptRawBytes(
        plaintext = plaintext,
        key = masterKey,
        aad = attachmentAad(attachmentId),
      )
    FileOutputStream(targetFile).use { out ->
      out.write(encrypted)
      out.flush()
    }
    return attachmentId
  }

  private fun resolveSafeFile(attachmentId: String): File? {
    if (!SAFE_ID_REGEX.matches(attachmentId)) return null
    val candidate = File(docsDir, "$attachmentId.enc")
    val canonicalRoot = docsDir.canonicalPath + File.separator
    return if (candidate.canonicalPath.startsWith(canonicalRoot)) candidate else null
  }

  private fun attachmentAad(attachmentId: String): ByteArray =
    "doc_file:$attachmentId".toByteArray(Charsets.UTF_8)

  private fun readBoundedBytes(uri: Uri, maxBytes: Int): ByteArray? {
    val resolver = appContext.contentResolver
    return resolver.openInputStream(uri)?.use { input ->
      val out = ByteArrayOutputStream()
      val buffer = ByteArray(8192)
      var total = 0
      while (true) {
        val read = input.read(buffer)
        if (read <= 0) break
        total += read
        if (total > maxBytes) return@use null
        out.write(buffer, 0, read)
      }
      out.toByteArray().takeIf { it.isNotEmpty() }
    }
  }

  private fun resolvePdfDisplayName(uri: Uri): String {
    val queried =
      runCatching {
        appContext.contentResolver.query(
          uri,
          arrayOf(OpenableColumns.DISPLAY_NAME),
          null,
          null,
          null,
        )?.use { cursor ->
          if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) cursor.getString(idx) else null
          } else {
            null
          }
        }
      }.getOrNull()
    val rawCandidate =
      queried?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.takeIf { it.isNotBlank() }
    val sanitized =
      rawCandidate
        ?.substringAfterLast('/')
        ?.substringAfterLast('\\')
        ?.trim()
        ?.take(64)
        .orEmpty()
    return sanitized.ifBlank { "documento.pdf" }
  }

  private fun decodeAndResizeUri(uri: Uri): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val decoded =
        runCatching {
          val source = ImageDecoder.createSource(appContext.contentResolver, uri)
          ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val srcW = info.size.width.coerceAtLeast(1)
            val srcH = info.size.height.coerceAtLeast(1)
            val (targetW, targetH) = computeProportionalSize(srcW, srcH, MAX_IMAGE_DIMENSION_PX)
            decoder.setTargetSize(targetW, targetH)
          }
        }.getOrNull()
      if (decoded != null) return decoded
    }
    val raw = readBoundedBytes(uri, MAX_INPUT_READ_BYTES) ?: return null
    return try {
      decodeAndResizeBytes(raw)
    } finally {
      VaultCryptoEngine.wipe(raw)
    }
  }

  private fun decodeAndResizeBytes(raw: ByteArray): Bitmap? {
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(raw, 0, raw.size, boundsOpts)
    val srcW = boundsOpts.outWidth
    val srcH = boundsOpts.outHeight
    if (srcW <= 0 || srcH <= 0) return null

    var sampleSize = 1
    while (max(srcW / sampleSize, srcH / sampleSize) > MAX_IMAGE_DIMENSION_PX * 2) {
      sampleSize *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size, decodeOpts) ?: return null
    val (targetW, targetH) = computeProportionalSize(decoded.width, decoded.height, MAX_IMAGE_DIMENSION_PX)
    if (decoded.width == targetW && decoded.height == targetH) {
      return decoded
    }
    val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
    if (scaled != decoded) {
      decoded.recycle()
    }
    return scaled
  }

  private fun compressBitmap(bitmap: Bitmap): ByteArray {
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
    return out.toByteArray()
  }

  companion object {
    private const val MAX_IMAGE_DIMENSION_PX = 2048
    private const val JPEG_QUALITY = 88
    private const val MAX_INPUT_READ_BYTES = 20 * 1024 * 1024
    const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
    const val MAX_PDF_BYTES = 15 * 1024 * 1024
    private const val MAX_ENCRYPTED_FILE_BYTES = 16L * 1024L * 1024L
    private val SAFE_ID_REGEX = Regex("^doc_[a-zA-Z0-9_-]{8,64}$")

    fun looksLikePdf(bytes: ByteArray): Boolean {
      if (bytes.size < 5) return false
      val headerWindow = bytes.copyOfRange(0, minOf(bytes.size, 64)).toString(Charsets.ISO_8859_1)
      return headerWindow.contains("%PDF-")
    }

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
  }
}

class InMemoryDocumentFileStorage : DocumentFileStorage {
  private val files = mutableMapOf<String, ByteArray>()

  fun putTestBytes(attachmentId: String = "doc_${UUID.randomUUID()}", bytes: ByteArray): String {
    files[attachmentId] = bytes.copyOf()
    return attachmentId
  }

  override suspend fun saveImageFromUri(uri: Uri): String? = null

  override suspend fun saveImageFromBytes(rawImageBytes: ByteArray): String? {
    if (rawImageBytes.isEmpty()) return null
    val id = "doc_${UUID.randomUUID()}"
    files[id] = rawImageBytes.copyOf()
    return id
  }

  override suspend fun savePdfFromUri(uri: Uri): PdfImportResult? = null

  override suspend fun saveEncryptedRawAttachment(rawBytes: ByteArray, isPdf: Boolean): String? {
    if (rawBytes.isEmpty()) return null
    if (isPdf && !EncryptedDocumentFileStorage.looksLikePdf(rawBytes)) return null
    val id = "doc_${UUID.randomUUID()}"
    files[id] = rawBytes.copyOf()
    return id
  }

  override suspend fun readDecryptedBytes(attachmentId: String): ByteArray? =
    files[attachmentId]?.copyOf()

  override suspend fun readDecryptedBytesWithKey(
    attachmentId: String,
    masterKey: ByteArray,
  ): ByteArray? = files[attachmentId]?.copyOf()

  override suspend fun decodeImageBitmap(attachmentId: String, maxDimensionPx: Int): ImageBitmap? =
    null

  override suspend fun getPdfPageCount(attachmentId: String): Int =
    if (files.containsKey(attachmentId)) 1 else 0

  override suspend fun renderPdfPage(
    attachmentId: String,
    pageIndex: Int,
    targetWidthPx: Int,
  ): PdfRenderPageResult? = null

  override suspend fun deleteAttachment(attachmentId: String) {
    files.remove(attachmentId)
  }

  override suspend fun wipeAllAttachments() {
    files.clear()
  }

  override fun clearMemoryCache() = Unit
}
