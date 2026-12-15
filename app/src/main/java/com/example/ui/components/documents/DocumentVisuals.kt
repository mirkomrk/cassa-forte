package com.example.ui.components.documents

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.model.DocumentExpiryEvaluator
import com.example.model.DocumentExpiryStatus
import com.example.model.DocumentType
import com.example.ui.components.LocalExternalPickerActive
import com.example.ui.components.VaultScreenSecurity
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultThemeColors
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

fun documentTypeIcon(type: DocumentType): ImageVector =
  when (type) {
    DocumentType.TAX_CODE -> Icons.Outlined.Badge
    DocumentType.HEALTH_CARD -> Icons.Outlined.LocalHospital
    DocumentType.IDENTITY_CARD -> Icons.Outlined.Badge
    DocumentType.DRIVING_LICENSE -> Icons.Outlined.DirectionsCar
    DocumentType.PASSPORT -> Icons.Outlined.FlightTakeoff
    DocumentType.CUSTOM -> Icons.Outlined.Description
  }

fun formatItalianDate(millis: Long): String =
  SimpleDateFormat("dd MMM yyyy", Locale.ITALIAN).format(Date(millis))

@Composable
fun DocumentExpiryBadge(
  expiryDateMillis: Long?,
  showValidState: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val customColors = VaultThemeColors.current
  val evaluation = DocumentExpiryEvaluator.evaluate(expiryDateMillis)
  if (evaluation.status == DocumentExpiryStatus.NONE) return
  if (evaluation.status == DocumentExpiryStatus.VALID && !showValidState) return

  val days = evaluation.daysRemaining ?: 0L
  val label =
    when (evaluation.status) {
      DocumentExpiryStatus.EXPIRED ->
        if (days < 0L) stringResource(R.string.doc_expiry_expired_days, -days)
        else stringResource(R.string.doc_expiry_expired)
      DocumentExpiryStatus.EXPIRING_SOON ->
        if (days == 0L) stringResource(R.string.doc_expiry_today)
        else stringResource(R.string.doc_expiry_in_days, days)
      DocumentExpiryStatus.VALID -> stringResource(R.string.doc_expiry_valid)
      DocumentExpiryStatus.NONE -> ""
    }

  val containerColor: Color
  val contentColor: Color
  val borderColor: Color
  val icon: ImageVector
  when (evaluation.status) {
    DocumentExpiryStatus.EXPIRED -> {
      containerColor = MaterialTheme.colorScheme.errorContainer
      contentColor = MaterialTheme.colorScheme.onErrorContainer
      borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
      icon = Icons.Outlined.EventBusy
    }
    DocumentExpiryStatus.EXPIRING_SOON -> {
      containerColor = customColors.selectedButton
      contentColor = customColors.selectedButtonText
      borderColor = customColors.primaryButton.copy(alpha = 0.7f)
      icon = Icons.Outlined.Schedule
    }
    DocumentExpiryStatus.VALID,
    DocumentExpiryStatus.NONE -> {
      containerColor = customColors.background
      contentColor = customColors.secondaryText
      borderColor = customColors.border
      icon = Icons.Outlined.Verified
    }
  }

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(8.dp),
    color = containerColor,
    border = BorderStroke(1.dp, borderColor),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = contentColor,
        modifier = Modifier.size(13.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
        color = contentColor,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun rememberSafePdfPickerLauncher(
  onPdfPicked: (Uri) -> Unit,
  onPickerUnavailable: () -> Unit = {},
): () -> Unit {
  val setExternalPickerActive = LocalExternalPickerActive.current
  val currentOnPicked by rememberUpdatedState(onPdfPicked)
  val currentOnUnavailable by rememberUpdatedState(onPickerUnavailable)

  val openPdfLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument(),
      onResult = { uri ->
        setExternalPickerActive(false)
        if (uri != null) {
          currentOnPicked(uri)
        }
      },
    )

  return {
    setExternalPickerActive(true)
    val launched = runCatching { openPdfLauncher.launch(arrayOf("application/pdf")) }.isSuccess
    if (!launched) {
      setExternalPickerActive(false)
      currentOnUnavailable()
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDatePickerDialog(
  initialMillis: Long?,
  onDateSelected: (Long?) -> Unit,
  onDismiss: () -> Unit,
) {
  val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
  DatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      TextButton(
        onClick = {
          onDateSelected(pickerState.selectedDateMillis)
          onDismiss()
        }
      ) {
        Text(stringResource(R.string.doc_date_picker_confirm))
      }
    },
    dismissButton = {
      Row {
        if (initialMillis != null) {
          TextButton(
            onClick = {
              onDateSelected(null)
              onDismiss()
            }
          ) {
            Text(stringResource(R.string.doc_date_clear))
          }
        }
        TextButton(onClick = onDismiss) {
          Text(stringResource(R.string.add_cancel_button))
        }
      }
    },
    properties = DialogProperties(securePolicy = VaultScreenSecurity.dialogSecurePolicy),
  ) {
    DatePicker(state = pickerState)
  }
}

@Composable
fun DocumentCameraCaptureDialog(
  title: String,
  onPhotoCaptured: (ByteArray) -> Unit,
  onDismiss: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val currentOnPhotoCaptured by rememberUpdatedState(onPhotoCaptured)

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var permissionDenied by remember { mutableStateOf(false) }
  var cameraError by remember { mutableStateOf(false) }
  var captureError by remember { mutableStateOf(false) }
  var isCapturing by remember { mutableStateOf(false) }
  var torchEnabled by remember { mutableStateOf(false) }
  var boundCamera by remember { mutableStateOf<Camera?>(null) }
  var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
  val captureExecutor = remember { Executors.newSingleThreadExecutor() }

  DisposableEffect(Unit) {
    onDispose { captureExecutor.shutdown() }
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasCameraPermission = granted
      permissionDenied = !granted
    }

  LaunchedEffect(Unit) {
    if (!hasCameraPermission) {
      permissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  val onPrimary =
    Color(
      ThemeContrastChecker.bestOnColorArgb(
        customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL
      )
    )

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        securePolicy = VaultScreenSecurity.dialogSecurePolicy,
      ),
  ) {
    VaultAdaptiveContainer { spec ->
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = customColors.surface,
        border = BorderStroke(1.dp, customColors.border),
        modifier =
          Modifier
            .widthIn(max = spec.dialogMaxWidth)
            .heightIn(max = (spec.maxHeight * 0.92f).coerceAtLeast(320.dp))
            .fillMaxWidth()
            .padding(horizontal = if (spec.isUltraCompactWidth) 12.dp else 16.dp, vertical = 12.dp)
            .testTag("doc_camera_capture_dialog"),
      ) {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(if (spec.isUltraCompactWidth) 14.dp else 18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = title,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
              color = customColors.primaryText,
            )
            Text(
              text = stringResource(R.string.doc_camera_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = customColors.secondaryText,
            )
          }

          if (hasCameraPermission && boundCamera?.cameraInfo?.hasFlashUnit() == true) {
            IconButton(
              onClick = {
                val next = !torchEnabled
                torchEnabled = next
                boundCamera?.cameraControl?.enableTorch(next)
              },
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Icon(
                imageVector =
                  if (torchEnabled) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff,
                contentDescription = stringResource(R.string.wallet_scanner_cd_torch),
                tint = customColors.icon,
              )
            }
          }

          IconButton(
            onClick = onDismiss,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("doc_camera_close_btn"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Close,
              contentDescription = stringResource(R.string.doc_viewer_close),
              tint = customColors.icon,
            )
          }
        }

        if (hasCameraPermission && !cameraError) {
          val previewView = remember {
            PreviewView(context).apply {
              scaleType = PreviewView.ScaleType.FILL_CENTER
            }
          }

          DisposableEffect(lifecycleOwner) {
            var cameraProvider: ProcessCameraProvider? = null
            val providerFuture = ProcessCameraProvider.getInstance(context)
            providerFuture.addListener(
              {
                runCatching {
                  val provider = providerFuture.get()
                  cameraProvider = provider
                  val preview =
                    Preview.Builder().build().apply {
                      setSurfaceProvider(previewView.surfaceProvider)
                    }
                  val imageCapture =
                    ImageCapture.Builder()
                      .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                      .build()
                  imageCaptureRef = imageCapture
                  provider.unbindAll()
                  boundCamera =
                    provider.bindToLifecycle(
                      lifecycleOwner,
                      CameraSelector.DEFAULT_BACK_CAMERA,
                      preview,
                      imageCapture,
                    )
                }.onFailure { cameraError = true }
              },
              ContextCompat.getMainExecutor(context),
            )
            onDispose {
              runCatching { cameraProvider?.unbindAll() }
              boundCamera = null
              imageCaptureRef = null
            }
          }

          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(if (spec.isShortHeight) 180.dp else 320.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center,
          ) {
            AndroidView(
              factory = { previewView },
              modifier = Modifier.fillMaxSize(),
            )
            Box(
              modifier =
                Modifier
                  .fillMaxWidth(0.86f)
                  .height(if (spec.isShortHeight) 125.dp else 210.dp)
                  .border(
                    width = 2.dp,
                    color = Color.White.copy(alpha = 0.8f),
                    shape = RoundedCornerShape(12.dp),
                  ),
            )
          }

          if (captureError) {
            Text(
              text = stringResource(R.string.doc_camera_capture_error),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }

          Button(
            onClick = {
              val capture = imageCaptureRef ?: return@Button
              if (isCapturing) return@Button
              isCapturing = true
              captureError = false
              capture.takePicture(
                captureExecutor,
                object : ImageCapture.OnImageCapturedCallback() {
                  override fun onCaptureSuccess(image: ImageProxy) {
                    val bytes =
                      try {
                        extractOrientedJpegBytes(image)
                      } finally {
                        image.close()
                      }
                    ContextCompat.getMainExecutor(context).execute {
                      isCapturing = false
                      if (bytes != null && bytes.isNotEmpty()) {
                        currentOnPhotoCaptured(bytes)
                      } else {
                        captureError = true
                      }
                    }
                  }

                  override fun onError(exception: ImageCaptureException) {
                    ContextCompat.getMainExecutor(context).execute {
                      isCapturing = false
                      captureError = true
                    }
                  }
                },
              )
            },
            enabled = !isCapturing && imageCaptureRef != null,
            shape = RoundedCornerShape(12.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = customColors.primaryButton,
                contentColor = onPrimary,
              ),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("doc_camera_shutter_btn"),
          ) {
            if (isCapturing) {
              CircularProgressIndicator(
                color = onPrimary,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp),
              )
            } else {
              Icon(
                imageVector = Icons.Outlined.PhotoCamera,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(text = stringResource(R.string.doc_camera_capture))
            }
          }
        } else {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = customColors.background,
            border = BorderStroke(1.dp, customColors.border),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.PhotoCamera,
                contentDescription = null,
                tint = customColors.icon,
                modifier = Modifier.size(36.dp),
              )
              Text(
                text =
                  stringResource(
                    if (cameraError) R.string.doc_camera_unavailable
                    else if (permissionDenied) R.string.doc_camera_permission_denied
                    else R.string.doc_camera_permission_needed,
                  ),
                style = MaterialTheme.typography.bodyMedium,
                color = customColors.primaryText,
                textAlign = TextAlign.Center,
              )
              if (!cameraError) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    colors =
                      ButtonDefaults.buttonColors(
                        containerColor = customColors.primaryButton,
                        contentColor = onPrimary,
                      ),
                    modifier = Modifier.height(48.dp),
                  ) {
                    Text(stringResource(R.string.wallet_scanner_retry_permission))
                  }
                  OutlinedButton(
                    onClick = {
                      val intent =
                        Intent(
                          Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                          Uri.fromParts("package", context.packageName, null),
                        )
                      runCatching { context.startActivity(intent) }
                    },
                    border = BorderStroke(1.dp, customColors.border),
                    modifier = Modifier.height(48.dp),
                  ) {
                    Text(
                      text = stringResource(R.string.wallet_scanner_open_settings),
                      color = customColors.primaryText,
                    )
                  }
                }
              }
            }
          }
        }

        OutlinedButton(
          onClick = onDismiss,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          Text(
            text = stringResource(R.string.add_cancel_button),
            color = customColors.primaryText,
          )
        }
      }
    }
  }
}
}

private fun extractOrientedJpegBytes(image: ImageProxy): ByteArray? =
  runCatching {
    val buffer = image.planes.firstOrNull()?.buffer ?: return null
    val rawBytes = ByteArray(buffer.remaining())
    buffer.get(rawBytes)
    val rotation = image.imageInfo.rotationDegrees
    if (rotation == 0) {
      return rawBytes
    }
    val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return rawBytes
    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    val rotated =
      Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    if (rotated != decoded) decoded.recycle()
    try {
      val out = ByteArrayOutputStream()
      rotated.compress(Bitmap.CompressFormat.JPEG, 90, out)
      out.toByteArray()
    } finally {
      if (!rotated.isRecycled) rotated.recycle()
    }
  }.getOrNull()

@Composable
fun DocumentFullscreenImageDialog(
  title: String,
  bitmap: ImageBitmap,
  onDismiss: () -> Unit,
) {
  var scale by remember { mutableFloatStateOf(1f) }
  var offset by remember { mutableStateOf(Offset.Zero) }

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        securePolicy = VaultScreenSecurity.dialogSecurePolicy,
      ),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color.Black)
          .testTag("doc_fullscreen_image_dialog"),
    ) {
      Image(
        bitmap = bitmap,
        contentDescription = title,
        contentScale = ContentScale.Fit,
        modifier =
          Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
              detectTapGestures(
                onDoubleTap = {
                  if (scale > 1.2f) {
                    scale = 1f
                    offset = Offset.Zero
                  } else {
                    scale = 2.5f
                  }
                }
              )
            }
            .pointerInput(Unit) {
              detectTransformGestures { _, pan, zoom, _ ->
                val nextScale = (scale * zoom).coerceIn(1f, 5f)
                scale = nextScale
                offset =
                  if (nextScale <= 1.01f) {
                    Offset.Zero
                  } else {
                    offset + pan
                  }
              }
            }
            .graphicsLayer {
              scaleX = scale
              scaleY = scale
              translationX = offset.x
              translationY = offset.y
            },
      )

      Row(
        modifier =
          Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (scale > 1.05f) {
          IconButton(
            onClick = {
              scale = 1f
              offset = Offset.Zero
            },
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(
              imageVector = Icons.Outlined.Refresh,
              contentDescription = stringResource(R.string.doc_viewer_zoom_reset),
              tint = Color.White,
            )
          }
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("doc_fullscreen_close_btn"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Close,
            contentDescription = stringResource(R.string.doc_viewer_close),
            tint = Color.White,
          )
        }
      }
    }
  }
}

@Composable
fun DocumentFullscreenPdfDialog(
  title: String,
  pdfFileName: String,
  pageBitmap: ImageBitmap?,
  currentPage: Int,
  pageCount: Int,
  isLoadingPage: Boolean,
  onSelectPage: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  var scale by remember(currentPage) { mutableFloatStateOf(1f) }
  var offset by remember(currentPage) { mutableStateOf(Offset.Zero) }

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        securePolicy = VaultScreenSecurity.dialogSecurePolicy,
      ),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color(0xFF121417))
          .testTag("doc_fullscreen_pdf_dialog"),
    ) {
      Box(
        modifier = Modifier.fillMaxSize().padding(top = 64.dp, bottom = 78.dp),
        contentAlignment = Alignment.Center,
      ) {
        when {
          isLoadingPage -> {
            CircularProgressIndicator(color = Color.White)
          }
          pageBitmap != null -> {
            Image(
              bitmap = pageBitmap,
              contentDescription = title,
              contentScale = ContentScale.Fit,
              modifier =
                Modifier
                  .fillMaxSize()
                  .padding(horizontal = 12.dp)
                  .pointerInput(currentPage) {
                    detectTapGestures(
                      onDoubleTap = {
                        if (scale > 1.2f) {
                          scale = 1f
                          offset = Offset.Zero
                        } else {
                          scale = 2.4f
                        }
                      }
                    )
                  }
                  .pointerInput(currentPage) {
                    detectTransformGestures { _, pan, zoom, _ ->
                      val nextScale = (scale * zoom).coerceIn(1f, 5f)
                      scale = nextScale
                      offset =
                        if (nextScale <= 1.01f) {
                          Offset.Zero
                        } else {
                          offset + pan
                        }
                    }
                  }
                  .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                  },
            )
          }
          else -> {
            Text(
              text = stringResource(R.string.doc_viewer_pdf_error),
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White.copy(alpha = 0.85f),
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(24.dp),
            )
          }
        }
      }

      Row(
        modifier =
          Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            .background(Color.Black.copy(alpha = 0.65f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (pdfFileName.isNotBlank()) {
            Text(
              text = pdfFileName,
              style = MaterialTheme.typography.labelSmall,
              color = Color.White.copy(alpha = 0.72f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("doc_pdf_close_btn"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Close,
            contentDescription = stringResource(R.string.doc_viewer_close),
            tint = Color.White,
          )
        }
      }

      Row(
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            .background(Color.Black.copy(alpha = 0.65f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = { onSelectPage(currentPage - 1) },
          enabled = currentPage > 0 && !isLoadingPage,
          modifier = Modifier.minimumInteractiveComponentSize().clip(CircleShape),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
            contentDescription = stringResource(R.string.doc_viewer_prev_page),
            tint =
              if (currentPage > 0) Color.White
              else Color.White.copy(alpha = 0.35f),
          )
        }

        Text(
          text =
            stringResource(
              R.string.doc_viewer_pdf_page,
              (currentPage + 1).coerceAtLeast(1),
              pageCount.coerceAtLeast(1),
            ),
          style = MaterialTheme.typography.labelLarge,
          color = Color.White,
        )

        IconButton(
          onClick = { onSelectPage(currentPage + 1) },
          enabled = currentPage + 1 < pageCount && !isLoadingPage,
          modifier = Modifier.minimumInteractiveComponentSize().clip(CircleShape),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = stringResource(R.string.doc_viewer_next_page),
            tint =
              if (currentPage + 1 < pageCount) Color.White
              else Color.White.copy(alpha = 0.35f),
          )
        }
      }
    }
  }
}
