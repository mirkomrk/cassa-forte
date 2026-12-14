package com.example.model

enum class PrivateServerType(val displayName: String) {
  NEXTCLOUD("Nextcloud / ownCloud"),
  WEBDAV("WebDAV / NAS locale"),
}

data class PrivateBackupServer(
  val id: String,
  val name: String,
  val type: PrivateServerType = PrivateServerType.NEXTCLOUD,
  val serverUrl: String,
  val username: String = "",
  val password: String = "",
  val remoteFolder: String = "CassaForte",
  val lastUploadedAtMillis: Long = 0L,
  val lastUploadedFileName: String = "",
  val createdAtMillis: Long = 0L,
  val updatedAtMillis: Long = 0L,
)

data class RemoteBackupFileItem(
  val fileName: String,
  val sizeBytes: Long = 0L,
  val lastModifiedRaw: String = "",
)
