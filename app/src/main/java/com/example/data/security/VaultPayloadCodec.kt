package com.example.data.security

import com.example.model.Credential
import com.example.model.CredentialCategory
import com.example.model.CredentialIconSource
import com.example.model.ServiceIconType
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi

@JsonClass(generateAdapter = true)
data class CredentialPayloadJson(
  val serviceName: String,
  val username: String,
  val email: String = "",
  val password: String,
  val website: String = "",
  val notes: String = "",
  val category: String = CredentialCategory.PERSONAL.name,
  val iconType: String = ServiceIconType.KEY.name,
  val iconSource: String = CredentialIconSource.BUILTIN.name,
  val customIconPath: String = "",
  val iconLabel: String = "",
  val isFavorite: Boolean = false,
  val updatedLabel: String = "Oggi",
)

object VaultPayloadCodec {
  private val moshi: Moshi = Moshi.Builder().build()
  private val adapter = moshi.adapter(CredentialPayloadJson::class.java)

  fun serializeCredential(credential: Credential): String {
    val payload =
      CredentialPayloadJson(
        serviceName = credential.serviceName,
        username = credential.username,
        email = credential.email,
        password = credential.password,
        website = credential.website,
        notes = credential.notes,
        category = credential.category.name,
        iconType = credential.iconType.name,
        iconSource = credential.iconSource.name,
        customIconPath = credential.customIconPath,
        iconLabel = credential.iconLabel,
        isFavorite = credential.isFavorite,
        updatedLabel = credential.updatedLabel,
      )
    return adapter.toJson(payload)
  }

  fun deserializeCredential(id: String, json: String): Credential? =
    runCatching {
      val parsed = adapter.fromJson(json) ?: return null
      Credential(
        id = id,
        serviceName = parsed.serviceName,
        username = parsed.username,
        email = parsed.email,
        password = parsed.password,
        website = parsed.website,
        notes = parsed.notes,
        category =
          CredentialCategory.entries.firstOrNull { it.name == parsed.category }
            ?: CredentialCategory.PERSONAL,
        iconType =
          ServiceIconType.entries.firstOrNull { it.name == parsed.iconType }
            ?: ServiceIconType.KEY,
        iconSource =
          CredentialIconSource.entries.firstOrNull { it.name == parsed.iconSource }
            ?: CredentialIconSource.BUILTIN,
        customIconPath = parsed.customIconPath,
        iconLabel = parsed.iconLabel,
        isFavorite = parsed.isFavorite,
        updatedLabel = parsed.updatedLabel,
      )
    }.getOrNull()
}
