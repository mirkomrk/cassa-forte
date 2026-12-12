package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

val LocalExternalPickerActive = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

@Composable
fun rememberSafeImagePickerLauncher(
  onImagePicked: (Uri) -> Unit,
  onPickerUnavailable: () -> Unit = {},
): () -> Unit {
  val context = LocalContext.current
  val setExternalPickerActive = LocalExternalPickerActive.current
  val currentOnPicked by rememberUpdatedState(onImagePicked)
  val currentOnUnavailable by rememberUpdatedState(onPickerUnavailable)

  val photoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia(),
      onResult = { uri ->
        setExternalPickerActive(false)
        if (uri != null) {
          currentOnPicked(uri)
        }
      },
    )

  val openDocumentLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument(),
      onResult = { uri ->
        setExternalPickerActive(false)
        if (uri != null) {
          currentOnPicked(uri)
        }
      },
    )

  val getContentLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.GetContent(),
      onResult = { uri ->
        setExternalPickerActive(false)
        if (uri != null) {
          currentOnPicked(uri)
        }
      },
    )

  return {
    setExternalPickerActive(true)
    val launched =
      if (ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(context)) {
        runCatching {
          photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
          )
        }.isSuccess
      } else {
        false
      }

    val openedFallback =
      if (!launched) {
        runCatching { openDocumentLauncher.launch(arrayOf("image/*")) }.isSuccess ||
          runCatching { getContentLauncher.launch("image/*") }.isSuccess
      } else {
        true
      }

    if (!openedFallback) {
      setExternalPickerActive(false)
      currentOnUnavailable()
    }
  }
}
