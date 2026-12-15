package com.example.ui.screens.documents

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.DocumentType
import com.example.ui.components.VaultPrimaryButton
import com.example.ui.components.VaultSubScreenTopBar
import com.example.ui.components.documents.DocumentCameraCaptureDialog
import com.example.ui.components.documents.DocumentDatePickerDialog
import com.example.ui.components.documents.documentTypeIcon
import com.example.ui.components.documents.formatItalianDate
import com.example.ui.components.documents.rememberSafePdfPickerLauncher
import com.example.ui.components.rememberSafeImagePickerLauncher
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.AddEditDocumentUiState
import kotlinx.coroutines.launch

private enum class DocumentCameraSide {
  FRONT,
  BACK,
}

private enum class DocumentDateTarget {
  ISSUE,
  EXPIRY,
}

@Composable
fun AddEditDocumentScreen(
  uiState: AddEditDocumentUiState,
  onNameChange: (String) -> Unit,
  onTypeSelected: (DocumentType) -> Unit,
  onCustomTypeNameChange: (String) -> Unit,
  onHolderNameChange: (String) -> Unit,
  onDocumentNumberChange: (String) -> Unit,
  onIssueDateSelected: (Long?) -> Unit,
  onExpiryDateSelected: (Long?) -> Unit,
  onAuthorityChange: (String) -> Unit,
  onNotesChange: (String) -> Unit,
  onCapturedFrontBytes: (ByteArray) -> Unit,
  onCapturedBackBytes: (ByteArray) -> Unit,
  onFrontImagePicked: (Uri) -> Unit,
  onBackImagePicked: (Uri) -> Unit,
  onRemoveFrontImage: () -> Unit,
  onRemoveBackImage: () -> Unit,
  onPdfPicked: (Uri) -> Unit,
  onRemovePdf: () -> Unit,
  onConsumeFeedbackError: () -> Unit,
  onSaveClick: () -> Unit,
  onBack: () -> Unit,
  onNotifyOneMonthBeforeChanged: (Boolean) -> Unit = {},
) {
  val customColors = VaultThemeColors.current
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val permissionDeniedMessage = stringResource(R.string.doc_notify_permission_denied)

  var cameraTarget by remember { mutableStateOf<DocumentCameraSide?>(null) }
  var dateTarget by remember { mutableStateOf<DocumentDateTarget?>(null) }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        onNotifyOneMonthBeforeChanged(true)
      } else {
        onNotifyOneMonthBeforeChanged(false)
        coroutineScope.launch {
          snackbarHostState.currentSnackbarData?.dismiss()
          snackbarHostState.showSnackbar(permissionDeniedMessage)
        }
      }
    }

  val launchFrontGallery = rememberSafeImagePickerLauncher(onImagePicked = onFrontImagePicked)
  val launchBackGallery = rememberSafeImagePickerLauncher(onImagePicked = onBackImagePicked)
  val launchPdfPicker = rememberSafePdfPickerLauncher(onPdfPicked = onPdfPicked)

  val errorMessage = uiState.feedbackErrorRes?.let { stringResource(it) }
  LaunchedEffect(uiState.feedbackErrorRes) {
    if (errorMessage != null) {
      snackbarHostState.showSnackbar(errorMessage)
      onConsumeFeedbackError()
    }
  }

  val fieldColors =
    OutlinedTextFieldDefaults.colors(
      focusedBorderColor = customColors.primaryButton,
      unfocusedBorderColor = customColors.border,
      focusedTextColor = customColors.primaryText,
      unfocusedTextColor = customColors.primaryText,
      focusedLabelColor = customColors.primaryButton,
      unfocusedLabelColor = customColors.secondaryText,
      cursorColor = customColors.primaryButton,
      focusedContainerColor = customColors.surface,
      unfocusedContainerColor = customColors.surface,
    )

  Scaffold(
    containerColor = customColors.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      VaultSubScreenTopBar(
        title =
          stringResource(
            if (uiState.isEditMode) R.string.doc_edit_title else R.string.doc_add_title
          ),
        onBack = onBack,
      )
    },
  ) { innerPadding ->
    VaultAdaptiveContainer(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .imePadding()
          .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
    ) { spec ->
      val fieldsPane: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(spec.sectionSpacing)) {
          // Document Type Chips
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = stringResource(R.string.doc_type_label),
              style = MaterialTheme.typography.titleSmall,
              color = customColors.primaryText,
            )
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              DocumentType.entries.forEach { docType ->
                val selected = uiState.type == docType
                FilterChip(
                  selected = selected,
                  onClick = { onTypeSelected(docType) },
                  leadingIcon = {
                    Icon(
                      imageVector = documentTypeIcon(docType),
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                  },
                  label = {
                    Text(
                      text = stringResource(docType.labelRes),
                      style = MaterialTheme.typography.labelMedium,
                    )
                  },
                  shape = RoundedCornerShape(10.dp),
                  colors =
                    FilterChipDefaults.filterChipColors(
                      containerColor = customColors.surface,
                      labelColor = customColors.primaryText,
                      iconColor = customColors.icon,
                      selectedContainerColor = customColors.selectedButton,
                      selectedLabelColor = customColors.selectedButtonText,
                      selectedLeadingIconColor = customColors.selectedButtonText,
                    ),
                  border =
                    FilterChipDefaults.filterChipBorder(
                      enabled = true,
                      selected = selected,
                      borderColor = customColors.border,
                      selectedBorderColor = customColors.primaryButton,
                    ),
                  modifier = Modifier.testTag("doc_type_chip_${docType.name.lowercase()}"),
                )
              }
            }
          }

          if (uiState.type == DocumentType.CUSTOM) {
            OutlinedTextField(
              value = uiState.customTypeName,
              onValueChange = onCustomTypeNameChange,
              label = { Text(stringResource(R.string.doc_custom_type_label)) },
              placeholder = { Text(stringResource(R.string.doc_custom_type_placeholder)) },
              isError = uiState.showCustomTypeError,
              supportingText =
                if (uiState.showCustomTypeError) {
                  { Text(stringResource(R.string.doc_custom_type_error)) }
                } else null,
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              colors = fieldColors,
              modifier = Modifier.fillMaxWidth().testTag("doc_custom_type_input"),
            )
          }

          OutlinedTextField(
            value = uiState.name,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.doc_name_label)) },
            placeholder = { Text(stringResource(R.string.doc_name_placeholder)) },
            isError = uiState.showNameError,
            supportingText =
              if (uiState.showNameError) {
                { Text(stringResource(R.string.doc_name_error)) }
              } else null,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("doc_name_input"),
          )

          OutlinedTextField(
            value = uiState.holderName,
            onValueChange = onHolderNameChange,
            label = { Text(stringResource(R.string.doc_holder_label)) },
            placeholder = { Text(stringResource(R.string.doc_holder_placeholder)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("doc_holder_input"),
          )

          OutlinedTextField(
            value = uiState.documentNumber,
            onValueChange = onDocumentNumberChange,
            label = { Text(stringResource(R.string.doc_number_label)) },
            placeholder = { Text(stringResource(R.string.doc_number_placeholder)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("doc_number_input"),
          )

          OutlinedTextField(
            value = uiState.issuingAuthority,
            onValueChange = onAuthorityChange,
            label = { Text(stringResource(R.string.doc_authority_label)) },
            placeholder = { Text(stringResource(R.string.doc_authority_placeholder)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("doc_authority_input"),
          )

          // Issue & Expiry Dates
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (spec.isUltraCompactWidth) 8.dp else 10.dp),
          ) {
            DocumentDateSelectorCard(
              label = stringResource(R.string.doc_issue_date_label),
              dateMillis = uiState.issueDateMillis,
              onClick = { dateTarget = DocumentDateTarget.ISSUE },
              onClear = { onIssueDateSelected(null) },
              modifier = Modifier.weight(1f).testTag("doc_issue_date_btn"),
            )
            DocumentDateSelectorCard(
              label = stringResource(R.string.doc_expiry_date_label),
              dateMillis = uiState.expiryDateMillis,
              onClick = { dateTarget = DocumentDateTarget.EXPIRY },
              onClear = { onExpiryDateSelected(null) },
              modifier = Modifier.weight(1f).testTag("doc_expiry_date_btn"),
            )
          }

          // 1-month-before renewal notification toggle
          val hasExpiryDate = uiState.expiryDateMillis != null
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = customColors.surface,
            border = BorderStroke(1.dp, customColors.border),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = null,
                tint = if (hasExpiryDate) customColors.icon else customColors.secondaryText,
                modifier = Modifier.size(22.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = stringResource(R.string.doc_notify_one_month_title),
                  style = MaterialTheme.typography.titleSmall,
                  color = if (hasExpiryDate) customColors.primaryText else customColors.secondaryText,
                )
                Text(
                  text =
                    stringResource(
                      if (hasExpiryDate) R.string.doc_notify_one_month_desc
                      else R.string.doc_notify_requires_expiry
                    ),
                  style = MaterialTheme.typography.bodySmall,
                  color = customColors.secondaryText,
                )
              }
              Spacer(modifier = Modifier.width(10.dp))
              Switch(
                checked = uiState.notifyOneMonthBefore && hasExpiryDate,
                enabled = hasExpiryDate,
                onCheckedChange = { enable ->
                  if (!enable) {
                    onNotifyOneMonthBeforeChanged(false)
                  } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted =
                      ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                      ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                      onNotifyOneMonthBeforeChanged(true)
                    } else {
                      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                  } else {
                    onNotifyOneMonthBeforeChanged(true)
                  }
                },
                modifier = Modifier.testTag("doc_notify_one_month_switch"),
              )
            }
          }
        }
      }

      val frontAttachmentSection: @Composable () -> Unit = {
        DocumentImageAttachmentCard(
          title = stringResource(R.string.doc_front_section_title),
          hasAttachment = uiState.frontImagePath.isNotBlank(),
          previewBitmap = uiState.frontPreviewBitmap,
          onCameraClick = { cameraTarget = DocumentCameraSide.FRONT },
          onGalleryClick = launchFrontGallery,
          onRemoveClick = onRemoveFrontImage,
          testTagPrefix = "doc_front",
        )
      }

      val backAttachmentSection: @Composable () -> Unit = {
        DocumentImageAttachmentCard(
          title = stringResource(R.string.doc_back_section_title),
          hasAttachment = uiState.backImagePath.isNotBlank(),
          previewBitmap = uiState.backPreviewBitmap,
          onCameraClick = { cameraTarget = DocumentCameraSide.BACK },
          onGalleryClick = launchBackGallery,
          onRemoveClick = onRemoveBackImage,
          testTagPrefix = "doc_back",
        )
      }

      val pdfAttachmentSection: @Composable () -> Unit = {
        DocumentPdfAttachmentCard(
          hasPdf = uiState.pdfPath.isNotBlank(),
          pdfFileName = uiState.pdfFileName,
          onPickPdfClick = launchPdfPicker,
          onRemoveClick = onRemovePdf,
        )
      }

      val notesAndSaveSection: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(spec.sectionSpacing)) {
          OutlinedTextField(
            value = uiState.notes,
            onValueChange = onNotesChange,
            label = { Text(stringResource(R.string.doc_notes_label)) },
            placeholder = { Text(stringResource(R.string.doc_notes_placeholder)) },
            minLines = 3,
            maxLines = 5,
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("doc_notes_input"),
          )

          VaultPrimaryButton(
            text =
              stringResource(
                if (uiState.isEditMode) R.string.doc_update_button else R.string.doc_save_button
              ),
            onClick = onSaveClick,
            enabled = !uiState.isSaving && !uiState.isBusyAttachment,
            modifier = Modifier.testTag("doc_save_button"),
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
            if (uiState.isBusyAttachment) {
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
                modifier = Modifier.weight(1.05f),
                verticalArrangement = Arrangement.spacedBy(spec.sectionSpacing),
              ) {
                fieldsPane()
                notesAndSaveSection()
              }
              Column(
                modifier = Modifier.weight(0.95f),
                verticalArrangement = Arrangement.spacedBy(spec.sectionSpacing),
              ) {
                frontAttachmentSection()
                backAttachmentSection()
                pdfAttachmentSection()
              }
            }
            Spacer(modifier = Modifier.height(16.dp))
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
            if (uiState.isBusyAttachment) {
              LinearProgressIndicator(
                color = customColors.primaryButton,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
              )
            }
            fieldsPane()
            frontAttachmentSection()
            backAttachmentSection()
            pdfAttachmentSection()
            notesAndSaveSection()
            Spacer(modifier = Modifier.height(16.dp))
          }
        }
      }
    }
  }

  cameraTarget?.let { side ->
    DocumentCameraCaptureDialog(
      title =
        stringResource(
          if (side == DocumentCameraSide.FRONT) R.string.doc_camera_front_title
          else R.string.doc_camera_back_title
        ),
      onPhotoCaptured = { bytes ->
        cameraTarget = null
        if (side == DocumentCameraSide.FRONT) {
          onCapturedFrontBytes(bytes)
        } else {
          onCapturedBackBytes(bytes)
        }
      },
      onDismiss = { cameraTarget = null },
    )
  }

  dateTarget?.let { target ->
    DocumentDatePickerDialog(
      initialMillis =
        if (target == DocumentDateTarget.ISSUE) uiState.issueDateMillis
        else uiState.expiryDateMillis,
      onDateSelected = { millis ->
        if (target == DocumentDateTarget.ISSUE) {
          onIssueDateSelected(millis)
        } else {
          onExpiryDateSelected(millis)
        }
      },
      onDismiss = { dateTarget = null },
    )
  }
}

@Composable
private fun DocumentDateSelectorCard(
  label: String,
  dateMillis: Long?,
  onClick: () -> Unit,
  onClear: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val customColors = VaultThemeColors.current
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = customColors.surface,
    border = BorderStroke(1.dp, customColors.border),
    modifier = modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Outlined.CalendarMonth,
        contentDescription = null,
        tint = customColors.icon,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = customColors.secondaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = dateMillis?.let(::formatItalianDate) ?: stringResource(R.string.doc_date_not_set),
          style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
          color = if (dateMillis != null) customColors.primaryText else customColors.secondaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (dateMillis != null) {
        IconButton(
          onClick = onClear,
          modifier = Modifier.minimumInteractiveComponentSize(),
        ) {
          Icon(
            imageVector = Icons.Outlined.Close,
            contentDescription = stringResource(R.string.doc_date_clear),
            tint = customColors.secondaryText,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun DocumentImageAttachmentCard(
  title: String,
  hasAttachment: Boolean,
  previewBitmap: ImageBitmap?,
  onCameraClick: () -> Unit,
  onGalleryClick: () -> Unit,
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
        if (hasAttachment) {
          Text(
            text = stringResource(R.string.doc_image_encrypted_ready),
            style = MaterialTheme.typography.labelSmall,
            color = customColors.secondary,
          )
        }
      }

      if (previewBitmap != null) {
        Image(
          bitmap = previewBitmap,
          contentDescription = title,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier
              .fillMaxWidth()
              .height(156.dp)
              .clip(RoundedCornerShape(10.dp)),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onCameraClick,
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
          onClick = onGalleryClick,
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

        if (hasAttachment) {
          IconButton(
            onClick = onRemoveClick,
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .testTag("${testTagPrefix}_remove_btn"),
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
private fun DocumentPdfAttachmentCard(
  hasPdf: Boolean,
  pdfFileName: String,
  onPickPdfClick: () -> Unit,
  onRemoveClick: () -> Unit,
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
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Outlined.PictureAsPdf,
              contentDescription = null,
              tint = customColors.primaryButton,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = pdfFileName.ifBlank { "documento.pdf" },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = customColors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = stringResource(R.string.doc_pdf_attached_label),
                style = MaterialTheme.typography.labelSmall,
                color = customColors.secondaryText,
              )
            }
            IconButton(
              onClick = onRemoveClick,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("doc_pdf_remove_btn"),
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

      OutlinedButton(
        onClick = onPickPdfClick,
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 10.dp),
        border = BorderStroke(1.dp, customColors.border),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("doc_pdf_pick_btn"),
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
    }
  }
}
