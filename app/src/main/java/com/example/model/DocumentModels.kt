package com.example.model

import androidx.annotation.StringRes
import com.example.R

enum class DocumentType(
  @StringRes val labelRes: Int,
  val italianName: String,
) {
  TAX_CODE(R.string.doc_type_tax_code, "Codice fiscale"),
  HEALTH_CARD(R.string.doc_type_health_card, "Tessera sanitaria"),
  IDENTITY_CARD(R.string.doc_type_identity_card, "Carta d'identità"),
  DRIVING_LICENSE(R.string.doc_type_driving_license, "Patente di guida"),
  PASSPORT(R.string.doc_type_passport, "Passaporto"),
  CUSTOM(R.string.doc_type_custom, "Altro documento"),
}

enum class DocumentSortOrder {
  NAME_ASC,
  EXPIRY_ASC,
  UPDATED_DESC,
}

enum class DocumentExpiryStatus {
  NONE,
  VALID,
  EXPIRING_SOON,
  EXPIRED,
}

data class DocumentExpiryEvaluation(
  val status: DocumentExpiryStatus,
  val daysRemaining: Long? = null,
)

object DocumentExpiryEvaluator {
  const val EXPIRING_SOON_THRESHOLD_DAYS = 60L
  private const val MILLIS_PER_DAY = 86_400_000L

  fun evaluate(
    expiryDateMillis: Long?,
    nowMillis: Long = System.currentTimeMillis(),
  ): DocumentExpiryEvaluation {
    if (expiryDateMillis == null) {
      return DocumentExpiryEvaluation(status = DocumentExpiryStatus.NONE, daysRemaining = null)
    }
    val diffMillis = expiryDateMillis - nowMillis
    val days =
      if (diffMillis >= 0L) {
        diffMillis / MILLIS_PER_DAY
      } else {
        -(((-diffMillis) + MILLIS_PER_DAY - 1L) / MILLIS_PER_DAY)
      }
    val status =
      when {
        days < 0L -> DocumentExpiryStatus.EXPIRED
        days <= EXPIRING_SOON_THRESHOLD_DAYS -> DocumentExpiryStatus.EXPIRING_SOON
        else -> DocumentExpiryStatus.VALID
      }
    return DocumentExpiryEvaluation(status = status, daysRemaining = days)
  }
}

data class VaultDocument(
  val id: String,
  val name: String,
  val type: DocumentType = DocumentType.IDENTITY_CARD,
  val customTypeName: String = "",
  val holderName: String = "",
  val documentNumber: String = "",
  val issueDateMillis: Long? = null,
  val expiryDateMillis: Long? = null,
  val issuingAuthority: String = "",
  val frontImagePath: String = "",
  val backImagePath: String = "",
  val pdfPath: String = "",
  val pdfFileName: String = "",
  val notes: String = "",
  val notifyOneMonthBefore: Boolean = false,
  val createdAtMillis: Long = System.currentTimeMillis(),
  val updatedAtMillis: Long = System.currentTimeMillis(),
) {
  val displayTypeName: String
    get() =
      if (type == DocumentType.CUSTOM && customTypeName.isNotBlank()) {
        customTypeName.trim()
      } else {
        type.italianName
      }

  val hasFrontImage: Boolean
    get() = frontImagePath.isNotBlank()

  val hasBackImage: Boolean
    get() = backImagePath.isNotBlank()

  val hasPdf: Boolean
    get() = pdfPath.isNotBlank()

  val hasAnyAttachment: Boolean
    get() = hasFrontImage || hasBackImage || hasPdf
}
