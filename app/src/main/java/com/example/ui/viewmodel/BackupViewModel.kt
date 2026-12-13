package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.CredentialRepository
import com.example.data.VaultMetaStore
import com.example.data.documents.DocumentRepository
import com.example.data.security.BackupDecryptResult
import com.example.data.security.BackupDocumentPreviewItem
import com.example.data.security.BackupOperationResult
import com.example.data.security.BackupPreviewItem
import com.example.data.security.BackupWalletPreviewItem
import com.example.data.security.CsvExportResult
import com.example.data.security.CsvImportApplyResult
import com.example.data.security.CsvImportParseUriResult
import com.example.data.security.CsvImportPreviewItem
import com.example.data.security.CsvImportPreviewReport
import com.example.data.security.RestoreMergeMode
import com.example.data.security.RestoredBackupEntry
import com.example.data.security.RestoredDocumentEntry
import com.example.data.security.RestoredWalletCardEntry
import com.example.data.security.VaultBackupManager
import com.example.data.security.VaultCsvExportManager
import com.example.data.wallet.WalletRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class BackupDialogMode {
  NONE,
  EXPORT_PASSPHRASE,
  RESTORE_PASSPHRASE,
  RESTORE_PREVIEW,
}

enum class CsvExportScope {
  ALL,
  SELECTED,
}

data class CsvCredentialOption(
  val id: String,
  val serviceName: String,
  val username: String,
  val isSelected: Boolean,
)

data class CsvExportModalState(
  val scope: CsvExportScope = CsvExportScope.ALL,
  val options: List<CsvCredentialOption> = emptyList(),
  val selectedCount: Int = 0,
  val explicitRiskConfirmed: Boolean = false,
  val errorRes: Int? = null,
  val isBusy: Boolean = false,
  val completedCount: Int? = null,
)

data class RestorePreviewUiState(
  val exportedAtFormatted: String,
  val customIconsCount: Int,
  val categoriesSummary: List<String>,
  val integrityVerified: Boolean,
  val items: List<BackupPreviewItem>,
  val duplicateCount: Int,
  val newCount: Int,
  val mergeMode: RestoreMergeMode = RestoreMergeMode.ADD_SKIP_DUPLICATES,
  val errorRes: Int? = null,
  val isBusy: Boolean = false,
  val walletItems: List<BackupWalletPreviewItem> = emptyList(),
  val walletDuplicateCount: Int = 0,
  val walletNewCount: Int = 0,
  val documentItems: List<BackupDocumentPreviewItem> = emptyList(),
  val documentDuplicateCount: Int = 0,
  val documentNewCount: Int = 0,
)

data class CsvImportModalState(
  val items: List<CsvImportPreviewItem>,
  val skippedMalformedRows: Int,
  val duplicateCount: Int,
  val newCount: Int,
  val mergeMode: RestoreMergeMode = RestoreMergeMode.ADD_SKIP_DUPLICATES,
  val explicitInsecureConfirmed: Boolean = false,
  val errorRes: Int? = null,
  val isBusy: Boolean = false,
)

private data class CsvModalTransient(
  val isOpen: Boolean = false,
  val scope: CsvExportScope = CsvExportScope.ALL,
  val selectedIds: Set<String> = emptySet(),
  val explicitRiskConfirmed: Boolean = false,
  val errorRes: Int? = null,
  val isBusy: Boolean = false,
  val completedCount: Int? = null,
)

private data class BackupTransientState(
  val periodicReminderEnabled: Boolean = false,
  val dialogMode: BackupDialogMode = BackupDialogMode.NONE,
  val passphrase: String = "",
  val confirmPassphrase: String = "",
  val replaceExisting: Boolean = false,
  val dialogErrorRes: Int? = null,
  val isBusy: Boolean = false,
  val snackbarMessageRes: Int? = null,
  val snackbarCountArg: Int? = null,
  val restorePreview: RestorePreviewUiState? = null,
  val csvImportModal: CsvImportModalState? = null,
)

data class BackupUiState(
  val savedCredentialsCount: Int = 0,
  val savedWalletCardsCount: Int = 0,
  val savedDocumentsCount: Int = 0,
  val lastBackupFormatted: String? = null,
  val periodicReminderEnabled: Boolean = false,
  val dialogMode: BackupDialogMode = BackupDialogMode.NONE,
  val passphrase: String = "",
  val confirmPassphrase: String = "",
  val replaceExisting: Boolean = false,
  val dialogErrorRes: Int? = null,
  val isBusy: Boolean = false,
  val snackbarMessageRes: Int? = null,
  val snackbarCountArg: Int? = null,
  val csvModal: CsvExportModalState? = null,
  val restorePreview: RestorePreviewUiState? = null,
  val csvImportModal: CsvImportModalState? = null,
)

class BackupViewModel(
  private val repository: CredentialRepository,
  private val backupManager: VaultBackupManager,
  private val csvExportManager: VaultCsvExportManager? = null,
  private val metaStore: VaultMetaStore? = null,
  private val walletRepository: WalletRepository? = null,
  private val documentRepository: DocumentRepository? = null,
) : ViewModel() {

  private val transient =
    MutableStateFlow(
      BackupTransientState(
        periodicReminderEnabled = metaStore?.isPeriodicBackupReminderEnabled() ?: false,
      )
    )
  private val csvTransient = MutableStateFlow(CsvModalTransient())
  private var pendingUri: Uri? = null
  private var pendingConfirmedCsvLaunch: Boolean = false
  private var pendingRestoreEntries: List<RestoredBackupEntry> = emptyList()
  private var pendingRestoreWalletEntries: List<RestoredWalletCardEntry> = emptyList()
  private var pendingRestoreDocumentEntries: List<RestoredDocumentEntry> = emptyList()

  private val vaultCountsFlow =
    combine(
      repository.credentials,
      walletRepository?.cards ?: flowOf(emptyList()),
      documentRepository?.documents ?: flowOf(emptyList()),
    ) { creds, walletCards, docs ->
      Triple(creds, walletCards, docs.size)
    }

  val uiState: StateFlow<BackupUiState> =
    combine(
      vaultCountsFlow,
      backupManager.lastBackupTimestamp,
      transient,
      csvTransient,
    ) { (creds, walletCards, docsCount), lastTs, t, csv ->
      val sortedCreds = creds.sortedBy { it.serviceName.lowercase() }
      val formattedTs =
        if (lastTs > 0L) {
          SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.ITALIAN).format(Date(lastTs))
        } else {
          null
        }
      val csvModalState =
        if (!csv.isOpen) {
          null
        } else {
          val options =
            sortedCreds.map { c ->
              CsvCredentialOption(
                id = c.id,
                serviceName = c.serviceName,
                username = c.username,
                isSelected = c.id in csv.selectedIds,
              )
            }
          val selectedCount =
            if (csv.scope == CsvExportScope.ALL) sortedCreds.size
            else options.count { it.isSelected }
          CsvExportModalState(
            scope = csv.scope,
            options = options,
            selectedCount = selectedCount,
            explicitRiskConfirmed = csv.explicitRiskConfirmed,
            errorRes = csv.errorRes,
            isBusy = csv.isBusy,
            completedCount = csv.completedCount,
          )
        }
      BackupUiState(
        savedCredentialsCount = sortedCreds.size,
        savedWalletCardsCount = walletCards.size,
        savedDocumentsCount = docsCount,
        lastBackupFormatted = formattedTs,
        periodicReminderEnabled = t.periodicReminderEnabled,
        dialogMode = t.dialogMode,
        passphrase = t.passphrase,
        confirmPassphrase = t.confirmPassphrase,
        replaceExisting = t.replaceExisting,
        dialogErrorRes = t.dialogErrorRes,
        isBusy = t.isBusy,
        snackbarMessageRes = t.snackbarMessageRes,
        snackbarCountArg = t.snackbarCountArg,
        csvModal = csvModalState,
        restorePreview = t.restorePreview,
        csvImportModal = t.csvImportModal,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = BackupUiState(),
    )

  fun onPeriodicReminderChanged(enabled: Boolean) {
    metaStore?.setPeriodicBackupReminderEnabled(enabled)
    transient.update { it.copy(periodicReminderEnabled = enabled) }
  }

  fun onExportUriSelected(uri: Uri) {
    if (
      uiState.value.savedCredentialsCount == 0 &&
      uiState.value.savedWalletCardsCount == 0 &&
      uiState.value.savedDocumentsCount == 0
    ) {
      transient.update {
        it.copy(snackbarMessageRes = R.string.backup_error_empty, snackbarCountArg = null)
      }
      return
    }
    pendingUri = uri
    transient.update {
      it.copy(
        dialogMode = BackupDialogMode.EXPORT_PASSPHRASE,
        passphrase = "",
        confirmPassphrase = "",
        dialogErrorRes = null,
        restorePreview = null,
      )
    }
  }

  fun onRestoreUriSelected(uri: Uri) {
    pendingUri = uri
    pendingRestoreEntries = emptyList()
    pendingRestoreWalletEntries = emptyList()
    pendingRestoreDocumentEntries = emptyList()
    transient.update {
      it.copy(
        dialogMode = BackupDialogMode.RESTORE_PASSPHRASE,
        passphrase = "",
        confirmPassphrase = "",
        replaceExisting = false,
        dialogErrorRes = null,
        restorePreview = null,
      )
    }
  }

  fun onPassphraseChange(value: String) {
    transient.update { it.copy(passphrase = value, dialogErrorRes = null) }
  }

  fun onConfirmPassphraseChange(value: String) {
    transient.update { it.copy(confirmPassphrase = value, dialogErrorRes = null) }
  }

  fun onReplaceExistingChanged(replace: Boolean) {
    transient.update { it.copy(replaceExisting = replace) }
  }

  fun dismissDialog() {
    pendingUri = null
    pendingRestoreEntries = emptyList()
    pendingRestoreWalletEntries = emptyList()
    pendingRestoreDocumentEntries = emptyList()
    transient.update {
      it.copy(
        dialogMode = BackupDialogMode.NONE,
        passphrase = "",
        confirmPassphrase = "",
        dialogErrorRes = null,
        isBusy = false,
        restorePreview = null,
      )
    }
  }

  fun submitDialog() {
    val current = transient.value
    val targetUri = pendingUri ?: return
    if (current.isBusy) return

    when (current.dialogMode) {
      BackupDialogMode.NONE,
      BackupDialogMode.RESTORE_PREVIEW -> Unit
      BackupDialogMode.EXPORT_PASSPHRASE -> {
        if (current.passphrase.length < VaultBackupManager.MIN_PASSPHRASE_LENGTH) {
          transient.update { it.copy(dialogErrorRes = R.string.backup_password_too_short) }
          return
        }
        if (current.passphrase != current.confirmPassphrase) {
          transient.update { it.copy(dialogErrorRes = R.string.backup_password_mismatch) }
          return
        }
        val chars = current.passphrase.toCharArray()
        transient.update {
          it.copy(isBusy = true, passphrase = "", confirmPassphrase = "", dialogErrorRes = null)
        }
        viewModelScope.launch {
          when (val res = backupManager.exportBackupToUri(targetUri, chars)) {
            is BackupOperationResult.Success -> {
              pendingUri = null
              transient.update {
                it.copy(
                  dialogMode = BackupDialogMode.NONE,
                  isBusy = false,
                  snackbarMessageRes = R.string.backup_export_success,
                  snackbarCountArg = res.count,
                )
              }
            }
            BackupOperationResult.EmptyVault -> {
              pendingUri = null
              transient.update {
                it.copy(
                  dialogMode = BackupDialogMode.NONE,
                  isBusy = false,
                  snackbarMessageRes = R.string.backup_error_empty,
                  snackbarCountArg = null,
                )
              }
            }
            BackupOperationResult.IoFailure,
            BackupOperationResult.InvalidFormat,
            BackupOperationResult.IntegrityCheckFailed,
            BackupOperationResult.WrongPasswordOrCorrupted -> {
              transient.update {
                it.copy(isBusy = false, dialogErrorRes = R.string.backup_error_io)
              }
            }
          }
        }
      }
      BackupDialogMode.RESTORE_PASSPHRASE -> {
        if (current.passphrase.isBlank()) {
          transient.update { it.copy(dialogErrorRes = R.string.backup_error_wrong_password) }
          return
        }
        val chars = current.passphrase.toCharArray()
        transient.update {
          it.copy(isBusy = true, passphrase = "", confirmPassphrase = "", dialogErrorRes = null)
        }
        viewModelScope.launch {
          when (val decrypted = backupManager.decryptBackupFromUri(targetUri, chars)) {
            is BackupDecryptResult.Success -> {
              showRestorePreviewFromDecrypted(decrypted)
            }
            BackupDecryptResult.WrongPasswordOrCorrupted -> {
              transient.update {
                it.copy(isBusy = false, dialogErrorRes = R.string.backup_error_wrong_password)
              }
            }
            BackupDecryptResult.IntegrityCheckFailed -> {
              transient.update {
                it.copy(isBusy = false, dialogErrorRes = R.string.backup_error_integrity)
              }
            }
            BackupDecryptResult.InvalidFormat -> {
              transient.update {
                it.copy(isBusy = false, dialogErrorRes = R.string.backup_error_invalid_format)
              }
            }
          }
        }
      }
    }
  }

  suspend fun showRestorePreviewFromDecrypted(decrypted: BackupDecryptResult.Success) {
    val report = backupManager.buildPreviewReport(decrypted)
    pendingRestoreEntries = report.entries
    pendingRestoreWalletEntries = report.walletEntries
    pendingRestoreDocumentEntries = report.documentEntries
    val dateLabel =
      SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.ITALIAN).format(Date(report.exportedAtMillis))
    transient.update {
      it.copy(
        dialogMode = BackupDialogMode.RESTORE_PREVIEW,
        isBusy = false,
        dialogErrorRes = null,
        restorePreview =
          RestorePreviewUiState(
            exportedAtFormatted = dateLabel,
            customIconsCount = report.customIconsCount,
            categoriesSummary = report.categoriesSummary,
            integrityVerified = report.integrityVerified,
            items = report.items,
            duplicateCount = report.duplicateCount,
            newCount = report.newCount,
            mergeMode = RestoreMergeMode.ADD_SKIP_DUPLICATES,
            walletItems = report.walletItems,
            walletDuplicateCount = report.walletDuplicateCount,
            walletNewCount = report.walletNewCount,
            documentItems = report.documentItems,
            documentDuplicateCount = report.documentDuplicateCount,
            documentNewCount = report.documentNewCount,
          ),
      )
    }
  }

  fun onRestoreMergeModeSelected(mode: RestoreMergeMode) {
    transient.update { current ->
      current.copy(
        restorePreview = current.restorePreview?.copy(mergeMode = mode, errorRes = null)
      )
    }
  }

  fun confirmRestoreFromPreview() {
    val preview = transient.value.restorePreview ?: return
    if (preview.isBusy) return
    val entries = pendingRestoreEntries
    val walletEntries = pendingRestoreWalletEntries
    val documentEntries = pendingRestoreDocumentEntries
    transient.update {
      it.copy(restorePreview = preview.copy(isBusy = true, errorRes = null))
    }
    viewModelScope.launch {
      when (
        val res =
          backupManager.applyBackupRestore(
            entries = entries,
            mergeMode = preview.mergeMode,
            walletEntries = walletEntries,
            documentEntries = documentEntries,
          )
      ) {
        is BackupOperationResult.Success -> {
          pendingUri = null
          pendingRestoreEntries = emptyList()
          pendingRestoreWalletEntries = emptyList()
          pendingRestoreDocumentEntries = emptyList()
          transient.update {
            it.copy(
              dialogMode = BackupDialogMode.NONE,
              isBusy = false,
              restorePreview = null,
              snackbarMessageRes = R.string.backup_restore_success,
              snackbarCountArg = res.count,
            )
          }
        }
        else -> {
          transient.update {
            it.copy(
              restorePreview = it.restorePreview?.copy(isBusy = false, errorRes = R.string.backup_error_io)
            )
          }
        }
      }
    }
  }

  // ---- Plaintext CSV Export Flow ----

  fun openCsvExportModal() {
    viewModelScope.launch {
      val snapshot = repository.getAllCredentialsSnapshot()
      if (snapshot.isEmpty()) {
        transient.update {
          it.copy(snackbarMessageRes = R.string.backup_error_empty, snackbarCountArg = null)
        }
        return@launch
      }
      pendingConfirmedCsvLaunch = false
      csvTransient.value =
        CsvModalTransient(
          isOpen = true,
          scope = CsvExportScope.ALL,
          selectedIds = snapshot.map { it.id }.toSet(),
          explicitRiskConfirmed = false,
          errorRes = null,
          isBusy = false,
          completedCount = null,
        )
    }
  }

  fun onCsvScopeChanged(scope: CsvExportScope) {
    csvTransient.update { it.copy(scope = scope, errorRes = null) }
  }

  fun onCsvCredentialToggled(id: String) {
    csvTransient.update { current ->
      val updated =
        if (id in current.selectedIds) current.selectedIds - id
        else current.selectedIds + id
      current.copy(selectedIds = updated, errorRes = null)
    }
  }

  fun onCsvSelectAll() {
    viewModelScope.launch {
      val allIds = repository.getAllCredentialsSnapshot().map { it.id }.toSet()
      csvTransient.update { it.copy(selectedIds = allIds, errorRes = null) }
    }
  }

  fun onCsvDeselectAll() {
    csvTransient.update { it.copy(selectedIds = emptySet(), errorRes = null) }
  }

  fun onCsvRiskConfirmedChanged(confirmed: Boolean) {
    if (!confirmed) pendingConfirmedCsvLaunch = false
    csvTransient.update { it.copy(explicitRiskConfirmed = confirmed, errorRes = null) }
  }

  fun prepareCsvDestinationLaunch(): Boolean {
    val current = csvTransient.value
    if (!current.isOpen || current.isBusy) return false
    if (current.scope == CsvExportScope.SELECTED && current.selectedIds.isEmpty()) {
      csvTransient.update { it.copy(errorRes = R.string.csv_error_none_selected) }
      return false
    }
    if (!current.explicitRiskConfirmed) {
      csvTransient.update { it.copy(errorRes = R.string.csv_error_confirmation_required) }
      return false
    }
    pendingConfirmedCsvLaunch = true
    csvTransient.update { it.copy(errorRes = null) }
    return true
  }

  fun onCsvDestinationCancelled() {
    pendingConfirmedCsvLaunch = false
  }

  fun onCsvUriSelected(uri: Uri) {
    val current = csvTransient.value
    val manager = csvExportManager
    val confirmed = pendingConfirmedCsvLaunch && current.explicitRiskConfirmed
    pendingConfirmedCsvLaunch = false

    if (!confirmed) {
      csvTransient.update { it.copy(errorRes = R.string.csv_error_confirmation_required) }
      return
    }
    if (manager == null) {
      csvTransient.update { it.copy(errorRes = R.string.backup_error_io) }
      return
    }

    val targetIds = if (current.scope == CsvExportScope.ALL) null else current.selectedIds
    csvTransient.update { it.copy(isBusy = true, errorRes = null) }
    viewModelScope.launch {
      when (
        val res =
          manager.exportToUri(
            uri = uri,
            selectedIds = targetIds,
            userConfirmedPlaintextRisk = true,
          )
      ) {
        is CsvExportResult.Success -> {
          csvTransient.update {
            it.copy(
              isBusy = false,
              completedCount = res.count,
              explicitRiskConfirmed = false,
              errorRes = null,
            )
          }
          transient.update {
            it.copy(
              snackbarMessageRes = R.string.csv_export_success_snackbar,
              snackbarCountArg = res.count,
            )
          }
        }
        CsvExportResult.VaultLocked -> {
          csvTransient.update {
            it.copy(isBusy = false, errorRes = R.string.csv_error_vault_locked)
          }
        }
        CsvExportResult.ConfirmationRequired -> {
          csvTransient.update {
            it.copy(isBusy = false, errorRes = R.string.csv_error_confirmation_required)
          }
        }
        CsvExportResult.NoCredentialsSelected -> {
          csvTransient.update {
            it.copy(isBusy = false, errorRes = R.string.csv_error_none_selected)
          }
        }
        CsvExportResult.IoFailure -> {
          csvTransient.update {
            it.copy(isBusy = false, errorRes = R.string.backup_error_io)
          }
        }
      }
    }
  }

  fun dismissCsvModal() {
    pendingConfirmedCsvLaunch = false
    csvTransient.value = CsvModalTransient(isOpen = false)
  }

  // ---- CSV Import Flow ----

  fun onCsvImportUriSelected(uri: Uri) {
    val manager = csvExportManager ?: return
    viewModelScope.launch {
      when (val parsed = manager.parseCsvFromUri(uri)) {
        is CsvImportParseUriResult.Success -> {
          val report = manager.buildCsvImportPreview(parsed.parseResult)
          showCsvImportPreview(report)
        }
        CsvImportParseUriResult.VaultLocked -> {
          transient.update {
            it.copy(snackbarMessageRes = R.string.csv_error_vault_locked, snackbarCountArg = null)
          }
        }
        CsvImportParseUriResult.EmptyOrInvalid -> {
          transient.update {
            it.copy(snackbarMessageRes = R.string.csv_import_error_empty, snackbarCountArg = null)
          }
        }
        CsvImportParseUriResult.IoFailure -> {
          transient.update {
            it.copy(snackbarMessageRes = R.string.backup_error_io, snackbarCountArg = null)
          }
        }
      }
    }
  }

  fun showCsvImportPreview(report: CsvImportPreviewReport) {
    transient.update {
      it.copy(
        csvImportModal =
          CsvImportModalState(
            items = report.items,
            skippedMalformedRows = report.skippedMalformedRows,
            duplicateCount = report.duplicateCount,
            newCount = report.newCount,
            mergeMode = RestoreMergeMode.ADD_SKIP_DUPLICATES,
            explicitInsecureConfirmed = false,
          )
      )
    }
  }

  fun onCsvImportMergeModeSelected(mode: RestoreMergeMode) {
    transient.update { current ->
      current.copy(
        csvImportModal = current.csvImportModal?.copy(mergeMode = mode, errorRes = null)
      )
    }
  }

  fun onCsvImportConfirmChecked(confirmed: Boolean) {
    transient.update { current ->
      current.copy(
        csvImportModal =
          current.csvImportModal?.copy(explicitInsecureConfirmed = confirmed, errorRes = null)
      )
    }
  }

  fun confirmCsvImport() {
    val modal = transient.value.csvImportModal ?: return
    val manager = csvExportManager ?: return
    if (modal.isBusy) return
    if (!modal.explicitInsecureConfirmed) {
      transient.update {
        it.copy(csvImportModal = modal.copy(errorRes = R.string.csv_error_confirmation_required))
      }
      return
    }
    transient.update {
      it.copy(csvImportModal = modal.copy(isBusy = true, errorRes = null))
    }
    viewModelScope.launch {
      val credentials = modal.items.map { it.credential }
      when (
        val res =
          manager.applyCsvImport(
            items = credentials,
            mergeMode = modal.mergeMode,
            userConfirmedInsecureFormat = true,
          )
      ) {
        is CsvImportApplyResult.Success -> {
          transient.update {
            it.copy(
              csvImportModal = null,
              snackbarMessageRes = R.string.csv_import_success,
              snackbarCountArg = res.importedCount,
            )
          }
        }
        CsvImportApplyResult.VaultLocked -> {
          transient.update {
            it.copy(
              csvImportModal =
                it.csvImportModal?.copy(isBusy = false, errorRes = R.string.csv_error_vault_locked)
            )
          }
        }
        CsvImportApplyResult.ConfirmationRequired -> {
          transient.update {
            it.copy(
              csvImportModal =
                it.csvImportModal?.copy(isBusy = false, errorRes = R.string.csv_error_confirmation_required)
            )
          }
        }
        CsvImportApplyResult.EmptyOrInvalid -> {
          transient.update {
            it.copy(
              csvImportModal =
                it.csvImportModal?.copy(isBusy = false, errorRes = R.string.csv_import_error_empty)
            )
          }
        }
        CsvImportApplyResult.IoFailure -> {
          transient.update {
            it.copy(
              csvImportModal =
                it.csvImportModal?.copy(isBusy = false, errorRes = R.string.backup_error_io)
            )
          }
        }
      }
    }
  }

  fun dismissCsvImportModal() {
    transient.update { it.copy(csvImportModal = null) }
  }

  fun consumeSnackbar() {
    transient.update { it.copy(snackbarMessageRes = null, snackbarCountArg = null) }
  }
}
