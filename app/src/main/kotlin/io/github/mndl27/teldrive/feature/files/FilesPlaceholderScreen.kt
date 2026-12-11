package io.github.mndl27.teldrive.feature.files

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.mndl27.teldrive.R
import io.github.mndl27.teldrive.core.ui.InlineProgress
import io.github.mndl27.teldrive.core.ui.ServerFlowLayout
import io.github.mndl27.teldrive.core.ui.ServerSummary
import io.github.mndl27.teldrive.core.ui.SessionNotice
import io.github.mndl27.teldrive.core.ui.theme.TeldriveTheme

@Composable
internal fun FilesPlaceholderScreen(
    serverBaseUrl: String = "",
    lastVerifiedVersion: String? = null,
    authMethodLabel: String = "",
    uiState: FilesPlaceholderUiState = FilesPlaceholderUiState(),
    onVerifySession: () -> Unit = {},
    onRequestDialog: (FilesConfirmationDialog) -> Unit = {},
    onConfirmDialog: () -> Unit = {},
    onDismissDialog: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val actionSize = Modifier.defaultMinSize(minHeight = 48.dp)
    val colors = MaterialTheme.colorScheme
    ServerFlowLayout(modifier) {
        Text(
            stringResource(R.string.files_title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(16.dp))
        ServerSummary(
            serverBaseUrl,
            lastVerifiedVersion,
            stringResource(R.string.files_placeholder),
        ) {
            Text(authMethodLabel, style = MaterialTheme.typography.labelLarge)
        }
        val feedback = uiState.feedback
        if (feedback != null) {
            Spacer(Modifier.height(16.dp))
            val message =
                when (feedback) {
                    is FilesSessionFeedback.Active ->
                        feedback.accountLabel?.let {
                            stringResource(R.string.files_session_active_for, it)
                        } ?: stringResource(R.string.files_session_active)
                    FilesSessionFeedback.VerifyFailed ->
                        stringResource(R.string.files_verify_failed)
                    FilesSessionFeedback.StorageFailed ->
                        stringResource(R.string.files_storage_failed)
                }
            SessionNotice(message, isError = feedback !is FilesSessionFeedback.Active)
        }
        Spacer(Modifier.height(24.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(onVerifySession, actionSize, enabled = !uiState.isBusy) {
                if (uiState.isCheckingSession)
                    InlineProgress(stringResource(R.string.files_checking_session))
                else Text(stringResource(R.string.files_verify_session))
            }
            OutlinedButton(
                onClick = { onRequestDialog(FilesConfirmationDialog.SignOut) },
                modifier = actionSize,
                enabled = !uiState.isBusy,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error),
                border =
                    BorderStroke(1.dp, if (uiState.isBusy) colors.outlineVariant else colors.error),
            ) {
                Text(stringResource(R.string.files_sign_out))
            }
            TextButton(
                onClick = { onRequestDialog(FilesConfirmationDialog.ResetServer) },
                modifier = actionSize,
                enabled = !uiState.isBusy,
            ) {
                Text(stringResource(R.string.setup_edit_title))
            }
        }
    }
    val dialog = uiState.activeDialog
    if (dialog != null) {
        val signOut = dialog == FilesConfirmationDialog.SignOut
        val title =
            if (signOut) R.string.files_sign_out_title else R.string.files_change_server_title
        val body = if (signOut) R.string.files_sign_out_body else R.string.files_change_server_body
        val confirm = if (signOut) R.string.files_sign_out else R.string.files_reset_server
        val dismiss = if (signOut) R.string.files_keep_signed_in else R.string.files_stay_signed_in
        AlertDialog(
            onDismissRequest = onDismissDialog,
            title = { Text(stringResource(title)) },
            text = { Text(stringResource(body)) },
            confirmButton = {
                TextButton(
                    onConfirmDialog,
                    actionSize,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
                ) {
                    Text(stringResource(confirm))
                }
            },
            dismissButton = {
                TextButton(onDismissDialog, actionSize) { Text(stringResource(dismiss)) }
            },
        )
    }
}

@PreviewLightDark
@Composable
private fun FilesPreview() {
    TeldriveTheme(dynamicColor = false) {
        FilesPlaceholderScreen(
            "https://drive.example.com/proxy",
            "2.0.14",
            stringResource(R.string.files_auth_telegram),
            FilesPlaceholderUiState(feedback = FilesSessionFeedback.Active("Alex")),
        )
    }
}
