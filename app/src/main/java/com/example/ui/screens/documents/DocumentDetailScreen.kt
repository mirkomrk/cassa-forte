package com.example.ui.screens.documents

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.security.VaultClipboardHelper
import com.example.ui.components.VaultPrimaryButton
import com.example.ui.components.VaultScreenSecurity
import com.example.ui.components.VaultSubScreenTopBar
import com.example.ui.components.documents.DocumentCameraCaptureDialog
import com.example.ui.components.documents.DocumentExpiryBadge
import com.example.ui.components.documents.DocumentFullscreenImageDialog
import com.example.ui.components.documents.DocumentFullscreenPdfDialog
import com.example.ui.components.documents.documentTypeIcon
import com.example.ui.components.documents.formatItalianDate
import com.example.ui.components.documents.rememberSafePdfPickerLauncher
import com.example.ui.components.rememberSafeImagePickerLauncher
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.DocumentDetailUiState
import kotlinx.coroutines.launch

private enum class DetailCameraTarget {
  FRONT,
  BACK,
}

@Composable
fun DocumentDetailScreen(
  uiState: DocumentDetailUiState,
  clipboardAutoClearEnabled: Boolean,
  onBack: () -> Unit,
  onEditClick: () -> Unit,
  onOpenFullscreenFront: (String) -> Unit,
  onOpenFullscreenBack: (String) -> Unit,
  onDismissFullscreenImage: () -> Unit,
  onOpenFullscreenPdf: () -> Unit,
  onSelectPdfPage: (Int) -> Unit,
  onDismissFullscreenPdf: () -> Unit,
  onReplaceFrontFromBytes: (ByteArray) -> Unit,
  onReplaceFrontFromUri: (Uri) -> Unit,
  onRemoveFrontImage: () -> Unit,
  onReplaceBackFromBytes: (ByteArray) -> Unit,
  onReplaceBackFromUri: (Uri) -> Unit,
  onRemoveBackImage: () -> Unit,
  onReplacePdfFromUri: (Uri) -> Unit,
  onRemovePdf: () -> Unit,
  onOpenDeleteDialog: () -> Unit,
  onDismissDeleteDialog: () -> Unit,
  onConfirmDelete: () -> Unit,
  onConsumeFeedbackError: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val coroutineScope = rememberCoroutineScope()

  var cameraTarget by remember { mutableStateOf<DetailCameraTarget?>(null) }

  val launchFrontGallery = rememberSafeImagePickerLauncher(onImagePicked = onReplaceFrontFromUri)
  val launchBackGallery = rememberSafeImagePickerLauncher(onImagePicked = onReplaceBackFromUri)
  val launchPdfPicker = rememberSafePdfPickerLauncher(onPdfPicked = onReplacePdfFromUri)

  val loaded = uiState as? DocumentDetailUiState.Loaded
  val errorMessage = loaded?.feedbackErrorRes?.let { stringResource(it) }
  LaunchedEffect(loaded?.feedbackErrorRes) {
    if (errorMessage != null) {
      snackbarHostState.showSnackbar(errorMessage)
      onConsumeFeedbackError()
    }
  }

  Scaffold(
    containerColor = customColors.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      VaultSubScreenTopBar(
        title = stringResource(R.string.doc_detail_title),
        onBack = onBack,
        actions = {
          if (loaded != null) {
            IconButton(
              onClick = onEditClick,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("doc_detail_edit_icon"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = stringResource(R.string.doc_detail_edit_button),
                tint = customColors.icon,
              )
            }
            IconButton(
              onClick = onOpenDeleteDialog,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("doc_detail_delete_icon"),
            ) {
              Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(R.string.doc_detail_delete_button),
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
        },
      )
    },
  ) { innerPadding ->
    if (loaded == null) {
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = stringResource(R.string.doc_detail_not_found),
          style = MaterialTheme.typography.bodyLarge,
          color = customColors.secondaryText,
        )
      }
      return@Scaffold
    }

    val doc = loaded.document
    val frontTitle = stringResource(R.string.doc_front_section_title)
    val backTitle = stringResource(R.string.doc_back_section_title)
    val copiedNumberMsg = stringResource(R.string.doc_detail_copied_number)

    VaultAdaptiveContainer(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
    ) { spec ->
      val hasMetadata =
        doc.holderName.isNotBlank() ||
          doc.documentNumber.isNotBlank() ||
          doc.issuingAuthority.isNotBlank() ||
          doc.issueDateMillis != null ||
          doc.expiryDateMillis != null ||
          doc.notes.isNotBlank()

      val headerCard: @Composable () -> Unit = {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = customColors.background,
                border = BorderStroke(1.dp, customColors.border),
                modifier = Modifier.size(48.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = documentTypeIcon(doc.type),
                    contentDescription = null,
                    tint = customColors.icon,
                    modifier = Modifier.size(24.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = doc.name,
                  style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = customColors.primaryText,
                )
                Text(
                  text = doc.displayTypeName,
                  style = MaterialTheme.typography.bodyMedium,
                  color = customColors.secondaryText,
                )
              }
            }

            DocumentExpiryBadge(
              expiryDateMillis = doc.expiryDateMillis,
              showValidState = true,
            )

            if (doc.notifyOneMonthBefore && doc.expiryDateMillis != null) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.testTag("doc_detail_notify_badge"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.NotificationsActive,
                  contentDescription = null,
                  tint = customColors.icon,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = stringResource(R.string.doc_notify_active_badge),
                  style = MaterialTheme.typography.labelMedium,
                  color = customColors.secondaryText,
                )
              }
            }
          }
        }
      }

      val metadataCard: @Composable () -> Unit = {
        if (hasMetadata) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = customColors.surface,
            border = BorderStroke(1.dp, customColors.border),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              var needsDivider = false

              if (doc.holderName.isNotBlank()) {
                MetadataRow(
                  label = stringResource(R.string.doc_holder_label),
                  value = doc.holderName,
                )
                needsDivider = true
              }

              if (doc.documentNumber.isNotBlank()) {
                if (needsDivider) HorizontalDivider(color = customColors.border)
                Row(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clickable {
                        VaultClipboardHelper.copySensitive(
                          context = context,
                          label = "document_number",
                          text = doc.documentNumber,
                          autoClearEnabled = clipboardAutoClearEnabled,
                        )
                        coroutineScope.launch {
                          snackbarHostState.currentSnackbarData?.dismiss()
                          snackbarHostState.showSnackbar(copiedNumberMsg)
                        }
                      }
                      .padding(horizontal = 16.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = stringResource(R.string.doc_number_label),
                      style = MaterialTheme.typography.labelSmall,
                      color = customColors.secondaryText,
                    )
                    Text(
                      text = doc.documentNumber,
                      style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                      color = customColors.primaryText,
                    )
                  }
                  Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = stringResource(R.string.doc_detail_copy_number),
                    tint = customColors.icon,
                    modifier = Modifier.size(18.dp),
                  )
                }
                needsDivider = true
              }

              if (doc.issuingAuthority.isNotBlank()) {
                if (needsDivider) HorizontalDivider(color = customColors.border)
                MetadataRow(
                  label = stringResource(R.string.doc_authority_label),
                  value = doc.issuingAuthority,
                )
                needsDivider = true
              }

              if (doc.issueDateMillis != null) {
                if (needsDivider) HorizontalDivider(color = customColors.border)
                MetadataRow(
                  label = stringResource(R.string.doc_issue_date_label),
                  value = formatItalianDate(doc.issueDateMillis),
                )
                needsDivider = true
              }

              if (doc.expiryDateMillis != null) {
                if (needsDivider) HorizontalDivider(color = customColors.border)
                MetadataRow(
                  label = stringResource(R.string.doc_expiry_date_label),
                  value = formatItalianDate(doc.expiryDateMillis),
                )
                needsDivider = true
              }

              if (doc.notes.isNotBlank()) {
                if (needsDivider) HorizontalDivider(color = customColors.border)
                MetadataRow(
                  label = stringResource(R.string.doc_notes_label),
                  value = doc.notes,
                )
              }
            }
          }
        }
      }

      val frontImageSection: @Composable () -> Unit = {
        DetailImageCard(
          title = frontTitle,
          hasImage = doc.hasFrontImage,
          bitmap = loaded.frontBitmap,
          onZoomClick = { onOpenFullscreenFront("${doc.name} • $frontTitle") },
          onReplaceCameraClick = { cameraTarget = DetailCameraTarget.FRONT },
          onReplaceGalleryClick = launchFrontGallery,
          onRemoveClick = onRemoveFrontImage,
          testTagPrefix = "doc_detail_front",
        )
      }

      val backImageSection: @Composable () -> Unit = {
        DetailImageCard(
          title = backTitle,
          hasImage = doc.hasBackImage,
          bitmap = loaded.backBitmap,
          onZoomClick = { onOpenFullscreenBack("${doc.name} • $backTitle") },
          onReplaceCameraClick = { cameraTarget = DetailCameraTarget.BACK },
          onReplaceGalleryClick = launchBackGallery,
          onRemoveClick = onRemoveBackImage,
          testTagPrefix = "doc_detail_back",
        )
      }

      val pdfSection: @Composable () -> Unit = {
        DetailPdfCard(
          hasPdf = doc.hasPdf,
          pdfFileName = doc.pdfFileName,
          pageCount = loaded.pdfPageCount,
          onOpenFullscreenPdf = onOpenFullscreenPdf,
          onReplacePdfClick = launchPdfPicker,
          onRemovePdfClick = onRemovePdf,
        )
      }

      val bottomActionsRow: @Composable () -> Unit = {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onOpenDeleteDialog,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.height(50.dp).testTag("doc_detail_delete_btn"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.detail_delete_confirm),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          VaultPrimaryButton(
            text = stringResource(R.string.doc_detail_edit_button),
            onClick = onEditClick,
            icon = Icons.Outlined.Edit,
            modifier = Modifier.weight(1f).testTag("doc_detail_edit_btn"),
          )
        }
      }

      if (spec.useTwoColumnLayout) {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.TopCenter,
        ) {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = spec.wideContentMaxWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spec.horizontalPadding, vertical = spec.verticalPadding)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(spec.sectionSpacing),
          ) {
            if (loaded.isBusyAttachment) {
              LinearProgressIndicator(
                color = customColors.primaryButton,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(spec.sectionSpacing),
              verticalAlignment = Alignment.Top,
            ) {
              Column(
                modifier = Modifier.weight(0.95f),
                verticalArrangement = Arrangement.spacedBy(spec.sectionSpacing),
              ) {
                headerCard()
                metadataCard()
                bottomActionsRow()
              }
              Column(
                modifier = Modifier.weight(1.05f),
                verticalArrangement = Arrangement.spacedBy(spec.sectionSpacing),
              ) {
                frontImageSection()
                backImageSection()
                pdfSection()
              }
            }
            Spacer(modifier = Modifier.height(14.dp))
          }
        }
      } else {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.TopCenter,
        ) {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .widthIn(max = spec.singleColumnMaxWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spec.horizontalPadding, vertical = spec.verticalPadding)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(spec.sectionSpacing),
          ) {
            if (loaded.isBusyAttachment) {
              LinearProgressIndicator(
                color = customColors.primaryButton,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
              )
            }
            headerCard()
            metadataCard()
            frontImageSection()
            backImageSection()
            pdfSection()
            bottomActionsRow()
            Spacer(modifier = Modifier.height(14.dp))
          }
        }
      }
    }



    loaded.fullscreenImageBitmap?.let { bmp ->
      DocumentFullscreenImageDialog(
        title = loaded.fullscreenImageTitle ?: doc.name,
        bitmap = bmp,
        onDismiss = onDismissFullscreenImage,
      )
    }

    if (loaded.showFullscreenPdf) {
      DocumentFullscreenPdfDialog(
        title = doc.name,
        pdfFileName = doc.pdfFileName,
        pageBitmap = loaded.pdfPageBitmap,
        currentPage = loaded.pdfCurrentPage,
        pageCount = loaded.pdfPageCount,
        isLoadingPage = loaded.isLoadingPdfPage,
        onSelectPage = onSelectPdfPage,
        onDismiss = onDismissFullscreenPdf,
      )
    }

    if (loaded.showDeleteDialog) {
      AlertDialog(
        onDismissRequest = onDismissDeleteDialog,
        title = { Text(stringResource(R.string.doc_delete_dialog_title)) },
        text = { Text(stringResource(R.string.doc_delete_dialog_body, doc.name)) },
        confirmButton = {
          TextButton(
            onClick = onConfirmDelete,
            modifier = Modifier.testTag("doc_delete_confirm_btn"),
          ) {
            Text(
              text = stringResource(R.string.detail_delete_confirm),
              color = MaterialTheme.colorScheme.error,
            )
          }
        },
        dismissButton = {
          TextButton(onClick = onDismissDeleteDialog) {
            Text(stringResource(R.string.add_cancel_button))
          }
        },
        properties = DialogProperties(securePolicy = VaultScreenSecurity.dialogSecurePolicy),
      )
    }
  }

  cameraTarget?.let { target ->
    DocumentCameraCaptureDialog(
      title =
        stringResource(
          if (target == DetailCameraTarget.FRONT) R.string.doc_camera_front_title
          else R.string.doc_camera_back_title
        ),
      onPhotoCaptured = { bytes ->
        cameraTarget = null
        if (target == DetailCameraTarget.FRONT) {
          onReplaceFrontFromBytes(bytes)
        } else {
          onReplaceBackFromBytes(bytes)
        }
      },
      onDismiss = { cameraTarget = null },
    )
  }
}

@Composable
private fun MetadataRow(
  label: String,
  value: String,
) {
  val customColors = VaultThemeColors.current
  Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = customColors.secondaryText,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodyLarge,
      color = customColors.primaryText,
    )
  }
}

@Composable
private fun DetailImageCard(
  title: String,
  hasImage: Boolean,
  bitmap: ImageBitmap?,
  onZoomClick: () -> Unit,
  onReplaceCameraClick: () -> Unit,
  onReplaceGalleryClick: () -> Unit,
  onRemoveClick: () -> Unit,
  testTagPrefix: String,
) {
  val customColors = VaultThemeColors.current

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = customColors.surface,
    border = BorderStroke(1.dp, customColors.border),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color = customColors.primaryText,
        )
        if (hasImage && bitmap != null) {
          Row(
            modifier =
              Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onZoomClick)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.ZoomIn,
              contentDescription = null,
              tint = customColors.primaryButton,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = stringResource(R.string.doc_detail_zoom_hint),
              style = MaterialTheme.typography.labelSmall,
              color = customColors.primaryButton,
            )
          }
        }
      }

      if (hasImage && bitmap != null) {
        Image(
          bitmap = bitmap,
          contentDescription = title,
          contentScale = ContentScale.Fit,
          modifier =
            Modifier
              .fillMaxWidth()
              .height(210.dp)
              .clip(RoundedCornerShape(10.dp))
              .clickable(onClick = onZoomClick)
              .testTag("${testTagPrefix}_image"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onReplaceCameraClick,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 8.dp),
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.weight(1f).height(48.dp).testTag("${testTagPrefix}_camera_btn"),
        ) {
          Icon(
            imageVector = Icons.Outlined.PhotoCamera,
            contentDescription = null,
            tint = customColors.icon,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.doc_action_camera),
            color = customColors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        OutlinedButton(
          onClick = onReplaceGalleryClick,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 8.dp),
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.weight(1f).height(48.dp).testTag("${testTagPrefix}_gallery_btn"),
        ) {
          Icon(
            imageVector = Icons.Outlined.PhotoLibrary,
            contentDescription = null,
            tint = customColors.icon,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.doc_action_gallery),
            color = customColors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (hasImage) {
          IconButton(
            onClick = onRemoveClick,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("${testTagPrefix}_remove_btn"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = stringResource(R.string.doc_action_remove),
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun DetailPdfCard(
  hasPdf: Boolean,
  pdfFileName: String,
  pageCount: Int,
  onOpenFullscreenPdf: () -> Unit,
  onReplacePdfClick: () -> Unit,
  onRemovePdfClick: () -> Unit,
) {
  val customColors = VaultThemeColors.current

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = customColors.surface,
    border = BorderStroke(1.dp, customColors.border),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = stringResource(R.string.doc_pdf_section_title),
        style = MaterialTheme.typography.titleSmall,
        color = customColors.primaryText,
      )

      if (hasPdf) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = customColors.background,
          border = BorderStroke(1.dp, customColors.border),
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .clickable(onClick = onOpenFullscreenPdf)
              .testTag("doc_detail_pdf_card"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Outlined.PictureAsPdf,
              contentDescription = null,
              tint = customColors.primaryButton,
              modifier = Modifier.size(26.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = pdfFileName.ifBlank { "documento.pdf" },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = customColors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val sub =
                when {
                  pageCount > 1 ->
                    stringResource(
                      R.string.doc_detail_pdf_pages,
                      pageCount,
                      stringResource(R.string.doc_pdf_attached_label),
                    )
                  pageCount == 1 ->
                    stringResource(
                      R.string.doc_detail_pdf_single_page,
                      stringResource(R.string.doc_pdf_attached_label),
                    )
                  else -> stringResource(R.string.doc_pdf_attached_label)
                }
              Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = customColors.secondaryText,
              )
            }
            Icon(
              imageVector = Icons.Outlined.OpenInFull,
              contentDescription = stringResource(R.string.doc_detail_open_pdf),
              tint = customColors.icon,
              modifier = Modifier.size(18.dp),
            )
          }
        }

        VaultPrimaryButton(
          text = stringResource(R.string.doc_detail_open_pdf),
          onClick = onOpenFullscreenPdf,
          icon = Icons.Outlined.OpenInFull,
          modifier = Modifier.testTag("doc_detail_open_pdf_btn"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onReplacePdfClick,
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 10.dp),
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.weight(1f).height(48.dp).testTag("doc_detail_pdf_replace_btn"),
        ) {
          Icon(
            imageVector = Icons.Outlined.UploadFile,
            contentDescription = null,
            tint = customColors.icon,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text =
              stringResource(
                if (hasPdf) R.string.doc_action_replace else R.string.doc_action_pick_pdf
              ),
            color = customColors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (hasPdf) {
          IconButton(
            onClick = onRemovePdfClick,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("doc_detail_pdf_remove_btn"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = stringResource(R.string.doc_action_remove),
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    }
  }
}
