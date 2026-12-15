package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.icons.IconPackEntry
import com.example.data.icons.IconPackInfo
import com.example.data.icons.InstalledAppInfo
import com.example.model.CredentialCategory
import com.example.model.ServiceIconType
import com.example.ui.components.CredentialIconSelectorSection
import com.example.ui.components.IconPackPickerSheet
import com.example.ui.components.InstalledAppsPickerSheet
import com.example.ui.components.PasswordGeneratorDialog
import com.example.ui.components.PasswordStrengthBar
import com.example.ui.components.VaultPrimaryButton
import com.example.ui.components.VaultSubScreenTopBar
import com.example.ui.components.VaultTonalButton
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultMonoTextStyle
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.AddCredentialUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddCredentialScreen(
  uiState: AddCredentialUiState,
  onServiceNameChange: (String) -> Unit,
  onUsernameChange: (String) -> Unit,
  onEmailChange: (String) -> Unit,
  onPasswordChange: (String) -> Unit,
  onWebsiteChange: (String) -> Unit,
  onNotesChange: (String) -> Unit,
  onCategorySelected: (CredentialCategory) -> Unit,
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
  onFavoriteToggle: (Boolean) -> Unit,
  onTogglePasswordVisibility: () -> Unit,
  onApplyGeneratedPassword: (String) -> Unit,
  onSaveClick: () -> Unit,
  onBack: () -> Unit,
  clipboardAutoClearEnabled: Boolean = true,
) {
  val customColors = VaultThemeColors.current
  val snackbarHostState = remember { SnackbarHostState() }
  val iconErrorText = stringResource(R.string.icon_error_loading_image)
  var showPasswordGeneratorDialog by remember { mutableStateOf(false) }

  LaunchedEffect(uiState.showIconError) {
    if (uiState.showIconError) {
      snackbarHostState.showSnackbar(iconErrorText)
      onDismissIconError()
    }
  }

  if (showPasswordGeneratorDialog) {
    PasswordGeneratorDialog(
      clipboardAutoClearEnabled = clipboardAutoClearEnabled,
      onDismiss = { showPasswordGeneratorDialog = false },
      onUsePassword = { generated ->
        onApplyGeneratedPassword(generated)
        showPasswordGeneratorDialog = false
      },
    )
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

  Scaffold(
    containerColor = customColors.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      VaultSubScreenTopBar(
        title =
          stringResource(if (uiState.isEditMode) R.string.edit_title else R.string.add_title),
        onBack = onBack,
      )
    },
  ) { innerPadding ->
    VaultAdaptiveContainer(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .imePadding()
          .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
    ) { spec ->
      val formFieldsPane: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
          text =
            stringResource(
              if (uiState.isEditMode) R.string.edit_subtitle else R.string.add_subtitle
            ),
          style = MaterialTheme.typography.bodyMedium,
          color = customColors.secondaryText,
        )

        AnimatedVisibility(visible = uiState.showValidationError) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = stringResource(R.string.add_validation_error),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.padding(14.dp),
            )
          }
        }

        // Main Form Card
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            VaultFormField(
              value = uiState.serviceName,
              onValueChange = onServiceNameChange,
              label = stringResource(R.string.add_service_label),
              placeholder = stringResource(R.string.add_service_placeholder),
              testTag = "add_service_input",
              imeAction = ImeAction.Next,
            )

            VaultFormField(
              value = uiState.username,
              onValueChange = onUsernameChange,
              label = stringResource(R.string.add_username_label),
              placeholder = stringResource(R.string.add_username_placeholder),
              leadingIcon = {
                Icon(
                  imageVector = Icons.Outlined.Person,
                  contentDescription = null,
                  tint = customColors.icon,
                )
              },
              testTag = "add_username_input",
              keyboardType = KeyboardType.Text,
              imeAction = ImeAction.Next,
            )

            VaultFormField(
              value = uiState.email,
              onValueChange = onEmailChange,
              label = stringResource(R.string.add_email_label),
              placeholder = stringResource(R.string.add_email_placeholder),
              leadingIcon = {
                Icon(
                  imageVector = Icons.Outlined.Email,
                  contentDescription = null,
                  tint = customColors.icon,
                )
              },
              testTag = "add_email_input",
              keyboardType = KeyboardType.Email,
              imeAction = ImeAction.Next,
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              OutlinedTextField(
                value = uiState.password,
                onValueChange = onPasswordChange,
                modifier = Modifier.fillMaxWidth().testTag("add_password_input"),
                label = { Text(stringResource(R.string.add_password_label)) },
                placeholder = { Text(stringResource(R.string.add_password_placeholder)) },
                textStyle = VaultMonoTextStyle.copy(color = customColors.primaryText),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = customColors.icon,
                  )
                },
                trailingIcon = {
                  IconButton(
                    onClick = onTogglePasswordVisibility,
                    modifier =
                      Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("add_toggle_password_button"),
                  ) {
                    Icon(
                      imageVector =
                        if (uiState.isPasswordVisible) {
                          Icons.Outlined.VisibilityOff
                        } else {
                          Icons.Outlined.Visibility
                        },
                      contentDescription = stringResource(R.string.cd_toggle_password),
                      tint = customColors.icon,
                    )
                  }
                },
                visualTransformation =
                  if (uiState.isPasswordVisible) {
                    VisualTransformation.None
                  } else {
                    PasswordVisualTransformation()
                  },
                keyboardOptions =
                  KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next,
                  ),
                colors = vaultTextFieldColors(),
              )

              if (uiState.password.isNotEmpty()) {
                PasswordStrengthBar(
                  password = uiState.password,
                  modifier = Modifier.padding(top = 4.dp),
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
              ) {
                TextButton(
                  onClick = { showPasswordGeneratorDialog = true },
                  modifier = Modifier.testTag("add_suggest_password_button"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = customColors.icon,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = stringResource(R.string.add_generate_password),
                    style = MaterialTheme.typography.labelMedium,
                    color = customColors.primaryText,
                  )
                }
              }
            }

            VaultFormField(
              value = uiState.website,
              onValueChange = onWebsiteChange,
              label = stringResource(R.string.add_website_label),
              placeholder = stringResource(R.string.add_website_placeholder),
              leadingIcon = {
                Icon(
                  imageVector = Icons.Outlined.Language,
                  contentDescription = null,
                  tint = customColors.icon,
                )
              },
              testTag = "add_website_input",
              keyboardType = KeyboardType.Uri,
              imeAction = ImeAction.Next,
            )

            VaultFormField(
              value = uiState.notes,
              onValueChange = onNotesChange,
              label = stringResource(R.string.add_notes_label),
              placeholder = stringResource(R.string.add_notes_placeholder),
              leadingIcon = {
                Icon(
                  imageVector = Icons.Outlined.Notes,
                  contentDescription = null,
                  tint = customColors.icon,
                )
              },
              singleLine = false,
              minLines = 3,
              testTag = "add_notes_input",
              imeAction = ImeAction.Done,
            )
          }
        }
        }
      }

      val metaAndActionsPane: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
          // Custom Icon Selector
          CredentialIconSelectorSection(
            serviceName = uiState.serviceName,
            iconType = uiState.iconType,
            iconSource = uiState.iconSource,
            customIconPath = uiState.customIconPath,
            iconLabel = uiState.iconLabel,
            onSelectBuiltin = onBuiltinIconSelected,
            onOpenIconPacksPicker = onOpenIconPacksSheet,
            onOpenInstalledAppsPicker = onOpenInstalledAppsSheet,
            onRemoveCustomIcon = onRemoveCustomIcon,
          )

          // Category Selection
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(R.string.add_category_label),
            style = MaterialTheme.typography.labelLarge,
            color = customColors.secondaryText,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            CredentialCategory.entries.forEach { category ->
              val selected = uiState.category == category
              FilterChip(
                selected = selected,
                onClick = { onCategorySelected(category) },
                shape = RoundedCornerShape(10.dp),
                border =
                  FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = customColors.border,
                    selectedBorderColor = customColors.selectedButton,
                  ),
                label = {
                  Text(
                    text = stringResource(category.labelRes),
                    style = MaterialTheme.typography.labelMedium,
                  )
                },
                colors =
                  FilterChipDefaults.filterChipColors(
                    containerColor = customColors.surface,
                    labelColor = customColors.secondaryText,
                    selectedContainerColor = customColors.selectedButton,
                    selectedLabelColor = customColors.selectedButtonText,
                  ),
              )
            }
          }
        }

        // Favorite toggle card
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.StarOutline,
                contentDescription = null,
                tint = customColors.icon,
                modifier = Modifier.size(22.dp),
              )
              Text(
                text = stringResource(R.string.add_favorite_label),
                style = MaterialTheme.typography.titleSmall,
                color = customColors.primaryText,
              )
            }
            Switch(
              checked = uiState.isFavorite,
              onCheckedChange = onFavoriteToggle,
              modifier = Modifier.testTag("add_favorite_switch"),
            )
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        VaultPrimaryButton(
          text =
            stringResource(
              if (uiState.isEditMode) R.string.edit_save_button else R.string.add_save_button
            ),
          onClick = onSaveClick,
          icon = Icons.Outlined.Check,
          modifier = Modifier.testTag("add_save_button"),
        )

        VaultTonalButton(
          text = stringResource(R.string.add_cancel_button),
          onClick = onBack,
          modifier = Modifier.testTag("add_cancel_button"),
        )
        }
      }

      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
      ) {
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
                  .weight(1.1f)
                  .fillMaxHeight()
                  .verticalScroll(rememberScrollState())
                  .navigationBarsPadding()
                  .padding(vertical = spec.verticalPadding),
            ) {
              formFieldsPane()
            }
            Column(
              modifier =
                Modifier
                  .weight(0.9f)
                  .fillMaxHeight()
                  .verticalScroll(rememberScrollState())
                  .navigationBarsPadding()
                  .padding(vertical = spec.verticalPadding),
            ) {
              metaAndActionsPane()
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
            formFieldsPane()
            metaAndActionsPane()
            Spacer(modifier = Modifier.height(12.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun VaultFormField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  placeholder: String,
  testTag: String,
  modifier: Modifier = Modifier,
  leadingIcon: (@Composable () -> Unit)? = null,
  singleLine: Boolean = true,
  minLines: Int = 1,
  keyboardType: KeyboardType = KeyboardType.Text,
  imeAction: ImeAction = ImeAction.Next,
) {
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    modifier = modifier.fillMaxWidth().testTag(testTag),
    label = { Text(label) },
    placeholder = { Text(placeholder) },
    leadingIcon = leadingIcon,
    singleLine = singleLine,
    minLines = minLines,
    shape = RoundedCornerShape(12.dp),
    keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
    colors = vaultTextFieldColors(),
  )
}

@Composable
private fun vaultTextFieldColors() =
  VaultThemeColors.current.let { c ->
    OutlinedTextFieldDefaults.colors(
      focusedBorderColor = c.primaryButton,
      unfocusedBorderColor = c.border,
      focusedContainerColor = c.background,
      unfocusedContainerColor = c.background,
      focusedTextColor = c.primaryText,
      unfocusedTextColor = c.primaryText,
      focusedLabelColor = c.primaryText,
      unfocusedLabelColor = c.secondaryText,
      focusedPlaceholderColor = c.secondaryText,
      unfocusedPlaceholderColor = c.secondaryText,
      cursorColor = c.primaryButton,
    )
  }
