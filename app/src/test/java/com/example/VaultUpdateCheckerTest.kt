package com.example

import com.example.data.InMemoryAppPreferencesRepository
import com.example.data.updates.AppVersionComparator
import com.example.data.updates.GitHubAssetDto
import com.example.data.updates.GitHubFetchResult
import com.example.data.updates.GitHubReleaseDto
import com.example.data.updates.GitHubReleaseFetcher
import com.example.data.updates.GitHubRepoValidator
import com.example.data.updates.GitHubUpdateChecker
import com.example.data.updates.UpdateCheckErrorKind
import com.example.data.updates.UpdateCheckOutcome
import com.example.ui.viewmodel.UpdatesViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VaultUpdateCheckerTest {

  private val testDispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun `AppVersionComparator orders alpha beta rc and stable releases accurately`() {
    assertTrue(
      AppVersionComparator.isNewerRelease(
        installedVersionName = "1.0.0-beta",
        installedVersionCode = 1,
        candidateTag = "v1.0.0-beta.2",
        isPrereleaseFlag = true,
      )
    )
    assertTrue(
      AppVersionComparator.isNewerRelease(
        installedVersionName = "1.0.0-beta",
        installedVersionCode = 1,
        candidateTag = "v1.0.0",
        isPrereleaseFlag = false,
      )
    )
    assertFalse(
      AppVersionComparator.isNewerRelease(
        installedVersionName = "1.0.0",
        installedVersionCode = 2,
        candidateTag = "v1.0.0-beta",
        isPrereleaseFlag = true,
      )
    )
    assertFalse(
      AppVersionComparator.isNewerRelease(
        installedVersionName = "1.0.0-beta",
        installedVersionCode = 1,
        candidateTag = "v1.0.0-beta",
        isPrereleaseFlag = true,
      )
    )
    assertTrue(
      AppVersionComparator.isNewerRelease(
        installedVersionName = "1.0.0-beta",
        installedVersionCode = 1,
        candidateTag = "v1.0.0-beta",
        candidateBody = "versionCode: 2",
        isPrereleaseFlag = true,
      )
    )
  }

  @Test
  fun `GitHubRepoValidator normalizes slugs and rejects non-APK or HTTP asset URLs`() {
    assertEquals("mutti/cassa-forte", GitHubRepoValidator.normalizeSlug("mutti/cassa-forte"))
    assertEquals(
      "mutti/cassa-forte",
      GitHubRepoValidator.normalizeSlug("https://github.com/mutti/cassa-forte/releases"),
    )
    assertNull(GitHubRepoValidator.normalizeSlug("not a valid repo"))

    assertTrue(
      GitHubRepoValidator.isValidApkAssetUrl(
        "https://github.com/mutti/cassa-forte/releases/download/v1.0.0-beta/CassaForte-v1.0.0-beta.apk"
      )
    )
    assertFalse(
      GitHubRepoValidator.isValidApkAssetUrl(
        "https://github.com/mutti/cassa-forte/archive/refs/tags/v1.0.0-beta.zip"
      )
    )
    assertFalse(
      GitHubRepoValidator.isValidApkAssetUrl(
        "http://github.com/mutti/cassa-forte/releases/download/v1.0.0-beta/CassaForte.apk"
      )
    )
  }

  @Test
  fun `GitHubUpdateChecker detects available stable or beta update and selects APK asset only`() =
    runTest(testDispatcher) {
      val fakeFetcher =
        object : GitHubReleaseFetcher {
          override suspend fun fetchReleases(ownerRepo: String): GitHubFetchResult =
            GitHubFetchResult.Success(
              listOf(
                GitHubReleaseDto(
                  tagName = "v1.0.0-beta",
                  name = "Cassa Forte v1.0.0 Beta",
                  body = "Prima beta",
                  prerelease = true,
                  assets =
                    listOf(
                      GitHubAssetDto(
                        name = "CassaForte-v1.0.0-beta.apk",
                        browserDownloadUrl =
                          "https://github.com/mutti/cassa-forte/releases/download/v1.0.0-beta/CassaForte-v1.0.0-beta.apk",
                        size = 18_500_000L,
                      )
                    ),
                ),
                GitHubReleaseDto(
                  tagName = "v1.0.0",
                  name = "Cassa Forte v1.0.0",
                  body = "Rilascio stabile con correzione backup.",
                  prerelease = false,
                  assets =
                    listOf(
                      GitHubAssetDto(
                        name = "source-only.zip",
                        browserDownloadUrl =
                          "https://github.com/mutti/cassa-forte/archive/refs/tags/v1.0.0.zip",
                      ),
                      GitHubAssetDto(
                        name = "CassaForte-v1.0.0.apk",
                        browserDownloadUrl =
                          "https://github.com/mutti/cassa-forte/releases/download/v1.0.0/CassaForte-v1.0.0.apk",
                        size = 19_100_000L,
                      ),
                    ),
                ),
              )
            )
        }

      val checker = GitHubUpdateChecker(fakeFetcher)
      val prefs = InMemoryAppPreferencesRepository(initialGithubRepo = "mutti/cassa-forte")
      val vm =
        UpdatesViewModel(
          preferencesRepository = prefs,
          updateChecker = checker,
          installedVersionName = "1.0.0-beta",
          installedVersionCode = 1,
        )

      vm.checkForUpdates()
      advanceUntilIdle()

      val outcome = vm.uiState.value.outcome as UpdateCheckOutcome.UpdateAvailable
      assertEquals("1.0.0", outcome.release.versionName)
      assertFalse(outcome.release.isBetaOrPreRelease)
      assertEquals("CassaForte-v1.0.0.apk", outcome.release.apkAssetName)
      assertEquals("Rilascio stabile con correzione backup.", outcome.release.changelog)
    }

  @Test
  fun `GitHubUpdateChecker handles up-to-date, missing APK asset, empty releases, and errors`() =
    runTest(testDispatcher) {
      val upToDateChecker =
        GitHubUpdateChecker(
          object : GitHubReleaseFetcher {
            override suspend fun fetchReleases(ownerRepo: String) =
              GitHubFetchResult.Success(
                listOf(GitHubReleaseDto(tagName = "v1.0.0-beta", prerelease = true))
              )
          }
        )
      assertTrue(
        upToDateChecker.checkForUpdates("mutti/cassa-forte", "1.0.0-beta", 1)
          is UpdateCheckOutcome.UpToDate
      )

      val noApkChecker =
        GitHubUpdateChecker(
          object : GitHubReleaseFetcher {
            override suspend fun fetchReleases(ownerRepo: String) =
              GitHubFetchResult.Success(
                listOf(
                  GitHubReleaseDto(
                    tagName = "v1.0.1",
                    assets =
                      listOf(
                        GitHubAssetDto(
                          name = "CassaForte-v1.0.1.aab",
                          browserDownloadUrl =
                            "https://github.com/mutti/cassa-forte/releases/download/v1.0.1/CassaForte-v1.0.1.aab",
                        )
                      ),
                  )
                )
              )
          }
        )
      val noApkOutcome =
        noApkChecker.checkForUpdates("mutti/cassa-forte", "1.0.0-beta", 1)
          as UpdateCheckOutcome.UpdateAvailable
      assertNull(noApkOutcome.release.apkDownloadUrl)

      val emptyChecker =
        GitHubUpdateChecker(
          object : GitHubReleaseFetcher {
            override suspend fun fetchReleases(ownerRepo: String) =
              GitHubFetchResult.Success(emptyList())
          }
        )
      assertEquals(
        UpdateCheckOutcome.NoReleasesPublished,
        emptyChecker.checkForUpdates("mutti/cassa-forte", "1.0.0-beta", 1),
      )

      val networkChecker =
        GitHubUpdateChecker(
          object : GitHubReleaseFetcher {
            override suspend fun fetchReleases(ownerRepo: String) = GitHubFetchResult.NetworkError
          }
        )
      assertEquals(
        UpdateCheckOutcome.Error(UpdateCheckErrorKind.NETWORK),
        networkChecker.checkForUpdates("mutti/cassa-forte", "1.0.0-beta", 1),
      )

      val notFoundChecker =
        GitHubUpdateChecker(
          object : GitHubReleaseFetcher {
            override suspend fun fetchReleases(ownerRepo: String) =
              GitHubFetchResult.HttpError(404, "Not Found")
          }
        )
      assertEquals(
        UpdateCheckErrorKind.NOT_FOUND,
        (notFoundChecker.checkForUpdates("mutti/cassa-forte", "1.0.0-beta", 1)
          as UpdateCheckOutcome.Error)
          .kind,
      )
    }
}
