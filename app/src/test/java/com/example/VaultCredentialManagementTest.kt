package com.example

import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import com.example.data.InMemoryCredentialRepository
import com.example.data.icons.AndroidIconPackProvider
import com.example.data.icons.AndroidIconStorageManager
import com.example.data.icons.IconPackEntry
import com.example.data.icons.IconPackInfo
import com.example.data.icons.IconPackProvider
import com.example.data.icons.IconStorageManager
import com.example.data.icons.InstalledAppInfo
import com.example.data.icons.InstalledAppsProvider
import com.example.model.Credential
import com.example.model.CredentialCategory
import com.example.model.CredentialIconSource
import com.example.model.ServiceIconType
import com.example.ui.viewmodel.AddCredentialViewModel
import com.example.ui.viewmodel.CredentialDetailUiState
import com.example.ui.viewmodel.CredentialDetailViewModel
import com.example.ui.viewmodel.DashboardFilter
import com.example.ui.viewmodel.DashboardViewModel
import java.io.ByteArrayInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VaultCredentialManagementTest {
  private val testDispatcher = UnconfinedTestDispatcher()

  private class FakeIconStorageManager : IconStorageManager {
    var nextId = 1
    val deletedPaths = mutableListOf<String>()

    override suspend fun saveFromUri(uri: Uri): String {
      return "/fake/icons/gallery_${nextId++}.png"
    }

    override suspend fun saveFromInstalledApp(packageName: String): String {
      return "/fake/icons/app_${packageName}_${nextId++}.png"
    }

    override suspend fun saveFromIconPack(packageName: String, resId: Int): String? {
      if (resId < 0) return null
      return "/fake/icons/pack_${packageName}_${resId}_${nextId++}.png"
    }

    override suspend fun deleteIconFile(path: String) {
      deletedPaths.add(path)
    }
  }

  private class FakeInstalledAppsProvider : InstalledAppsProvider {
    override suspend fun loadLaunchableApps(): List<InstalledAppInfo> =
      listOf(
        InstalledAppInfo("com.whatsapp", "WhatsApp", null),
        InstalledAppInfo("com.spotify.music", "Spotify", null),
      )
  }

  private class FakeIconPackProvider : IconPackProvider {
    val packs =
      listOf(
        IconPackInfo("com.delta.icons", "Delta Icons", null, isCompatible = true),
        IconPackInfo("com.oem.lockedtheme", "OEM Locked", null, isCompatible = false),
      )

    override suspend fun loadIconPacks(): List<IconPackInfo> = packs

    override suspend fun loadPackIcons(packageName: String): List<IconPackEntry> =
      when (packageName) {
        "com.delta.icons" ->
          listOf(
            IconPackEntry("com.delta.icons", "banca_intesa_alt", "Banca Intesa Alt", 101),
            IconPackEntry("com.delta.icons", "github_minimal", "Github Minimal", 102),
          )
        else -> emptyList()
      }

    override suspend fun loadEntryBitmap(packageName: String, resId: Int): ImageBitmap? = null
  }

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun `dashboard sorts credentials alphabetically and searches by name username and category`() =
    runTest(testDispatcher) {
      val repository = InMemoryCredentialRepository()
      val viewModel = DashboardViewModel(repository)
      val collectJob = launch { viewModel.uiState.collect() }

      val initialNames = viewModel.uiState.value.credentials.map { it.serviceName }
      assertEquals(initialNames.sortedBy { it.lowercase() }, initialNames)

      // Search by category ("Finanza")
      viewModel.onSearchQueryChange("Finanza")
      assertEquals(listOf("Banca Intesa"), viewModel.uiState.value.credentials.map { it.serviceName })

      // Search by username
      viewModel.onSearchQueryChange("lucamoretti-dev")
      assertEquals(listOf("GitHub"), viewModel.uiState.value.credentials.map { it.serviceName })

      // Search by application name
      viewModel.onSearchQueryChange("poste")
      assertEquals(
        listOf("Poste Italiane"),
        viewModel.uiState.value.credentials.map { it.serviceName },
      )

      // Filter favorites
      viewModel.onSearchQueryChange("")
      viewModel.onFilterSelected(DashboardFilter.FAVORITES)
      assertTrue(viewModel.uiState.value.credentials.all { it.isFavorite })
      assertEquals(2, viewModel.uiState.value.credentials.size)

      collectJob.cancel()
    }

  @Test
  fun `add and edit credential validates required fields and persists alphabetically`() =
    runTest(testDispatcher) {
      val repository = InMemoryCredentialRepository(emptyList())
      val dashboardVm = DashboardViewModel(repository)
      val dashboardCollect = launch { dashboardVm.uiState.collect() }

      val addVm = AddCredentialViewModel(repository)
      var saved = false
      addVm.saveCredential { saved = true }
      assertFalse(saved)
      assertTrue(addVm.uiState.value.showValidationError)

      addVm.onServiceNameChange("Apple ID")
      addVm.onUsernameChange("luca.apple")
      addVm.onEmailChange("luca@icloud.com")
      addVm.onPasswordChange("Ap#99xLm!22")
      addVm.onWebsiteChange("https://appleid.apple.com")
      addVm.onCategorySelected(CredentialCategory.PERSONAL)
      addVm.onBuiltinIconSelected(ServiceIconType.CLOUD)
      addVm.onNotesChange("Note personali")
      addVm.saveCredential { saved = true }

      assertTrue(saved)
      assertEquals(1, dashboardVm.uiState.value.credentials.size)
      val created = dashboardVm.uiState.value.credentials.first()
      assertEquals("Apple ID", created.serviceName)
      assertEquals("luca@icloud.com", created.email)

      // Edit created credential
      val editVm = AddCredentialViewModel(repository, credentialId = created.id)
      assertTrue(editVm.uiState.value.isEditMode)
      assertEquals("Apple ID", editVm.uiState.value.serviceName)

      editVm.onServiceNameChange("ZeroCloud")
      editVm.onPasswordChange("NewPass!99")
      var updated = false
      editVm.saveCredential { updated = true }
      assertTrue(updated)

      // Add another starting with B to verify alphabetical sorting
      repository.saveCredential(
        Credential(
          id = "second-id",
          serviceName = "Dropbox",
          username = "luca.db",
          password = "Db!123456",
        )
      )
      assertEquals(
        listOf("Dropbox", "ZeroCloud"),
        dashboardVm.uiState.value.credentials.map { it.serviceName },
      )

      dashboardCollect.cancel()
    }

  @Test
  fun `detail viewmodel toggles password visibility and deletes credential`() =
    runTest(testDispatcher) {
      val repository = InMemoryCredentialRepository()
      val detailVm = CredentialDetailViewModel("demo-1", repository)
      val collectJob = launch { detailVm.uiState.collect() }

      val loaded = detailVm.uiState.value as CredentialDetailUiState.Loaded
      assertFalse(loaded.isPasswordRevealed)

      detailVm.togglePasswordVisibility()
      val revealed = detailVm.uiState.value as CredentialDetailUiState.Loaded
      assertTrue(revealed.isPasswordRevealed)

      detailVm.openDeleteDialog()
      assertTrue((detailVm.uiState.value as CredentialDetailUiState.Loaded).showDeleteDialog)

      var deletedCallback = false
      detailVm.confirmDelete { deletedCallback = true }
      assertTrue(deletedCallback)
      assertEquals(CredentialDetailUiState.NotFound, detailVm.uiState.value)

      collectJob.cancel()
    }

  @Test
  fun `custom icon proportional resize preserves aspect ratio`() {
    assertEquals(256 to 144, AndroidIconStorageManager.computeProportionalSize(1920, 1080, 256))
    assertEquals(128 to 256, AndroidIconStorageManager.computeProportionalSize(1000, 2000, 256))
    assertEquals(120 to 80, AndroidIconStorageManager.computeProportionalSize(120, 80, 256))
  }

  @Test
  fun `custom icon can be selected from gallery or installed app replaced and removed`() =
    runTest(testDispatcher) {
      val repository = InMemoryCredentialRepository()
      val storage = FakeIconStorageManager()
      val appsProvider = FakeInstalledAppsProvider()

      // 1. Add credential with installed app icon
      val addVm =
        AddCredentialViewModel(
          repository = repository,
          iconStorageManager = storage,
          installedAppsProvider = appsProvider,
        )
      addVm.onServiceNameChange("Spotify")
      addVm.onUsernameChange("luca.music")
      addVm.onPasswordChange("Sp#123456")

      addVm.openInstalledAppsSheet()
      assertEquals(2, addVm.uiState.value.installedApps.size)
      addVm.onInstalledAppSelected(addVm.uiState.value.installedApps.last())

      assertEquals(CredentialIconSource.INSTALLED_APP, addVm.uiState.value.iconSource)
      assertEquals("Spotify", addVm.uiState.value.iconLabel)
      assertTrue(addVm.uiState.value.customIconPath.contains("com.spotify.music"))

      var saved = false
      addVm.saveCredential { saved = true }
      assertTrue(saved)

      val savedSpotify =
        repository.getCredential(
          addVm.uiState.value.let {
            // Look up saved credential by serviceName
            "Spotify"
          }
        )
      // Verify via DetailViewModel using actual ID from repository flow
      val dashboardVm = DashboardViewModel(repository)
      val dashJob = launch { dashboardVm.uiState.collect() }
      val spotifyCred = dashboardVm.uiState.value.credentials.first { it.serviceName == "Spotify" }
      assertEquals(CredentialIconSource.INSTALLED_APP, spotifyCred.iconSource)
      assertEquals("Spotify", spotifyCred.iconLabel)

      // 2. Replace with WhatsApp installed app icon from DetailViewModel, then persist gallery icon and remove
      val detailVm =
        CredentialDetailViewModel(
          credentialId = spotifyCred.id,
          repository = repository,
          iconStorageManager = storage,
          installedAppsProvider = appsProvider,
        )
      val detailJob = launch { detailVm.uiState.collect() }

      detailVm.openInstalledAppsSheet()
      val whatsappApp = (detailVm.uiState.value as CredentialDetailUiState.Loaded).installedApps.first()
      detailVm.onInstalledAppSelected(whatsappApp)
      val afterReplace = (detailVm.uiState.value as CredentialDetailUiState.Loaded).credential
      assertEquals(CredentialIconSource.INSTALLED_APP, afterReplace.iconSource)
      assertEquals("WhatsApp", afterReplace.iconLabel)
      assertTrue(afterReplace.customIconPath.contains("com.whatsapp"))

      // Simulate gallery icon persisted to repository and verify DetailViewModel reflects & removes it
      repository.saveCredential(
        afterReplace.copy(
          iconSource = CredentialIconSource.GALLERY_IMAGE,
          customIconPath = "/fake/icons/gallery_1.png",
          iconLabel = "",
        )
      )
      val afterGallery = (detailVm.uiState.value as CredentialDetailUiState.Loaded).credential
      assertEquals(CredentialIconSource.GALLERY_IMAGE, afterGallery.iconSource)
      assertTrue(afterGallery.customIconPath.contains("gallery_"))

      detailVm.onRemoveCustomIcon()
      val afterRemove = (detailVm.uiState.value as CredentialDetailUiState.Loaded).credential
      assertEquals(CredentialIconSource.BUILTIN, afterRemove.iconSource)
      assertEquals("", afterRemove.customIconPath)

      dashJob.cancel()
      detailJob.cancel()
    }

  @Test
  fun `icon pack xml parser extracts drawable names and handles malformed xml safely`() {
    val xml =
      """
      <?xml version="1.0" encoding="utf-8"?>
      <resources>
        <category title="Social" />
        <item component="ComponentInfo{com.whatsapp/com.whatsapp.Main}" drawable="whatsapp_alt" />
        <item drawable="ic_bank_minimal" />
        <item drawable="@null" />
        <item drawable="whatsapp_alt" />
      </resources>
      """.trimIndent()
    val parsed = AndroidIconPackProvider.parseDrawableNamesFromXmlStream(ByteArrayInputStream(xml.toByteArray()))
    assertEquals(listOf("whatsapp_alt", "ic_bank_minimal"), parsed)
    assertEquals("Whatsapp Alt", AndroidIconPackProvider.formatDrawableDisplayName("whatsapp_alt"))
    assertEquals("Bank Minimal", AndroidIconPackProvider.formatDrawableDisplayName("ic_bank_minimal"))

    val malformed = "<resources><item drawable=\"broken\""
    val emptyOnError =
      AndroidIconPackProvider.parseDrawableNamesFromXmlStream(ByteArrayInputStream(malformed.toByteArray()))
    assertTrue(emptyOnError.isEmpty())
  }

  @Test
  fun `icon pack selection saves local copy and handles incompatible packs cleanly`() =
    runTest(testDispatcher) {
      val repository = InMemoryCredentialRepository(emptyList())
      val storage = FakeIconStorageManager()
      val packProvider = FakeIconPackProvider()

      val addVm =
        AddCredentialViewModel(
          repository = repository,
          iconStorageManager = storage,
          iconPackProvider = packProvider,
        )
      addVm.onServiceNameChange("GitHub")
      addVm.onUsernameChange("luca.dev")
      addVm.onPasswordChange("Gh!9922xx")

      // Open packs sheet -> sees compatible & incompatible pack
      addVm.openIconPacksSheet()
      assertTrue(addVm.uiState.value.showIconPacksSheet)
      assertEquals(2, addVm.uiState.value.iconPacks.size)

      // Selecting incompatible pack returns empty list without errors
      val oemPack = addVm.uiState.value.iconPacks.last()
      addVm.onSelectIconPack(oemPack)
      assertTrue(addVm.uiState.value.iconPackEntries.isEmpty())
      assertFalse(addVm.uiState.value.showIconError)

      // Navigate back and select compatible Delta Icons pack
      addVm.onBackToIconPackList()
      val deltaPack = addVm.uiState.value.iconPacks.first()
      addVm.onSelectIconPack(deltaPack)
      assertEquals(2, addVm.uiState.value.iconPackEntries.size)

      // Pick an icon pack entry -> saves local copy and sets ICON_PACK source
      val chosenEntry = addVm.uiState.value.iconPackEntries.last()
      addVm.onIconPackEntrySelected(deltaPack, chosenEntry)
      assertEquals(CredentialIconSource.ICON_PACK, addVm.uiState.value.iconSource)
      assertEquals("Delta Icons • Github Minimal", addVm.uiState.value.iconLabel)
      assertTrue(addVm.uiState.value.customIconPath.contains("pack_com.delta.icons_102"))
      assertFalse(addVm.uiState.value.showIconPacksSheet)

      var saved = false
      addVm.saveCredential { saved = true }
      assertTrue(saved)

      // Verify persisted in repository and editable in DetailViewModel
      val dashVm = DashboardViewModel(repository)
      val dashJob = launch { dashVm.uiState.collect() }
      val savedCred = dashVm.uiState.value.credentials.first()
      assertEquals(CredentialIconSource.ICON_PACK, savedCred.iconSource)
      assertEquals("Delta Icons • Github Minimal", savedCred.iconLabel)

      val detailVm =
        CredentialDetailViewModel(
          credentialId = savedCred.id,
          repository = repository,
          iconStorageManager = storage,
          iconPackProvider = packProvider,
        )
      val detailJob = launch { detailVm.uiState.collect() }

      // Replace with another icon from pack via DetailViewModel
      detailVm.openIconPacksSheet()
      detailVm.onSelectIconPack(deltaPack)
      val altEntry = (detailVm.uiState.value as CredentialDetailUiState.Loaded).iconPackEntries.first()
      detailVm.onIconPackEntrySelected(deltaPack, altEntry)

      val updatedCred = (detailVm.uiState.value as CredentialDetailUiState.Loaded).credential
      assertEquals(CredentialIconSource.ICON_PACK, updatedCred.iconSource)
      assertEquals("Delta Icons • Banca Intesa Alt", updatedCred.iconLabel)
      assertTrue(updatedCred.customIconPath.contains("pack_com.delta.icons_101"))

      // Switch back to built-in icon
      detailVm.onBuiltinIconSelected(ServiceIconType.CODE)
      val builtinCred = (detailVm.uiState.value as CredentialDetailUiState.Loaded).credential
      assertEquals(CredentialIconSource.BUILTIN, builtinCred.iconSource)
      assertEquals(ServiceIconType.CODE, builtinCred.iconType)

      dashJob.cancel()
      detailJob.cancel()
    }
}
