package com.example.ui.screens.wallet

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.security.VaultClipboardHelper
import com.example.model.WalletCard
import com.example.model.WalletCodeFormat
import com.example.model.WalletDisplayCodePreference
import com.example.ui.components.VaultPrimaryButton
import com.example.ui.components.VaultScreenSecurity
import com.example.ui.components.VaultSubScreenTopBar
import com.example.ui.components.wallet.WalletCodeGraphicPlate
import com.example.ui.components.wallet.WalletStoreLogoBadge
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.WalletCardDetailUiState
import kotlinx.coroutines.launch

@Composable
fun WalletCardDetailScreen(
  uiState: WalletCardDetailUiState,
  onBack: () -> Unit,
  onEditClick: () -> Unit,
  onToggleFavorite: () -> Unit,
  onSelectDisplayMode: (WalletDisplayCodePreference) -> Unit,
  onOpenFullscreen: () -> Unit,
  onDismissFullscreen: () -> Unit,
  onOpenDeleteDialog: () -> Unit,
  onDismissDeleteDialog: () -> Unit,
  onConfirmDelete: () -> Unit,
  clipboardAutoClearEnabled: Boolean = true,
) {
  val customColors = VaultThemeColors.current
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val coroutineScope = rememberCoroutineScope()
  val copiedNumberText = stringResource(R.string.wallet_detail_copied_number)
  val copiedCodeText = stringResource(R.string.wallet_detail_copied_code)

  val loadedState = uiState as? WalletCardDetailUiState.Loaded

  Scaffold(
    containerColor = customColors.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      VaultSubScreenTopBar(
        title = loadedState?.card?.storeName ?: stringResource(R.string.wallet_detail_title),
        onBack = onBack,
        actions = {
          if (loadedState != null) {
            IconButton(
              onClick = onToggleFavorite,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("wallet_detail_fav_btn"),
            ) {
              Icon(
                imageVector =
                  if (loadedState.card.isFavorite) Icons.Rounded.Star
                  else Icons.Outlined.StarOutline,
                contentDescription = stringResource(R.string.wallet_cd_favorite),
                tint = customColors.icon,
              )
            }
            IconButton(
              onClick = onEditClick,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("wallet_detail_edit_btn"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = stringResource(R.string.wallet_detail_edit_button),
                tint = customColors.icon,
              )
            }
          }
        },
      )
    },
  ) { innerPadding ->
    VaultAdaptiveContainer(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
    ) { spec ->
      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
      ) {
        when (uiState) {
          WalletCardDetailUiState.Loading -> Unit
          WalletCardDetailUiState.NotFound -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              Text(
                text = stringResource(R.string.wallet_detail_not_found),
                style = MaterialTheme.typography.titleMedium,
                color = customColors.secondaryText,
              )
            }
          }
          is WalletCardDetailUiState.Loaded -> {
            val card = uiState.card
            val mode = uiState.selectedDisplayMode

            val infoAndActionsPane: @Composable () -> Unit = {
              Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Card Identity Header
                Surface(
              shape = RoundedCornerShape(16.dp),
              color = customColors.surface,
              border = BorderStroke(1.dp, customColors.border),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                WalletStoreLogoBadge(
                  storeName = card.storeName,
                  category = card.category,
                  customLogoPath = card.logoPath,
                  size = 60.dp,
                  cornerRadius = 15.dp,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(
                    text = card.storeName,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = customColors.primaryText,
                  )
                  if (card.cardName.isNotBlank()) {
                    Text(
                      text = card.cardName,
                      style = MaterialTheme.typography.bodyMedium,
                      color = customColors.secondaryText,
                    )
                  }
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = customColors.background,
                    border = BorderStroke(0.8.dp, customColors.border),
                  ) {
                    Text(
                      text = card.category.italianName,
                      style = MaterialTheme.typography.labelSmall,
                      color = customColors.secondaryText,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                }
              }
            }

            // Card Number Row
            if (card.cardNumber.isNotBlank()) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = customColors.surface,
                border = BorderStroke(1.dp, customColors.border),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clickable {
                        VaultClipboardHelper.copySensitive(
                          context = context,
                          label = "card_number",
                          text = card.cardNumber,
                          autoClearEnabled = clipboardAutoClearEnabled,
                        )
                        coroutineScope.launch {
                          snackbarHostState.currentSnackbarData?.dismiss()
                          snackbarHostState.showSnackbar(copiedNumberText)
                        }
                      }
                      .padding(horizontal = 16.dp, vertical = 14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                      text = stringResource(R.string.wallet_card_number_label),
                      style = MaterialTheme.typography.labelMedium,
                      color = customColors.secondaryText,
                    )
                    Text(
                      text = card.cardNumber,
                      style =
                        MaterialTheme.typography.titleMedium.copy(
                          fontFamily = FontFamily.Monospace,
                          fontWeight = FontWeight.Medium,
                        ),
                      color = customColors.primaryText,
                    )
                  }
                  Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = stringResource(R.string.wallet_detail_copy_number),
                    tint = customColors.icon,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            }

            // Personal Notes
            if (card.notes.isNotBlank()) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = customColors.surface,
                border = BorderStroke(1.dp, customColors.border),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                  verticalAlignment = Alignment.Top,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Notes,
                    contentDescription = null,
                    tint = customColors.icon,
                    modifier = Modifier.size(20.dp),
                  )
                  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                      text = stringResource(R.string.wallet_notes_label),
                      style = MaterialTheme.typography.labelMedium,
                      color = customColors.secondaryText,
                    )
                    Text(
                      text = card.notes,
                      style = MaterialTheme.typography.bodyMedium,
                      color = customColors.primaryText,
                    )
                  }
                }
              }
            }

            // Bottom Edit / Delete row
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = onEditClick,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                border = BorderStroke(1.dp, customColors.border),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wallet_bottom_edit_btn"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Edit,
                  contentDescription = null,
                  tint = customColors.icon,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.wallet_detail_edit_button),
                  color = customColors.primaryText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              OutlinedButton(
                onClick = onOpenDeleteDialog,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wallet_bottom_delete_btn"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.DeleteOutline,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(R.string.wallet_detail_delete_button),
                  color = MaterialTheme.colorScheme.error,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
              }
            }

            val codesPane: @Composable () -> Unit = {
              // Scannable Codes Display Section
            if (card.hasAnyCode) {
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
                  if (card.hasBarcode && card.hasQrCode) {
                    DisplayModeSelectorRow(
                      selectedMode = mode,
                      onSelectMode = onSelectDisplayMode,
                    )
                  }

                  val showBarcode =
                    card.hasBarcode &&
                      (mode == WalletDisplayCodePreference.BARCODE ||
                        mode == WalletDisplayCodePreference.BOTH ||
                        !card.hasQrCode)
                  val showQr =
                    card.hasQrCode &&
                      (mode == WalletDisplayCodePreference.QR_CODE ||
                        mode == WalletDisplayCodePreference.BOTH ||
                        !card.hasBarcode)

                  if (showBarcode) {
                    WalletCodeGraphicPlate(
                      value = card.barcodeValue,
                      format = card.barcodeFormat,
                      modifier =
                        Modifier
                          .clickable {
                            VaultClipboardHelper.copySensitive(
                              context = context,
                              label = "barcode",
                              text = card.barcodeValue,
                              autoClearEnabled = clipboardAutoClearEnabled,
                            )
                            coroutineScope.launch {
                              snackbarHostState.currentSnackbarData?.dismiss()
                              snackbarHostState.showSnackbar(copiedCodeText)
                            }
                          }
                          .testTag("wallet_detail_barcode_plate"),
                    )
                  }

                  if (showQr) {
                    WalletCodeGraphicPlate(
                      value = card.qrCodeValue,
                      format = WalletCodeFormat.QR_CODE,
                      modifier =
                        Modifier
                          .clickable {
                            VaultClipboardHelper.copySensitive(
                              context = context,
                              label = "qr_code",
                              text = card.qrCodeValue,
                              autoClearEnabled = clipboardAutoClearEnabled,
                            )
                            coroutineScope.launch {
                              snackbarHostState.currentSnackbarData?.dismiss()
                              snackbarHostState.showSnackbar(copiedCodeText)
                            }
                          }
                          .testTag("wallet_detail_qr_plate"),
                    )
                  }

                  VaultPrimaryButton(
                    text = stringResource(R.string.wallet_detail_fullscreen_button),
                    onClick = onOpenFullscreen,
                    icon = Icons.Outlined.Fullscreen,
                    modifier = Modifier.testTag("wallet_fullscreen_button"),
                  )
                }
              }
            } else {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = customColors.surface,
                border = BorderStroke(1.dp, customColors.border),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = stringResource(R.string.wallet_detail_no_codes),
                  style = MaterialTheme.typography.bodyMedium,
                  color = customColors.secondaryText,
                  modifier = Modifier.padding(16.dp),
                )
              }
            }
            }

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
                      .weight(0.95f)
                      .fillMaxHeight()
                      .verticalScroll(rememberScrollState())
                      .navigationBarsPadding()
                      .padding(vertical = spec.verticalPadding),
                ) {
                  infoAndActionsPane()
                }
                Column(
                  modifier =
                    Modifier
                      .weight(1.05f)
                      .fillMaxHeight()
                      .verticalScroll(rememberScrollState())
                      .navigationBarsPadding()
                      .padding(vertical = spec.verticalPadding),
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
                codesPane()
                infoAndActionsPane()
                Spacer(modifier = Modifier.height(10.dp))
              }
            }

          if (uiState.showDeleteDialog) {
            AlertDialog(
              onDismissRequest = onDismissDeleteDialog,
              properties = DialogProperties(securePolicy = VaultScreenSecurity.dialogSecurePolicy),
              title = { Text(stringResource(R.string.wallet_delete_dialog_title)) },
              text = { Text(stringResource(R.string.wallet_delete_dialog_body, card.storeName)) },
              confirmButton = {
                TextButton(
                  onClick = onConfirmDelete,
                  modifier = Modifier.testTag("wallet_confirm_delete_btn"),
                ) {
                  Text(
                    text = stringResource(R.string.wallet_detail_delete_button),
                    color = MaterialTheme.colorScheme.error,
                  )
                }
              },
              dismissButton = {
                TextButton(onClick = onDismissDeleteDialog) {
                  Text(stringResource(R.string.add_cancel_button))
                }
              },
            )
          }

          if (uiState.isFullscreenScanner) {
            WalletFullscreenCodeDialog(
              card = card,
              selectedMode = mode,
              onSelectMode = onSelectDisplayMode,
              onDismiss = onDismissFullscreen,
            )
          }
        }
      }
      }
    }
  }
}

@Composable
private fun DisplayModeSelectorRow(
  selectedMode: WalletDisplayCodePreference,
  onSelectMode: (WalletDisplayCodePreference) -> Unit,
  lightModeSurface: Boolean = false,
) {
  val customColors = VaultThemeColors.current
  val options =
    listOf(
      WalletDisplayCodePreference.BARCODE to R.string.wallet_detail_display_barcode,
      WalletDisplayCodePreference.QR_CODE to R.string.wallet_detail_display_qr,
      WalletDisplayCodePreference.BOTH to R.string.wallet_detail_display_both,
    )
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    options.forEach { (pref, labelRes) ->
      val selected = selectedMode == pref
      FilterChip(
        selected = selected,
        onClick = { onSelectMode(pref) },
        label = {
          Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
          )
        },
        shape = RoundedCornerShape(10.dp),
        colors =
          if (lightModeSurface) {
            FilterChipDefaults.filterChipColors(
              containerColor = Color(0xFFF1F5F9),
              labelColor = Color(0xFF0F172A),
              selectedContainerColor = Color(0xFF0F172A),
              selectedLabelColor = Color.White,
            )
          } else {
            FilterChipDefaults.filterChipColors(
              containerColor = customColors.background,
              labelColor = customColors.primaryText,
              selectedContainerColor = customColors.selectedButton,
              selectedLabelColor = customColors.selectedButtonText,
            )
          },
        border =
          FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = if (lightModeSurface) Color(0xFFCBD5E1) else customColors.border,
            selectedBorderColor = if (lightModeSurface) Color(0xFF0F172A) else customColors.primaryButton,
          ),
        modifier = Modifier.weight(1f).testTag("wallet_display_mode_${pref.name.lowercase()}"),
      )
    }
  }
}

@Composable
private fun WalletFullscreenCodeDialog(
  card: WalletCard,
  selectedMode: WalletDisplayCodePreference,
  onSelectMode: (WalletDisplayCodePreference) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  DisposableEffect(context) {
    val window = context.findActivity()?.window
    val originalBrightness = window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    if (window != null) {
      val lp = window.attributes
      lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
      window.attributes = lp
    }
    onDispose {
      if (window != null) {
        val lp = window.attributes
        lp.screenBrightness = originalBrightness
        window.attributes = lp
      }
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
        securePolicy = VaultScreenSecurity.dialogSecurePolicy,
      ),
  ) {
    Surface(
      color = Color.White,
      modifier = Modifier.fillMaxSize().testTag("wallet_fullscreen_dialog"),
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = card.storeName,
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = Color(0xFF0F172A),
            )
            if (card.cardName.isNotBlank()) {
              Text(
                text = card.cardName,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF475569),
              )
            }
          }

          IconButton(
            onClick = onDismiss,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("wallet_fullscreen_close_btn"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Close,
              contentDescription = stringResource(R.string.wallet_fullscreen_close),
              tint = Color(0xFF0F172A),
            )
          }
        }

        Column(
          modifier =
            Modifier
              .weight(1f)
              .fillMaxWidth()
              .widthIn(max = 560.dp)
              .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.Center,
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          if (card.hasBarcode && card.hasQrCode) {
            DisplayModeSelectorRow(
              selectedMode = selectedMode,
              onSelectMode = onSelectMode,
              lightModeSurface = true,
            )
            Spacer(modifier = Modifier.height(16.dp))
          }

          val showBarcode =
            card.hasBarcode &&
              (selectedMode == WalletDisplayCodePreference.BARCODE ||
                selectedMode == WalletDisplayCodePreference.BOTH ||
                !card.hasQrCode)
          val showQr =
            card.hasQrCode &&
              (selectedMode == WalletDisplayCodePreference.QR_CODE ||
                selectedMode == WalletDisplayCodePreference.BOTH ||
                !card.hasBarcode)

          if (showBarcode) {
            WalletCodeGraphicPlate(
              value = card.barcodeValue,
              format = card.barcodeFormat,
              isFullscreen = true,
            )
          }
          if (showBarcode && showQr) {
            Spacer(modifier = Modifier.height(16.dp))
          }
          if (showQr) {
            WalletCodeGraphicPlate(
              value = card.qrCodeValue,
              format = WalletCodeFormat.QR_CODE,
              isFullscreen = true,
            )
          }

          if (card.cardNumber.isNotBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
              text = card.cardNumber,
              style =
                MaterialTheme.typography.titleMedium.copy(
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.SemiBold,
                ),
              color = Color(0xFF0F172A),
              textAlign = TextAlign.Center,
            )
          }
        }

        Text(
          text = stringResource(R.string.wallet_fullscreen_hint),
          style = MaterialTheme.typography.bodySmall,
          color = Color(0xFF64748B),
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(top = 8.dp),
        )
      }
    }
  }
}

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }
