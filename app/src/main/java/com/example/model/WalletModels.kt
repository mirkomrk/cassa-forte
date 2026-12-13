package com.example.model

import androidx.annotation.StringRes
import com.example.R

enum class WalletCategory(
  @StringRes val labelRes: Int,
  val italianName: String,
) {
  SUPERMARKET(R.string.wallet_category_supermarket, "Supermercato"),
  FUEL(R.string.wallet_category_fuel, "Carburante"),
  SHOPS(R.string.wallet_category_shops, "Negozi"),
  PHARMACY(R.string.wallet_category_pharmacy, "Farmacia"),
  APPAREL(R.string.wallet_category_apparel, "Abbigliamento"),
  OTHER(R.string.wallet_category_other, "Altro"),
}

enum class WalletCodeFormat(
  val displayName: String,
  val isQr: Boolean,
  val is2D: Boolean,
) {
  QR_CODE("QR Code", isQr = true, is2D = true),
  EAN_13("EAN-13", isQr = false, is2D = false),
  EAN_8("EAN-8", isQr = false, is2D = false),
  UPC_A("UPC-A", isQr = false, is2D = false),
  UPC_E("UPC-E", isQr = false, is2D = false),
  CODE_128("Code 128", isQr = false, is2D = false),
  CODE_39("Code 39", isQr = false, is2D = false),
  PDF_417("PDF417", isQr = false, is2D = true),
  ;

  companion object {
    val barcodeSlotFormats: List<WalletCodeFormat> =
      entries.filterNot { it.isQr }
  }
}

enum class WalletSortOrder {
  ALPHABETICAL,
  FAVORITES_FIRST,
}

enum class WalletDisplayCodePreference {
  BARCODE,
  QR_CODE,
  BOTH,
}

data class WalletCard(
  val id: String,
  val storeName: String,
  val cardName: String = "",
  val category: WalletCategory = WalletCategory.SUPERMARKET,
  val cardNumber: String = "",
  val barcodeValue: String = "",
  val barcodeFormat: WalletCodeFormat = WalletCodeFormat.EAN_13,
  val qrCodeValue: String = "",
  val logoPath: String = "",
  val notes: String = "",
  val isFavorite: Boolean = false,
  val updatedAtMillis: Long = System.currentTimeMillis(),
  val updatedLabel: String = "Oggi",
) {
  val hasBarcode: Boolean
    get() = barcodeValue.isNotEmpty()

  val hasQrCode: Boolean
    get() = qrCodeValue.isNotEmpty()

  val hasAnyCode: Boolean
    get() = hasBarcode || hasQrCode
}
