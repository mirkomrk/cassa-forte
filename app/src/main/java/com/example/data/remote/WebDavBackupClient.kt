package com.example.data.remote

import com.example.data.security.VaultBackupManager
import com.example.model.PrivateBackupServer
import com.example.model.RemoteBackupFileItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.StringReader
import java.net.URI
import java.net.URLDecoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

sealed interface RemoteBackupResult<out T> {
  data class Success<T>(val data: T) : RemoteBackupResult<T>
  data class AuthFailed(val httpCode: Int) : RemoteBackupResult<Nothing>
  data class NotFound(val httpCode: Int = 404) : RemoteBackupResult<Nothing>
  data class HttpError(val httpCode: Int) : RemoteBackupResult<Nothing>
  data object TlsError : RemoteBackupResult<Nothing>
  data object RedirectBlocked : RemoteBackupResult<Nothing>
  data object InvalidConfiguration : RemoteBackupResult<Nothing>
  data object SizeExceeded : RemoteBackupResult<Nothing>
  data object NetworkError : RemoteBackupResult<Nothing>
}

interface RemoteBackupTransport {
  suspend fun testConnection(server: PrivateBackupServer): RemoteBackupResult<Unit>
  suspend fun uploadBackup(
    server: PrivateBackupServer,
    fileName: String,
    bytes: ByteArray,
  ): RemoteBackupResult<String>

  suspend fun listRemoteBackups(server: PrivateBackupServer): RemoteBackupResult<List<RemoteBackupFileItem>>
  suspend fun downloadBackup(
    server: PrivateBackupServer,
    fileName: String,
  ): RemoteBackupResult<ByteArray>
}

class OkHttpWebDavBackupClient(
  private val client: OkHttpClient = createDefaultClient(),
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : RemoteBackupTransport {

  override suspend fun testConnection(server: PrivateBackupServer): RemoteBackupResult<Unit> =
    withContext(ioDispatcher) {
      val rootUrl = PrivateServerUrlValidator.buildDavRootUrl(server)
        ?: return@withContext RemoteBackupResult.InvalidConfiguration
      val authHeader = buildAuthHeader(server)
      val body = PROPFIND_ROOT_BODY.toRequestBody(XML_MEDIA_TYPE)
      val reqBuilder =
        Request.Builder()
          .url(rootUrl)
          .method("PROPFIND", body)
          .header("Depth", "0")
          .header("User-Agent", USER_AGENT)
      if (authHeader != null) {
        reqBuilder.header("Authorization", authHeader)
      }

      executeSafely(reqBuilder.build()) { response ->
        val code = response.code
        when {
          code in listOf(200, 204, 207) -> RemoteBackupResult.Success(Unit)
          code == 401 || code == 403 -> RemoteBackupResult.AuthFailed(code)
          code == 404 -> RemoteBackupResult.NotFound(code)
          code in 300..399 -> RemoteBackupResult.RedirectBlocked
          else -> RemoteBackupResult.HttpError(code)
        }
      }
    }

  override suspend fun uploadBackup(
    server: PrivateBackupServer,
    fileName: String,
    bytes: ByteArray,
  ): RemoteBackupResult<String> =
    withContext(ioDispatcher) {
      if (bytes.isEmpty() || bytes.size > VaultBackupManager.MAX_BACKUP_BYTES) {
        return@withContext RemoteBackupResult.SizeExceeded
      }
      val safeFileName = PrivateServerUrlValidator.sanitizeVaultFileName(fileName)
      val targetFileUrl = PrivateServerUrlValidator.buildTargetFileUrl(server, safeFileName)
        ?: return@withContext RemoteBackupResult.InvalidConfiguration
      val authHeader = buildAuthHeader(server)

      // Ensure remote folder hierarchy exists (MKCOL step by step)
      val folderSteps = PrivateServerUrlValidator.buildFolderStepUrls(server)
      for (folderUrl in folderSteps) {
        val mkcolReq =
          Request.Builder()
            .url(folderUrl)
            .method("MKCOL", ByteArray(0).toRequestBody(null))
            .header("User-Agent", USER_AGENT)
            .apply { if (authHeader != null) header("Authorization", authHeader) }
            .build()
        val mkcolError: RemoteBackupResult<String>? =
          executeSafely(mkcolReq) { response ->
            val code = response.code
            when {
              // 200/201/204 created, 405 already exists on Nextcloud/Apache/Nginx
              code in listOf(200, 201, 204, 405) -> RemoteBackupResult.Success(safeFileName)
              code == 401 || code == 403 -> RemoteBackupResult.AuthFailed(code)
              code in 300..399 -> RemoteBackupResult.RedirectBlocked
              else -> RemoteBackupResult.HttpError(code)
            }
          }.takeIf { it !is RemoteBackupResult.Success }
        if (mkcolError != null) {
          return@withContext mkcolError
        }
      }

      val putReq =
        Request.Builder()
          .url(targetFileUrl)
          .put(bytes.toRequestBody(OCTET_STREAM_MEDIA_TYPE))
          .header("User-Agent", USER_AGENT)
          .apply { if (authHeader != null) header("Authorization", authHeader) }
          .build()

      executeSafely(putReq) { response ->
        val code = response.code
        when {
          code in 200..299 -> RemoteBackupResult.Success(safeFileName)
          code == 401 || code == 403 -> RemoteBackupResult.AuthFailed(code)
          code == 404 || code == 409 -> RemoteBackupResult.NotFound(code)
          code in 300..399 -> RemoteBackupResult.RedirectBlocked
          else -> RemoteBackupResult.HttpError(code)
        }
      }
    }

  override suspend fun listRemoteBackups(
    server: PrivateBackupServer,
  ): RemoteBackupResult<List<RemoteBackupFileItem>> =
    withContext(ioDispatcher) {
      val targetFolderUrl = PrivateServerUrlValidator.buildTargetFolderUrl(server)
        ?: return@withContext RemoteBackupResult.InvalidConfiguration
      val authHeader = buildAuthHeader(server)
      val body = PROPFIND_LIST_BODY.toRequestBody(XML_MEDIA_TYPE)
      val req =
        Request.Builder()
          .url(targetFolderUrl)
          .method("PROPFIND", body)
          .header("Depth", "1")
          .header("User-Agent", USER_AGENT)
          .apply { if (authHeader != null) header("Authorization", authHeader) }
          .build()

      executeSafely(req) { response ->
        val code = response.code
        when {
          code == 207 || code == 200 -> {
            val rawXml =
              readBoundedUtf8(response.body?.byteStream(), MAX_PROPFIND_XML_BYTES)
                ?: return@executeSafely RemoteBackupResult.SizeExceeded
            val parsed = parsePropfindVaultFiles(rawXml)
              ?: return@executeSafely RemoteBackupResult.HttpError(422)
            RemoteBackupResult.Success(parsed)
          }
          code == 401 || code == 403 -> RemoteBackupResult.AuthFailed(code)
          code == 404 -> RemoteBackupResult.NotFound(code)
          code in 300..399 -> RemoteBackupResult.RedirectBlocked
          else -> RemoteBackupResult.HttpError(code)
        }
      }
    }

  override suspend fun downloadBackup(
    server: PrivateBackupServer,
    fileName: String,
  ): RemoteBackupResult<ByteArray> =
    withContext(ioDispatcher) {
      val fileUrl = PrivateServerUrlValidator.buildTargetFileUrl(server, fileName)
        ?: return@withContext RemoteBackupResult.InvalidConfiguration
      val authHeader = buildAuthHeader(server)
      val req =
        Request.Builder()
          .url(fileUrl)
          .get()
          .header("User-Agent", USER_AGENT)
          .apply { if (authHeader != null) header("Authorization", authHeader) }
          .build()

      executeSafely(req) { response ->
        val code = response.code
        when {
          code in 200..299 -> {
            val contentLength = response.header("Content-Length")?.toLongOrNull() ?: -1L
            if (contentLength > VaultBackupManager.MAX_BACKUP_BYTES) {
              return@executeSafely RemoteBackupResult.SizeExceeded
            }
            val bytes =
              readBoundedBytes(response.body?.byteStream(), VaultBackupManager.MAX_BACKUP_BYTES)
                ?: return@executeSafely RemoteBackupResult.SizeExceeded
            if (bytes.isEmpty()) RemoteBackupResult.NotFound(404)
            else RemoteBackupResult.Success(bytes)
          }
          code == 401 || code == 403 -> RemoteBackupResult.AuthFailed(code)
          code == 404 -> RemoteBackupResult.NotFound(code)
          code in 300..399 -> RemoteBackupResult.RedirectBlocked
          else -> RemoteBackupResult.HttpError(code)
        }
      }
    }

  private fun buildAuthHeader(server: PrivateBackupServer): String? {
    if (server.username.isBlank() && server.password.isBlank()) return null
    return Credentials.basic(server.username, server.password, Charsets.UTF_8)
  }

  private inline fun <T> executeSafely(
    request: Request,
    block: (okhttp3.Response) -> RemoteBackupResult<T>,
  ): RemoteBackupResult<T> {
    return try {
      client.newCall(request).execute().use { response ->
        block(response)
      }
    } catch (_: SSLException) {
      RemoteBackupResult.TlsError
    } catch (_: IOException) {
      RemoteBackupResult.NetworkError
    } catch (_: IllegalArgumentException) {
      RemoteBackupResult.InvalidConfiguration
    }
  }

  private fun readBoundedUtf8(stream: java.io.InputStream?, maxBytes: Int): String? {
    val bytes = readBoundedBytes(stream, maxBytes) ?: return null
    return bytes.toString(Charsets.UTF_8)
  }

  private fun readBoundedBytes(stream: java.io.InputStream?, maxBytes: Int): ByteArray? {
    stream ?: return ByteArray(0)
    return stream.use { input ->
      val out = ByteArrayOutputStream()
      val buf = ByteArray(8192)
      var total = 0
      while (true) {
        val read = input.read(buf)
        if (read == -1) break
        total += read
        if (total > maxBytes) return null
        out.write(buf, 0, read)
      }
      out.toByteArray()
    }
  }

  companion object {
    private const val USER_AGENT = "CassaForte-Android/1.0"
    private const val MAX_PROPFIND_XML_BYTES = 2 * 1024 * 1024 // 2 MB cap on PROPFIND XML
    private val XML_MEDIA_TYPE = "application/xml; charset=utf-8".toMediaType()
    private val OCTET_STREAM_MEDIA_TYPE = "application/octet-stream".toMediaType()

    private val PROPFIND_ROOT_BODY =
      """<?xml version="1.0" encoding="utf-8"?>
<d:propfind xmlns:d="DAV:">
  <d:prop>
    <d:resourcetype/>
  </d:prop>
</d:propfind>"""

    private val PROPFIND_LIST_BODY =
      """<?xml version="1.0" encoding="utf-8"?>
<d:propfind xmlns:d="DAV:">
  <d:prop>
    <d:getcontentlength/>
    <d:getlastmodified/>
    <d:resourcetype/>
  </d:prop>
</d:propfind>"""

    fun createDefaultClient(): OkHttpClient =
      OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    internal fun parsePropfindVaultFiles(xml: String): List<RemoteBackupFileItem>? {
      val trimmed = xml.trim()
      if (trimmed.isEmpty()) return emptyList()
      val lower = trimmed.lowercase(Locale.US)
      if ("<!doctype" in lower || "<!entity" in lower) {
        // Reject XML containing DTDs or external entities to prevent XXE/expansion attacks.
        return null
      }

      return runCatching {
        val factory = XmlPullParserFactory.newInstance().apply {
          isNamespaceAware = true
          runCatching { setFeature("http://xmlpull.org/v1/doc/features.html#process-docdecl", false) }
          runCatching { setFeature(XmlPullParser.FEATURE_VALIDATION, false) }
        }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(trimmed))

        val items = mutableListOf<RemoteBackupFileItem>()
        var inResponse = false
        var inResourceType = false
        var currentHref = ""
        var currentSize = 0L
        var currentLastModified = ""
        var currentIsCollection = false
        var eventType = parser.eventType

        while (eventType != XmlPullParser.END_DOCUMENT) {
          when (eventType) {
            XmlPullParser.START_TAG -> {
              val tagName = parser.name?.lowercase(Locale.US).orEmpty()
              when (tagName) {
                "response" -> {
                  inResponse = true
                  inResourceType = false
                  currentHref = ""
                  currentSize = 0L
                  currentLastModified = ""
                  currentIsCollection = false
                }
                "resourcetype" -> if (inResponse) inResourceType = true
                "collection" -> if (inResponse && inResourceType) currentIsCollection = true
                "href" -> if (inResponse) currentHref = parser.nextText().trim()
                "getcontentlength" -> if (inResponse) {
                  currentSize = parser.nextText().trim().toLongOrNull() ?: 0L
                }
                "getlastmodified" -> if (inResponse) {
                  currentLastModified = parser.nextText().trim()
                }
              }
            }
            XmlPullParser.END_TAG -> {
              val tagName = parser.name?.lowercase(Locale.US).orEmpty()
              when (tagName) {
                "resourcetype" -> inResourceType = false
                "response" -> {
                  if (inResponse && !currentIsCollection && currentHref.isNotBlank()) {
                    extractVaultFileName(currentHref)?.let { fileName ->
                      items += RemoteBackupFileItem(
                        fileName = fileName,
                        sizeBytes = currentSize,
                        lastModifiedRaw = currentLastModified,
                      )
                    }
                  }
                  inResponse = false
                }
              }
            }
          }
          eventType = parser.next()
        }
        items
          .distinctBy { it.fileName }
          .sortedByDescending { it.fileName }
      }.getOrNull()
    }

    private fun extractVaultFileName(rawHref: String): String? {
      val path = runCatching { URI(rawHref).rawPath ?: rawHref }.getOrDefault(rawHref)
      val cleanPath = path.trimEnd('/')
      if (cleanPath.isEmpty()) return null
      val lastSegment = cleanPath.substringAfterLast('/')
      val decoded = runCatching { URLDecoder.decode(lastSegment, "UTF-8") }.getOrDefault(lastSegment)
        .trim()
      if (
        decoded.isEmpty() ||
          decoded.contains('/') ||
          decoded.contains('\\') ||
          decoded == "." ||
          decoded == ".." ||
          !decoded.lowercase(Locale.US).endsWith(".vault")
      ) {
        return null
      }
      return decoded
    }
  }
}
