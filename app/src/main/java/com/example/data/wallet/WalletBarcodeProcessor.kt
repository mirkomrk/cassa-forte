package com.example.data.wallet

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.R
import com.example.model.WalletCodeFormat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.MultiFormatWriter
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.max

data class DecodedWalletCode(
  val rawValue: String,
  val format: WalletCodeFormat,
)

sealed interface WalletImageDecodeResult {
  data class Success(val detectedCodes: List<DecodedWalletCode>) : WalletImageDecodeResult {
    val primary: DecodedWalletCode
      get() = detectedCodes.first()
  }

  data object NoBarcodeFound : WalletImageDecodeResult
  data object DecodeError : WalletImageDecodeResult
}

sealed interface WalletCodeValidationResult {
  data object Valid : WalletCodeValidationResult
  data class Invalid(@StringRes val errorRes: Int) : WalletCodeValidationResult
}

object WalletBarcodeFormatMapper {
  val supportedMlKitFormats: IntArray =
    intArrayOf(
      Barcode.FORMAT_QR_CODE,
      Barcode.FORMAT_EAN_8,
      Barcode.FORMAT_EAN_13,
      Barcode.FORMAT_UPC_A,
      Barcode.FORMAT_UPC_E,
      Barcode.FORMAT_CODE_128,
      Barcode.FORMAT_CODE_39,
      Barcode.FORMAT_PDF417,
    )

  fun toZxingFormat(format: WalletCodeFormat): BarcodeFormat =
    when (format) {
      WalletCodeFormat.QR_CODE -> BarcodeFormat.QR_CODE
      WalletCodeFormat.EAN_8 -> BarcodeFormat.EAN_8
      WalletCodeFormat.EAN_13 -> BarcodeFormat.EAN_13
      WalletCodeFormat.UPC_A -> BarcodeFormat.UPC_A
      WalletCodeFormat.UPC_E -> BarcodeFormat.UPC_E
      WalletCodeFormat.CODE_128 -> BarcodeFormat.CODE_128
      WalletCodeFormat.CODE_39 -> BarcodeFormat.CODE_39
      WalletCodeFormat.PDF_417 -> BarcodeFormat.PDF_417
    }

  fun fromZxingFormat(format: BarcodeFormat): WalletCodeFormat? =
    when (format) {
      BarcodeFormat.QR_CODE -> WalletCodeFormat.QR_CODE
      BarcodeFormat.EAN_8 -> WalletCodeFormat.EAN_8
      BarcodeFormat.EAN_13 -> WalletCodeFormat.EAN_13
      BarcodeFormat.UPC_A -> WalletCodeFormat.UPC_A
      BarcodeFormat.UPC_E -> WalletCodeFormat.UPC_E
      BarcodeFormat.CODE_128 -> WalletCodeFormat.CODE_128
      BarcodeFormat.CODE_39 -> WalletCodeFormat.CODE_39
      BarcodeFormat.PDF_417 -> WalletCodeFormat.PDF_417
      else -> null
    }

  fun fromMlKitFormat(format: Int): WalletCodeFormat? =
    when (format) {
      Barcode.FORMAT_QR_CODE -> WalletCodeFormat.QR_CODE
      Barcode.FORMAT_EAN_8 -> WalletCodeFormat.EAN_8
      Barcode.FORMAT_EAN_13 -> WalletCodeFormat.EAN_13
      Barcode.FORMAT_UPC_A -> WalletCodeFormat.UPC_A
      Barcode.FORMAT_UPC_E -> WalletCodeFormat.UPC_E
      Barcode.FORMAT_CODE_128 -> WalletCodeFormat.CODE_128
      Barcode.FORMAT_CODE_39 -> WalletCodeFormat.CODE_39
      Barcode.FORMAT_PDF417 -> WalletCodeFormat.PDF_417
      else -> null
    }
}

object WalletCodeRenderer {
  fun encodeBitMatrix(
    rawValue: String,
    format: WalletCodeFormat,
    widthPx: Int,
    heightPx: Int,
  ): BitMatrix? {
    if (rawValue.isEmpty()) return null
    val zxingFormat = WalletBarcodeFormatMapper.toZxingFormat(format)
    val hints =
      buildMap<EncodeHintType, Any> {
        put(EncodeHintType.CHARACTER_SET, "UTF-8")
        put(
          EncodeHintType.MARGIN,
          when (format) {
            WalletCodeFormat.QR_CODE -> 2
            WalletCodeFormat.PDF_417 -> 4
            else -> 8
          },
        )
        if (format == WalletCodeFormat.QR_CODE) {
          put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M)
        }
      }
    return runCatching {
      MultiFormatWriter().encode(rawValue, zxingFormat, widthPx, heightPx, hints)
    }.getOrNull()
  }

  fun validateCode(
    rawValue: String,
    format: WalletCodeFormat,
  ): WalletCodeValidationResult {
    if (rawValue.isEmpty()) {
      return WalletCodeValidationResult.Invalid(R.string.wallet_error_code_empty)
    }
    return when (format) {
      WalletCodeFormat.EAN_13 ->
        if (rawValue.length !in listOf(12, 13) || !rawValue.all { it.isDigit() }) {
          WalletCodeValidationResult.Invalid(R.string.wallet_error_invalid_ean13)
        } else if (encodeBitMatrix(rawValue, format, 320, 120) == null) {
          WalletCodeValidationResult.Invalid(R.string.wallet_error_invalid_ean13_checksum)
        } else {
          WalletCodeValidationResult.Valid
        }
      WalletCodeFormat.EAN_8 ->
        if (rawValue.length !in listOf(7, 8) || !rawValue.all { it.isDigit() }) {
          WalletCodeValidationResult.Invalid(R.string.wallet_error_invalid_ean8)
        } else if (encodeBitMatrix(rawValue, format, 240, 100) == null) {
          WalletCodeValidationResult.Invalid(R.string.wallet_error_invalid_ean8_checksum)
        } else {
          WalletCodeValidationResult.Valid
        }
      WalletCodeFormat.UPC_A ->
        if (rawValue.length !in listOf(11, 12) || !rawValue.all { it.isDigit() }) {
          WalletCodeValidationResult.Invalid(R.string.wallet_error_invalid_upca)
        } else if (encodeBitMatrix(rawValue, format, 320, 120) == null) {
          WalletCodeValidationResult.Invalid(R.string.wallet_error_invalid_upca_checksum)
        } else {
          WalletCodeValidationResult.Valid
        }
      WalletCodeFormat.UPC_E ->
        if (rawValue.length !in listOf(7, 8) || !rawValue.all { it.isDigit() }) {
          WalletCodeValidationResult.Invalid(R.string.wallet_error_invalid_upce)
        } else if (encodeBitMatrix(rawValue, format, 240, 100) == null) {
          WalletCodeValidationResult.Invalid(R.string.wallet_error_invalid_upce_checksum)
        } else {
          WalletCodeValidationResult.Valid
        }
      WalletCodeFormat.CODE_39 ->
        if (encodeBitMatrix(rawValue, format, 360, 120) == null) {
          WalletCodeValidationResult.Invalid(R.string.wallet_error_invalid_code39)
        } else {
          WalletCodeValidationResult.Valid
        }
      WalletCodeFormat.CODE_128,
      WalletCodeFormat.PDF_417,
      WalletCodeFormat.QR_CODE ->
        if (encodeBitMatrix(rawValue, format, 320, if (format == WalletCodeFormat.QR_CODE) 320 else 120) == null) {
          WalletCodeValidationResult.Invalid(R.string.wallet_error_invalid_generic_code)
        } else {
          WalletCodeValidationResult.Valid
        }
    }
  }

  fun renderBitmap(
    rawValue: String,
    format: WalletCodeFormat,
    widthPx: Int = if (format == WalletCodeFormat.QR_CODE) 720 else 960,
    heightPx: Int = if (format == WalletCodeFormat.QR_CODE) 720 else 320,
  ): Bitmap? {
    val matrix = encodeBitMatrix(rawValue, format, widthPx, heightPx) ?: return null
    val w = matrix.width
    val h = matrix.height
    val pixels = IntArray(w * h)
    for (y in 0 until h) {
      val rowOffset = y * w
      for (x in 0 until w) {
        pixels[rowOffset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
      }
    }
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
      setPixels(pixels, 0, w, 0, 0, w, h)
    }
  }

  fun renderImageBitmap(
    rawValue: String,
    format: WalletCodeFormat,
    widthPx: Int = if (format == WalletCodeFormat.QR_CODE) 720 else 960,
    heightPx: Int = if (format == WalletCodeFormat.QR_CODE) 720 else 320,
  ): ImageBitmap? = renderBitmap(rawValue, format, widthPx, heightPx)?.asImageBitmap()

  fun decodeFromPixelsZxing(
    pixels: IntArray,
    width: Int,
    height: Int,
    possibleFormats: List<WalletCodeFormat> = WalletCodeFormat.entries,
  ): DecodedWalletCode? {
    if (width <= 0 || height <= 0 || pixels.size != width * height) return null
    val hints =
      mapOf(
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.POSSIBLE_FORMATS to
          possibleFormats.map { WalletBarcodeFormatMapper.toZxingFormat(it) },
      )
    val source = RGBLuminanceSource(width, height, pixels)
    val binary = BinaryBitmap(HybridBinarizer(source))
    val result = runCatching { MultiFormatReader().decode(binary, hints) }.getOrNull() ?: return null
    val raw = result.text ?: return null
    val mappedFormat = WalletBarcodeFormatMapper.fromZxingFormat(result.barcodeFormat) ?: return null
    return DecodedWalletCode(rawValue = raw, format = mappedFormat)
  }
}

object WalletImageBarcodeDecoder {
  private const val MAX_DECODE_DIMENSION_PX = 1920

  suspend fun decodeFromUri(context: Context, uri: Uri): WalletImageDecodeResult =
    withContext(Dispatchers.IO) {
      val bitmap =
        loadScaledBitmap(context.applicationContext, uri)
          ?: return@withContext WalletImageDecodeResult.DecodeError
      try {
        val mlKitCodes = decodeWithMlKit(bitmap)
        if (mlKitCodes.isNotEmpty()) {
          return@withContext WalletImageDecodeResult.Success(mlKitCodes)
        }
        val zxingCode = decodeBitmapWithZxingFallback(bitmap)
        if (zxingCode != null) {
          return@withContext WalletImageDecodeResult.Success(listOf(zxingCode))
        }
        WalletImageDecodeResult.NoBarcodeFound
      } finally {
        if (!bitmap.isRecycled) {
          bitmap.recycle()
        }
      }
    }

  private suspend fun decodeWithMlKit(bitmap: Bitmap): List<DecodedWalletCode> {
    val options =
      BarcodeScannerOptions.Builder()
        .setBarcodeFormats(
          WalletBarcodeFormatMapper.supportedMlKitFormats.first(),
          *WalletBarcodeFormatMapper.supportedMlKitFormats.drop(1).toIntArray(),
        )
        .build()
    val scanner = BarcodeScanning.getClient(options)
    return try {
      suspendCancellableCoroutine { cont ->
        val image = InputImage.fromBitmap(bitmap, 0)
        scanner
          .process(image)
          .addOnSuccessListener { barcodes ->
            val mapped =
              barcodes.mapNotNull { barcode ->
                val raw = barcode.rawValue?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val format =
                  WalletBarcodeFormatMapper.fromMlKitFormat(barcode.format)
                    ?: return@mapNotNull null
                DecodedWalletCode(rawValue = raw, format = format)
              }
            if (cont.isActive) cont.resume(mapped)
          }
          .addOnFailureListener {
            if (cont.isActive) cont.resume(emptyList())
          }
      }
    } finally {
      runCatching { scanner.close() }
    }
  }

  private fun decodeBitmapWithZxingFallback(bitmap: Bitmap): DecodedWalletCode? {
    decodeSingleOrientationZxing(bitmap)?.let { return it }
    val matrix = Matrix().apply { postRotate(90f) }
    val rotated =
      runCatching {
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
      }.getOrNull() ?: return null
    return try {
      decodeSingleOrientationZxing(rotated)
    } finally {
      if (rotated !== bitmap && !rotated.isRecycled) {
        rotated.recycle()
      }
    }
  }

  private fun decodeSingleOrientationZxing(bitmap: Bitmap): DecodedWalletCode? {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return null
    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    return WalletCodeRenderer.decodeFromPixelsZxing(pixels, w, h)
  }

  private fun loadScaledBitmap(context: Context, uri: Uri): Bitmap? {
    val resolver = context.contentResolver
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val decoded =
        runCatching {
          val source = ImageDecoder.createSource(resolver, uri)
          ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val maxDim = max(info.size.width, info.size.height)
            if (maxDim > MAX_DECODE_DIMENSION_PX) {
              val ratio = MAX_DECODE_DIMENSION_PX.toFloat() / maxDim.toFloat()
              decoder.setTargetSize(
                max(1, (info.size.width * ratio).toInt()),
                max(1, (info.size.height * ratio).toInt()),
              )
            }
          }
        }.getOrNull()
      if (decoded != null) return decoded
    }

    val bounds =
      BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, bounds)
    }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sampleSize = 1
    while (
      bounds.outWidth / sampleSize > MAX_DECODE_DIMENSION_PX ||
        bounds.outHeight / sampleSize > MAX_DECODE_DIMENSION_PX
    ) {
      sampleSize *= 2
    }
    val decodeOpts =
      BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
    return resolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, decodeOpts)
    }
  }
}
