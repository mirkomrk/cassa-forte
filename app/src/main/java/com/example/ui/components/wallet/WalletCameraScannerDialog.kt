package com.example.ui.components.wallet

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.wallet.DecodedWalletCode
import com.example.data.wallet.WalletBarcodeFormatMapper
import com.example.model.WalletCodeFormat
import com.example.ui.components.VaultScreenSecurity
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultThemeColors
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

enum class WalletScanTargetMode {
  ANY,
  BARCODE_1D_OR_PDF417,
  QR_ONLY,
}

@OptIn(ExperimentalGetImage::class)
@Composable
fun WalletCameraScannerDialog(
  targetMode: WalletScanTargetMode,
  onCodeScanned: (DecodedWalletCode) -> Unit,
  onDismiss: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val currentOnCodeScanned by rememberUpdatedState(onCodeScanned)

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var permissionDenied by remember { mutableStateOf(false) }
  var cameraError by remember { mutableStateOf(false) }
  var torchEnabled by remember { mutableStateOf(false) }
  var boundCamera by remember { mutableStateOf<Camera?>(null) }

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
    Color(ThemeContrastChecker.bestOnColorArgb(customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL))

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        securePolicy = VaultScreenSecurity.dialogSecurePolicy,
      ),
  ) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = customColors.surface,
      border = BorderStroke(1.dp, customColors.border),
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .testTag("wallet_camera_scanner_dialog"),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text =
                stringResource(
                  when (targetMode) {
                    WalletScanTargetMode.QR_ONLY -> R.string.wallet_scanner_title_qr
                    WalletScanTargetMode.BARCODE_1D_OR_PDF417 -> R.string.wallet_scanner_title_barcode
                    WalletScanTargetMode.ANY -> R.string.wallet_scanner_title_any
                  }
                ),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
              color = customColors.primaryText,
            )
            Text(
              text = stringResource(R.string.wallet_scanner_subtitle),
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
              modifier = Modifier.minimumInteractiveComponentSize().testTag("wallet_scanner_torch_btn"),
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
            modifier = Modifier.minimumInteractiveComponentSize().testTag("wallet_scanner_close_btn"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Close,
              contentDescription = stringResource(R.string.cd_back),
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

          DisposableEffect(lifecycleOwner, targetMode) {
            val captured = AtomicBoolean(false)
            val executor = Executors.newSingleThreadExecutor()
            val mlKitFormats =
              when (targetMode) {
                WalletScanTargetMode.QR_ONLY -> intArrayOf(com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE)
                WalletScanTargetMode.BARCODE_1D_OR_PDF417 ->
                  WalletBarcodeFormatMapper.supportedMlKitFormats
                    .filter { it != com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE }
                    .toIntArray()
                WalletScanTargetMode.ANY -> WalletBarcodeFormatMapper.supportedMlKitFormats
              }
            val options =
              BarcodeScannerOptions.Builder()
                .setBarcodeFormats(mlKitFormats.first(), *mlKitFormats.drop(1).toIntArray())
                .build()
            val scanner = BarcodeScanning.getClient(options)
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
                  val analysis =
                    ImageAnalysis.Builder()
                      .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                      .build()

                  analysis.setAnalyzer(executor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage == null || captured.get()) {
                      imageProxy.close()
                      return@setAnalyzer
                    }
                    val inputImage =
                      InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                    scanner
                      .process(inputImage)
                      .addOnSuccessListener { barcodes ->
                        if (captured.get()) return@addOnSuccessListener
                        val match =
                          barcodes.firstNotNullOfOrNull { barcode ->
                            val raw = barcode.rawValue?.takeIf { it.isNotEmpty() } ?: return@firstNotNullOfOrNull null
                            val mapped =
                              WalletBarcodeFormatMapper.fromMlKitFormat(barcode.format)
                                ?: return@firstNotNullOfOrNull null
                            if (targetMode == WalletScanTargetMode.QR_ONLY && mapped != WalletCodeFormat.QR_CODE) {
                              return@firstNotNullOfOrNull null
                            }
                            if (targetMode == WalletScanTargetMode.BARCODE_1D_OR_PDF417 && mapped == WalletCodeFormat.QR_CODE) {
                              return@firstNotNullOfOrNull null
                            }
                            DecodedWalletCode(rawValue = raw, format = mapped)
                          }
                        if (match != null && captured.compareAndSet(false, true)) {
                          currentOnCodeScanned(match)
                        }
                      }
                      .addOnCompleteListener { imageProxy.close() }
                  }

                  provider.unbindAll()
                  boundCamera =
                    provider.bindToLifecycle(
                      lifecycleOwner,
                      CameraSelector.DEFAULT_BACK_CAMERA,
                      preview,
                      analysis,
                    )
                }.onFailure { cameraError = true }
              },
              ContextCompat.getMainExecutor(context),
            )

            onDispose {
              runCatching { cameraProvider?.unbindAll() }
              runCatching { scanner.close() }
              executor.shutdown()
              boundCamera = null
            }
          }

          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(290.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center,
          ) {
            AndroidView(
              factory = { previewView },
              modifier = Modifier.fillMaxSize(),
            )
            // Minimalist aiming reticle
            Box(
              modifier =
                Modifier
                  .fillMaxWidth(0.8f)
                  .height(if (targetMode == WalletScanTargetMode.QR_ONLY) 190.dp else 120.dp)
                  .border(
                    width = 2.dp,
                    color = Color.White.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(12.dp),
                  ),
            )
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
                    if (cameraError) R.string.wallet_scanner_camera_unavailable
                    else if (permissionDenied) R.string.wallet_scanner_permission_denied
                    else R.string.wallet_scanner_permission_needed,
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
                    modifier = Modifier.height(48.dp).testTag("wallet_scanner_retry_permission"),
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
                      stringResource(R.string.wallet_scanner_open_settings),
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
