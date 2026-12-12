package com.example.data.updates

import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.HttpsURLConnection

@JsonClass(generateAdapter = true)
data class GitHubAssetDto(
  val name: String = "",
  @Json(name = "browser_download_url") val browserDownloadUrl: String = "",
  val size: Long = 0L,
  @Json(name = "content_type") val contentType: String = "",
)

@JsonClass(generateAdapter = true)
data class GitHubReleaseDto(
  @Json(name = "tag_name") val tagName: String = "",
  val name: String? = null,
  val body: String? = null,
  val prerelease: Boolean = false,
  val draft: Boolean = false,
  @Json(name = "html_url") val htmlUrl: String = "",
  @Json(name = "published_at") val publishedAt: String? = null,
  val assets: List<GitHubAssetDto> = emptyList(),
)

data class ParsedAppVersion(
  val major: Int,
  val minor: Int,
  val patch: Int,
  val stageRank: Int,
  val stageNumber: Int,
  val explicitVersionCode: Int? = null,
  val normalizedName: String,
) : Comparable<ParsedAppVersion> {

  val isBetaOrPreRelease: Boolean
    get() = stageRank < STAGE_STABLE

  override fun compareTo(other: ParsedAppVersion): Int {
    if (major != other.major) return major.compareTo(other.major)
    if (minor != other.minor) return minor.compareTo(other.minor)
    if (patch != other.patch) return patch.compareTo(other.patch)
    if (stageRank != other.stageRank) return stageRank.compareTo(other.stageRank)
    if (stageNumber != other.stageNumber) return stageNumber.compareTo(other.stageNumber)
    if (explicitVersionCode != null && other.explicitVersionCode != null) {
      return explicitVersionCode.compareTo(other.explicitVersionCode)
    }
    return 0
  }

  companion object {
    const val STAGE_ALPHA = 1
    const val STAGE_BETA = 2
    const val STAGE_RC = 3
    const val STAGE_STABLE = 4
  }
}

object AppVersionComparator {
  private val coreRegex = Regex("""^v?(\d+)(?:\.(\d+))?(?:\.(\d+))?(?:-([0-9A-Za-z.-]+))?""")
  private val versionCodeRegex = Regex("""(?i)\bversionCode\s*[:=]\s*(\d+)\b""")

  fun parse(rawVersion: String, releaseBody: String? = null, explicitCode: Int? = null): ParsedAppVersion? {
    val cleaned = rawVersion.trim()
    val match = coreRegex.find(cleaned) ?: return null
    val major = match.groupValues[1].toIntOrNull() ?: return null
    val minor = match.groupValues[2].toIntOrNull() ?: 0
    val patch = match.groupValues[3].toIntOrNull() ?: 0
    val preTag = match.groupValues[4].trim().lowercase()

    val (stageRank, stageNum) =
      if (preTag.isEmpty()) {
        ParsedAppVersion.STAGE_STABLE to 0
      } else {
        val rank =
          when {
            preTag.startsWith("alpha") -> ParsedAppVersion.STAGE_ALPHA
            preTag.startsWith("beta") -> ParsedAppVersion.STAGE_BETA
            preTag.startsWith("rc") -> ParsedAppVersion.STAGE_RC
            else -> ParsedAppVersion.STAGE_ALPHA
          }
        val num = Regex("""(\d+)""").find(preTag)?.groupValues?.get(1)?.toIntOrNull() ?: 1
        rank to num
      }

    val bodyCode =
      explicitCode
        ?: releaseBody?.let { body ->
          versionCodeRegex.find(body)?.groupValues?.get(1)?.toIntOrNull()
        }

    return ParsedAppVersion(
      major = major,
      minor = minor,
      patch = patch,
      stageRank = stageRank,
      stageNumber = stageNum,
      explicitVersionCode = bodyCode,
      normalizedName = cleaned.removePrefix("v").removePrefix("V"),
    )
  }

  fun isNewerRelease(
    installedVersionName: String,
    installedVersionCode: Int,
    candidateTag: String,
    candidateBody: String? = null,
    isPrereleaseFlag: Boolean = false,
  ): Boolean {
    val installed =
      parse(installedVersionName, explicitCode = installedVersionCode)
        ?: return false
    var candidate =
      parse(candidateTag, releaseBody = candidateBody)
        ?: return false
    if (isPrereleaseFlag && !candidate.isBetaOrPreRelease) {
      candidate = candidate.copy(stageRank = ParsedAppVersion.STAGE_BETA, stageNumber = 1)
    }
    return candidate > installed
  }
}

sealed interface GitHubFetchResult {
  data class Success(val releases: List<GitHubReleaseDto>) : GitHubFetchResult
  data class HttpError(val code: Int, val message: String) : GitHubFetchResult
  data object NetworkError : GitHubFetchResult
  data class ParseError(val message: String) : GitHubFetchResult
}

interface GitHubReleaseFetcher {
  suspend fun fetchReleases(ownerRepo: String): GitHubFetchResult
}

class HttpGitHubReleaseFetcher(
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : GitHubReleaseFetcher {

  private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
  private val listType = Types.newParameterizedType(List::class.java, GitHubReleaseDto::class.java)
  private val adapter = moshi.adapter<List<GitHubReleaseDto>>(listType)

  override suspend fun fetchReleases(ownerRepo: String): GitHubFetchResult =
    withContext(ioDispatcher) {
      val normalized = GitHubRepoValidator.normalizeSlug(ownerRepo)
        ?: return@withContext GitHubFetchResult.HttpError(400, "Invalid repository format")
      var connection: HttpsURLConnection? = null
      try {
        val apiUrl = URL("https://api.github.com/repos/$normalized/releases?per_page=15")
        connection =
          (apiUrl.openConnection() as? HttpsURLConnection)
            ?: return@withContext GitHubFetchResult.NetworkError
        connection.requestMethod = "GET"
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        connection.setRequestProperty("User-Agent", "CassaForte-Android/${BuildConfig.VERSION_NAME}")

        val statusCode = connection.responseCode
        if (statusCode in 200..299) {
          val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
          val parsed = adapter.fromJson(body) ?: emptyList()
          GitHubFetchResult.Success(parsed)
        } else {
          val errText =
            runCatching {
              connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
          GitHubFetchResult.HttpError(statusCode, errText.take(200))
        }
      } catch (_: UnknownHostException) {
        GitHubFetchResult.NetworkError
      } catch (_: SocketTimeoutException) {
        GitHubFetchResult.NetworkError
      } catch (_: IOException) {
        GitHubFetchResult.NetworkError
      } catch (e: Exception) {
        GitHubFetchResult.ParseError(e.message ?: "Unexpected error")
      } finally {
        connection?.disconnect()
      }
    }
}

object GitHubRepoValidator {
  private val slugRegex = Regex("""^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$""")
  private val githubUrlRegex =
    Regex("""^https?://(?:www\.)?github\.com/([A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+?)(?:\.git|/.*)?$""")

  fun normalizeSlug(raw: String): String? {
    val trimmed = raw.trim().trimEnd('/')
    if (trimmed.isEmpty()) return null
    if (slugRegex.matches(trimmed)) return trimmed
    val match = githubUrlRegex.find(trimmed) ?: return null
    val extracted = match.groupValues[1]
    return if (slugRegex.matches(extracted)) extracted else null
  }

  fun isValidApkAssetUrl(url: String): Boolean {
    val trimmed = url.trim()
    if (!trimmed.startsWith("https://")) return false
    val pathOnly = trimmed.substringBefore('?').lowercase()
    return pathOnly.endsWith(".apk")
  }
}

data class AvailableReleaseInfo(
  val versionName: String,
  val title: String,
  val tagName: String,
  val isBetaOrPreRelease: Boolean,
  val changelog: String,
  val releasePageUrl: String,
  val apkAssetName: String?,
  val apkDownloadUrl: String?,
  val apkSizeBytes: Long?,
)

enum class UpdateCheckErrorKind {
  NETWORK,
  NOT_FOUND,
  RATE_LIMITED,
  GENERIC,
}

sealed interface UpdateCheckOutcome {
  data object Idle : UpdateCheckOutcome
  data object RepositoryNotConfigured : UpdateCheckOutcome
  data object NoReleasesPublished : UpdateCheckOutcome
  data class UpToDate(val latestVersionName: String, val isBeta: Boolean) : UpdateCheckOutcome
  data class UpdateAvailable(val release: AvailableReleaseInfo) : UpdateCheckOutcome
  data class Error(val kind: UpdateCheckErrorKind, val detail: String = "") : UpdateCheckOutcome
}

class GitHubUpdateChecker(
  private val fetcher: GitHubReleaseFetcher = HttpGitHubReleaseFetcher(),
) {
  suspend fun checkForUpdates(
    repositorySlug: String,
    installedVersionName: String,
    installedVersionCode: Int,
  ): UpdateCheckOutcome {
    val normalizedRepo =
      GitHubRepoValidator.normalizeSlug(repositorySlug)
        ?: return UpdateCheckOutcome.RepositoryNotConfigured

    return when (val result = fetcher.fetchReleases(normalizedRepo)) {
      is GitHubFetchResult.NetworkError -> UpdateCheckOutcome.Error(UpdateCheckErrorKind.NETWORK)
      is GitHubFetchResult.ParseError ->
        UpdateCheckOutcome.Error(UpdateCheckErrorKind.GENERIC, result.message)
      is GitHubFetchResult.HttpError -> {
        val kind =
          when (result.code) {
            404 -> UpdateCheckErrorKind.NOT_FOUND
            403, 429 -> UpdateCheckErrorKind.RATE_LIMITED
            else -> UpdateCheckErrorKind.GENERIC
          }
        UpdateCheckOutcome.Error(kind, "HTTP ${result.code}")
      }
      is GitHubFetchResult.Success -> {
        val published =
          result.releases
            .filter { !it.draft }
            .mapNotNull { dto ->
              val parsed = AppVersionComparator.parse(dto.tagName, dto.body) ?: return@mapNotNull null
              val effective =
                if (dto.prerelease && !parsed.isBetaOrPreRelease) {
                  parsed.copy(stageRank = ParsedAppVersion.STAGE_BETA, stageNumber = 1)
                } else {
                  parsed
                }
              dto to effective
            }

        if (published.isEmpty()) {
          return UpdateCheckOutcome.NoReleasesPublished
        }

        val (latestDto, latestVersion) =
          published.maxWithOrNull { a, b -> a.second.compareTo(b.second) }!!

        val isNewer =
          AppVersionComparator.isNewerRelease(
            installedVersionName = installedVersionName,
            installedVersionCode = installedVersionCode,
            candidateTag = latestDto.tagName,
            candidateBody = latestDto.body,
            isPrereleaseFlag = latestDto.prerelease,
          )

        if (!isNewer) {
          return UpdateCheckOutcome.UpToDate(
            latestVersionName = latestVersion.normalizedName,
            isBeta = latestVersion.isBetaOrPreRelease || latestDto.prerelease,
          )
        }

        // Only accept real APK release assets — NEVER source zip/tarballs
        val apkAsset =
          latestDto.assets.firstOrNull { asset ->
            asset.name.trim().lowercase().endsWith(".apk") &&
              GitHubRepoValidator.isValidApkAssetUrl(asset.browserDownloadUrl)
          }

        UpdateCheckOutcome.UpdateAvailable(
          AvailableReleaseInfo(
            versionName = latestVersion.normalizedName,
            title = latestDto.name?.takeIf { it.isNotBlank() } ?: latestDto.tagName,
            tagName = latestDto.tagName,
            isBetaOrPreRelease = latestVersion.isBetaOrPreRelease || latestDto.prerelease,
            changelog = latestDto.body?.trim().orEmpty(),
            releasePageUrl = latestDto.htmlUrl,
            apkAssetName = apkAsset?.name,
            apkDownloadUrl = apkAsset?.browserDownloadUrl,
            apkSizeBytes = apkAsset?.size?.takeIf { it > 0L },
          )
        )
      }
    }
  }
}
