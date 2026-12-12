package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AppPreferencesRepository
import com.example.data.updates.GitHubRepoValidator
import com.example.data.updates.GitHubUpdateChecker
import com.example.data.updates.UpdateCheckOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UpdatesUiState(
  val installedVersionName: String = BuildConfig.VERSION_NAME,
  val installedVersionCode: Int = BuildConfig.VERSION_CODE,
  val isInstalledBeta: Boolean = BuildConfig.VERSION_NAME.contains("beta", ignoreCase = true),
  val configuredRepositorySlug: String = "",
  val isBuildConfiguredRepository: Boolean = BuildConfig.GITHUB_REPOSITORY.isNotBlank(),
  val repoInput: String = "",
  val showRepoInputError: Boolean = false,
  val isChecking: Boolean = false,
  val outcome: UpdateCheckOutcome = UpdateCheckOutcome.Idle,
)

private data class UpdatesTransientState(
  val repoInput: String,
  val repoInputInitialized: Boolean = false,
  val showRepoInputError: Boolean = false,
  val isChecking: Boolean = false,
  val outcome: UpdateCheckOutcome = UpdateCheckOutcome.Idle,
)

class UpdatesViewModel(
  private val preferencesRepository: AppPreferencesRepository,
  private val updateChecker: GitHubUpdateChecker = GitHubUpdateChecker(),
  private val installedVersionName: String = BuildConfig.VERSION_NAME,
  private val installedVersionCode: Int = BuildConfig.VERSION_CODE,
) : ViewModel() {

  private val transientState =
    MutableStateFlow(
      UpdatesTransientState(
        repoInput = preferencesRepository.githubRepositorySlug.value,
        repoInputInitialized = preferencesRepository.githubRepositorySlug.value.isNotBlank(),
      )
    )

  val uiState: StateFlow<UpdatesUiState> =
    combine(preferencesRepository.githubRepositorySlug, transientState) { repoSlug, transient ->
      val effectiveRepo = BuildConfig.GITHUB_REPOSITORY.trim().ifBlank { repoSlug.trim() }
      val displayInput =
        if (transient.repoInputInitialized) transient.repoInput else effectiveRepo
      UpdatesUiState(
        installedVersionName = installedVersionName,
        installedVersionCode = installedVersionCode,
        isInstalledBeta =
          installedVersionName.contains("beta", ignoreCase = true) ||
            installedVersionName.contains("rc", ignoreCase = true) ||
            installedVersionName.contains("alpha", ignoreCase = true),
        configuredRepositorySlug = effectiveRepo,
        isBuildConfiguredRepository = BuildConfig.GITHUB_REPOSITORY.isNotBlank(),
        repoInput = displayInput,
        showRepoInputError = transient.showRepoInputError,
        isChecking = transient.isChecking,
        outcome = transient.outcome,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.Eagerly,
      initialValue =
        UpdatesUiState(
          installedVersionName = installedVersionName,
          installedVersionCode = installedVersionCode,
          isInstalledBeta = installedVersionName.contains("beta", ignoreCase = true),
          configuredRepositorySlug =
            BuildConfig.GITHUB_REPOSITORY.trim().ifBlank {
              preferencesRepository.githubRepositorySlug.value.trim()
            },
          repoInput =
            BuildConfig.GITHUB_REPOSITORY.trim().ifBlank {
              preferencesRepository.githubRepositorySlug.value.trim()
            },
        ),
    )

  fun onRepoInputChanged(value: String) {
    transientState.update {
      it.copy(
        repoInput = value,
        repoInputInitialized = true,
        showRepoInputError = false,
      )
    }
  }

  fun saveRepositorySlug(): Boolean {
    val normalized = GitHubRepoValidator.normalizeSlug(transientState.value.repoInput)
    if (normalized == null) {
      transientState.update { it.copy(showRepoInputError = true) }
      return false
    }
    preferencesRepository.setGithubRepositorySlug(normalized)
    transientState.update {
      it.copy(
        repoInput = normalized,
        repoInputInitialized = true,
        showRepoInputError = false,
      )
    }
    return true
  }

  fun checkForUpdates() {
    if (transientState.value.isChecking) return
    val currentUi = uiState.value
    val activeSlug =
      if (!currentUi.isBuildConfiguredRepository && currentUi.repoInput.isNotBlank()) {
        val candidate = GitHubRepoValidator.normalizeSlug(currentUi.repoInput)
        if (candidate != null) {
          if (candidate != currentUi.configuredRepositorySlug) {
            preferencesRepository.setGithubRepositorySlug(candidate)
          }
          candidate
        } else {
          transientState.update {
            it.copy(
              showRepoInputError = true,
              outcome = UpdateCheckOutcome.RepositoryNotConfigured,
            )
          }
          return
        }
      } else {
        currentUi.configuredRepositorySlug
      }

    if (activeSlug.isBlank()) {
      transientState.update {
        it.copy(outcome = UpdateCheckOutcome.RepositoryNotConfigured)
      }
      return
    }

    transientState.update { it.copy(isChecking = true, outcome = UpdateCheckOutcome.Idle) }
    viewModelScope.launch {
      val result =
        updateChecker.checkForUpdates(
          repositorySlug = activeSlug,
          installedVersionName = installedVersionName,
          installedVersionCode = installedVersionCode,
        )
      transientState.update { it.copy(isChecking = false, outcome = result) }
    }
  }
}
