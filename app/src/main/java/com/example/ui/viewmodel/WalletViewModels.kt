package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.icons.IconStorageManager
import com.example.data.wallet.DecodedWalletCode
import com.example.data.wallet.WalletCodeRenderer
import com.example.data.wallet.WalletCodeValidationResult
import com.example.data.wallet.WalletImageBarcodeDecoder
import com.example.data.wallet.WalletImageDecodeResult
import com.example.data.wallet.WalletRepository
import com.example.model.WalletCard
import com.example.model.WalletCategory
import com.example.model.WalletCodeFormat
import com.example.model.WalletDisplayCodePreference
import com.example.model.WalletSortOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface WalletListFilter {
  data object All : WalletListFilter
  data object Favorites : WalletListFilter
  data class Category(val category: WalletCategory) : WalletListFilter
}

data class WalletListUiState(
  val cards: List<WalletCard> = emptyList(),
  val totalCardsCount: Int = 0,
  val searchQuery: String = "",
  val filter: WalletListFilter = WalletListFilter.All,
  val sortOrder: WalletSortOrder = WalletSortOrder.FAVORITES_FIRST,
)

class WalletListViewModel(
  private val repository: WalletRepository,
) : ViewModel() {
  private val searchQuery = MutableStateFlow("")
  private val activeFilter = MutableStateFlow<WalletListFilter>(WalletListFilter.All)
  private val sortOrder = MutableStateFlow(WalletSortOrder.FAVORITES_FIRST)

  val uiState: StateFlow<WalletListUiState> =
    combine(
      repository.cards,
      searchQuery,
      activeFilter,
      sortOrder,
    ) { allCards, query, filter, sort ->
      val trimmedQuery = query.trim().lowercase()
      val filtered =
        allCards.filter { card ->
          val matchesFilter =
            when (filter) {
              WalletListFilter.All -> true
              WalletListFilter.Favorites -> card.isFavorite
              is WalletListFilter.Category -> card.category == filter.category
            }
          val matchesQuery =
            if (trimmedQuery.isEmpty()) {
              true
            } else {
              card.storeName.lowercase().contains(trimmedQuery) ||
                card.cardName.lowercase().contains(trimmedQuery) ||
                card.cardNumber.lowercase().contains(trimmedQuery) ||
                card.category.italianName.lowercase().contains(trimmedQuery) ||
                card.notes.lowercase().contains(trimmedQuery)
            }
          matchesFilter && matchesQuery
        }

      val sorted =
        when (sort) {
          WalletSortOrder.ALPHABETICAL ->
            filtered.sortedWith(
              compareBy<WalletCard> { it.storeName.lowercase() }
                .thenBy { it.cardName.lowercase() }
            )
          WalletSortOrder.FAVORITES_FIRST ->
            filtered.sortedWith(
              compareByDescending<WalletCard> { it.isFavorite }
                .thenBy { it.storeName.lowercase() }
                .thenBy { it.cardName.lowercase() }
            )
        }

      WalletListUiState(
        cards = sorted,
        totalCardsCount = allCards.size,
        searchQuery = query,
        filter = filter,
        sortOrder = sort,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = WalletListUiState(),
    )

  fun onSearchQueryChange(query: String) {
    searchQuery.value = query
  }

  fun onFilterSelected(filter: WalletListFilter) {
    activeFilter.value = filter
  }

  fun onSortOrderSelected(order: WalletSortOrder) {
    sortOrder.value = order
  }

  fun onToggleFavorite(cardId: String) {
    viewModelScope.launch {
      repository.toggleFavorite(cardId)
    }
  }
}

data class AddEditWalletCardUiState(
  val isEditMode: Boolean = false,
  val storeName: String = "",
  val cardName: String = "",
  val category: WalletCategory = WalletCategory.SUPERMARKET,
  val cardNumber: String = "",
  val barcodeValue: String = "",
  val barcodeFormat: WalletCodeFormat = WalletCodeFormat.EAN_13,
  val qrCodeValue: String = "",
  val customLogoPath: String = "",
  val notes: String = "",
  val isFavorite: Boolean = false,
  val isSaving: Boolean = false,
  val isDecodingImage: Boolean = false,
  val storeNameError: Boolean = false,
  val barcodeErrorRes: Int? = null,
  val feedbackMessageRes: Int? = null,
)

class AddEditWalletCardViewModel(
  private val repository: WalletRepository,
  private val cardId: String? = null,
  private val iconStorageManager: IconStorageManager? = null,
  private val appContext: Context? = null,
) : ViewModel() {

  private val _uiState = MutableStateFlow(AddEditWalletCardUiState(isEditMode = cardId != null))
  val uiState: StateFlow<AddEditWalletCardUiState> = _uiState

  private var originalLogoPath: String = ""
  private val pendingCleanupLogoPaths = mutableListOf<String>()

  init {
    if (cardId != null) {
      viewModelScope.launch {
        val existing = repository.getCard(cardId)
        if (existing != null) {
          originalLogoPath = existing.logoPath
          _uiState.update {
            it.copy(
              isEditMode = true,
              storeName = existing.storeName,
              cardName = existing.cardName,
              category = existing.category,
              cardNumber = existing.cardNumber,
              barcodeValue = existing.barcodeValue,
              barcodeFormat = existing.barcodeFormat,
              qrCodeValue = existing.qrCodeValue,
              customLogoPath = existing.logoPath,
              notes = existing.notes,
              isFavorite = existing.isFavorite,
            )
          }
        }
      }
    }
  }

  fun onStoreNameChange(value: String) {
    _uiState.update { it.copy(storeName = value, storeNameError = false) }
  }

  fun onCardNameChange(value: String) {
    _uiState.update { it.copy(cardName = value) }
  }

  fun onCategorySelected(category: WalletCategory) {
    _uiState.update { it.copy(category = category) }
  }

  fun onCardNumberChange(value: String) {
    _uiState.update { it.copy(cardNumber = value) }
  }

  fun onBarcodeValueChange(value: String) {
    _uiState.update { it.copy(barcodeValue = value, barcodeErrorRes = null) }
  }

  fun onBarcodeFormatSelected(format: WalletCodeFormat) {
    _uiState.update { it.copy(barcodeFormat = format, barcodeErrorRes = null) }
  }

  fun onQrCodeValueChange(value: String) {
    _uiState.update { it.copy(qrCodeValue = value) }
  }

  fun onNotesChange(value: String) {
    _uiState.update { it.copy(notes = value) }
  }

  fun onFavoriteToggle() {
    _uiState.update { it.copy(isFavorite = !it.isFavorite) }
  }

  fun onCodeScannedFromCamera(decoded: DecodedWalletCode) {
    applyDetectedCode(decoded, preferQrTarget = null)
  }

  fun onLogoImagePicked(uri: Uri) {
    val storage = iconStorageManager ?: return
    viewModelScope.launch {
      val path = storage.saveFromUri(uri)
      if (path != null) {
        val currentPath = _uiState.value.customLogoPath
        if (currentPath.isNotBlank() && currentPath != originalLogoPath) {
          pendingCleanupLogoPaths.add(currentPath)
        }
        _uiState.update { it.copy(customLogoPath = path, feedbackMessageRes = null) }
      } else {
        _uiState.update { it.copy(feedbackMessageRes = R.string.wallet_error_logo_import) }
      }
    }
  }

  fun onRemoveLogo() {
    val currentPath = _uiState.value.customLogoPath
    if (currentPath.isNotBlank() && currentPath != originalLogoPath) {
      pendingCleanupLogoPaths.add(currentPath)
    }
    _uiState.update { it.copy(customLogoPath = "") }
  }

  fun onImportCodeFromImage(uri: Uri, targetIsQr: Boolean? = null) {
    val context = appContext ?: return
    if (_uiState.value.isDecodingImage) return
    _uiState.update { it.copy(isDecodingImage = true, feedbackMessageRes = null) }
    viewModelScope.launch {
      when (val result = WalletImageBarcodeDecoder.decodeFromUri(context, uri)) {
        is WalletImageDecodeResult.Success -> {
          val detected = result.detectedCodes
          val qrMatch = detected.firstOrNull { it.format == WalletCodeFormat.QR_CODE }
          val barcodeMatch = detected.firstOrNull { it.format != WalletCodeFormat.QR_CODE }
          val selected =
            when (targetIsQr) {
              true -> qrMatch ?: result.primary
              false -> barcodeMatch ?: result.primary
              null -> result.primary
            }
          applyDetectedCode(selected, preferQrTarget = targetIsQr)
          if (targetIsQr == null && qrMatch != null && barcodeMatch != null && selected != qrMatch) {
            applyDetectedCode(qrMatch, preferQrTarget = true)
          }
          _uiState.update { it.copy(isDecodingImage = false) }
        }
        WalletImageDecodeResult.NoBarcodeFound -> {
          _uiState.update {
            it.copy(
              isDecodingImage = false,
              feedbackMessageRes = R.string.wallet_image_decode_not_found,
            )
          }
        }
        WalletImageDecodeResult.DecodeError -> {
          _uiState.update {
            it.copy(
              isDecodingImage = false,
              feedbackMessageRes = R.string.wallet_image_decode_error,
            )
          }
        }
      }
    }
  }

  private fun applyDetectedCode(
    decoded: DecodedWalletCode,
    preferQrTarget: Boolean?,
  ) {
    if (decoded.format == WalletCodeFormat.QR_CODE) {
      _uiState.update { current ->
        current.copy(
          qrCodeValue = decoded.rawValue,
          feedbackMessageRes =
            if (preferQrTarget == false) R.string.wallet_detected_qr_routed
            else R.string.wallet_code_detected_success,
        )
      }
    } else {
      _uiState.update { current ->
        current.copy(
          barcodeValue = decoded.rawValue,
          barcodeFormat = decoded.format,
          barcodeErrorRes = null,
          feedbackMessageRes =
            if (preferQrTarget == true) R.string.wallet_detected_barcode_routed
            else R.string.wallet_code_detected_success,
        )
      }
    }
  }

  fun consumeFeedbackMessage() {
    _uiState.update { it.copy(feedbackMessageRes = null) }
  }

  fun saveCard(onSaved: () -> Unit) {
    val current = _uiState.value
    if (current.isSaving) return
    val storeValid = current.storeName.trim().isNotEmpty()
    val barcodeValidation =
      if (current.barcodeValue.isNotEmpty()) {
        WalletCodeRenderer.validateCode(current.barcodeValue, current.barcodeFormat)
      } else {
        WalletCodeValidationResult.Valid
      }
    val barcodeErrRes = (barcodeValidation as? WalletCodeValidationResult.Invalid)?.errorRes

    if (!storeValid || barcodeErrRes != null) {
      _uiState.update {
        it.copy(
          storeNameError = !storeValid,
          barcodeErrorRes = barcodeErrRes,
        )
      }
      return
    }

    _uiState.update { it.copy(isSaving = true) }
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val card =
        WalletCard(
          id = cardId ?: UUID.randomUUID().toString(),
          storeName = current.storeName.trim(),
          cardName = current.cardName.trim(),
          category = current.category,
          cardNumber = current.cardNumber.trim(),
          barcodeValue = current.barcodeValue,
          barcodeFormat = current.barcodeFormat,
          qrCodeValue = current.qrCodeValue,
          logoPath = current.customLogoPath,
          notes = current.notes.trim(),
          isFavorite = current.isFavorite,
          updatedAtMillis = now,
        )
      repository.saveCard(card)
      pendingCleanupLogoPaths.distinct().forEach { stale ->
        if (stale != card.logoPath) {
          runCatching { iconStorageManager?.deleteIconFile(stale) }
        }
      }
      pendingCleanupLogoPaths.clear()
      _uiState.update { it.copy(isSaving = false) }
      onSaved()
    }
  }

  override fun onCleared() {
    super.onCleared()
    val unsavedCurrent = _uiState.value.customLogoPath
    val toDelete =
      (pendingCleanupLogoPaths + listOfNotNull(unsavedCurrent.takeIf { it.isNotBlank() && it != originalLogoPath }))
        .distinct()
    if (toDelete.isNotEmpty()) {
      // Best-effort non-blocking cleanup if the form was discarded before save
      toDelete.forEach { path ->
        viewModelScope.launch {
          runCatching { iconStorageManager?.deleteIconFile(path) }
        }
      }
    }
  }
}

sealed interface WalletCardDetailUiState {
  data object Loading : WalletCardDetailUiState
  data object NotFound : WalletCardDetailUiState
  data class Loaded(
    val card: WalletCard,
    val selectedDisplayMode: WalletDisplayCodePreference,
    val showDeleteDialog: Boolean = false,
    val isFullscreenScanner: Boolean = false,
  ) : WalletCardDetailUiState
}

class WalletCardDetailViewModel(
  private val cardId: String,
  private val repository: WalletRepository,
) : ViewModel() {

  private val displayOverride = MutableStateFlow<WalletDisplayCodePreference?>(null)
  private val showDeleteDialog = MutableStateFlow(false)
  private val isFullscreenScanner = MutableStateFlow(false)

  val uiState: StateFlow<WalletCardDetailUiState> =
    combine(
      repository.observeCard(cardId),
      displayOverride,
      showDeleteDialog,
      isFullscreenScanner,
    ) { card, overrideMode, deleteDialog, fullscreen ->
      if (card == null) {
        WalletCardDetailUiState.NotFound
      } else {
        val defaultMode =
          when {
            card.hasBarcode && card.hasQrCode -> WalletDisplayCodePreference.BOTH
            card.hasQrCode -> WalletDisplayCodePreference.QR_CODE
            else -> WalletDisplayCodePreference.BARCODE
          }
        WalletCardDetailUiState.Loaded(
          card = card,
          selectedDisplayMode = overrideMode ?: defaultMode,
          showDeleteDialog = deleteDialog,
          isFullscreenScanner = fullscreen,
        )
      }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = WalletCardDetailUiState.Loading,
    )

  fun onSelectDisplayMode(mode: WalletDisplayCodePreference) {
    displayOverride.value = mode
  }

  fun onToggleFavorite() {
    viewModelScope.launch { repository.toggleFavorite(cardId) }
  }

  fun onOpenFullscreen() {
    isFullscreenScanner.value = true
  }

  fun onDismissFullscreen() {
    isFullscreenScanner.value = false
  }

  fun onOpenDeleteDialog() {
    showDeleteDialog.value = true
  }

  fun onDismissDeleteDialog() {
    showDeleteDialog.value = false
  }

  fun onConfirmDelete(onDeleted: () -> Unit) {
    viewModelScope.launch {
      showDeleteDialog.value = false
      repository.deleteCard(cardId)
      onDeleted()
    }
  }
}
