package com.example.model

import androidx.annotation.StringRes
import com.example.R

enum class ThemePreference {
  SYSTEM,
  LIGHT,
  DARK,
}

enum class CredentialCategory(
  @StringRes val labelRes: Int,
  val italianName: String,
) {
  FINANCE(R.string.category_finance, "Finanza"),
  WORK(R.string.category_work, "Lavoro"),
  SOCIAL(R.string.category_social, "Social"),
  SHOPPING(R.string.category_shopping, "Acquisti"),
  PERSONAL(R.string.category_personal, "Personale"),
  OTHER(R.string.category_other, "Altro"),
}

enum class ServiceIconType {
  BANK,
  CLOUD,
  CODE,
  MAIL,
  SHOP,
  SOCIAL,
  WORK,
  KEY,
}

enum class CredentialIconSource {
  BUILTIN,
  GALLERY_IMAGE,
  INSTALLED_APP,
  ICON_PACK,
}

data class Credential(
  val id: String,
  val serviceName: String,
  val username: String,
  val email: String = "",
  val password: String,
  val website: String = "",
  val notes: String = "",
  val category: CredentialCategory = CredentialCategory.PERSONAL,
  val iconType: ServiceIconType = ServiceIconType.KEY,
  val iconSource: CredentialIconSource = CredentialIconSource.BUILTIN,
  val customIconPath: String = "",
  val iconLabel: String = "",
  val isFavorite: Boolean = false,
  val updatedLabel: String = "Oggi",
)
