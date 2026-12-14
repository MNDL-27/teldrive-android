package io.github.mndl27.teldrive.feature.settings

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.mndl27.teldrive.R
import io.github.mndl27.teldrive.core.storage.ThemeMode
import io.github.mndl27.teldrive.core.storage.UserSettings
import io.github.mndl27.teldrive.core.ui.ServerFlowLayout
import io.github.mndl27.teldrive.core.ui.ServerSummary
import io.github.mndl27.teldrive.core.ui.SessionNotice
import io.github.mndl27.teldrive.core.ui.theme.TeldriveTheme

/**
 * Settings screen (D-06/D-08), pushed above Files; system Back pops back to Files with the browse
 * state intact. Shows only real state: the server summary, the persisted theme preference, the
 * in-memory download-records reset, and the existing sign-out/change-server actions.
 */
@Composable
internal fun SettingsScreen(
    model: SettingsViewModel,
    uiState: SettingsUiState,
    userSettings: UserSettings,
    serverBaseUrl: String,
    lastVerifiedVersion: String?,
    authMethodLabel: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val actionSize = Modifier.defaultMinSize(minHeight = 48.dp)

    ServerFlowLayout(modifier) {
        Text(
            stringResource(R.string.settings_title),
            Modifier.semantics { heading() },
            style = type.headlineSmall,
        )
        Spacer(Modifier.height(16.dp))
        ServerSummary(serverBaseUrl, lastVerifiedVersion) {
            Text(authMethodLabel, style = type.labelLarge)
        }
        if (uiState.feedback == SettingsSessionFeedback.StorageFailed) {
            Spacer(Modifier.height(16.dp))
            SessionNotice(stringResource(R.string.files_storage_failed), isError = true)
        }

        Spacer(Modifier.height(24.dp))
        Text(
            stringResource(R.string.settings_appearance),
            Modifier.semantics { heading() },
            style = type.titleMedium,
        )
        Spacer(Modifier.height(8.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            ThemeMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = userSettings.themeMode == mode,
                    onClick = { model.setThemeMode(mode) },
                    enabled = !uiState.isBusy,
                    shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                ) {
                    Text(stringResource(themeModeLabelRes(mode)), maxLines = 2)
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val dynamicColorLabel = stringResource(R.string.settings_dynamic_color)
            Row(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    dynamicColorLabel,
                    Modifier.weight(1f),
                    style = type.bodyLarge,
                )
                Switch(
                    checked = userSettings.dynamicColor,
                    onCheckedChange = model::setDynamicColor,
                    enabled = !uiState.isBusy,
                    modifier = Modifier.semantics { contentDescription = dynamicColorLabel },
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        Text(
            stringResource(R.string.settings_local_data),
            Modifier.semantics { heading() },
            style = type.titleMedium,
        )
        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = { model.requestDialog(SettingsConfirmationDialog.ClearDownloadRecords) },
            modifier = actionSize,
            enabled = !uiState.isBusy,
        ) {
            Text(stringResource(R.string.settings_clear_download_records))
        }

        Spacer(Modifier.height(24.dp))
        Text(
            stringResource(R.string.settings_account),
            Modifier.semantics { heading() },
            style = type.titleMedium,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { model.requestDialog(SettingsConfirmationDialog.SignOut) },
            modifier = actionSize,
            enabled = !uiState.isBusy,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error),
            border =
                BorderStroke(
                    1.dp,
                    if (uiState.isBusy) colors.outlineVariant else colors.error,
                ),
        ) {
            Text(stringResource(R.string.files_sign_out))
        }
        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = { model.requestDialog(SettingsConfirmationDialog.ResetServer) },
            modifier = actionSize,
            enabled = !uiState.isBusy,
        ) {
            Text(stringResource(R.string.setup_edit_title))
        }
        Spacer(Modifier.height(16.dp))
    }

    val dialog = uiState.activeDialog
    if (dialog != null) {
        val clearRecords = dialog == SettingsConfirmationDialog.ClearDownloadRecords
        val title =
            when (dialog) {
                SettingsConfirmationDialog.SignOut -> R.string.files_sign_out_title
                SettingsConfirmationDialog.ResetServer -> R.string.files_change_server_title
                SettingsConfirmationDialog.ClearDownloadRecords ->
                    R.string.settings_clear_download_records
            }
        val body =
            when (dialog) {
                SettingsConfirmationDialog.SignOut -> R.string.files_sign_out_body
                SettingsConfirmationDialog.ResetServer -> R.string.files_change_server_body
                SettingsConfirmationDialog.ClearDownloadRecords ->
                    R.string.settings_clear_download_records_body
            }
        val confirm =
            when (dialog) {
                SettingsConfirmationDialog.SignOut -> R.string.files_sign_out
                SettingsConfirmationDialog.ResetServer -> R.string.files_reset_server
                SettingsConfirmationDialog.ClearDownloadRecords ->
                    R.string.settings_clear_download_records
            }
        val dismiss =
            when (dialog) {
                SettingsConfirmationDialog.SignOut -> R.string.files_keep_signed_in
                SettingsConfirmationDialog.ResetServer -> R.string.files_stay_signed_in
                SettingsConfirmationDialog.ClearDownloadRecords -> R.string.setup_cancel
            }
        AlertDialog(
            onDismissRequest = model::dismissDialog,
            title = { Text(stringResource(title)) },
            text = { Text(stringResource(body)) },
            confirmButton = {
                TextButton(
                    model::confirmDialog,
                    actionSize,
                    colors =
                        ButtonDefaults.textButtonColors(
                            contentColor = if (clearRecords) colors.primary else colors.error,
                        ),
                ) {
                    Text(stringResource(confirm))
                }
            },
            dismissButton = {
                TextButton(model::dismissDialog, actionSize) { Text(stringResource(dismiss)) }
            },
        )
    }
}

private fun themeModeLabelRes(mode: ThemeMode): Int =
    when (mode) {
        ThemeMode.System -> R.string.settings_theme_system
        ThemeMode.Light -> R.string.settings_theme_light
        ThemeMode.Dark -> R.string.settings_theme_dark
    }

@PreviewLightDark
@Composable
private fun SettingsPreview() {
    TeldriveTheme(dynamicColor = false) {
        Column(Modifier.padding(16.dp)) {
            Text(
                stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            ServerSummary("https://drive.example.com", "1.8.3") {
                Text(
                    stringResource(R.string.files_auth_telegram),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Text(
                stringResource(R.string.settings_local_data),
                style = MaterialTheme.typography.titleMedium,
            )
            TextButton(onClick = {}) {
                Text(stringResource(R.string.settings_clear_download_records))
            }
        }
    }
}
