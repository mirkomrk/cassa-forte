package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.PrivateServerType
import com.example.ui.theme.ThemeContrastChecker
import com.example.ui.theme.VaultAdaptiveContainer
import com.example.ui.theme.VaultThemeColors
import com.example.ui.viewmodel.PrivateServerEditorState
import com.example.ui.viewmodel.RemoteBackupListModalState
import com.example.ui.viewmodel.ServerTestStatus
import java.util.Locale

@Composable
fun PrivateServerEditorDialog(
  state: PrivateServerEditorState,
  onNameChange: (String) -> Unit,
  onTypeSelected: (PrivateServerType) -> Unit,
  onUrlChange: (String) -> Unit,
  onUsernameChange: (String) -> Unit,
  onPasswordChange: (String) -> Unit,
  onFolderChange: (String) -> Unit,
  onTestConnection: () -> Unit,
  onSave: () -> Unit,
  onDismiss: () -> Unit,
) {
  val customColors = VaultThemeColors.current
  val onPrimary =
    Color(ThemeContrastChecker.bestOnColorArgb(customColors.primaryButton.toArgb().toLong() and 0xFFFFFFFFL))
  var passwordVisible by remember { mutableStateOf(false) }

  val textFieldColors =
    OutlinedTextFieldDefaults.colors(
      focusedBorderColor = customColors.primaryButton,
      unfocusedBorderColor = customColors.border,
      focusedTextColor = customColors.primaryText,
      unfocusedTextColor = customColors.primaryText,
    )

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        securePolicy = VaultScreenSecurity.dialogSecurePolicy,
      ),
  ) {
    VaultAdaptiveContainer(modifier = Modifier.fillMaxWidth().imePadding()) { spec ->
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier =
            Modifier
              .fillMaxWidth()
              .widthIn(max = spec.dialogMaxWidth)
              .heightIn(max = (spec.maxHeight * 0.92f).coerceAtLeast(320.dp))
              .padding(horizontal = if (spec.isUltraCompactWidth) 12.dp else 16.dp, vertical = 12.dp)
              .testTag("server_editor_dialog"),
        ) {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(if (spec.isUltraCompactWidth) 16.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
        Text(
          text =
            stringResource(
              if (state.id == null) R.string.server_editor_add_title
              else R.string.server_editor_edit_title,
            ),
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
          color = customColors.primaryText,
        )

        Text(
          text = stringResource(R.string.server_editor_type_label),
          style = MaterialTheme.typography.labelMedium,
          color = customColors.secondaryText,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          PrivateServerType.entries.forEach { option ->
            val selected = state.type == option
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = if (selected) customColors.secondary.copy(alpha = 0.16f) else customColors.background,
              border =
                BorderStroke(
                  width = if (selected) 1.5.dp else 1.dp,
                  color = if (selected) customColors.secondary else customColors.border,
                ),
              modifier =
                Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .clickable { onTypeSelected(option) }
                  .testTag("server_type_${option.name}"),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
              ) {
                Text(
                  text = option.displayName,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (selected) customColors.secondary else customColors.primaryText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        OutlinedTextField(
          value = state.name,
          onValueChange = onNameChange,
          label = { Text(stringResource(R.string.server_editor_name_label)) },
          placeholder = { Text(stringResource(R.string.server_editor_name_placeholder)) },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          colors = textFieldColors,
          modifier = Modifier.fillMaxWidth().testTag("server_name_input"),
        )

        OutlinedTextField(
          value = state.serverUrl,
          onValueChange = onUrlChange,
          label = { Text(stringResource(R.string.server_editor_url_label)) },
          placeholder = {
            Text(
              stringResource(
                if (state.type == PrivateServerType.NEXTCLOUD) R.string.server_editor_url_placeholder_nextcloud
                else R.string.server_editor_url_placeholder_webdav,
              )
            )
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
          shape = RoundedCornerShape(12.dp),
          colors = textFieldColors,
          modifier = Modifier.fillMaxWidth().testTag("server_url_input"),
        )

        if (state.isCleartextLanNotice) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = customColors.secondary.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, customColors.secondary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = customColors.secondary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.server_editor_lan_http_notice),
                style = MaterialTheme.typography.bodySmall,
                color = customColors.primaryText,
              )
            }
          }
        }

        OutlinedTextField(
          value = state.username,
          onValueChange = onUsernameChange,
          label = { Text(stringResource(R.string.server_editor_username_label)) },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          colors = textFieldColors,
          modifier = Modifier.fillMaxWidth().testTag("server_username_input"),
        )

        OutlinedTextField(
          value = state.password,
          onValueChange = onPasswordChange,
          label = { Text(stringResource(R.string.server_editor_password_label)) },
          supportingText =
            if (state.type == PrivateServerType.NEXTCLOUD) {
              { Text(stringResource(R.string.server_editor_password_hint_nextcloud)) }
            } else {
              null
            },
          singleLine = true,
          visualTransformation =
            if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          trailingIcon = {
            IconButton(onClick = { passwordVisible = !passwordVisible }) {
              Icon(
                imageVector =
                  if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription = stringResource(R.string.cd_toggle_password),
                tint = customColors.icon,
              )
            }
          },
          shape = RoundedCornerShape(12.dp),
          colors = textFieldColors,
          modifier = Modifier.fillMaxWidth().testTag("server_password_input"),
        )

        OutlinedTextField(
          value = state.remoteFolder,
          onValueChange = onFolderChange,
          label = { Text(stringResource(R.string.server_editor_folder_label)) },
          placeholder = { Text(stringResource(R.string.server_editor_folder_placeholder)) },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          colors = textFieldColors,
          modifier = Modifier.fillMaxWidth().testTag("server_folder_input"),
        )

        // Test connection action & result
        OutlinedButton(
          onClick = onTestConnection,
          enabled = !state.isSaving && state.testStatus != ServerTestStatus.TESTING,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, customColors.border),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("server_test_button"),
        ) {
          if (state.testStatus == ServerTestStatus.TESTING) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
              color = customColors.secondary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.server_editor_testing), color = customColors.primaryText)
          } else {
            Text(stringResource(R.string.server_editor_test_button), color = customColors.primaryText)
          }
        }

        state.testMessageRes?.let { msgRes ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            if (state.testStatus == ServerTestStatus.SUCCESS) {
              Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = customColors.secondary,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
              text = stringResource(msgRes),
              style = MaterialTheme.typography.bodySmall,
              color =
                if (state.testStatus == ServerTestStatus.SUCCESS) customColors.secondary
                else MaterialTheme.colorScheme.error,
            )
          }
        }

        state.errorRes?.let { errRes ->
          if (errRes != state.testMessageRes) {
            Text(
              text = stringResource(errRes),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = onDismiss,
            enabled = !state.isSaving,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, customColors.border),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text(
              text = stringResource(R.string.add_cancel_button),
              color = customColors.secondaryText,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Button(
            onClick = onSave,
            enabled = !state.isSaving,
            shape = RoundedCornerShape(12.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = customColors.primaryButton,
                contentColor = onPrimary,
              ),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("server_save_button"),
          ) {
            Text(
              text = stringResource(R.string.server_editor_save_button),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
        }
      }
    }
  }
}

@Composable
fun RemoteBackupListDialog(
  state: RemoteBackupListModalState,
  onRefresh: () -> Unit,
  onSelectFile: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val customColors = VaultThemeColors.current

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        securePolicy = VaultScreenSecurity.dialogSecurePolicy,
      ),
  ) {
    VaultAdaptiveContainer(modifier = Modifier.fillMaxWidth().imePadding()) { spec ->
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = customColors.surface,
          border = BorderStroke(1.dp, customColors.border),
          modifier =
            Modifier
              .fillMaxWidth()
              .widthIn(max = spec.dialogMaxWidth)
              .heightIn(max = (spec.maxHeight * 0.90f).coerceAtLeast(300.dp))
              .padding(horizontal = if (spec.isUltraCompactWidth) 12.dp else 16.dp)
              .testTag("remote_backup_list_dialog"),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(if (spec.isUltraCompactWidth) 16.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.server_remote_list_title, state.server.name),
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
              color = customColors.primaryText,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                stringResource(
                  R.string.server_remote_list_folder,
                  state.server.remoteFolder.ifBlank { "" },
                ),
              style = MaterialTheme.typography.bodySmall,
              color = customColors.secondaryText,
            )
          }
          IconButton(
            onClick = onRefresh,
            enabled = !state.isLoading && state.downloadingFileName == null,
            modifier = Modifier.size(48.dp).testTag("remote_backup_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Refresh,
              contentDescription = stringResource(R.string.server_remote_list_refresh),
              tint = customColors.icon,
            )
          }
        }

        state.errorRes?.let { errRes ->
          Text(
            text = stringResource(errRes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }

        when {
          state.isLoading -> {
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
                color = customColors.secondary,
              )
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = stringResource(R.string.server_remote_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = customColors.secondaryText,
              )
            }
          }
          state.files.isEmpty() -> {
            Text(
              text = stringResource(R.string.server_remote_list_empty),
              style = MaterialTheme.typography.bodyMedium,
              color = customColors.secondaryText,
              modifier = Modifier.padding(vertical = 12.dp),
            )
          }
          else -> {
            LazyColumn(
              modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              items(state.files, key = { it.fileName }) { file ->
                val isDownloading = state.downloadingFileName == file.fileName
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = customColors.background,
                  border = BorderStroke(1.dp, customColors.border),
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .heightIn(min = 56.dp)
                      .clickable(enabled = state.downloadingFileName == null) {
                        onSelectFile(file.fileName)
                      }
                      .testTag("remote_backup_item_${file.fileName}"),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(
                      modifier = Modifier.weight(1f),
                      verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                      Text(
                        text = file.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        color = customColors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      val metaParts = buildList {
                        if (file.sizeBytes > 0L) add(formatRemoteSize(file.sizeBytes))
                        if (file.lastModifiedRaw.isNotBlank()) add(file.lastModifiedRaw)
                      }
                      if (metaParts.isNotEmpty()) {
                        Text(
                          text = metaParts.joinToString(" • "),
                          style = MaterialTheme.typography.bodySmall,
                          color = customColors.secondaryText,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      if (isDownloading) {
                        Text(
                          text = stringResource(R.string.server_remote_downloading),
                          style = MaterialTheme.typography.labelSmall,
                          color = customColors.secondary,
                        )
                      }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    if (isDownloading) {
                      CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = customColors.secondary,
                      )
                    } else {
                      Icon(
                        imageVector = Icons.Outlined.CloudDownload,
                        contentDescription = stringResource(R.string.backup_restore_button),
                        tint = customColors.icon,
                      )
                    }
                  }
                }
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          OutlinedButton(
            onClick = onDismiss,
            enabled = state.downloadingFileName == null,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, customColors.border),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text(stringResource(R.string.doc_viewer_close), color = customColors.secondaryText)
          }
        }
      }
        }
      }
    }
  }
}

private fun formatRemoteSize(bytes: Long): String {
  if (bytes < 1024L) return "$bytes B"
  val kb = bytes / 1024.0
  if (kb < 1024.0) return String.format(Locale.ITALIAN, "%.1f KB", kb)
  val mb = kb / 1024.0
  return String.format(Locale.ITALIAN, "%.2f MB", mb)
}
