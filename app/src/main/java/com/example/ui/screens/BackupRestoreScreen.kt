package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.security.RestoreMergeMode
import com.example.ui.components.CsvExportDialog
import com.example.ui.components.CsvImportPreviewDialog
import com.example.ui.components.LocalExternalPickerActive
import com.example.ui.components.VaultPrimaryButton
import com.example.ui.components.VaultRestorePreviewDialog
import com.example.ui.components.VaultScreenSecurity
import com.example.ui.components.VaultSubScreenTopBar
import com.example.ui.components.VaultTonalButton
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.BackupDialogMode
import com.example.ui.viewmodel.BackupUiState
import com.example.ui.viewmodel.CsvExportScope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupRestoreScreen(
  uiState: BackupUiState,
  onPeriodicReminderChanged: (Boolean) -> Unit,
  onExportUriSelected: (Uri) -> Unit,
  onRestoreUriSelected: (Uri) -> Unit,
  onPassphraseChange: (String) -> Unit,
  onConfirmPassphraseChange: (String) -> Unit,
  onSubmitDialog: () -> Unit,
  onDismissDialog: () -> Unit,
  onRestoreMergeModeSelected: (RestoreMergeMode) -> Unit,
  onConfirmRestore: () -> Unit,
  onOpenCsvExport: () -> Unit,
  onCsvScopeChanged: (CsvExportScope) -> Unit,
  onCsvToggleCredential: (String) -> Unit,
  onCsvSelectAll: () -> Unit,
  onCsvDeselectAll: () -> Unit,
  onCsvRiskConfirmedChanged: (Boolean) -> Unit,
  onPrepareCsvDestination: () -> Boolean,
  onCsvUriSelected: (Uri) -> Unit,
  onCsvDestinationCancelled: () -> Unit,
  onDismissCsvModal: () -> Unit,
  onCsvImportUriSelected: (Uri) -> Unit,
  onCsvImportMergeModeSelected: (RestoreMergeMode) -> Unit,
  onCsvImportConfirmChecked: (Boolean) -> Unit,
  onConfirmCsvImport: () -> Unit,
  onDismissCsvImportModal: () -> Unit,
  onConsumeSnackbar: () -> Unit,
  onBack: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val snackbarHostState = remember { SnackbarHostState() }
  val setExternalPickerActive = LocalExternalPickerActive.current

  val exportLauncher =
    rememberLauncherForActivityResult(
      ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
      setExternalPickerActive(false)
      if (uri != null) {
        onExportUriSelected(uri)
      }
    }

  val restoreLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      setExternalPickerActive(false)
      if (uri != null) {
        onRestoreUriSelected(uri)
      }
    }

  val csvExportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      setExternalPickerActive(false)
      if (uri != null) {
        onCsvUriSelected(uri)
      } else {
        onCsvDestinationCancelled()
      }
    }

  val csvImportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      setExternalPickerActive(false)
      if (uri != null) {
        onCsvImportUriSelected(uri)
      }
    }

  val resolvedSnackbar =
    uiState.snackbarMessageRes?.let { resId ->
      val count = uiState.snackbarCountArg
      if (count != null) stringResource(resId, count) else stringResource(resId)
    }

  LaunchedEffect(resolvedSnackbar) {
    if (!resolvedSnackbar.isNullOrBlank()) {
      snackbarHostState.currentSnackbarData?.dismiss()
      snackbarHostState.showSnackbar(resolvedSnackbar)
      onConsumeSnackbar()
    }
  }

  Scaffold(
    containerColor = customColors.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      VaultSubScreenTopBar(
        title = stringResource(R.string.backup_title),
        onBack = onBack,
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Minimalist Header Summary Card
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Image(
              painter = painterResource(R.drawable.ic_safe_logo),
              contentDescription = stringResource(R.string.cd_vault_shield),
              modifier = Modifier.size(44.dp).clip(CircleShape),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Text(
                text = stringResource(R.string.backup_hero_title),
                style = MaterialTheme.typography.titleMedium,
                color = customColors.primaryText,
              )
              Text(
                text = stringResource(R.string.backup_hero_subtitle_real),
                style = MaterialTheme.typography.bodySmall,
                color = customColors.secondaryText,
              )
              Text(
                text = stringResource(R.string.dashboard_credentials_count, uiState.savedCredentialsCount),
                style = MaterialTheme.typography.labelMedium,
                color = customColors.secondary,
              )
              if (uiState.savedWalletCardsCount > 0) {
                Text(
                  text = stringResource(R.string.wallet_cards_count, uiState.savedWalletCardsCount),
                  style = MaterialTheme.typography.labelMedium,
                  color = customColors.secondary,
                )
              }
              if (uiState.savedDocumentsCount > 0) {
                Text(
                  text = stringResource(R.string.documents_count, uiState.savedDocumentsCount),
                  style = MaterialTheme.typography.labelMedium,
                  color = customColors.secondary,
                )
              }
            }
          }
        }

        // Status Card
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Outlined.VerifiedUser,
              contentDescription = null,
              tint = customColors.icon,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = stringResource(R.string.backup_status_label),
                style = MaterialTheme.typography.labelMedium,
                color = customColors.secondaryText,
              )
              Text(
                text =
                  uiState.lastBackupFormatted?.let { ts ->
                    stringResource(R.string.backup_status_last, ts)
                  } ?: stringResource(R.string.backup_status_never),
                style = MaterialTheme.typography.titleSmall,
                color = customColors.primaryText,
              )
            }
          }
        }

        // Export Backup Card
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = stringResource(R.string.backup_create_title),
              style = MaterialTheme.typography.titleMedium,
              color = customColors.primaryText,
            )
            Text(
              text = stringResource(R.string.backup_create_desc),
              style = MaterialTheme.typography.bodyMedium,
              color = customColors.secondaryText,
            )
            VaultPrimaryButton(
              text = stringResource(R.string.backup_create_button),
              onClick = {
                val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                setExternalPickerActive(true)
                runCatching { exportLauncher.launch("cassaforte_backup_$stamp.vault") }
                  .onFailure { setExternalPickerActive(false) }
              },
              icon = Icons.Outlined.CloudUpload,
              modifier = Modifier.testTag("backup_export_button"),
            )
          }
        }

        // Restore Backup Card
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = stringResource(R.string.backup_restore_title),
              style = MaterialTheme.typography.titleMedium,
              color = customColors.primaryText,
            )
            Text(
              text = stringResource(R.string.backup_restore_desc),
              style = MaterialTheme.typography.bodyMedium,
              color = customColors.secondaryText,
            )
            VaultTonalButton(
              text = stringResource(R.string.backup_restore_button),
              onClick = {
                setExternalPickerActive(true)
                runCatching { restoreLauncher.launch(arrayOf("*/*")) }
                  .onFailure { setExternalPickerActive(false) }
              },
              icon = Icons.Outlined.CloudDownload,
              modifier = Modifier.testTag("backup_restore_button"),
            )
          }
        }

        // Plaintext CSV Export Card
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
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
              Text(
                text = stringResource(R.string.csv_export_card_title),
                style = MaterialTheme.typography.titleMedium,
                color = customColors.primaryText,
                modifier = Modifier.weight(1f),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.csv_export_badge_plaintext),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
            Text(
              text = stringResource(R.string.csv_export_card_desc),
              style = MaterialTheme.typography.bodyMedium,
              color = customColors.secondaryText,
            )
            VaultTonalButton(
              text = stringResource(R.string.csv_export_button),
              onClick = onOpenCsvExport,
              icon = Icons.Outlined.TableView,
              modifier = Modifier.testTag("backup_csv_export_button"),
            )
          }
        }

        // Plaintext CSV Import Card
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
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
              Text(
                text = stringResource(R.string.csv_import_card_title),
                style = MaterialTheme.typography.titleMedium,
                color = customColors.primaryText,
                modifier = Modifier.weight(1f),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.csv_export_badge_plaintext),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
              )
            }
            Text(
              text = stringResource(R.string.csv_import_card_desc),
              style = MaterialTheme.typography.bodyMedium,
              color = customColors.secondaryText,
            )
            VaultTonalButton(
              text = stringResource(R.string.csv_import_button),
              onClick = {
                setExternalPickerActive(true)
                runCatching {
                  csvImportLauncher.launch(
                    arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")
                  )
                }.onFailure { setExternalPickerActive(false) }
              },
              icon = Icons.Outlined.FileOpen,
              modifier = Modifier.testTag("backup_csv_import_button"),
            )
          }
        }

        // Periodic Reminder Toggle
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Outlined.NotificationsActive,
              contentDescription = null,
              tint = customColors.icon,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = stringResource(R.string.backup_auto_title),
                style = MaterialTheme.typography.titleSmall,
                color = customColors.primaryText,
              )
              Text(
                text = stringResource(R.string.backup_auto_desc),
                style = MaterialTheme.typography.bodySmall,
                color = customColors.secondaryText,
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Switch(
              checked = uiState.periodicReminderEnabled,
              onCheckedChange = onPeriodicReminderChanged,
              modifier = Modifier.testTag("backup_reminder_switch"),
            )
          }
        }

        Spacer(modifier = Modifier.height(8.dp))
      }
    }
  }

  if (
    uiState.dialogMode == BackupDialogMode.EXPORT_PASSPHRASE ||
      uiState.dialogMode == BackupDialogMode.RESTORE_PASSPHRASE
  ) {
    BackupPassphraseDialog(
      uiState = uiState,
      onPassphraseChange = onPassphraseChange,
      onConfirmPassphraseChange = onConfirmPassphraseChange,
      onSubmit = onSubmitDialog,
      onDismiss = onDismissDialog,
    )
  }

  if (uiState.dialogMode == BackupDialogMode.RESTORE_PREVIEW && uiState.restorePreview != null) {
    VaultRestorePreviewDialog(
      state = uiState.restorePreview,
      onMergeModeSelected = onRestoreMergeModeSelected,
      onConfirmRestore = onConfirmRestore,
      onDismiss = onDismissDialog,
    )
  }

  uiState.csvModal?.let { modal ->
    CsvExportDialog(
      modalState = modal,
      onScopeChanged = onCsvScopeChanged,
      onToggleCredential = onCsvToggleCredential,
      onSelectAll = onCsvSelectAll,
      onDeselectAll = onCsvDeselectAll,
      onRiskConfirmedChanged = onCsvRiskConfirmedChanged,
      onChooseDestination = {
        if (onPrepareCsvDestination()) {
          val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
          setExternalPickerActive(true)
          runCatching { csvExportLauncher.launch("cassaforte_export_$stamp.csv") }
            .onFailure {
              setExternalPickerActive(false)
              onCsvDestinationCancelled()
            }
        }
      },
      onDismiss = onDismissCsvModal,
    )
  }

  uiState.csvImportModal?.let { importModal ->
    CsvImportPreviewDialog(
      state = importModal,
      onMergeModeSelected = onCsvImportMergeModeSelected,
      onConfirmChecked = onCsvImportConfirmChecked,
      onConfirmImport = onConfirmCsvImport,
      onDismiss = onDismissCsvImportModal,
    )
  }
}

@Composable
private fun BackupPassphraseDialog(
  uiState: BackupUiState,
  onPassphraseChange: (String) -> Unit,
  onConfirmPassphraseChange: (String) -> Unit,
  onSubmit: () -> Unit,
  onDismiss: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val onPrimary =
    Color(ThemeContrastChecker.bestOnColorArgb(customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL))
  val isExport = uiState.dialogMode == BackupDialogMode.EXPORT_PASSPHRASE
  var passwordVisible by remember { mutableStateOf(false) }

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
          .padding(horizontal = 20.dp)
          .testTag("backup_passphrase_dialog"),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text =
            stringResource(
              if (isExport) R.string.backup_export_dialog_title
              else R.string.backup_restore_dialog_title,
            ),
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
          color = customColors.primaryText,
        )
        Text(
          text =
            stringResource(
              if (isExport) R.string.backup_export_dialog_desc
              else R.string.backup_restore_dialog_desc,
            ),
          style = MaterialTheme.typography.bodySmall,
          color = customColors.secondaryText,
        )

        OutlinedTextField(
          value = uiState.passphrase,
          onValueChange = onPassphraseChange,
          label = { Text(stringResource(R.string.backup_password_label)) },
          singleLine = true,
          visualTransformation =
            if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          trailingIcon = {
            IconButton(onClick = { passwordVisible = !passwordVisible }) {
              Icon(
                imageVector =
                  if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription = stringResource(R.string.cd_toggle_password),
                tint = customColors.icon,
              )
            }
          },
          shape = RoundedCornerShape(12.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = customColors.primaryButton,
              unfocusedBorderColor = customColors.border,
              focusedTextColor = customColors.primaryText,
              unfocusedTextColor = customColors.primaryText,
            ),
          modifier = Modifier.fillMaxWidth().testTag("backup_passphrase_input"),
        )

        if (isExport) {
          OutlinedTextField(
            value = uiState.confirmPassphrase,
            onValueChange = onConfirmPassphraseChange,
            label = { Text(stringResource(R.string.backup_password_confirm_label)) },
            singleLine = true,
            visualTransformation =
              if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            shape = RoundedCornerShape(12.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = customColors.primaryButton,
                unfocusedBorderColor = customColors.border,
                focusedTextColor = customColors.primaryText,
                unfocusedTextColor = customColors.primaryText,
              ),
            modifier = Modifier.fillMaxWidth().testTag("backup_confirm_passphrase_input"),
          )
        }

        uiState.dialogErrorRes?.let { errRes ->
          Text(
            text = stringResource(errRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onDismiss,
            enabled = !uiState.isBusy,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, customColors.border),
            modifier = Modifier.height(48.dp),
          ) {
            Text(stringResource(R.string.add_cancel_button), color = customColors.secondaryText)
          }
          Button(
            onClick = onSubmit,
            enabled = !uiState.isBusy,
            shape = RoundedCornerShape(12.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = customColors.primaryButton,
                contentColor = onPrimary,
              ),
            modifier = Modifier.weight(1f).height(48.dp).testTag("backup_dialog_submit"),
          ) {
            Text(
              text =
                stringResource(
                  if (isExport) R.string.backup_create_button
                  else R.string.backup_restore_button,
                ),
            )
          }
        }
      }
    }
  }
}
