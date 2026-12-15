package com.example.ui.screens.wallet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.QrCodeScanner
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.wallet.DecodedWalletCode
import com.example.data.wallet.WalletCodeRenderer
import com.example.data.wallet.WalletCodeValidationResult
import com.example.model.WalletCategory
import com.example.model.WalletCodeFormat
import com.example.ui.components.VaultPrimaryButton
import com.example.ui.components.VaultSubScreenTopBar
import com.example.ui.components.rememberSafeImagePickerLauncher
import com.example.ui.components.wallet.WalletCameraScannerDialog
import com.example.ui.components.wallet.WalletCodeGraphicPlate
import com.example.ui.components.wallet.WalletScanTargetMode
import com.example.ui.components.wallet.WalletStoreLogoBadge
import com.example.ui.components.wallet.walletCategoryIcon
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.AddEditWalletCardUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditWalletCardScreen(
  uiState: AddEditWalletCardUiState,
  onStoreNameChange: (String) -> Unit,
  onCardNameChange: (String) -> Unit,
  onCategorySelected: (WalletCategory) -> Unit,
  onCardNumberChange: (String) -> Unit,
  onBarcodeValueChange: (String) -> Unit,
  onBarcodeFormatSelected: (WalletCodeFormat) -> Unit,
  onQrCodeValueChange: (String) -> Unit,
  onNotesChange: (String) -> Unit,
  onFavoriteToggle: () -> Unit,
  onCodeScannedFromCamera: (DecodedWalletCode) -> Unit,
  onLogoImagePicked: (android.net.Uri) -> Unit,
  onRemoveLogo: () -> Unit,
  onImportCodeFromImage: (android.net.Uri, Boolean?) -> Unit,
  onConsumeFeedbackMessage: () -> Unit,
  onSaveClick: () -> Unit,
  onBack: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val snackbarHostState = remember { SnackbarHostState() }
  var scannerTargetMode by remember { mutableStateOf<WalletScanTargetMode?>(null) }

  val logoPickerLauncher =
    rememberSafeImagePickerLauncher(
      onImagePicked = onLogoImagePicked,
    )
  val barcodeImagePickerLauncher =
    rememberSafeImagePickerLauncher(
      onImagePicked = { uri -> onImportCodeFromImage(uri, false) },
    )
  val qrImagePickerLauncher =
    rememberSafeImagePickerLauncher(
      onImagePicked = { uri -> onImportCodeFromImage(uri, true) },
    )

  val resolvedFeedback = uiState.feedbackMessageRes?.let { stringResource(it) }
  LaunchedEffect(resolvedFeedback) {
    if (!resolvedFeedback.isNullOrBlank()) {
      snackbarHostState.currentSnackbarData?.dismiss()
      snackbarHostState.showSnackbar(resolvedFeedback)
      onConsumeFeedbackMessage()
    }
  }

  val fieldColors =
    OutlinedTextFieldDefaults.colors(
      focusedBorderColor = customColors.primaryButton,
      unfocusedBorderColor = customColors.border,
      focusedTextColor = customColors.primaryText,
      unfocusedTextColor = customColors.primaryText,
      focusedLabelColor = customColors.primaryText,
      unfocusedLabelColor = customColors.secondaryText,
      cursorColor = customColors.primaryButton,
    )

  Scaffold(
    containerColor = customColors.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      VaultSubScreenTopBar(
        title =
          stringResource(
            if (uiState.isEditMode) R.string.wallet_edit_title else R.string.wallet_add_title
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
      val detailsAndLogoPane: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (uiState.isDecodingImage) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = stringResource(R.string.wallet_decoding_image),
              style = MaterialTheme.typography.labelMedium,
              color = customColors.secondaryText,
            )
            LinearProgressIndicator(
              modifier = Modifier.fillMaxWidth(),
              color = customColors.primaryButton,
            )
          }
        }

        // General details card
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            OutlinedTextField(
              value = uiState.storeName,
              onValueChange = onStoreNameChange,
              label = { Text(stringResource(R.string.wallet_store_name_label)) },
              placeholder = { Text(stringResource(R.string.wallet_store_name_placeholder)) },
              singleLine = true,
              isError = uiState.storeNameError,
              supportingText =
                if (uiState.storeNameError) {
                  { Text(stringResource(R.string.wallet_store_name_error)) }
                } else null,
              keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
              shape = RoundedCornerShape(12.dp),
              colors = fieldColors,
              modifier = Modifier.fillMaxWidth().testTag("wallet_store_input"),
            )

            OutlinedTextField(
              value = uiState.cardName,
              onValueChange = onCardNameChange,
              label = { Text(stringResource(R.string.wallet_card_name_label)) },
              placeholder = { Text(stringResource(R.string.wallet_card_name_placeholder)) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
              shape = RoundedCornerShape(12.dp),
              colors = fieldColors,
              modifier = Modifier.fillMaxWidth().testTag("wallet_card_name_input"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = stringResource(R.string.wallet_category_label),
                style = MaterialTheme.typography.labelLarge,
                color = customColors.primaryText,
              )
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                WalletCategory.entries.forEach { category ->
                  val isSelected = uiState.category == category
                  FilterChip(
                    selected = isSelected,
                    onClick = { onCategorySelected(category) },
                    leadingIcon = {
                      Icon(
                        imageVector = walletCategoryIcon(category),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                    },
                    label = { Text(category.italianName) },
                    shape = RoundedCornerShape(10.dp),
                    colors =
                      FilterChipDefaults.filterChipColors(
                        containerColor = customColors.background,
                        labelColor = customColors.primaryText,
                        iconColor = customColors.icon,
                        selectedContainerColor = customColors.selectedButton,
                        selectedLabelColor = customColors.selectedButtonText,
                        selectedLeadingIconColor = customColors.selectedButtonText,
                      ),
                    border =
                      FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = customColors.border,
                        selectedBorderColor = customColors.primaryButton,
                      ),
                    modifier = Modifier.testTag("wallet_category_${category.name.lowercase()}"),
                  )
                }
              }
            }

            OutlinedTextField(
              value = uiState.cardNumber,
              onValueChange = onCardNumberChange,
              label = { Text(stringResource(R.string.wallet_card_number_label)) },
              placeholder = { Text(stringResource(R.string.wallet_card_number_placeholder)) },
              singleLine = true,
              textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
              shape = RoundedCornerShape(12.dp),
              colors = fieldColors,
              modifier = Modifier.fillMaxWidth().testTag("wallet_card_number_input"),
            )
          }
        }

        // Logo section
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            WalletStoreLogoBadge(
              storeName = uiState.storeName.ifBlank { stringResource(R.string.wallet_title) },
              category = uiState.category,
              customLogoPath = uiState.customLogoPath,
              size = 56.dp,
              cornerRadius = 14.dp,
            )

            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = stringResource(R.string.wallet_logo_section_title),
                style = MaterialTheme.typography.titleSmall,
                color = customColors.primaryText,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                  onClick = logoPickerLauncher,
                  shape = RoundedCornerShape(10.dp),
                  contentPadding = PaddingValues(horizontal = 10.dp),
                  border = BorderStroke(1.dp, customColors.border),
                  modifier = Modifier.heightIn(min = 48.dp).testTag("wallet_logo_pick_button"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Image,
                    contentDescription = null,
                    tint = customColors.icon,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text =
                      stringResource(
                        if (uiState.customLogoPath.isNotBlank()) R.string.wallet_logo_replace
                        else R.string.wallet_logo_choose
                      ),
                    color = customColors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                if (uiState.customLogoPath.isNotBlank()) {
                  OutlinedButton(
                    onClick = onRemoveLogo,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, customColors.border),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("wallet_logo_remove_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.DeleteOutline,
                      contentDescription = stringResource(R.string.wallet_logo_remove),
                      tint = MaterialTheme.colorScheme.error,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        }
        }
      }

      val codesPane: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Barcode (1D / PDF417) Section
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = stringResource(R.string.wallet_barcode_section_title),
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              color = customColors.primaryText,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = { scannerTargetMode = WalletScanTargetMode.BARCODE_1D_OR_PDF417 },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                border = BorderStroke(1.dp, customColors.border),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wallet_barcode_scan_btn"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.QrCodeScanner,
                  contentDescription = null,
                  tint = customColors.icon,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.wallet_action_scan_camera),
                  color = customColors.primaryText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              OutlinedButton(
                onClick = barcodeImagePickerLauncher,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                border = BorderStroke(1.dp, customColors.border),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wallet_barcode_import_btn"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Image,
                  contentDescription = null,
                  tint = customColors.icon,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.wallet_action_import_image),
                  color = customColors.primaryText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            OutlinedTextField(
              value = uiState.barcodeValue,
              onValueChange = onBarcodeValueChange,
              label = { Text(stringResource(R.string.wallet_barcode_value_label)) },
              placeholder = { Text(stringResource(R.string.wallet_barcode_value_placeholder)) },
              singleLine = true,
              isError = uiState.barcodeErrorRes != null,
              supportingText =
                uiState.barcodeErrorRes?.let { errRes ->
                  { Text(stringResource(errRes)) }
                },
              trailingIcon =
                if (uiState.barcodeValue.isNotEmpty()) {
                  {
                    IconButton(onClick = { onBarcodeValueChange("") }) {
                      Icon(
                        imageVector = Icons.Outlined.Clear,
                        contentDescription = stringResource(R.string.cd_search_clear),
                        tint = customColors.icon,
                      )
                    }
                  }
                } else null,
              textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
              shape = RoundedCornerShape(12.dp),
              colors = fieldColors,
              modifier = Modifier.fillMaxWidth().testTag("wallet_barcode_input"),
            )

            Text(
              text = stringResource(R.string.wallet_barcode_format_label),
              style = MaterialTheme.typography.labelMedium,
              color = customColors.secondaryText,
            )

            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              WalletCodeFormat.entries
                .filter { it != WalletCodeFormat.QR_CODE }
                .forEach { format ->
                  val selected = uiState.barcodeFormat == format
                  FilterChip(
                    selected = selected,
                    onClick = { onBarcodeFormatSelected(format) },
                    label = { Text(format.displayName) },
                    shape = RoundedCornerShape(10.dp),
                    colors =
                      FilterChipDefaults.filterChipColors(
                        containerColor = customColors.background,
                        labelColor = customColors.primaryText,
                        selectedContainerColor = customColors.selectedButton,
                        selectedLabelColor = customColors.selectedButtonText,
                      ),
                    border =
                      FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = customColors.border,
                        selectedBorderColor = customColors.primaryButton,
                      ),
                    modifier = Modifier.testTag("wallet_format_${format.name.lowercase()}"),
                  )
                }
            }

            if (
              uiState.barcodeValue.isNotEmpty() &&
                WalletCodeRenderer.validateCode(uiState.barcodeValue, uiState.barcodeFormat) ==
                  WalletCodeValidationResult.Valid
            ) {
              WalletCodeGraphicPlate(
                value = uiState.barcodeValue,
                format = uiState.barcodeFormat,
              )
            }
          }
        }

        // QR Code Section
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = stringResource(R.string.wallet_qr_section_title),
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              color = customColors.primaryText,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = { scannerTargetMode = WalletScanTargetMode.QR_ONLY },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                border = BorderStroke(1.dp, customColors.border),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wallet_qr_scan_btn"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.QrCodeScanner,
                  contentDescription = null,
                  tint = customColors.icon,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.wallet_action_scan_camera),
                  color = customColors.primaryText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              OutlinedButton(
                onClick = qrImagePickerLauncher,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                border = BorderStroke(1.dp, customColors.border),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wallet_qr_import_btn"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Image,
                  contentDescription = null,
                  tint = customColors.icon,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.wallet_action_import_image),
                  color = customColors.primaryText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            OutlinedTextField(
              value = uiState.qrCodeValue,
              onValueChange = onQrCodeValueChange,
              label = { Text(stringResource(R.string.wallet_qr_value_label)) },
              placeholder = { Text(stringResource(R.string.wallet_qr_value_placeholder)) },
              maxLines = 3,
              trailingIcon =
                if (uiState.qrCodeValue.isNotEmpty()) {
                  {
                    IconButton(onClick = { onQrCodeValueChange("") }) {
                      Icon(
                        imageVector = Icons.Outlined.Clear,
                        contentDescription = stringResource(R.string.cd_search_clear),
                        tint = customColors.icon,
                      )
                    }
                  }
                } else null,
              textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
              shape = RoundedCornerShape(12.dp),
              colors = fieldColors,
              modifier = Modifier.fillMaxWidth().testTag("wallet_qr_input"),
            )

            if (uiState.qrCodeValue.isNotEmpty()) {
              WalletCodeGraphicPlate(
                value = uiState.qrCodeValue,
                format = WalletCodeFormat.QR_CODE,
              )
            }
          }
        }
        }
      }

      val notesAndSavePane: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Notes & Favorite Section
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            OutlinedTextField(
              value = uiState.notes,
              onValueChange = onNotesChange,
              label = { Text(stringResource(R.string.wallet_notes_label)) },
              placeholder = { Text(stringResource(R.string.wallet_notes_placeholder)) },
              minLines = 2,
              maxLines = 4,
              keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
              shape = RoundedCornerShape(12.dp),
              colors = fieldColors,
              modifier = Modifier.fillMaxWidth().testTag("wallet_notes_input"),
            )

            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable(onClick = onFavoriteToggle)
                  .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.wallet_favorite_toggle_label),
                  style = MaterialTheme.typography.titleSmall,
                  color = customColors.primaryText,
                )
                Text(
                  text = stringResource(R.string.wallet_favorite_toggle_desc),
                  style = MaterialTheme.typography.bodySmall,
                  color = customColors.secondaryText,
                )
              }
              Spacer(modifier = Modifier.width(10.dp))
              Switch(
                checked = uiState.isFavorite,
                onCheckedChange = { onFavoriteToggle() },
                modifier = Modifier.testTag("wallet_favorite_switch"),
              )
            }
          }
        }

        VaultPrimaryButton(
          text =
            stringResource(
              if (uiState.isEditMode) R.string.wallet_update_card else R.string.wallet_save_card
            ),
          onClick = onSaveClick,
          enabled = !uiState.isSaving,
          modifier = Modifier.testTag("wallet_save_button"),
        )
        }
      }

      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
      ) {
        if (spec.useTwoColumnLayout) {
          Row(
            modifier =
              Modifier
                .fillMaxSize()
                .widthIn(max = spec.wideContentMaxWidth)
                .padding(horizontal = spec.horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
          ) {
            Column(
              modifier =
                Modifier
                  .weight(1f)
                  .fillMaxHeight()
                  .verticalScroll(rememberScrollState())
                  .navigationBarsPadding()
                  .padding(vertical = spec.verticalPadding),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              detailsAndLogoPane()
              notesAndSavePane()
            }
            Column(
              modifier =
                Modifier
                  .weight(1f)
                  .fillMaxHeight()
                  .verticalScroll(rememberScrollState())
                  .navigationBarsPadding()
                  .padding(vertical = spec.verticalPadding),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              codesPane()
            }
          }
        } else {
          Column(
            modifier =
              Modifier
                .fillMaxSize()
                .widthIn(max = spec.singleColumnMaxWidth)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = spec.horizontalPadding, vertical = spec.verticalPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            detailsAndLogoPane()
            codesPane()
            notesAndSavePane()
            Spacer(modifier = Modifier.height(10.dp))
          }
        }
      }
    }
  }

  scannerTargetMode?.let { mode ->
    WalletCameraScannerDialog(
      targetMode = mode,
      onCodeScanned = { decoded ->
        scannerTargetMode = null
        onCodeScannedFromCamera(decoded)
      },
      onDismiss = { scannerTargetMode = null },
    )
  }
}
