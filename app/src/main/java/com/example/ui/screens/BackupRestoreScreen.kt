package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.remote.PrivateServerUrlValidation
import com.example.data.remote.PrivateServerUrlValidator
import com.example.data.security.RestoreMergeMode
import com.example.model.PrivateBackupServer
import com.example.model.PrivateServerType
import com.example.ui.components.CsvExportDialog
import com.example.ui.components.CsvImportPreviewDialog
import com.example.ui.components.LocalExternalPickerActive
import com.example.ui.components.PrivateServerEditorDialog
import com.example.ui.components.RemoteBackupListDialog
import com.example.ui.components.VaultPrimaryButton
import com.example.ui.components.VaultRestorePreviewDialog
import com.example.ui.components.VaultScreenSecurity
import com.example.ui.components.VaultSubScreenTopBar
import com.example.ui.components.VaultTonalButton
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultAdaptiveContainer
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
  onOpenAddServer: () -> Unit = {},
  onOpenEditServer: (PrivateBackupServer) -> Unit = {},
  onDismissServerEditor: () -> Unit = {},
  onServerNameChange: (String) -> Unit = {},
  onServerTypeSelected: (PrivateServerType) -> Unit = {},
  onServerUrlChange: (String) -> Unit = {},
  onServerUsernameChange: (String) -> Unit = {},
  onServerPasswordChange: (String) -> Unit = {},
  onServerFolderChange: (String) -> Unit = {},
  onTestServerConnection: () -> Unit = {},
  onSaveServer: () -> Unit = {},
  onRequestDeleteServer: (PrivateBackupServer) -> Unit = {},
  onDismissDeleteServer: () -> Unit = {},
  onConfirmDeleteServer: () -> Unit = {},
  onStartCreateAndUploadToServer: (String) -> Unit = {},
  onExistingVaultFilePickedForServer: (String, Uri) -> Unit = { _, _ -> },
  onOpenRemoteServerBackups: (PrivateBackupServer) -> Unit = {},
  onRefreshRemoteServerBackups: () -> Unit = {},
  onSelectRemoteBackupForRestore: (String) -> Unit = {},
  onDismissRemoteServerBackups: () -> Unit = {},
) {
  val customColors = VaultThemeColors.current
  val snackbarHostState = remember { SnackbarHostState() }
  val setExternalPickerActive = LocalExternalPickerActive.current
  var pendingUploadServerId by remember { mutableStateOf<String?>(null) }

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

  val existingVaultForServerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      setExternalPickerActive(false)
      val serverId = pendingUploadServerId
      pendingUploadServerId = null
      if (uri != null && serverId != null) {
        onExistingVaultFilePickedForServer(serverId, uri)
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
    VaultAdaptiveContainer(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
    ) { spec ->
      val primaryColumnContent: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
        }
      }

      val secondaryColumnContent: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Private Server (Nextcloud / local WebDAV) Backup Card
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth().testTag("backup_private_server_section"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = stringResource(R.string.server_backup_card_title),
              style = MaterialTheme.typography.titleMedium,
              color = customColors.primaryText,
            )
            Text(
              text = stringResource(R.string.server_backup_card_desc),
              style = MaterialTheme.typography.bodyMedium,
              color = customColors.secondaryText,
            )

            if (uiState.privateServers.isEmpty()) {
              Text(
                text = stringResource(R.string.server_backup_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = customColors.secondaryText,
              )
            } else {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                uiState.privateServers.forEach { server ->
                  PrivateServerItemCard(
                    server = server,
                    isBusy = uiState.activeServerIdBusy == server.id,
                    anyBusy = uiState.activeServerIdBusy != null || uiState.isBusy,
                    onSendNewBackup = { onStartCreateAndUploadToServer(server.id) },
                    onSendExistingVault = {
                      pendingUploadServerId = server.id
                      setExternalPickerActive(true)
                      runCatching { existingVaultForServerLauncher.launch(arrayOf("*/*")) }
                        .onFailure {
                          setExternalPickerActive(false)
                          pendingUploadServerId = null
                        }
                    },
                    onBrowseRestore = { onOpenRemoteServerBackups(server) },
                    onEdit = { onOpenEditServer(server) },
                    onDelete = { onRequestDeleteServer(server) },
                  )
                }
              }
            }

            VaultTonalButton(
              text = stringResource(R.string.server_backup_add_button),
              onClick = onOpenAddServer,
              icon = Icons.Outlined.Add,
              modifier = Modifier.testTag("backup_add_server_button"),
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
        }
      }

      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
      ) {
        if (spec.useExpandedSplitPane) {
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
            ) {
              primaryColumnContent()
            }
            Column(
              modifier =
                Modifier
                  .weight(1f)
                  .fillMaxHeight()
                  .verticalScroll(rememberScrollState())
                  .navigationBarsPadding()
                  .padding(vertical = spec.verticalPadding),
            ) {
              secondaryColumnContent()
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
            primaryColumnContent()
            secondaryColumnContent()
            Spacer(modifier = Modifier.height(8.dp))
          }
        }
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

  uiState.serverEditorModal?.let { editorState ->
    PrivateServerEditorDialog(
      state = editorState,
      onNameChange = onServerNameChange,
      onTypeSelected = onServerTypeSelected,
      onUrlChange = onServerUrlChange,
      onUsernameChange = onServerUsernameChange,
      onPasswordChange = onServerPasswordChange,
      onFolderChange = onServerFolderChange,
      onTestConnection = onTestServerConnection,
      onSave = onSaveServer,
      onDismiss = onDismissServerEditor,
    )
  }

  uiState.remoteFilesModal?.let { remoteState ->
    RemoteBackupListDialog(
      state = remoteState,
      onRefresh = onRefreshRemoteServerBackups,
      onSelectFile = onSelectRemoteBackupForRestore,
      onDismiss = onDismissRemoteServerBackups,
    )
  }

  uiState.deleteServerConfirm?.let { serverToDelete ->
    AlertDialog(
      onDismissRequest = onDismissDeleteServer,
      properties = DialogProperties(securePolicy = VaultScreenSecurity.dialogSecurePolicy),
      containerColor = customColors.surface,
      title = {
        Text(
          text = stringResource(R.string.server_delete_title),
          color = customColors.primaryText,
        )
      },
      text = {
        Text(
          text = stringResource(R.string.server_delete_body, serverToDelete.name),
          color = customColors.secondaryText,
        )
      },
      confirmButton = {
        TextButton(
          onClick = onConfirmDeleteServer,
          modifier = Modifier.heightIn(min = 48.dp).testTag("server_delete_confirm_button"),
        ) {
          Text(
            text = stringResource(R.string.server_action_delete),
            color = MaterialTheme.colorScheme.error,
          )
        }
      },
      dismissButton = {
        TextButton(
          onClick = onDismissDeleteServer,
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(
            text = stringResource(R.string.add_cancel_button),
            color = customColors.secondaryText,
          )
        }
      },
    )
  }
}

@Composable
private fun PrivateServerItemCard(
  server: PrivateBackupServer,
  isBusy: Boolean,
  anyBusy: Boolean,
  onSendNewBackup: () -> Unit,
  onSendExistingVault: () -> Unit,
  onBrowseRestore: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val isLanHttp =
    (PrivateServerUrlValidator.validateAndNormalize(server.serverUrl)
      as? PrivateServerUrlValidation.Valid)?.isCleartextLan == true
  val lastUploadLabel =
    if (server.lastUploadedAtMillis > 0L) {
      val dateStr =
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.ITALIAN)
          .format(Date(server.lastUploadedAtMillis))
      stringResource(
        R.string.server_last_upload_fmt,
        dateStr,
        server.lastUploadedFileName.ifBlank { ".vault" },
      )
    } else {
      stringResource(R.string.server_never_uploaded)
    }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = customColors.background,
    border = BorderStroke(1.dp, customColors.border),
    modifier = Modifier.fillMaxWidth().testTag("private_server_card_${server.id}"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector =
            if (server.type == PrivateServerType.NEXTCLOUD) Icons.Outlined.CloudQueue
            else Icons.Outlined.Storage,
          contentDescription = null,
          tint = customColors.secondary,
          modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = server.name,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = customColors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text =
              "${server.type.displayName} • ${
                stringResource(if (isLanHttp) R.string.server_badge_lan_http else R.string.server_badge_https)
              }",
            style = MaterialTheme.typography.labelSmall,
            color = customColors.secondary,
          )
        }
        IconButton(
          onClick = onEdit,
          enabled = !anyBusy,
          modifier = Modifier.size(48.dp).testTag("server_edit_${server.id}"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Edit,
            contentDescription = stringResource(R.string.server_action_edit),
            tint = customColors.icon,
          )
        }
        IconButton(
          onClick = onDelete,
          enabled = !anyBusy,
          modifier = Modifier.size(48.dp).testTag("server_delete_${server.id}"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Delete,
            contentDescription = stringResource(R.string.server_action_delete),
            tint = customColors.secondaryText,
          )
        }
      }

      Text(
        text = "${server.serverUrl}  •  /${server.remoteFolder.ifBlank { "" }}",
        style = MaterialTheme.typography.bodySmall,
        color = customColors.secondaryText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      Text(
        text = lastUploadLabel,
        style = MaterialTheme.typography.labelSmall,
        color = customColors.secondaryText,
      )

      if (isBusy) {
        LinearProgressIndicator(
          modifier = Modifier.fillMaxWidth(),
          color = customColors.secondary,
        )
      }

      VaultPrimaryButton(
        text = stringResource(R.string.server_action_send_new),
        onClick = onSendNewBackup,
        enabled = !anyBusy,
        icon = Icons.Outlined.CloudUpload,
        modifier = Modifier.testTag("server_send_new_${server.id}"),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onSendExistingVault,
          enabled = !anyBusy,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, customColors.border),
          contentPadding = PaddingValues(horizontal = 10.dp),
          modifier =
            Modifier.weight(1f).heightIn(min = 48.dp).testTag("server_send_existing_${server.id}"),
        ) {
          Icon(
            imageVector = Icons.Outlined.FolderOpen,
            contentDescription = null,
            tint = customColors.icon,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.server_action_send_existing),
            color = customColors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        OutlinedButton(
          onClick = onBrowseRestore,
          enabled = !anyBusy,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, customColors.border),
          contentPadding = PaddingValues(horizontal = 10.dp),
          modifier =
            Modifier.weight(1f).heightIn(min = 48.dp).testTag("server_restore_${server.id}"),
        ) {
          Icon(
            imageVector = Icons.Outlined.CloudDownload,
            contentDescription = null,
            tint = customColors.icon,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.server_action_browse_restore),
            color = customColors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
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
    VaultAdaptiveContainer(modifier = Modifier.fillMaxWidth().imePadding()) { dialogSpec ->
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier =
            Modifier
              .fillMaxWidth()
              .widthIn(max = dialogSpec.dialogMaxWidth)
              .heightIn(max = (dialogSpec.maxHeight * 0.92f).coerceAtLeast(300.dp))
              .padding(horizontal = if (dialogSpec.isUltraCompactWidth) 12.dp else 16.dp)
              .testTag("backup_passphrase_dialog"),
        ) {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(if (dialogSpec.isUltraCompactWidth) 16.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
        Text(
          text =
            stringResource(
              when {
                isExport && uiState.isExportingToServer -> R.string.server_export_dialog_title
                isExport -> R.string.backup_export_dialog_title
                else -> R.string.backup_restore_dialog_title
              },
            ),
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
          color = customColors.primaryText,
        )
        Text(
          text =
            stringResource(
              when {
                isExport && uiState.isExportingToServer -> R.string.server_export_dialog_desc
                isExport -> R.string.backup_export_dialog_desc
                else -> R.string.backup_restore_dialog_desc
              },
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

        if (uiState.isBusy) {
          LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth(),
            color = customColors.secondary,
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
  }
}
