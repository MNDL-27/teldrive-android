package io.github.mndl27.teldrive.feature.files

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.mndl27.teldrive.R
import io.github.mndl27.teldrive.core.storage.DownloadedFile
import io.github.mndl27.teldrive.core.ui.InlineProgress
import io.github.mndl27.teldrive.core.ui.ServerSummary
import io.github.mndl27.teldrive.core.ui.SessionNotice
import io.github.mndl27.teldrive.core.ui.announceChanges
import io.github.mndl27.teldrive.core.ui.theme.TeldriveTheme
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.DriveEntry
import io.github.mndl27.teldrive.data.model.DriveEntryKind
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FilesScreen(
    model: FilesViewModel,
    uiState: FilesUiState,
    serverBaseUrl: String,
    lastVerifiedVersion: String?,
    authMethodLabel: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val actionSize = Modifier.defaultMinSize(minHeight = 48.dp)
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography

    var actionTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    var transientNotice by rememberSaveable { mutableStateOf<String?>(null) }
    val noAppMessage = stringResource(R.string.files_no_app_to_open)

    LaunchedEffect(Unit) { model.start() }
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            model.onStoragePermissionResult(granted)
        }
    LaunchedEffect(uiState.download) {
        if (uiState.download is DownloadUiState.NeedsPermission) {
            permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }
    LaunchedEffect(transientNotice) {
        if (transientNotice != null) {
            delay(4_000)
            transientNotice = null
        }
    }

    BackHandler(enabled = uiState.breadcrumbs.size > 1) { model.goBack() }

    Scaffold(modifier = modifier.fillMaxSize(), contentWindowInsets = WindowInsets.safeDrawing) {
        insets ->
        Column(
            Modifier.fillMaxSize().padding(insets).padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.files_title),
                Modifier.semantics { heading() },
                style = type.headlineSmall,
            )
            Spacer(Modifier.height(16.dp))
            ServerSummary(serverBaseUrl, lastVerifiedVersion) {
                Text(authMethodLabel, style = type.labelLarge)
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
            Spacer(Modifier.height(16.dp))
            BreadcrumbBar(
                breadcrumbs = uiState.breadcrumbs,
                rootLabel = rootLabel(serverBaseUrl, feedback),
                onPopTo = model::popTo,
            )
            val completed = uiState.download as? DownloadUiState.Completed
            if (completed != null && uiState.entries.any { it.id == completed.entryId }) {
                Spacer(Modifier.height(8.dp))
                SessionNotice(
                    stringResource(R.string.files_download_completed, completed.file.displayName),
                )
            }
            if (transientNotice != null) {
                Spacer(Modifier.height(8.dp))
                SessionNotice(transientNotice!!, isError = true)
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    uiState.isLoading && uiState.entries.isEmpty() ->
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            InlineProgress(stringResource(R.string.files_loading))
                        }
                    uiState.loadFailure != null && uiState.entries.isEmpty() -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SessionNotice(
                                stringResource(
                                    loadFailureMessageRes(uiState.loadFailure!!),
                                ),
                                isError = true,
                            )
                            Button(
                                onClick = model::retry,
                                modifier = actionSize,
                            ) {
                                Text(stringResource(R.string.files_retry))
                            }
                        }
                    }
                    uiState.entries.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                stringResource(R.string.files_empty_folder),
                                color = colors.onSurfaceVariant,
                                style = type.bodyMedium,
                            )
                        }
                    }
                    else ->
                        EntryList(
                            uiState = uiState,
                            onOpenFolder = model::openFolder,
                            onFileTap = { entry -> actionTargetId = entry.id },
                            onDownload = model::download,
                            onCancelDownload = model::cancelDownload,
                            onOpenDownloaded = { file, mime ->
                                if (!openDownloaded(context, file, mime)) {
                                    transientNotice = noAppMessage
                                }
                            },
                            onShareDownloaded = { file, mime ->
                                shareDownloaded(context, file, mime)
                            },
                            onRetryLoadMore = model::retryLoadMore,
                            onLoadMore = model::loadMore,
                            onRefresh = model::refresh,
                        )
                }
            }
            Spacer(Modifier.height(16.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = model::verifySession,
                    modifier = actionSize,
                    enabled = !uiState.isBusy && uiState.download !is DownloadUiState.Running,
                ) {
                    if (uiState.isCheckingSession)
                        InlineProgress(stringResource(R.string.files_checking_session))
                    else Text(stringResource(R.string.files_verify_session))
                }
                OutlinedButton(
                    onClick = { model.requestDialog(FilesConfirmationDialog.SignOut) },
                    modifier = actionSize,
                    enabled = !uiState.isBusy && uiState.download !is DownloadUiState.Running,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error),
                    border =
                        BorderStroke(
                            1.dp,
                            if (uiState.isBusy) colors.outlineVariant else colors.error,
                        ),
                ) {
                    Text(stringResource(R.string.files_sign_out))
                }
                TextButton(
                    onClick = { model.requestDialog(FilesConfirmationDialog.ResetServer) },
                    modifier = actionSize,
                    enabled = !uiState.isBusy && uiState.download !is DownloadUiState.Running,
                ) {
                    Text(stringResource(R.string.setup_edit_title))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    val actionEntry = uiState.entries.firstOrNull { it.id == actionTargetId }
    if (actionEntry != null) {
        ModalBottomSheet(onDismissRequest = { actionTargetId = null }) {
            FileActionSheet(
                entry = actionEntry,
                download = uiState.download?.takeIf { it.entryId == actionEntry.id },
                onDownload = {
                    model.download(actionEntry)
                    actionTargetId = null
                },
                onCancel = {
                    model.cancelDownload()
                    actionTargetId = null
                },
                onOpen = { file ->
                    if (!openDownloaded(context, file, actionEntry.mimeType)) {
                        transientNotice = noAppMessage
                    }
                    actionTargetId = null
                },
                onShare = { file ->
                    shareDownloaded(context, file, actionEntry.mimeType)
                    actionTargetId = null
                },
            )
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
        androidx.compose.material3.AlertDialog(
            onDismissRequest = model::dismissDialog,
            title = { Text(stringResource(title)) },
            text = { Text(stringResource(body)) },
            confirmButton = {
                TextButton(
                    model::confirmDialog,
                    actionSize,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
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

@Composable
private fun rootLabel(serverBaseUrl: String, feedback: FilesSessionFeedback?): String {
    val account = (feedback as? FilesSessionFeedback.Active)?.accountLabel
    if (!account.isNullOrBlank()) return account
    val host = remember(serverBaseUrl) { runCatching { serverBaseUrl.toUri().host }.getOrNull() }
    return host?.takeIf { it.isNotBlank() } ?: stringResource(R.string.files_root_label)
}

@Composable
private fun BreadcrumbBar(
    breadcrumbs: List<FolderRef>,
    rootLabel: String,
    onPopTo: (Int) -> Unit,
) {
    val type = MaterialTheme.typography
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        breadcrumbs.forEachIndexed { index, ref ->
            val isLast = index == breadcrumbs.lastIndex
            val label = if (index == 0) rootLabel else ref.name
            if (isLast) {
                Text(
                    label,
                    Modifier.defaultMinSize(minHeight = 48.dp).padding(horizontal = 12.dp),
                    style = type.labelLarge.copy(fontWeight = FontWeight.Bold),
                )
            } else {
                TextButton(
                    onClick = { onPopTo(index) },
                    Modifier.defaultMinSize(minHeight = 48.dp),
                ) {
                    Text(label, style = type.labelLarge)
                }
                Text("/", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryList(
    uiState: FilesUiState,
    onOpenFolder: (DriveEntry) -> Unit,
    onFileTap: (DriveEntry) -> Unit,
    onDownload: (DriveEntry) -> Unit,
    onCancelDownload: () -> Unit,
    onOpenDownloaded: (DownloadedFile, String?) -> Unit,
    onShareDownloaded: (DownloadedFile, String?) -> Unit,
    onRetryLoadMore: () -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && last >= total - 4
        }
            .collect { nearEnd -> if (nearEnd) onLoadMore() }
    }
    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            items(uiState.entries, key = { it.id }) { entry ->
                EntryRow(
                    entry = entry,
                    download = uiState.download?.takeIf { it.entryId == entry.id },
                    downloadBusy =
                        uiState.download is DownloadUiState.Running ||
                            uiState.download is DownloadUiState.NeedsPermission,
                    onOpenFolder = onOpenFolder,
                    onFileTap = onFileTap,
                    onDownload = onDownload,
                    onCancelDownload = onCancelDownload,
                    onOpenDownloaded = onOpenDownloaded,
                    onShareDownloaded = onShareDownloaded,
                )
            }
            if (uiState.isLoadingMore) {
                item(key = "load-more-spinner") {
                    Box(
                        Modifier.fillMaxWidth().padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        InlineProgress(stringResource(R.string.files_loading))
                    }
                }
            }
            if (uiState.loadMoreFailure != null) {
                item(key = "load-more-error") {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            stringResource(loadFailureMessageRes(uiState.loadMoreFailure!!)),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onRetryLoadMore) {
                            Text(stringResource(R.string.files_retry))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryRow(
    entry: DriveEntry,
    download: DownloadUiState?,
    downloadBusy: Boolean,
    onOpenFolder: (DriveEntry) -> Unit,
    onFileTap: (DriveEntry) -> Unit,
    onDownload: (DriveEntry) -> Unit,
    onCancelDownload: () -> Unit,
    onOpenDownloaded: (DownloadedFile, String?) -> Unit,
    onShareDownloaded: (DownloadedFile, String?) -> Unit,
) {
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val isFolder = entry.kind == DriveEntryKind.Folder
    Card(
        modifier =
            Modifier.fillMaxWidth().padding(vertical = 4.dp).semantics {
                role = Role.Button
                contentDescription = entry.name
            },
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        onClick = { if (isFolder) onOpenFolder(entry) else onFileTap(entry) },
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(entry.name, style = type.bodyLarge, maxLines = 1)
                    val subtitle = entrySubtitle(entry)
                    if (subtitle != null) {
                        Text(
                            subtitle,
                            color = colors.onSurfaceVariant,
                            style = type.bodySmall,
                            maxLines = 1,
                        )
                    }
                }
                if (!isFolder) {
                    EntryActions(
                        entry = entry,
                        download = download,
                        downloadBusy = downloadBusy,
                        onDownload = onDownload,
                        onCancelDownload = onCancelDownload,
                        onOpenDownloaded = onOpenDownloaded,
                        onShareDownloaded = onShareDownloaded,
                    )
                }
            }
            val running = download as? DownloadUiState.Running
            if (running != null) {
                Spacer(Modifier.height(8.dp))
                if (running.totalBytes != null && running.totalBytes > 0) {
                    LinearProgressIndicator(
                        progress = {
                            (running.bytesCopied.toFloat() / running.totalBytes).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        stringResource(
                            R.string.files_downloading_percent,
                            (running.bytesCopied * 100 / running.totalBytes).toInt(),
                        ),
                        color = colors.onSurfaceVariant,
                        style = type.bodySmall,
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
            val failed = download as? DownloadUiState.Failed
            if (failed != null) {
                Text(
                    stringResource(
                        if (failed.failure == AuthFailure.StorageError)
                            R.string.files_storage_permission_denied
                        else R.string.files_download_failed,
                    ),
                    color = colors.error,
                    style = type.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun EntryActions(
    entry: DriveEntry,
    download: DownloadUiState?,
    downloadBusy: Boolean,
    onDownload: (DriveEntry) -> Unit,
    onCancelDownload: () -> Unit,
    onOpenDownloaded: (DownloadedFile, String?) -> Unit,
    onShareDownloaded: (DownloadedFile, String?) -> Unit,
) {
    val actionSize = Modifier.defaultMinSize(minHeight = 48.dp)
    when (download) {
        is DownloadUiState.Running ->
            TextButton(onClick = onCancelDownload, modifier = actionSize) {
                Text(stringResource(R.string.files_cancel_download))
            }
        is DownloadUiState.NeedsPermission ->
            TextButton(onClick = {}, modifier = actionSize, enabled = false) {
                Text(stringResource(R.string.files_download))
            }
        is DownloadUiState.Completed -> {
            Row {
                TextButton(
                    onClick = { onOpenDownloaded(download.file, entry.mimeType) },
                    modifier = actionSize,
                ) {
                    Text(stringResource(R.string.files_open))
                }
                TextButton(
                    onClick = { onShareDownloaded(download.file, entry.mimeType) },
                    modifier = actionSize,
                ) {
                    Text(stringResource(R.string.files_share))
                }
            }
        }
        else ->
            TextButton(
                onClick = { onDownload(entry) },
                modifier = actionSize,
                enabled = !downloadBusy,
            ) {
                Text(stringResource(R.string.files_download))
            }
    }
}

@Composable
private fun FileActionSheet(
    entry: DriveEntry,
    download: DownloadUiState?,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onOpen: (DownloadedFile) -> Unit,
    onShare: (DownloadedFile) -> Unit,
) {
    val type = MaterialTheme.typography
    val actionSize = Modifier.defaultMinSize(minHeight = 48.dp)
    Column(
        Modifier.fillMaxWidth().widthIn(max = 560.dp).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(entry.name, style = type.titleMedium, modifier = Modifier.announceChanges())
        val subtitle = entrySubtitle(entry)
        if (subtitle != null) {
            Text(
                subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = type.bodyMedium,
            )
        }
        when (download) {
            is DownloadUiState.Running -> {
                if (download.totalBytes != null && download.totalBytes > 0) {
                    LinearProgressIndicator(
                        progress = {
                            (download.bytesCopied.toFloat() / download.totalBytes).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        stringResource(
                            R.string.files_downloading_percent,
                            (download.bytesCopied * 100 / download.totalBytes).toInt(),
                        ),
                        style = type.bodyMedium,
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                TextButton(onClick = onCancel, modifier = actionSize) {
                    Text(stringResource(R.string.files_cancel_download))
                }
            }
            is DownloadUiState.Completed -> {
                Button(onClick = { onOpen(download.file) }, modifier = actionSize) {
                    Text(stringResource(R.string.files_open))
                }
                OutlinedButton(onClick = { onShare(download.file) }, modifier = actionSize) {
                    Text(stringResource(R.string.files_share))
                }
            }
            is DownloadUiState.Failed -> {
                Text(
                    stringResource(
                        if (download.failure == AuthFailure.StorageError)
                            R.string.files_storage_permission_denied
                        else R.string.files_download_failed,
                    ),
                    color = MaterialTheme.colorScheme.error,
                    style = type.bodyMedium,
                )
                Button(onClick = onDownload, modifier = actionSize) {
                    Text(stringResource(R.string.files_download))
                }
            }
            else -> {
                Button(onClick = onDownload, modifier = actionSize) {
                    Text(stringResource(R.string.files_download))
                }
            }
        }
    }
}

private fun loadFailureMessageRes(failure: AuthFailure): Int =
    when (failure) {
        AuthFailure.InvalidCredential -> R.string.files_load_failed_session
        AuthFailure.BlockedRedirect -> R.string.files_load_failed_redirect
        is AuthFailure.TlsCertificateError -> R.string.files_load_failed_tls
        AuthFailure.CleartextConsentRequired -> R.string.files_load_failed_cleartext
        AuthFailure.ConnectionLost -> R.string.files_load_failed_connection
        AuthFailure.UnexpectedResponse -> R.string.files_load_failed_unexpected
        else -> R.string.files_load_failed
    }

@Composable
private fun entrySubtitle(entry: DriveEntry): String? {
    val parts = mutableListOf<String>()
    if (entry.kind == DriveEntryKind.Folder) {
        parts += stringResource(R.string.files_folder_kind)
    } else {
        formatSize(entry.sizeBytes)?.let { parts += it }
    }
    formatDate(entry.modifiedAtEpochMs)?.let { parts += it }
    if (entry.encrypted) parts += stringResource(R.string.files_encrypted_badge)
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" • ")
}

private fun formatSize(bytes: Long?): String? {
    if (bytes == null || bytes < 0) return null
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        bytes < 1024 * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
        else -> String.format(Locale.US, "%.1f GB", bytes / 1024.0 / 1024.0 / 1024.0)
    }
}

private fun formatDate(epochMs: Long?): String? = epochMs?.let {
    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it))
}

private fun openDownloaded(context: Context, file: DownloadedFile, mimeType: String?): Boolean {
    val intent =
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(file.uri.toUri(), mimeType?.takeIf { it.isNotBlank() } ?: FALLBACK_MIME)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}

private fun shareDownloaded(context: Context, file: DownloadedFile, mimeType: String?) {
    val intent =
        Intent(Intent.ACTION_SEND).apply {
            type = mimeType?.takeIf { it.isNotBlank() } ?: FALLBACK_MIME
            putExtra(Intent.EXTRA_STREAM, file.uri.toUri())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    try {
        context.startActivity(Intent.createChooser(intent, null))
    } catch (_: ActivityNotFoundException) {
        // No handler installed: the row actions remain the only signal needed; sheet/row stays
        // usable.
    }
}

private const val FALLBACK_MIME = "application/octet-stream"

@PreviewLightDark
@Composable
private fun FilesPreview() {
    TeldriveTheme(dynamicColor = false) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BreadcrumbBar(
                breadcrumbs =
                    listOf(
                        FolderRef(null, ""),
                        FolderRef("folder-1", "Documents"),
                    ),
                rootLabel = "drive.example.com",
                onPopTo = {},
            )
            EntryRow(
                entry = DriveEntry("folder-1", "Documents", DriveEntryKind.Folder),
                download = null,
                downloadBusy = false,
                onOpenFolder = {},
                onFileTap = {},
                onDownload = {},
                onCancelDownload = {},
                onOpenDownloaded = { _, _ -> },
                onShareDownloaded = { _, _ -> },
            )
            EntryRow(
                entry =
                    DriveEntry(
                        "file-1",
                        "report.pdf",
                        DriveEntryKind.File,
                        sizeBytes = 12_345,
                        mimeType = "application/pdf",
                        encrypted = true,
                    ),
                download =
                    DownloadUiState.Completed(
                        "file-1",
                        DownloadedFile("content://media/downloads/1", "report.pdf"),
                    ),
                downloadBusy = false,
                onOpenFolder = {},
                onFileTap = {},
                onDownload = {},
                onCancelDownload = {},
                onOpenDownloaded = { _, _ -> },
                onShareDownloaded = { _, _ -> },
            )
        }
    }
}
