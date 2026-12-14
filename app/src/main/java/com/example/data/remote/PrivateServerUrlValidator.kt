package com.example.data.remote

import com.example.model.PrivateBackupServer
import com.example.model.PrivateServerType
import java.net.Inet4Address
import java.net.InetAddress
import java.net.URI
import java.net.URLEncoder
import java.util.Locale

sealed interface PrivateServerUrlValidation {
  data class Valid(
    val normalizedBaseUrl: String,
    val host: String,
    val isCleartextLan: Boolean,
  ) : PrivateServerUrlValidation

  data object Empty : PrivateServerUrlValidation
  data object InvalidFormat : PrivateServerUrlValidation
  data object EmbeddedCredentialsNotAllowed : PrivateServerUrlValidation
  data object PublicHttpNotAllowed : PrivateServerUrlValidation
}

object PrivateServerUrlValidator {
  private val ipv4Regex = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")

  fun validateAndNormalize(rawUrl: String): PrivateServerUrlValidation {
    val trimmed = rawUrl.trim().trimEnd('/')
    if (trimmed.isEmpty()) return PrivateServerUrlValidation.Empty

    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return PrivateServerUrlValidation.InvalidFormat
    val scheme = uri.scheme?.lowercase(Locale.US)
    if (scheme != "https" && scheme != "http") {
      return PrivateServerUrlValidation.InvalidFormat
    }
    if (!uri.rawUserInfo.isNullOrBlank()) {
      return PrivateServerUrlValidation.EmbeddedCredentialsNotAllowed
    }
    val host = uri.host?.trim()?.lowercase(Locale.US)
    if (host.isNullOrBlank()) {
      return PrivateServerUrlValidation.InvalidFormat
    }
    val port = uri.port
    if (port != -1 && port !in 1..65535) {
      return PrivateServerUrlValidation.InvalidFormat
    }
    if (!uri.rawQuery.isNullOrBlank() || !uri.rawFragment.isNullOrBlank()) {
      return PrivateServerUrlValidation.InvalidFormat
    }

    val isLanHost = isLocalOrPrivateHost(host)
    if (scheme == "http" && !isLanHost) {
      return PrivateServerUrlValidation.PublicHttpNotAllowed
    }

    val cleanPath =
      uri.rawPath
        ?.trimEnd('/')
        ?.takeIf { it.isNotBlank() }
        .orEmpty()
    val authority =
      if (port != -1) {
        val formattedHost = if (host.contains(':')) "[$host]" else host
        "$formattedHost:$port"
      } else {
        if (host.contains(':')) "[$host]" else host
      }

    return PrivateServerUrlValidation.Valid(
      normalizedBaseUrl = "$scheme://$authority$cleanPath",
      host = host,
      isCleartextLan = (scheme == "http"),
    )
  }

  fun isLocalOrPrivateHost(rawHost: String): Boolean {
    val host = rawHost.trim().trim('[', ']').lowercase(Locale.US)
    if (host.isEmpty()) return false
    if (
      host == "localhost" ||
        host.endsWith(".local") ||
        host.endsWith(".lan") ||
        host.endsWith(".home") ||
        host.endsWith(".home.arpa") ||
        host.endsWith(".localdomain") ||
        host.endsWith(".internal") ||
        !host.contains('.')
    ) {
      return true
    }

    val ipv4Match = ipv4Regex.matchEntire(host)
    if (ipv4Match != null) {
      val octets = (1..4).map { ipv4Match.groupValues[it].toIntOrNull() ?: return false }
      if (octets.any { it !in 0..255 }) return false
      val a = octets[0]
      val b = octets[1]
      return when {
        a == 10 -> true // 10.0.0.0/8
        a == 127 -> true // 127.0.0.0/8 loopback
        a == 169 && b == 254 -> true // 169.254.0.0/16 link-local
        a == 172 && b in 16..31 -> true // 172.16.0.0/12
        a == 192 && b == 168 -> true // 192.168.0.0/16
        a == 100 && b in 64..127 -> true // 100.64.0.0/10 Tailscale / CGNAT
        else -> false
      }
    }

    if (host.contains(':')) {
      val addr = runCatching { InetAddress.getByName(host) }.getOrNull() ?: return false
      if (addr !is Inet4Address) {
        val bytes = addr.address
        val first = bytes.getOrNull(0)?.toInt()?.and(0xFF) ?: return false
        val second = bytes.getOrNull(1)?.toInt()?.and(0xFF) ?: return false
        return addr.isLoopbackAddress ||
          addr.isLinkLocalAddress ||
          addr.isSiteLocalAddress ||
          (first and 0xFE) == 0xFC || // fc00::/7 ULA
          (first == 0xFE && (second and 0xC0) == 0x80) // fe80::/10 link-local
      }
    }
    return false
  }

  fun sanitizeRemoteFolder(rawFolder: String): String {
    val segments =
      rawFolder
        .replace('\\', '/')
        .split('/')
        .map { it.trim() }
        .filter { seg ->
          seg.isNotEmpty() &&
            seg != "." &&
            seg != ".." &&
            seg.none { ch -> ch.isISOControl() || ch == '?' || ch == '#' }
        }
    return segments.joinToString("/")
  }

  fun sanitizeVaultFileName(rawName: String): String {
    val base =
      rawName
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .trim()
        .replace(Regex("[^A-Za-z0-9._-]"), "_")
        .trim('.')
    if (base.isBlank()) return "cassaforte_backup.vault"
    return if (base.lowercase(Locale.US).endsWith(".vault")) base else "$base.vault"
  }

  fun stripNextcloudDavSuffix(baseUrl: String): String {
    val clean = baseUrl.trim().trimEnd('/')
    val markerIdx = clean.indexOf("/remote.php/dav", ignoreCase = true)
    return if (markerIdx >= 0) clean.substring(0, markerIdx).trimEnd('/') else clean
  }

  fun buildDavRootUrl(server: PrivateBackupServer): String? {
    val validated = validateAndNormalize(server.serverUrl) as? PrivateServerUrlValidation.Valid
      ?: return null
    return when (server.type) {
      PrivateServerType.NEXTCLOUD -> {
        val user = server.username.trim()
        if (user.isBlank()) return null
        val hostRoot = stripNextcloudDavSuffix(validated.normalizedBaseUrl)
        "$hostRoot/remote.php/dav/files/${encodePathSegment(user)}/"
      }
      PrivateServerType.WEBDAV -> "${validated.normalizedBaseUrl}/"
    }
  }

  fun buildTargetFolderUrl(server: PrivateBackupServer): String? {
    val root = buildDavRootUrl(server) ?: return null
    val folder = sanitizeRemoteFolder(server.remoteFolder)
    if (folder.isEmpty()) return root
    val encodedFolder = folder.split('/').joinToString("/") { encodePathSegment(it) }
    return "$root$encodedFolder/"
  }

  fun buildFolderStepUrls(server: PrivateBackupServer): List<String> {
    val root = buildDavRootUrl(server) ?: return emptyList()
    val folder = sanitizeRemoteFolder(server.remoteFolder)
    if (folder.isEmpty()) return emptyList()
    val steps = mutableListOf<String>()
    var current = root
    folder.split('/').forEach { segment ->
      current = "$current${encodePathSegment(segment)}/"
      steps += current
    }
    return steps
  }

  fun buildTargetFileUrl(server: PrivateBackupServer, fileName: String): String? {
    val folderUrl = buildTargetFolderUrl(server) ?: return null
    val safeName = sanitizeVaultFileName(fileName)
    return "$folderUrl${encodePathSegment(safeName)}"
  }

  fun encodePathSegment(segment: String): String =
    URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
}
