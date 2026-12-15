package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.icons.IconPackEntry
import com.example.data.icons.IconPackInfo
import com.example.data.icons.InstalledAppInfo
import com.example.data.security.VaultClipboardHelper
import com.example.model.ServiceIconType
import com.example.ui.components.CredentialIconSelectorSection
import com.example.ui.components.IconPackPickerSheet
import com.example.ui.components.InstalledAppsPickerSheet
import com.example.ui.components.ServiceIconBadge
import com.example.ui.components.VaultSubScreenTopBar
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultMonoTextStyle
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.CredentialDetailUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CredentialDetailScreen(
  uiState: CredentialDetailUiState,
  onBack: () -> Unit,
  onEditClick: () -> Unit,
  onTogglePasswordVisibility: () -> Unit,
  onToggleFavorite: () -> Unit,
  onOpenDeleteDialog: () -> Unit,
  onDismissDeleteDialog: () -> Unit,
  onConfirmDelete: () -> Unit,
  onOpenIconManager: () -> Unit,
  onDismissIconManager: () -> Unit,
  onBuiltinIconSelected: (ServiceIconType) -> Unit,
  onOpenIconPacksSheet: () -> Unit,
  onDismissIconPacksSheet: () -> Unit,
  onSelectIconPack: (IconPackInfo) -> Unit,
  onBackToIconPackList: () -> Unit,
  loadIconPackEntryBitmap: suspend (IconPackEntry) -> ImageBitmap?,
  onIconPackEntrySelected: (IconPackInfo, IconPackEntry) -> Unit,
  onOpenInstalledAppsSheet: () -> Unit,
  onDismissInstalledAppsSheet: () -> Unit,
  onInstalledAppSelected: (InstalledAppInfo) -> Unit,
  onRemoveCustomIcon: () -> Unit,
  onDismissIconError: () -> Unit,
  clipboardAutoClearEnabled: Boolean = true,
) {
  val customColors = VaultThemeColors.current
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val coroutineScope = rememberCoroutineScope()
  val copiedTemplate = stringResource(R.string.detail_copied_message)
  val iconErrorText = stringResource(R.string.icon_error_loading_image)

  LaunchedEffect((uiState as? CredentialDetailUiState.Loaded)?.showIconError) {
    if ((uiState as? CredentialDetailUiState.Loaded)?.showIconError == true) {
      snackbarHostState.showSnackbar(iconErrorText)
      onDismissIconError()
    }
  }

  fun copyWithFeedback(label: String, value: String, isSensitive: Boolean = false) {
    if (isSensitive) {
      VaultClipboardHelper.copySensitive(
        context = context,
        label = label,
        text = value,
        autoClearEnabled = clipboardAutoClearEnabled,
      )
    } else {
      VaultClipboardHelper.copyPlain(context = context, label = label, text = value)
    }
    coroutineScope.launch {
      snackbarHostState.currentSnackbarData?.dismiss()
      snackbarHostState.showSnackbar(String.format(copiedTemplate, label))
    }
  }

  Scaffold(
    containerColor = customColors.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      VaultSubScreenTopBar(
        title = stringResource(R.string.detail_title),
        onBack = onBack,
        actions = {
          if (uiState is CredentialDetailUiState.Loaded) {
            IconButton(
              onClick = onEditClick,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("detail_edit_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = stringResource(R.string.cd_edit_credential),
                tint = customColors.icon,
              )
            }

            IconButton(
              onClick = onToggleFavorite,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("detail_favorite_button"),
            ) {
              Icon(
                imageVector =
                  if (uiState.credential.isFavorite) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                contentDescription = stringResource(R.string.cd_favorite_toggle),
                tint = customColors.icon,
              )
            }
          }
        },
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
      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
      ) {
      when (uiState) {
        CredentialDetailUiState.NotFound -> {
          Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = stringResource(R.string.detail_not_found),
              style = MaterialTheme.typography.titleMedium,
              color = customColors.secondaryText,
            )
          }
        }

        is CredentialDetailUiState.Loaded -> {
          val credential = uiState.credential

          if (uiState.showIconManagerSheet) {
            ModalBottomSheet(
              onDismissRequest = onDismissIconManager,
              sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
              shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
              containerColor = customColors.surface,
            ) {
              Column(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Text(
                  text = stringResource(R.string.icon_sheet_manage_title),
                  style = MaterialTheme.typography.titleLarge,
                  color = customColors.primaryText,
                )
                CredentialIconSelectorSection(
                  serviceName = credential.serviceName,
                  iconType = credential.iconType,
                  iconSource = credential.iconSource,
                  customIconPath = credential.customIconPath,
                  iconLabel = credential.iconLabel,
                  onSelectBuiltin = onBuiltinIconSelected,
                  onOpenIconPacksPicker = onOpenIconPacksSheet,
                  onOpenInstalledAppsPicker = onOpenInstalledAppsSheet,
                  onRemoveCustomIcon = onRemoveCustomIcon,
                )
                Spacer(modifier = Modifier.height(8.dp))
              }
            }
          }

          if (uiState.showIconPacksSheet) {
            IconPackPickerSheet(
              packs = uiState.iconPacks,
              isLoadingPacks = uiState.isLoadingIconPacks,
              selectedPack = uiState.selectedIconPack,
              packEntries = uiState.iconPackEntries,
              isLoadingEntries = uiState.isLoadingPackEntries,
              onSelectPack = onSelectIconPack,
              onBackToPacks = onBackToIconPackList,
              loadEntryBitmap = loadIconPackEntryBitmap,
              onConfirmIconSelected = onIconPackEntrySelected,
              onDismiss = onDismissIconPacksSheet,
            )
          }

          if (uiState.showInstalledAppsSheet) {
            InstalledAppsPickerSheet(
              apps = uiState.installedApps,
              isLoading = uiState.isLoadingInstalledApps,
              onAppSelected = onInstalledAppSelected,
              onDismiss = onDismissInstalledAppsSheet,
            )
          }

          if (uiState.showDeleteDialog) {
            AlertDialog(
              onDismissRequest = onDismissDeleteDialog,
              containerColor = customColors.surface,
              shape = RoundedCornerShape(18.dp),
              title = {
                Text(
                  text = stringResource(R.string.detail_delete_dialog_title),
                  style = MaterialTheme.typography.headlineSmall,
                  color = customColors.primaryText,
                )
              },
              text = {
                Text(
                  text = stringResource(R.string.detail_delete_dialog_body, credential.serviceName),
                  style = MaterialTheme.typography.bodyMedium,
                  color = customColors.secondaryText,
                )
              },
              confirmButton = {
                TextButton(
                  onClick = onConfirmDelete,
                  modifier = Modifier.testTag("detail_confirm_delete_button"),
                ) {
                  Text(
                    text = stringResource(R.string.detail_delete_confirm),
                    color = MaterialTheme.colorScheme.error,
                  )
                }
              },
              dismissButton = {
                TextButton(onClick = onDismissDeleteDialog) {
                  Text(
                    text = stringResource(R.string.add_cancel_button),
                    color = customColors.secondaryText,
                  )
                }
              },
            )
          }

          val headerCard: @Composable () -> Unit = {
            // Minimalist Service Header Card
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = customColors.surface,
              border = BorderStroke(1.dp, customColors.border),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier =
                    Modifier
                      .clip(RoundedCornerShape(14.dp))
                      .clickable(onClick = onOpenIconManager)
                      .testTag("detail_icon_badge_button"),
                ) {
                  ServiceIconBadge(
                    iconType = credential.iconType,
                    serviceName = credential.serviceName,
                    iconSource = credential.iconSource,
                    customIconPath = credential.customIconPath,
                    size = 56.dp,
                    cornerRadius = 14.dp,
                  )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(
                    text = credential.serviceName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = customColors.primaryText,
                  )
                  Text(
                    text =
                      "${stringResource(credential.category.labelRes)} • ${credential.updatedLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = customColors.secondaryText,
                  )
                  Text(
                    text = stringResource(R.string.icon_detail_change_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = customColors.secondary,
                    modifier =
                      Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenIconManager)
                        .padding(vertical = 2.dp),
                  )
                }
              }
            }
          }

          val credentialsCard: @Composable () -> Unit = {
            // Credentials Card (Username, optional Email, Password)
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = customColors.surface,
              border = BorderStroke(1.dp, customColors.border),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.fillMaxWidth()) {
                val usernameLabel = stringResource(R.string.detail_username_title)
                DetailFieldRow(
                  icon = Icons.Outlined.Person,
                  label = usernameLabel,
                  value = credential.username,
                  onCopy = { copyWithFeedback(usernameLabel, credential.username) },
                  copyButtonTag = "detail_copy_username_button",
                  copyContentDescription = stringResource(R.string.cd_copy_username),
                )

                if (credential.email.isNotBlank()) {
                  HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = customColors.border,
                  )
                  val emailLabel = stringResource(R.string.detail_email_title)
                  DetailFieldRow(
                    icon = Icons.Outlined.Email,
                    label = emailLabel,
                    value = credential.email,
                    onCopy = { copyWithFeedback(emailLabel, credential.email) },
                    copyButtonTag = "detail_copy_email_button",
                    copyContentDescription = stringResource(R.string.cd_copy_email),
                  )
                }

                HorizontalDivider(
                  modifier = Modifier.padding(horizontal = 16.dp),
                  color = customColors.border,
                )

                val passwordLabel = stringResource(R.string.detail_password_title)
                val displayPassword =
                  if (uiState.isPasswordRevealed) credential.password else "••••••••••••"

                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = customColors.icon,
                    modifier = Modifier.size(20.dp),
                  )
                  Spacer(modifier = Modifier.width(14.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = passwordLabel,
                      style = MaterialTheme.typography.labelMedium,
                      color = customColors.secondaryText,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    AnimatedContent(
                      targetState = displayPassword,
                      label = "password_reveal",
                    ) { targetText ->
                      Text(
                        text = targetText,
                        style = VaultMonoTextStyle,
                        color = customColors.primaryText,
                        modifier = Modifier.testTag("detail_password_value"),
                      )
                    }
                  }

                  IconButton(
                    onClick = onTogglePasswordVisibility,
                    modifier =
                      Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("detail_toggle_password_button"),
                  ) {
                    Icon(
                      imageVector =
                        if (uiState.isPasswordRevealed) {
                          Icons.Outlined.VisibilityOff
                        } else {
                          Icons.Outlined.Visibility
                        },
                      contentDescription = stringResource(R.string.cd_toggle_password),
                      tint = customColors.icon,
                    )
                  }

                  IconButton(
                    onClick = {
                      copyWithFeedback(
                        label = passwordLabel,
                        value = credential.password,
                        isSensitive = true,
                      )
                    },
                    modifier =
                      Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("detail_copy_password_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.ContentCopy,
                      contentDescription = stringResource(R.string.cd_copy_password),
                      tint = customColors.icon,
                    )
                  }
                }
              }
            }
          }

          val optionalAndDeleteContent: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // Optional Website & Notes Card
            if (credential.website.isNotBlank() || credential.notes.isNotBlank()) {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = customColors.surface,
                border = BorderStroke(1.dp, customColors.border),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                  if (credential.website.isNotBlank()) {
                    val websiteLabel = stringResource(R.string.detail_website_title)
                    DetailFieldRow(
                      icon = Icons.Outlined.Language,
                      label = websiteLabel,
                      value = credential.website,
                      onCopy = { copyWithFeedback(websiteLabel, credential.website) },
                      copyButtonTag = "detail_copy_website_button",
                      copyContentDescription = stringResource(R.string.cd_copy_url),
                    )
                  }
                  if (credential.website.isNotBlank() && credential.notes.isNotBlank()) {
                    HorizontalDivider(
                      modifier = Modifier.padding(horizontal = 16.dp),
                      color = customColors.border,
                    )
                  }
                  if (credential.notes.isNotBlank()) {
                    DetailFieldRow(
                      icon = Icons.Outlined.Notes,
                      label = stringResource(R.string.detail_notes_title),
                      value = credential.notes,
                      onCopy = null,
                      copyButtonTag = "",
                      copyContentDescription = null,
                    )
                  }
                }
              }
            }

            Spacer(modifier = Modifier.height(4.dp))

            OutlinedButton(
              onClick = onOpenDeleteDialog,
              modifier =
                Modifier
                  .fillMaxWidth()
                  .heightIn(min = 50.dp)
                  .testTag("detail_delete_button"),
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
              colors =
                ButtonDefaults.outlinedButtonColors(
                  contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
              Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.detail_delete_button),
                style = MaterialTheme.typography.labelLarge,
              )
            }
            }
          }

          if (spec.useTwoColumnLayout) {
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
                    .weight(0.9f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(vertical = spec.verticalPadding),
                verticalArrangement = Arrangement.spacedBy(16.dp),
              ) {
                headerCard()
                optionalAndDeleteContent()
              }
              Column(
                modifier =
                  Modifier
                    .weight(1.1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(vertical = spec.verticalPadding),
                verticalArrangement = Arrangement.spacedBy(16.dp),
              ) {
                credentialsCard()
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
              headerCard()
              credentialsCard()
              optionalAndDeleteContent()
            }
          }
        }
      }
      }
    }
  }
}

@Composable
private fun DetailFieldRow(
  icon: ImageVector,
  label: String,
  value: String,
  onCopy: (() -> Unit)?,
  copyButtonTag: String,
  copyContentDescription: String?,
  valueStyle: TextStyle = MaterialTheme.typography.bodyLarge,
) {
  val customColors = VaultThemeColors.current

  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = customColors.icon,
      modifier = Modifier.size(20.dp),
    )
    Spacer(modifier = Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = customColors.secondaryText,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = value,
        style = valueStyle,
        color = customColors.primaryText,
      )
    }
    if (onCopy != null) {
      Spacer(modifier = Modifier.width(8.dp))
      IconButton(
        onClick = onCopy,
        modifier = Modifier.minimumInteractiveComponentSize().testTag(copyButtonTag),
      ) {
        Icon(
          imageVector = Icons.Outlined.ContentCopy,
          contentDescription = copyContentDescription,
          tint = customColors.icon,
        )
      }
    }
  }
}
