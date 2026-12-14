package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "private_backup_servers")
data class PrivateBackupServerEntity(
  @PrimaryKey val id: String,
  val encryptedPayload: String = "",
  val payloadIv: String = "",
  val isEncrypted: Boolean = true,
)
