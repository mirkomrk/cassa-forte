package com.example.ui.viewmodel

import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.documents.DocumentExpiryNotificationScheduler
import com.example.data.documents.DocumentFileStorage
import com.example.data.documents.DocumentRepository
import com.example.data.documents.NoOpDocumentExpiryNotificationScheduler
import com.example.data.security.AuthUnlockResult
import com.example.data.security.VaultAuthRepository
import com.example.data.security.VaultCryptoEngine
import com.example.data.security.VaultSessionManager
import com.example.model.DocumentExpiryEvaluator
import com.example.model.DocumentExpiryStatus
import com.example.model.DocumentSortOrder
import com.example.model.DocumentType
import com.example.model.VaultDocument
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import javax.crypto.Cipher

data class DocumentsAuthGateUiState(
  val activeMethod: LockAuthMethod = LockAuthMethod.PIN,
  val pinInput: String = "",
  val errorRes: Int? = null,
  val errorMessageText: String? = null,
  val lockoutRemainingSeconds: Long = 0L,
  val isVerifying: Boolean = false,
  val isPatternEnabled: Boolean = false,
  val isBiometricEnabled: Boolean = false,
  val isStrongBiometricAvailable: Boolean = false,
)

class DocumentsAuthGateViewModel(
  private val authRepository: VaultAuthRepository,
  private val sessionManager: VaultSessionManager,
) : ViewModel() {
  private val _uiState = MutableStateFlow(buildInitialState())
  val uiState: StateFlow<DocumentsAuthGateUiState> = _uiState.asStateFlow()

  private var lockoutTickerJob: Job? = null

  init {
    syncState()
  }

  private fun buildInitialState(): DocumentsAuthGateUiState =
    DocumentsAuthGateUiState(
      isPatternEnabled = authRepository.isPatternEnabled.value,
      isBiometricEnabled = authRepository.isBiometricEnabled.value,
      isStrongBiometricAvailable = authRepository.isStrongBiometricAvailable(),
      lockoutRemainingSeconds = authRepository.remainingLockoutSeconds(),
    )

  fun syncState() {
    val remaining = authRepository.remainingLockoutSeconds()
    _uiState.update { current ->
      current.copy(
        activeMethod =
          if (current.activeMethod == LockAuthMethod.PATTERN && !authRepository.isPatternEnabled.value) {
            LockAuthMethod.PIN
          } else {
            current.activeMethod
          },
        pinInput = "",
        errorRes = null,
        errorMessageText = null,
        isVerifying = false,
        lockoutRemainingSeconds = remaining,
        isPatternEnabled = authRepository.isPatternEnabled.value,
        isBiometricEnabled = authRepository.isBiometricEnabled.value,
        isStrongBiometricAvailable = authRepository.isStrongBiometricAvailable(),
      )
    }
    if (remaining > 0L) {
      startLockoutTicker()
    } else {
      lockoutTickerJob?.cancel()
    }
  }

  fun selectMethod(method: LockAuthMethod) {
    _uiState.update {
      it.copy(
        activeMethod = method,
        pinInput = "",
        errorRes = null,
        errorMessageText = null,
      )
    }
  }

  fun onPinDigit(digit: Char) {
    if (!digit.isDigit()) return
    val current = _uiState.value
    if (current.lockoutRemainingSeconds > 0L || current.isVerifying) return
    if (current.pinInput.length >= AuthViewModel.MAX_PIN_LENGTH) return
    _uiState.update {
      it.copy(pinInput = it.pinInput + digit, errorRes = null, errorMessageText = null)
    }
  }

  fun onPinBackspace() {
    val current = _uiState.value
    if (current.lockoutRemainingSeconds > 0L || current.isVerifying) return
    _uiState.update {
      it.copy(pinInput = it.pinInput.dropLast(1), errorRes = null, errorMessageText = null)
    }
  }

  fun onPinSubmit() {
    val current = _uiState.value
    if (current.lockoutRemainingSeconds > 0L || current.isVerifying) return
    if (current.pinInput.length < AuthViewModel.MIN_PIN_LENGTH) {
      _uiState.update { it.copy(errorRes = R.string.auth_setup_pin_too_short) }
      return
    }
    val pinChars = current.pinInput.toCharArray()
    _uiState.update {
      it.copy(isVerifying = true, pinInput = "", errorRes = null, errorMessageText = null)
    }
    viewModelScope.launch {
      handleUnlockResult(
        result = authRepository.verifyPinAndUnwrap(pinChars),
        wrongRes = R.string.auth_error_wrong_pin,
      )
    }
  }

  fun onPatternSubmit(nodes: List<Int>) {
    val current = _uiState.value
    if (current.lockoutRemainingSeconds > 0L || current.isVerifying) return
    if (nodes.size < 4) {
      _uiState.update { it.copy(errorRes = R.string.auth_error_pattern_short) }
      return
    }
    _uiState.update { it.copy(isVerifying = true, errorRes = null, errorMessageText = null) }
    viewModelScope.launch {
      handleUnlockResult(
        result = authRepository.verifyPatternAndUnwrap(nodes),
        wrongRes = R.string.auth_error_wrong_pattern,
      )
    }
  }

  fun createBiometricCipher(): Cipher? = authRepository.createBiometricUnlockCipher()

  fun onBiometricSuccess(authenticatedCipher: Cipher) {
    if (_uiState.value.isVerifying) return
    _uiState.update { it.copy(isVerifying = true, errorRes = null, errorMessageText = null) }
    viewModelScope.launch {
      handleUnlockResult(
        result = authRepository.unlockWithBiometricCipher(authenticatedCipher),
        wrongRes = R.string.auth_error_biometric_failed,
      )
    }
  }

  fun onBiometricError(message: String?) {
    _uiState.update {
      it.copy(
        isVerifying = false,
        errorRes = if (message.isNullOrBlank()) R.string.auth_error_biometric_failed else null,
        errorMessageText = message?.takeIf { msg -> msg.isNotBlank() },
      )
    }
  }

  private fun handleUnlockResult(result: AuthUnlockResult, wrongRes: Int) {
    when (result) {
      is AuthUnlockResult.Success -> {
        VaultCryptoEngine.wipe(result.masterKey)
        lockoutTickerJob?.cancel()
        _uiState.update {
          it.copy(
            pinInput = "",
            isVerifying = false,
            errorRes = null,
            errorMessageText = null,
            lockoutRemainingSeconds = 0L,
          )
        }
        sessionManager.unlockDocumentsSection()
      }
      is AuthUnlockResult.Failed -> {
        _uiState.update {
          it.copy(isVerifying = false, errorRes = wrongRes, errorMessageText = null)
        }
      }
      is AuthUnlockResult.LockedOut -> {
        _uiState.update {
          it.copy(
            isVerifying = false,
            errorRes = null,
            errorMessageText = null,
            lockoutRemainingSeconds = result.remainingSeconds,
          )
        }
        startLockoutTicker()
      }
      AuthUnlockResult.KeystoreLost -> {
        _uiState.update { it.copy(isVerifying = false, pinInput = "") }
        sessionManager.lock()
      }
    }
  }

  private fun startLockoutTicker() {
    lockoutTickerJob?.cancel()
    lockoutTickerJob =
      viewModelScope.launch {
        while (true) {
          val remaining = authRepository.remainingLockoutSeconds()
          _uiState.update { it.copy(lockoutRemainingSeconds = remaining) }
          if (remaining <= 0L) break
          delay(500L)
        }
      }
  }
}

sealed interface DocumentsListFilter {
  data object All : DocumentsListFilter
  data object ExpiringSoon : DocumentsListFilter
  data class ByType(val type: DocumentType) : DocumentsListFilter
}

data class DocumentsListUiState(
  val searchQuery: String = "",
  val activeFilter: DocumentsListFilter = DocumentsListFilter.All,
  val sortOrder: DocumentSortOrder = DocumentSortOrder.NAME_ASC,
  val documents: List<VaultDocument> = emptyList(),
  val totalCount: Int = 0,
  val expiringOrExpiredCount: Int = 0,
)

class DocumentsListViewModel(
  private val repository: DocumentRepository,
  private val notificationScheduler: DocumentExpiryNotificationScheduler = NoOpDocumentExpiryNotificationScheduler,
) : ViewModel() {
  private val searchQuery = MutableStateFlow("")
  private val activeFilter = MutableStateFlow<DocumentsListFilter>(DocumentsListFilter.All)
  private val sortOrder = MutableStateFlow(DocumentSortOrder.NAME_ASC)

  val uiState: StateFlow<DocumentsListUiState> =
    combine(
      repository.documents,
      searchQuery,
      activeFilter,
      sortOrder,
    ) { allDocs, query, filter, sort ->
      val now = System.currentTimeMillis()
      val expiringCount =
        allDocs.count { doc ->
          val status = DocumentExpiryEvaluator.evaluate(doc.expiryDateMillis, now).status
          status == DocumentExpiryStatus.EXPIRING_SOON || status == DocumentExpiryStatus.EXPIRED
        }

      val byFilter =
        when (filter) {
          DocumentsListFilter.All -> allDocs
          DocumentsListFilter.ExpiringSoon ->
            allDocs.filter { doc ->
              val status = DocumentExpiryEvaluator.evaluate(doc.expiryDateMillis, now).status
              status == DocumentExpiryStatus.EXPIRING_SOON ||
                status == DocumentExpiryStatus.EXPIRED
            }
          is DocumentsListFilter.ByType -> allDocs.filter { it.type == filter.type }
        }

      val trimmed = query.trim()
      val bySearch =
        if (trimmed.isEmpty()) {
          byFilter
        } else {
          byFilter.filter { doc ->
            doc.name.contains(trimmed, ignoreCase = true) ||
              doc.displayTypeName.contains(trimmed, ignoreCase = true) ||
              doc.type.italianName.contains(trimmed, ignoreCase = true) ||
              doc.holderName.contains(trimmed, ignoreCase = true) ||
              doc.issuingAuthority.contains(trimmed, ignoreCase = true) ||
              doc.documentNumber.contains(trimmed, ignoreCase = true)
          }
        }

      val sorted =
        when (sort) {
          DocumentSortOrder.NAME_ASC ->
            bySearch.sortedBy { it.name.lowercase(Locale.getDefault()) }
          DocumentSortOrder.EXPIRY_ASC ->
            bySearch.sortedWith(
              compareBy<VaultDocument>(
                { it.expiryDateMillis == null },
                { it.expiryDateMillis ?: Long.MAX_VALUE },
                { it.name.lowercase(Locale.getDefault()) },
              )
            )
          DocumentSortOrder.UPDATED_DESC ->
            bySearch.sortedWith(
              compareByDescending<VaultDocument> { it.updatedAtMillis }
                .thenBy { it.name.lowercase(Locale.getDefault()) }
            )
        }

      notificationScheduler.syncAll(allDocs)

      DocumentsListUiState(
        searchQuery = query,
        activeFilter = filter,
        sortOrder = sort,
        documents = sorted,
        totalCount = allDocs.size,
        expiringOrExpiredCount = expiringCount,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = DocumentsListUiState(),
    )

  fun onSearchQueryChange(query: String) {
    searchQuery.value = query
  }

  fun onFilterSelected(filter: DocumentsListFilter) {
    activeFilter.value = filter
  }

  fun onSortOrderSelected(order: DocumentSortOrder) {
    sortOrder.value = order
  }

  fun cycleSortOrder() {
    sortOrder.update { current ->
      when (current) {
        DocumentSortOrder.NAME_ASC -> DocumentSortOrder.EXPIRY_ASC
        DocumentSortOrder.EXPIRY_ASC -> DocumentSortOrder.UPDATED_DESC
        DocumentSortOrder.UPDATED_DESC -> DocumentSortOrder.NAME_ASC
      }
    }
  }
}

data class AddEditDocumentUiState(
  val isEditMode: Boolean = false,
  val name: String = "",
  val type: DocumentType = DocumentType.IDENTITY_CARD,
  val customTypeName: String = "",
  val holderName: String = "",
  val documentNumber: String = "",
  val issueDateMillis: Long? = null,
  val expiryDateMillis: Long? = null,
  val issuingAuthority: String = "",
  val frontImagePath: String = "",
  val backImagePath: String = "",
  val frontPreviewBitmap: ImageBitmap? = null,
  val backPreviewBitmap: ImageBitmap? = null,
  val pdfPath: String = "",
  val pdfFileName: String = "",
  val notes: String = "",
  val notifyOneMonthBefore: Boolean = false,
  val isBusyAttachment: Boolean = false,
  val isSaving: Boolean = false,
  val showNameError: Boolean = false,
  val showCustomTypeError: Boolean = false,
  val feedbackErrorRes: Int? = null,
)

class AddEditDocumentViewModel(
  private val repository: DocumentRepository,
  private val fileStorage: DocumentFileStorage? = null,
  private val documentId: String? = null,
  private val notificationScheduler: DocumentExpiryNotificationScheduler = NoOpDocumentExpiryNotificationScheduler,
) : ViewModel() {
  private val _uiState = MutableStateFlow(AddEditDocumentUiState(isEditMode = !documentId.isNullOrBlank()))
  val uiState: StateFlow<AddEditDocumentUiState> = _uiState.asStateFlow()

  private var existingCreatedAtMillis: Long? = null
  private val pendingAttachments = mutableSetOf<String>()
  private val savedKeptAttachments = mutableSetOf<String>()
  private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  init {
    if (!documentId.isNullOrBlank()) {
      viewModelScope.launch {
        repository.getDocument(documentId)?.let { existing ->
          existingCreatedAtMillis = existing.createdAtMillis
          val frontBmp =
            if (existing.frontImagePath.isNotBlank()) {
              fileStorage?.decodeImageBitmap(existing.frontImagePath, maxDimensionPx = 900)
            } else {
              null
            }
          val backBmp =
            if (existing.backImagePath.isNotBlank()) {
              fileStorage?.decodeImageBitmap(existing.backImagePath, maxDimensionPx = 900)
            } else {
              null
            }
          _uiState.update {
            it.copy(
              isEditMode = true,
              name = existing.name,
              type = existing.type,
              customTypeName = existing.customTypeName,
              holderName = existing.holderName,
              documentNumber = existing.documentNumber,
              issueDateMillis = existing.issueDateMillis,
              expiryDateMillis = existing.expiryDateMillis,
              issuingAuthority = existing.issuingAuthority,
              frontImagePath = existing.frontImagePath,
              backImagePath = existing.backImagePath,
              frontPreviewBitmap = frontBmp,
              backPreviewBitmap = backBmp,
              pdfPath = existing.pdfPath,
              pdfFileName = existing.pdfFileName,
              notes = existing.notes,
              notifyOneMonthBefore = existing.notifyOneMonthBefore && existing.expiryDateMillis != null,
            )
          }
        }
      }
    }
  }

  fun onNameChange(value: String) {
    _uiState.update { it.copy(name = value, showNameError = false) }
  }

  fun onTypeSelected(type: DocumentType) {
    _uiState.update { it.copy(type = type, showCustomTypeError = false) }
  }

  fun onCustomTypeNameChange(value: String) {
    _uiState.update { it.copy(customTypeName = value, showCustomTypeError = false) }
  }

  fun onHolderNameChange(value: String) {
    _uiState.update { it.copy(holderName = value) }
  }

  fun onDocumentNumberChange(value: String) {
    _uiState.update { it.copy(documentNumber = value) }
  }

  fun onIssueDateSelected(millis: Long?) {
    _uiState.update { it.copy(issueDateMillis = millis) }
  }

  fun onExpiryDateSelected(millis: Long?) {
    _uiState.update {
      it.copy(
        expiryDateMillis = millis,
        notifyOneMonthBefore = if (millis == null) false else it.notifyOneMonthBefore,
      )
    }
  }

  fun onNotifyOneMonthBeforeChanged(enabled: Boolean) {
    _uiState.update { state ->
      state.copy(notifyOneMonthBefore = enabled && state.expiryDateMillis != null)
    }
  }

  fun onAuthorityChange(value: String) {
    _uiState.update { it.copy(issuingAuthority = value) }
  }

  fun onNotesChange(value: String) {
    _uiState.update { it.copy(notes = value) }
  }

  fun onCapturedFrontImageBytes(bytes: ByteArray) {
    val storage = fileStorage ?: return
    _uiState.update { it.copy(isBusyAttachment = true, feedbackErrorRes = null) }
    viewModelScope.launch {
      val path = storage.saveImageFromBytes(bytes)
      VaultCryptoEngine.wipe(bytes)
      if (path != null) {
        pendingAttachments.add(path)
        val preview = storage.decodeImageBitmap(path, maxDimensionPx = 900)
        _uiState.update {
          it.copy(
            frontImagePath = path,
            frontPreviewBitmap = preview,
            isBusyAttachment = false,
          )
        }
      } else {
        _uiState.update {
          it.copy(isBusyAttachment = false, feedbackErrorRes = R.string.doc_error_image_import)
        }
      }
    }
  }

  fun onCapturedBackImageBytes(bytes: ByteArray) {
    val storage = fileStorage ?: return
    _uiState.update { it.copy(isBusyAttachment = true, feedbackErrorRes = null) }
    viewModelScope.launch {
      val path = storage.saveImageFromBytes(bytes)
      VaultCryptoEngine.wipe(bytes)
      if (path != null) {
        pendingAttachments.add(path)
        val preview = storage.decodeImageBitmap(path, maxDimensionPx = 900)
        _uiState.update {
          it.copy(
            backImagePath = path,
            backPreviewBitmap = preview,
            isBusyAttachment = false,
          )
        }
      } else {
        _uiState.update {
          it.copy(isBusyAttachment = false, feedbackErrorRes = R.string.doc_error_image_import)
        }
      }
    }
  }

  fun onFrontImagePicked(uri: Uri) {
    val storage = fileStorage ?: return
    _uiState.update { it.copy(isBusyAttachment = true, feedbackErrorRes = null) }
    viewModelScope.launch {
      val path = storage.saveImageFromUri(uri)
      if (path != null) {
        pendingAttachments.add(path)
        val preview = storage.decodeImageBitmap(path, maxDimensionPx = 900)
        _uiState.update {
          it.copy(
            frontImagePath = path,
            frontPreviewBitmap = preview,
            isBusyAttachment = false,
          )
        }
      } else {
        _uiState.update {
          it.copy(isBusyAttachment = false, feedbackErrorRes = R.string.doc_error_image_import)
        }
      }
    }
  }

  fun onBackImagePicked(uri: Uri) {
    val storage = fileStorage ?: return
    _uiState.update { it.copy(isBusyAttachment = true, feedbackErrorRes = null) }
    viewModelScope.launch {
      val path = storage.saveImageFromUri(uri)
      if (path != null) {
        pendingAttachments.add(path)
        val preview = storage.decodeImageBitmap(path, maxDimensionPx = 900)
        _uiState.update {
          it.copy(
            backImagePath = path,
            backPreviewBitmap = preview,
            isBusyAttachment = false,
          )
        }
      } else {
        _uiState.update {
          it.copy(isBusyAttachment = false, feedbackErrorRes = R.string.doc_error_image_import)
        }
      }
    }
  }

  fun onRemoveFrontImage() {
    _uiState.update { it.copy(frontImagePath = "", frontPreviewBitmap = null) }
  }

  fun onRemoveBackImage() {
    _uiState.update { it.copy(backImagePath = "", backPreviewBitmap = null) }
  }

  fun onPdfPicked(uri: Uri) {
    val storage = fileStorage ?: return
    _uiState.update { it.copy(isBusyAttachment = true, feedbackErrorRes = null) }
    viewModelScope.launch {
      val res = storage.savePdfFromUri(uri)
      if (res != null) {
        pendingAttachments.add(res.attachmentId)
        _uiState.update {
          it.copy(
            pdfPath = res.attachmentId,
            pdfFileName = res.displayName,
            isBusyAttachment = false,
          )
        }
      } else {
        _uiState.update {
          it.copy(isBusyAttachment = false, feedbackErrorRes = R.string.doc_error_pdf_import)
        }
      }
    }
  }

  fun onRemovePdf() {
    _uiState.update { it.copy(pdfPath = "", pdfFileName = "") }
  }

  fun consumeFeedbackError() {
    _uiState.update { it.copy(feedbackErrorRes = null) }
  }

  fun saveDocument(onSaved: () -> Unit) {
    val current = _uiState.value
    if (current.isSaving || current.isBusyAttachment) return

    val trimmedName = current.name.trim()
    val customInvalid =
      current.type == DocumentType.CUSTOM && current.customTypeName.trim().isBlank()
    if (trimmedName.isBlank() || customInvalid) {
      _uiState.update {
        it.copy(
          showNameError = trimmedName.isBlank(),
          showCustomTypeError = customInvalid,
        )
      }
      return
    }

    val now = System.currentTimeMillis()
    val targetId = documentId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
    savedKeptAttachments.clear()
    listOf(current.frontImagePath, current.backImagePath, current.pdfPath)
      .filter { it.isNotBlank() }
      .forEach { savedKeptAttachments.add(it) }

    _uiState.update { it.copy(isSaving = true) }
    viewModelScope.launch {
      val docToSave =
        VaultDocument(
          id = targetId,
          name = trimmedName,
          type = current.type,
          customTypeName =
            if (current.type == DocumentType.CUSTOM) current.customTypeName.trim() else "",
          holderName = current.holderName.trim(),
          documentNumber = current.documentNumber.trim(),
          issueDateMillis = current.issueDateMillis,
          expiryDateMillis = current.expiryDateMillis,
          issuingAuthority = current.issuingAuthority.trim(),
          frontImagePath = current.frontImagePath,
          backImagePath = current.backImagePath,
          pdfPath = current.pdfPath,
          pdfFileName = if (current.pdfPath.isNotBlank()) current.pdfFileName else "",
          notes = current.notes.trim(),
          notifyOneMonthBefore = current.notifyOneMonthBefore && current.expiryDateMillis != null,
          createdAtMillis = existingCreatedAtMillis ?: now,
          updatedAtMillis = now,
        )
      repository.saveDocument(docToSave)
      notificationScheduler.syncForDocument(docToSave)
      _uiState.update { it.copy(isSaving = false) }
      onSaved()
    }
  }

  override fun onCleared() {
    super.onCleared()
    val storage = fileStorage ?: return
    val orphaned = pendingAttachments.filter { it !in savedKeptAttachments }
    if (orphaned.isNotEmpty()) {
      cleanupScope.launch {
        orphaned.forEach { storage.deleteAttachment(it) }
      }
    }
  }
}

sealed interface DocumentDetailUiState {
  data object NotFound : DocumentDetailUiState
  data class Loaded(
    val document: VaultDocument,
    val frontBitmap: ImageBitmap? = null,
    val backBitmap: ImageBitmap? = null,
    val pdfPageCount: Int = 0,
    val isBusyAttachment: Boolean = false,
    val fullscreenImageTitle: String? = null,
    val fullscreenImageBitmap: ImageBitmap? = null,
    val showFullscreenPdf: Boolean = false,
    val pdfCurrentPage: Int = 0,
    val pdfPageBitmap: ImageBitmap? = null,
    val isLoadingPdfPage: Boolean = false,
    val showDeleteDialog: Boolean = false,
    val feedbackErrorRes: Int? = null,
  ) : DocumentDetailUiState
}

private data class DocumentDetailModalState(
  val frontBitmap: ImageBitmap? = null,
  val backBitmap: ImageBitmap? = null,
  val pdfPageCount: Int = 0,
  val loadedFrontPath: String = "",
  val loadedBackPath: String = "",
  val loadedPdfPath: String = "",
  val isBusyAttachment: Boolean = false,
  val fullscreenImageTitle: String? = null,
  val fullscreenImageBitmap: ImageBitmap? = null,
  val showFullscreenPdf: Boolean = false,
  val pdfCurrentPage: Int = 0,
  val pdfPageBitmap: ImageBitmap? = null,
  val isLoadingPdfPage: Boolean = false,
  val showDeleteDialog: Boolean = false,
  val feedbackErrorRes: Int? = null,
)

class DocumentDetailViewModel(
  private val documentId: String,
  private val repository: DocumentRepository,
  private val fileStorage: DocumentFileStorage? = null,
  private val notificationScheduler: DocumentExpiryNotificationScheduler = NoOpDocumentExpiryNotificationScheduler,
) : ViewModel() {
  private val modalState = MutableStateFlow(DocumentDetailModalState())

  val uiState: StateFlow<DocumentDetailUiState> =
    combine(
      repository.observeDocument(documentId),
      modalState,
    ) { doc, modal ->
      if (doc == null) {
        DocumentDetailUiState.NotFound
      } else {
        DocumentDetailUiState.Loaded(
          document = doc,
          frontBitmap = modal.frontBitmap,
          backBitmap = modal.backBitmap,
          pdfPageCount = modal.pdfPageCount,
          isBusyAttachment = modal.isBusyAttachment,
          fullscreenImageTitle = modal.fullscreenImageTitle,
          fullscreenImageBitmap = modal.fullscreenImageBitmap,
          showFullscreenPdf = modal.showFullscreenPdf,
          pdfCurrentPage = modal.pdfCurrentPage,
          pdfPageBitmap = modal.pdfPageBitmap,
          isLoadingPdfPage = modal.isLoadingPdfPage,
          showDeleteDialog = modal.showDeleteDialog,
          feedbackErrorRes = modal.feedbackErrorRes,
        )
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = DocumentDetailUiState.NotFound,
    )

  init {
    viewModelScope.launch {
      repository.observeDocument(documentId).collect { doc ->
        if (doc == null) {
          modalState.update {
            it.copy(
              frontBitmap = null,
              backBitmap = null,
              pdfPageCount = 0,
              loadedFrontPath = "",
              loadedBackPath = "",
              loadedPdfPath = "",
            )
          }
          return@collect
        }
        val current = modalState.value
        val storage = fileStorage ?: return@collect
        if (doc.frontImagePath != current.loadedFrontPath) {
          val bmp =
            if (doc.frontImagePath.isNotBlank()) storage.decodeImageBitmap(doc.frontImagePath, 1200)
            else null
          modalState.update { it.copy(frontBitmap = bmp, loadedFrontPath = doc.frontImagePath) }
        }
        if (doc.backImagePath != current.loadedBackPath) {
          val bmp =
            if (doc.backImagePath.isNotBlank()) storage.decodeImageBitmap(doc.backImagePath, 1200)
            else null
          modalState.update { it.copy(backBitmap = bmp, loadedBackPath = doc.backImagePath) }
        }
        if (doc.pdfPath != current.loadedPdfPath) {
          val count = if (doc.pdfPath.isNotBlank()) storage.getPdfPageCount(doc.pdfPath) else 0
          modalState.update { it.copy(pdfPageCount = count, loadedPdfPath = doc.pdfPath) }
        }
      }
    }
  }

  fun openFullscreenFront(title: String) {
    val doc = (uiState.value as? DocumentDetailUiState.Loaded)?.document ?: return
    if (doc.frontImagePath.isBlank()) return
    val fallback = modalState.value.frontBitmap
    modalState.update {
      it.copy(fullscreenImageTitle = title, fullscreenImageBitmap = fallback)
    }
    viewModelScope.launch {
      val hiRes = fileStorage?.decodeImageBitmap(doc.frontImagePath, maxDimensionPx = 2200) ?: return@launch
      modalState.update {
        if (it.fullscreenImageTitle == title) it.copy(fullscreenImageBitmap = hiRes) else it
      }
    }
  }

  fun openFullscreenBack(title: String) {
    val doc = (uiState.value as? DocumentDetailUiState.Loaded)?.document ?: return
    if (doc.backImagePath.isBlank()) return
    val fallback = modalState.value.backBitmap
    modalState.update {
      it.copy(fullscreenImageTitle = title, fullscreenImageBitmap = fallback)
    }
    viewModelScope.launch {
      val hiRes = fileStorage?.decodeImageBitmap(doc.backImagePath, maxDimensionPx = 2200) ?: return@launch
      modalState.update {
        if (it.fullscreenImageTitle == title) it.copy(fullscreenImageBitmap = hiRes) else it
      }
    }
  }

  fun dismissFullscreenImage() {
    modalState.update { it.copy(fullscreenImageTitle = null, fullscreenImageBitmap = null) }
  }

  fun openFullscreenPdf() {
    val doc = (uiState.value as? DocumentDetailUiState.Loaded)?.document ?: return
    if (doc.pdfPath.isBlank()) return
    modalState.update {
      it.copy(
        showFullscreenPdf = true,
        pdfCurrentPage = 0,
        pdfPageBitmap = null,
        isLoadingPdfPage = true,
      )
    }
    loadPdfPage(doc.pdfPath, 0)
  }

  fun selectPdfPage(pageIndex: Int) {
    val doc = (uiState.value as? DocumentDetailUiState.Loaded)?.document ?: return
    if (doc.pdfPath.isBlank()) return
    val maxIdx = (modalState.value.pdfPageCount - 1).coerceAtLeast(0)
    val clamped = pageIndex.coerceIn(0, maxIdx)
    modalState.update { it.copy(pdfCurrentPage = clamped, isLoadingPdfPage = true) }
    loadPdfPage(doc.pdfPath, clamped)
  }

  fun dismissFullscreenPdf() {
    modalState.update {
      it.copy(showFullscreenPdf = false, pdfPageBitmap = null, isLoadingPdfPage = false)
    }
  }

  private fun loadPdfPage(attachmentId: String, pageIndex: Int) {
    val storage = fileStorage ?: return
    viewModelScope.launch {
      val result = storage.renderPdfPage(attachmentId, pageIndex, targetWidthPx = 1500)
      modalState.update { state ->
        if (!state.showFullscreenPdf || state.pdfCurrentPage != pageIndex) {
          state
        } else {
          state.copy(
            pdfPageBitmap = result?.bitmap,
            pdfPageCount = result?.pageCount ?: state.pdfPageCount,
            isLoadingPdfPage = false,
          )
        }
      }
    }
  }

  fun replaceFrontFromBytes(bytes: ByteArray) {
    val storage = fileStorage ?: return
    modalState.update { it.copy(isBusyAttachment = true, feedbackErrorRes = null) }
    viewModelScope.launch {
      val newPath = storage.saveImageFromBytes(bytes)
      VaultCryptoEngine.wipe(bytes)
      if (newPath != null) {
        val current = repository.getDocument(documentId)
        if (current != null) {
          repository.saveDocument(
            current.copy(frontImagePath = newPath, updatedAtMillis = System.currentTimeMillis())
          )
        } else {
          storage.deleteAttachment(newPath)
        }
        modalState.update { it.copy(isBusyAttachment = false) }
      } else {
        modalState.update {
          it.copy(isBusyAttachment = false, feedbackErrorRes = R.string.doc_error_image_import)
        }
      }
    }
  }

  fun replaceFrontFromUri(uri: Uri) {
    val storage = fileStorage ?: return
    modalState.update { it.copy(isBusyAttachment = true, feedbackErrorRes = null) }
    viewModelScope.launch {
      val newPath = storage.saveImageFromUri(uri)
      if (newPath != null) {
        val current = repository.getDocument(documentId)
        if (current != null) {
          repository.saveDocument(
            current.copy(frontImagePath = newPath, updatedAtMillis = System.currentTimeMillis())
          )
        } else {
          storage.deleteAttachment(newPath)
        }
        modalState.update { it.copy(isBusyAttachment = false) }
      } else {
        modalState.update {
          it.copy(isBusyAttachment = false, feedbackErrorRes = R.string.doc_error_image_import)
        }
      }
    }
  }

  fun removeFrontImage() {
    viewModelScope.launch {
      val current = repository.getDocument(documentId) ?: return@launch
      repository.saveDocument(
        current.copy(frontImagePath = "", updatedAtMillis = System.currentTimeMillis())
      )
    }
  }

  fun replaceBackFromBytes(bytes: ByteArray) {
    val storage = fileStorage ?: return
    modalState.update { it.copy(isBusyAttachment = true, feedbackErrorRes = null) }
    viewModelScope.launch {
      val newPath = storage.saveImageFromBytes(bytes)
      VaultCryptoEngine.wipe(bytes)
      if (newPath != null) {
        val current = repository.getDocument(documentId)
        if (current != null) {
          repository.saveDocument(
            current.copy(backImagePath = newPath, updatedAtMillis = System.currentTimeMillis())
          )
        } else {
          storage.deleteAttachment(newPath)
        }
        modalState.update { it.copy(isBusyAttachment = false) }
      } else {
        modalState.update {
          it.copy(isBusyAttachment = false, feedbackErrorRes = R.string.doc_error_image_import)
        }
      }
    }
  }

  fun replaceBackFromUri(uri: Uri) {
    val storage = fileStorage ?: return
    modalState.update { it.copy(isBusyAttachment = true, feedbackErrorRes = null) }
    viewModelScope.launch {
      val newPath = storage.saveImageFromUri(uri)
      if (newPath != null) {
        val current = repository.getDocument(documentId)
        if (current != null) {
          repository.saveDocument(
            current.copy(backImagePath = newPath, updatedAtMillis = System.currentTimeMillis())
          )
        } else {
          storage.deleteAttachment(newPath)
        }
        modalState.update { it.copy(isBusyAttachment = false) }
      } else {
        modalState.update {
          it.copy(isBusyAttachment = false, feedbackErrorRes = R.string.doc_error_image_import)
        }
      }
    }
  }

  fun removeBackImage() {
    viewModelScope.launch {
      val current = repository.getDocument(documentId) ?: return@launch
      repository.saveDocument(
        current.copy(backImagePath = "", updatedAtMillis = System.currentTimeMillis())
      )
    }
  }

  fun replacePdfFromUri(uri: Uri) {
    val storage = fileStorage ?: return
    modalState.update { it.copy(isBusyAttachment = true, feedbackErrorRes = null) }
    viewModelScope.launch {
      val res = storage.savePdfFromUri(uri)
      if (res != null) {
        val current = repository.getDocument(documentId)
        if (current != null) {
          repository.saveDocument(
            current.copy(
              pdfPath = res.attachmentId,
              pdfFileName = res.displayName,
              updatedAtMillis = System.currentTimeMillis(),
            )
          )
        } else {
          storage.deleteAttachment(res.attachmentId)
        }
        modalState.update { it.copy(isBusyAttachment = false) }
      } else {
        modalState.update {
          it.copy(isBusyAttachment = false, feedbackErrorRes = R.string.doc_error_pdf_import)
        }
      }
    }
  }

  fun removePdf() {
    viewModelScope.launch {
      val current = repository.getDocument(documentId) ?: return@launch
      repository.saveDocument(
        current.copy(
          pdfPath = "",
          pdfFileName = "",
          updatedAtMillis = System.currentTimeMillis(),
        )
      )
    }
  }

  fun openDeleteDialog() {
    modalState.update { it.copy(showDeleteDialog = true) }
  }

  fun dismissDeleteDialog() {
    modalState.update { it.copy(showDeleteDialog = false) }
  }

  fun confirmDelete(onDeleted: () -> Unit) {
    modalState.update { it.copy(showDeleteDialog = false) }
    viewModelScope.launch {
      repository.deleteDocument(documentId)
      notificationScheduler.cancelForDocument(documentId)
      onDeleted()
    }
  }

  fun consumeFeedbackError() {
    modalState.update { it.copy(feedbackErrorRes = null) }
  }
}
