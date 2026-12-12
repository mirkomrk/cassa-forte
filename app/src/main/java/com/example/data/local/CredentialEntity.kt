package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.Credential
import com.example.model.CredentialCategory
import com.example.model.CredentialIconSource
import com.example.model.ServiceIconType

@Entity(tableName = "credentials")
data class CredentialEntity(
  @PrimaryKey val id: String,
  val encryptedPayload: String = "",
  val payloadIv: String = "",
  val isEncrypted: Boolean = false,
  // Legacy v1/v2 fields retained empty after migration so Room schema upgrades cleanly without data loss
  val serviceName: String = "",
  val username: String = "",
  val email: String = "",
  val password: String = "",
  val website: String = "",
  val notes: String = "",
  val category: String = "",
  val iconType: String = "",
  val iconSource: String = "",
  val customIconPath: String = "",
  val iconLabel: String = "",
  val isFavorite: Boolean = false,
  val updatedLabel: String = "",
) {
  fun toLegacyDomain(): Credential =
    Credential(
      id = id,
      serviceName = serviceName,
      username = username,
      email = email,
      password = password,
      website = website,
      notes = notes,
      category =
        CredentialCategory.entries.firstOrNull { it.name == category }
          ?: CredentialCategory.PERSONAL,
      iconType =
        ServiceIconType.entries.firstOrNull { it.name == iconType } ?: ServiceIconType.KEY,
      iconSource =
        CredentialIconSource.entries.firstOrNull { it.name == iconSource }
          ?: CredentialIconSource.BUILTIN,
      customIconPath = customIconPath,
      iconLabel = iconLabel,
      isFavorite = isFavorite,
      updatedLabel = updatedLabel.ifBlank { "Oggi" },
    )
}
