package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vault_documents")
data class VaultDocumentEntity(
  @PrimaryKey val id: String,
  val encryptedPayload: String = "",
  val payloadIv: String = "",
  val isEncrypted: Boolean = true,
)
