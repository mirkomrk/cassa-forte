package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.updates.UpdateCheckErrorKind
import com.example.data.updates.UpdateCheckOutcome
import com.example.ui.components.VaultSubScreenTopBar
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.UpdatesUiState
import kotlinx.coroutines.launch

@Composable
fun UpdatesScreen(
  uiState: UpdatesUiState,
  onRepoInputChanged: (String) -> Unit,
  onSaveRepoSlug: () -> Unit,
  onCheckForUpdates: () -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val customColors = VaultThemeColors.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val browserErrorMsg = stringResource(R.string.updates_open_browser_error)

  Scaffold(
    containerColor = customColors.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      VaultSubScreenTopBar(
        title = stringResource(R.string.updates_title),
        onBack = onBack,
      )
    },
  ) { innerPadding ->
    VaultAdaptiveContainer(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
    ) { spec ->
      val installedVersionCard: @Composable () -> Unit = {
        // Installed version card
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.SystemUpdate,
                contentDescription = null,
                tint = customColors.icon,
                modifier = Modifier.size(26.dp),
              )
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = stringResource(R.string.updates_current_version_label),
                  style = MaterialTheme.typography.labelMedium,
                  color = customColors.secondaryText,
                )
                Text(
                  text =
                    stringResource(
                      R.string.updates_current_version_value,
                      uiState.installedVersionName,
                      uiState.installedVersionCode,
                    ),
                  style = MaterialTheme.typography.titleMedium,
                  color = customColors.primaryText,
                  modifier = Modifier.testTag("updates_installed_version"),
                )
              }
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = customColors.selectedButton,
              ) {
                Text(
                  text =
                    stringResource(
                      if (uiState.isInstalledBeta) R.string.updates_beta_badge
                      else R.string.updates_stable_badge,
                    ),
                  style = MaterialTheme.typography.labelSmall,
                  color = customColors.selectedButtonText,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
              }
            }

            HorizontalDivider(color = customColors.border)

            Text(
              text = stringResource(R.string.updates_repo_label),
              style = MaterialTheme.typography.labelMedium,
              color = customColors.secondaryText,
            )

            if (uiState.isBuildConfiguredRepository) {
              Text(
                text = uiState.configuredRepositorySlug,
                style = MaterialTheme.typography.bodyMedium,
                color = customColors.primaryText,
                modifier = Modifier.testTag("updates_repo_slug"),
              )
            } else {
              Text(
                text = stringResource(R.string.updates_repo_not_configured),
                style = MaterialTheme.typography.bodySmall,
                color = customColors.secondaryText,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                OutlinedTextField(
                  value = uiState.repoInput,
                  onValueChange = onRepoInputChanged,
                  singleLine = true,
                  label = { Text(stringResource(R.string.updates_repo_input_label)) },
                  placeholder = { Text(stringResource(R.string.updates_repo_input_placeholder)) },
                  isError = uiState.showRepoInputError,
                  supportingText =
                    if (uiState.showRepoInputError) {
                      { Text(stringResource(R.string.updates_repo_invalid)) }
                    } else null,
                  modifier = Modifier.weight(1f).testTag("updates_repo_input"),
                )
                OutlinedButton(
                  onClick = onSaveRepoSlug,
                  shape = RoundedCornerShape(12.dp),
                  border = BorderStroke(1.dp, customColors.border),
                  contentPadding = PaddingValues(horizontal = 12.dp),
                  modifier =
                    Modifier
                      .padding(top = 6.dp)
                      .heightIn(min = 52.dp)
                      .testTag("updates_repo_save_button"),
                ) {
                  Text(
                    text = stringResource(R.string.updates_repo_save_button),
                    color = customColors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }

            Button(
              onClick = onCheckForUpdates,
              enabled = !uiState.isChecking,
              shape = RoundedCornerShape(12.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = customColors.primaryButton,
                ),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("updates_check_button"),
            ) {
              if (uiState.isChecking) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = customColors.selectedButtonText,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(text = stringResource(R.string.updates_checking))
              } else {
                Icon(
                  imageVector = Icons.Outlined.Refresh,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.updates_check_button))
              }
            }
          }
        }
      }

      val outcomeCard: @Composable () -> Unit = {
        // Outcome card
        when (val outcome = uiState.outcome) {
          UpdateCheckOutcome.Idle -> Unit
          UpdateCheckOutcome.RepositoryNotConfigured -> {
            UpdateStatusSurface(
              icon = Icons.Outlined.Info,
              message = stringResource(R.string.updates_repo_not_configured),
              isError = false,
              testTag = "updates_status_not_configured",
            )
          }
          UpdateCheckOutcome.NoReleasesPublished -> {
            UpdateStatusSurface(
              icon = Icons.Outlined.Info,
              message = stringResource(R.string.updates_status_no_releases),
              isError = false,
              testTag = "updates_status_no_releases",
            )
          }
          is UpdateCheckOutcome.UpToDate -> {
            UpdateStatusSurface(
              icon = Icons.Outlined.CheckCircle,
              message = stringResource(R.string.updates_status_up_to_date, outcome.latestVersionName),
              isError = false,
              testTag = "updates_status_up_to_date",
            )
          }
          is UpdateCheckOutcome.Error -> {
            val errorText =
              when (outcome.kind) {
                UpdateCheckErrorKind.NETWORK ->
                  stringResource(R.string.updates_status_error_network)
                UpdateCheckErrorKind.NOT_FOUND ->
                  stringResource(
                    R.string.updates_status_error_not_found,
                    uiState.configuredRepositorySlug,
                  )
                UpdateCheckErrorKind.RATE_LIMITED ->
                  stringResource(R.string.updates_status_error_rate_limit)
                UpdateCheckErrorKind.GENERIC ->
                  stringResource(R.string.updates_status_error_generic, outcome.detail)
              }
            UpdateStatusSurface(
              icon = Icons.Outlined.ErrorOutline,
              message = errorText,
              isError = true,
              testTag = "updates_status_error",
            )
          }
          is UpdateCheckOutcome.UpdateAvailable -> {
            val release = outcome.release
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = customColors.surface,
              border = BorderStroke(1.5.dp, customColors.selectedButton),
              modifier = Modifier.fillMaxWidth().testTag("updates_status_available"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.NewReleases,
                    contentDescription = null,
                    tint = customColors.icon,
                    modifier = Modifier.size(22.dp),
                  )
                  Text(
                    text = stringResource(R.string.updates_status_available, release.versionName),
                    style = MaterialTheme.typography.titleMedium,
                    color = customColors.primaryText,
                    modifier = Modifier.weight(1f),
                  )
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = customColors.selectedButton,
                  ) {
                    Text(
                      text =
                        stringResource(
                          if (release.isBetaOrPreRelease) R.string.updates_beta_badge
                          else R.string.updates_stable_badge,
                        ),
                      style = MaterialTheme.typography.labelSmall,
                      color = customColors.selectedButtonText,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                  }
                }

                HorizontalDivider(color = customColors.border)

                Text(
                  text = stringResource(R.string.updates_changelog_title),
                  style = MaterialTheme.typography.labelLarge,
                  color = customColors.primaryText,
                )
                Text(
                  text = release.changelog.ifBlank { stringResource(R.string.updates_changelog_empty) },
                  style = MaterialTheme.typography.bodySmall,
                  color = customColors.secondaryText,
                  modifier = Modifier.testTag("updates_changelog_body"),
                )

                val downloadUrl = release.apkDownloadUrl
                if (!downloadUrl.isNullOrBlank()) {
                  val sizeLabel =
                    release.apkSizeBytes?.let { bytes ->
                      val mb = bytes / (1024.0 * 1024.0)
                      String.format(java.util.Locale.US, " (%.1f MB)", mb)
                    }.orEmpty()
                  Button(
                    onClick = {
                      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl))
                      runCatching { context.startActivity(intent) }.onFailure {
                        scope.launch { snackbarHostState.showSnackbar(browserErrorMsg) }
                      }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = customColors.primaryButton),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("updates_download_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.CloudDownload,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.updates_download_button) + sizeLabel)
                  }
                  Text(
                    text = stringResource(R.string.updates_download_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = customColors.secondaryText,
                  )
                } else {
                  Text(
                    text = stringResource(R.string.updates_no_apk_asset),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("updates_no_apk_asset"),
                  )
                }
              }
            }
          }
        }
      }

      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
      ) {
        if (spec.useExpandedSplitPane && uiState.outcome != UpdateCheckOutcome.Idle) {
          Row(
            modifier =
              Modifier
                .fillMaxSize()
                .widthIn(max = spec.wideContentMaxWidth)
                .padding(horizontal = spec.horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
          ) {
            Column(
              modifier =
                Modifier
                  .weight(0.95f)
                  .fillMaxHeight()
                  .verticalScroll(rememberScrollState())
                  .navigationBarsPadding()
                  .padding(vertical = spec.verticalPadding),
            ) {
              installedVersionCard()
            }
            Column(
              modifier =
                Modifier
                  .weight(1.05f)
                  .fillMaxHeight()
                  .verticalScroll(rememberScrollState())
                  .navigationBarsPadding()
                  .padding(vertical = spec.verticalPadding),
            ) {
              outcomeCard()
            }
          }
        } else {
          Column(
            modifier =
              Modifier
                .fillMaxSize()
                .widthIn(max = spec.singleColumnMaxWidth)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = spec.horizontalPadding, vertical = spec.verticalPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            installedVersionCard()
            outcomeCard()
          }
        }
      }
    }
  }
}

@Composable
private fun UpdateStatusSurface(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  message: String,
  isError: Boolean,
  testTag: String,
) {
  val customColors = VaultThemeColors.current
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = customColors.surface,
    border =
      BorderStroke(
        width = 1.dp,
        color = if (isError) MaterialTheme.colorScheme.error else customColors.border,
      ),
    modifier = Modifier.fillMaxWidth().testTag(testTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (isError) MaterialTheme.colorScheme.error else customColors.icon,
        modifier = Modifier.size(22.dp),
      )
      Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = customColors.primaryText,
      )
    }
  }
}
