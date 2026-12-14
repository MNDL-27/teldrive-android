package io.github.mndl27.teldrive.feature.files

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.mndl27.teldrive.R
import io.github.mndl27.teldrive.core.storage.DownloadedFile
import io.github.mndl27.teldrive.core.ui.InlineProgress
import io.github.mndl27.teldrive.core.ui.SessionNotice
import io.github.mndl27.teldrive.core.ui.announceChanges
import io.github.mndl27.teldrive.core.ui.theme.TeldriveTheme
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.DriveCategory
import io.github.mndl27.teldrive.data.model.DriveEntry
import io.github.mndl27.teldrive.data.model.DriveEntryKind
import io.github.mndl27.teldrive.data.model.FolderQuery
import io.github.mndl27.teldrive.data.model.SearchScope
import io.github.mndl27.teldrive.data.model.SortField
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
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val actionSize = Modifier.defaultMinSize(minHeight = 48.dp)
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography

    var actionTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    var transientNotice by rememberSaveable { mutableStateOf<String?>(null) }
    val noAppMessage = stringResource(R.string.files_no_app_to_open)
    val settingsDescription = stringResource(R.string.files_settings_action)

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
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.files_title),
                    Modifier.weight(1f).semantics { heading() },
                    style = type.headlineSmall,
                )
                TextButton(
                    onClick = onOpenSettings,
                    modifier =
                        Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clearAndSetSemantics {
                                contentDescription = settingsDescription
                                role = Role.Button
                            },
                ) {
                    Text(
                        "⋮",
                        Modifier.clearAndSetSemantics {},
                        style = type.headlineSmall,
                    )
                }
            }
            CompactServerHeader(serverBaseUrl, lastVerifiedVersion, authMethodLabel)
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
            Spacer(Modifier.height(8.dp))
            SearchField(query = uiState.query, onSearchChanged = model::onSearchChanged)
            Spacer(Modifier.height(8.dp))
            SearchOptionsRow(
                query = uiState.query,
                onSortChanged = model::onSortChanged,
                onScopeChanged = model::onSearchScopeChanged,
            )
            CategoryFilterRow(
                selected = uiState.query.categories,
                onCategoryToggled = model::onCategoryToggled,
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
                    uiState.entries.isEmpty() && uiState.hasActiveQuery && !uiState.isLoading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                stringResource(R.string.files_no_results),
                                color = colors.onSurfaceVariant,
                                style = type.bodyMedium,
                                modifier = Modifier.announceChanges(),
                            )
                        }
                    }
                    uiState.entries.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                stringResource(R.string.files_empty_folder),
                                color = colors.onSurfaceVariant,
                                style = type.bodyMedium,
                                modifier = Modifier.announceChanges(),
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
private fun CompactServerHeader(
    serverBaseUrl: String,
    lastVerifiedVersion: String?,
    authMethodLabel: String,
) {
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    val hostLabel =
        remember(serverBaseUrl) {
            val uri = runCatching { serverBaseUrl.toUri() }.getOrNull()
            val host = uri?.host
            if (host == null || uri == null) {
                serverBaseUrl
            } else if (uri.port != -1) {
                "$host:${uri.port}"
            } else {
                host
            }
        }
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription =
                "Server $serverBaseUrl, Teldrive ${lastVerifiedVersion ?: "unknown"}, $authMethodLabel"
        },
    ) {
        Text(
            hostLabel,
            style = type.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "Teldrive ${lastVerifiedVersion ?: "unknown"} · $authMethodLabel",
            color = colors.onSurfaceVariant,
            style = type.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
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

/**
 * The always-visible search field of the current folder (`01-UI-SPEC.md`).
 *
 * The field is a thin view over the ViewModel state: every keystroke updates the query text
 * immediately while the ViewModel debounces the request by 400 ms.
 */
@Composable
private fun SearchField(query: FolderQuery, onSearchChanged: (String) -> Unit) {
    OutlinedTextField(
        value = query.search,
        onValueChange = onSearchChanged,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text(stringResource(R.string.files_search_hint)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        // File names are always read left to right, whatever the device locale is.
        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
    )
}

/** Keeps sort and search scope on one compact options row (or wraps at large font sizes). */
@Composable
private fun SearchOptionsRow(
    query: FolderQuery,
    onSortChanged: (SortField, Boolean) -> Unit,
    onScopeChanged: (SearchScope) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SortControl(query = query, onSortChanged = onSortChanged)
        SearchScope.entries.forEach { option ->
            SearchScopeChip(
                option = option,
                selected = query.scope == option,
                onScopeChanged = onScopeChanged,
            )
        }
    }
}

/** One search-scope choice: this folder's direct children or the whole drive. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchScopeChip(
    option: SearchScope,
    selected: Boolean,
    onScopeChanged: (SearchScope) -> Unit,
) {
    val label =
        stringResource(
            if (option == SearchScope.ThisFolder) R.string.files_search_scope_folder
            else R.string.files_search_scope_drive,
        )
    // Direct FlowRow children (no inner Row) so the two chips can wrap onto separate lines
    // instead of squeezing at narrow widths / large font scales. The chip's own label and
    // selected state provide the semantics; no redundant contentDescription override.
    FilterChip(
        selected = selected,
        onClick = { onScopeChanged(option) },
        label = { Text(label) },
        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
    )
}

/**
 * The sort control of the current folder (`01-UI-SPEC.md`).
 *
 * The button label mirrors the active choice and the menu offers the three sort fields plus the two
 * directions; every entry restarts the listing at page 1 through [onSortChanged].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortControl(query: FolderQuery, onSortChanged: (SortField, Boolean) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val actionSize = Modifier.defaultMinSize(minHeight = 48.dp)
    val ascendingLabel = stringResource(R.string.files_sort_asc)
    val descendingLabel = stringResource(R.string.files_sort_desc)
    val sortLabel = stringResource(R.string.files_sort_label)
    val fieldLabel = stringResource(sortFieldLabelRes(query.sortField))
    val arrow = if (query.ascending) SORT_ASCENDING_MARK else SORT_DESCENDING_MARK
    val buttonLabel = stringResource(R.string.files_sort_current, sortLabel, fieldLabel, arrow)
    Box {
        TextButton(onClick = { expanded = true }, modifier = actionSize) { Text(buttonLabel) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            SORT_FIELDS.forEach { (field, labelRes) ->
                DropdownMenuItem(
                    text = { Text(stringResource(labelRes)) },
                    onClick = {
                        expanded = false
                        onSortChanged(field, query.ascending)
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(ascendingLabel) },
                onClick = {
                    expanded = false
                    onSortChanged(query.sortField, true)
                },
            )
            DropdownMenuItem(
                text = { Text(descendingLabel) },
                onClick = {
                    expanded = false
                    onSortChanged(query.sortField, false)
                },
            )
        }
    }
}

/**
 * The category filter chips of the current folder (`01-UI-SPEC.md`).
 *
 * The chips are a multi-select union filter: the selected state comes from the query and every
 * toggle restarts the listing at page 1 through [onCategoryToggled].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryFilterRow(
    selected: Set<DriveCategory>,
    onCategoryToggled: (DriveCategory) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CATEGORY_FILTERS.forEach { (category, labelRes) ->
            val label = stringResource(labelRes)
            // The chip's own label/selected semantics speak; no redundant description override.
            FilterChip(
                selected = category in selected,
                onClick = { onCategoryToggled(category) },
                label = { Text(label) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            )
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
        // The list is the live region of the result set: a replaced listing (search, sort or a
        // category filter) is announced instead of silently swapping the rows.
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().announceChanges()) {
            itemsIndexed(uiState.entries, key = { _, entry -> entry.id }) { index, entry ->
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
                if (index < uiState.entries.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 56.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                }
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
    val subtitle = entrySubtitle(entry)
    val openFolderLabel = stringResource(R.string.files_open_folder_action)
    val fileDetailsLabel = stringResource(R.string.files_file_details_action)
    Column(Modifier.fillMaxWidth()) {
        ListItem(
            modifier =
                Modifier.fillMaxWidth().clickable(
                    onClickLabel = if (isFolder) openFolderLabel else fileDetailsLabel,
                ) {
                    if (isFolder) onOpenFolder(entry) else onFileTap(entry)
                },
            leadingContent = { KindIcon(entry.kind) },
            supportingContent =
                subtitle?.let { text ->
                    {
                        Text(
                            text,
                            color = colors.onSurfaceVariant,
                            style = type.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
            // Completed downloads keep the trailing slot empty (Open/Share move below the row)
            // so the two buttons cannot squeeze the filename headline at narrow widths.
            trailingContent =
                if (isFolder || download is DownloadUiState.Completed) {
                    null
                } else {
                    {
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
                },
            headlineContent = {
                Text(
                    entry.name,
                    style = type.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
        val running = download as? DownloadUiState.Running
        val failed = download as? DownloadUiState.Failed
        val completed = download as? DownloadUiState.Completed
        if (completed != null) {
            Row(
                Modifier.fillMaxWidth().padding(start = 56.dp, end = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val actionSize = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                TextButton(
                    onClick = { onOpenDownloaded(completed.file, entry.mimeType) },
                    modifier = actionSize,
                ) {
                    Text(stringResource(R.string.files_open))
                }
                TextButton(
                    onClick = { onShareDownloaded(completed.file, entry.mimeType) },
                    modifier = actionSize,
                ) {
                    Text(stringResource(R.string.files_share))
                }
            }
        } else if (running != null || failed != null) {
            Column(
                Modifier.fillMaxWidth().padding(start = 56.dp, end = 16.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (running != null) {
                    if (running.totalBytes != null && running.totalBytes > 0) {
                        LinearProgressIndicator(
                            progress = {
                                (running.bytesCopied.toFloat() / running.totalBytes).coerceIn(
                                    0f,
                                    1f,
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val percentText =
                            stringResource(
                                R.string.files_downloading_percent,
                                (running.bytesCopied * 100 / running.totalBytes).toInt(),
                            )
                        val speed = running.bytesPerSecond?.let { formatSize(it) + "/s" }
                        Text(
                            if (speed == null) percentText else "$percentText · $speed",
                            color = colors.onSurfaceVariant,
                            style = type.bodySmall,
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        running.bytesPerSecond?.let { speed ->
                            Text(
                                formatSize(speed) + "/s",
                                color = colors.onSurfaceVariant,
                                style = type.bodySmall,
                            )
                        }
                    }
                }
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
}

@Composable
private fun KindIcon(kind: DriveEntryKind) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            Modifier.size(40.dp)
                .background(colors.primary.copy(alpha = 0.12f), CircleShape)
                .padding(8.dp)
                .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(24.dp)) {
            val unit = size.width / 24f
            val strokeWidth = 1.8.dp.toPx()
            val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (kind) {
                DriveEntryKind.Folder -> {
                    val folder =
                        Path().apply {
                            moveTo(3f * unit, 5.5f * unit)
                            lineTo(9f * unit, 5.5f * unit)
                            lineTo(11.5f * unit, 9f * unit)
                            lineTo(21f * unit, 9f * unit)
                            lineTo(21f * unit, 18.5f * unit)
                            lineTo(3f * unit, 18.5f * unit)
                            close()
                        }
                    drawPath(path = folder, color = colors.primary, style = stroke)
                }
                DriveEntryKind.File -> {
                    val file =
                        Path().apply {
                            moveTo(5.5f * unit, 2.75f * unit)
                            lineTo(14f * unit, 2.75f * unit)
                            lineTo(18.5f * unit, 7.25f * unit)
                            lineTo(18.5f * unit, 21.25f * unit)
                            lineTo(5.5f * unit, 21.25f * unit)
                            close()
                        }
                    val iconColor = colors.onSurfaceVariant
                    drawPath(path = file, color = iconColor, style = stroke)
                    drawLine(
                        color = iconColor,
                        start = Offset(14f * unit, 2.75f * unit),
                        end = Offset(14f * unit, 7.25f * unit),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = iconColor,
                        start = Offset(14f * unit, 7.25f * unit),
                        end = Offset(18.5f * unit, 7.25f * unit),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = iconColor,
                        start = Offset(9f * unit, 12.5f * unit),
                        end = Offset(15.5f * unit, 12.5f * unit),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = iconColor,
                        start = Offset(9f * unit, 16.25f * unit),
                        end = Offset(15.5f * unit, 16.25f * unit),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round,
                    )
                }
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
    val actionSize = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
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
        Modifier.fillMaxWidth()
            .widthIn(max = 560.dp)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(entry.name, style = type.titleMedium, modifier = Modifier.announceChanges())
        // The details block only renders what the listing already knows about the entry; no extra
        // request is issued for it (`D-05`).
        FileDetails(entry)
        HorizontalDivider()
        when (download) {
            is DownloadUiState.Running -> {
                if (download.totalBytes != null && download.totalBytes > 0) {
                    LinearProgressIndicator(
                        progress = {
                            (download.bytesCopied.toFloat() / download.totalBytes).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val percentText =
                        stringResource(
                            R.string.files_downloading_percent,
                            (download.bytesCopied * 100 / download.totalBytes).toInt(),
                        )
                    val speed = download.bytesPerSecond?.let { formatSize(it) + "/s" }
                    Text(
                        if (speed == null) percentText else "$percentText · $speed",
                        style = type.bodyMedium,
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    download.bytesPerSecond?.let { speed ->
                        Text(formatSize(speed) + "/s", style = type.bodyMedium)
                    }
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

/**
 * The metadata block of the file action sheet (`D-05`).
 *
 * Everything shown here comes from the listing entry, so opening the sheet never triggers another
 * request. The location row only appears when the server supplied a parent id.
 */
@Composable
private fun FileDetails(entry: DriveEntry) {
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val kindLabel =
            when (entry.kind) {
                DriveEntryKind.Folder -> stringResource(R.string.files_folder_kind)
                DriveEntryKind.File -> stringResource(R.string.files_file_kind)
            }
        DetailItem(label = stringResource(R.string.files_detail_kind), value = kindLabel)
        if (entry.kind == DriveEntryKind.File) {
            entry.sizeBytes?.let { bytes ->
                val sizeLabel = formatSizeDetail(bytes)
                DetailItem(label = stringResource(R.string.files_detail_size), value = sizeLabel)
            }
        }
        val mimeLabel = entry.mimeType?.takeIf { it.isNotBlank() }
        val mimeValue = mimeLabel ?: stringResource(R.string.files_detail_mime_unknown)
        DetailItem(label = stringResource(R.string.files_detail_mime), value = mimeValue)
        if (entry.encrypted) {
            Text(
                stringResource(R.string.files_encrypted_badge),
                color = colors.onSurfaceVariant,
                style = type.labelLarge,
            )
        }
        val modified = formatDate(entry.modifiedAtEpochMs)
        if (modified != null) {
            DetailItem(label = stringResource(R.string.files_detail_modified), value = modified)
        }
        val location = entry.parentId?.takeIf { it.isNotBlank() }
        if (location != null) {
            DetailItem(label = stringResource(R.string.files_detail_location), value = location)
        }
    }
}

@Composable
private fun DetailItem(label: String, value: String) {
    val type = MaterialTheme.typography
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Text(label, color = colors.onSurfaceVariant, style = type.labelMedium)
        Text(value, style = type.bodyMedium)
    }
}

private fun sortFieldLabelRes(field: SortField): Int =
    when (field) {
        SortField.Name -> R.string.files_sort_name
        SortField.UpdatedAt -> R.string.files_sort_date
        SortField.Size -> R.string.files_sort_size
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

/** The exact byte count plus its human-readable twin, e.g. `1,234,567 B (1.2 MB)`. */
private fun formatSizeDetail(bytes: Long): String {
    val exact = String.format(Locale.US, "%,d B", bytes)
    val human = formatSize(bytes) ?: exact
    return if (human == exact) exact else "$exact ($human)"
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

/** Direction marks of the sort button; they mirror the ascending/descending menu entries. */
private const val SORT_ASCENDING_MARK = "↑"
private const val SORT_DESCENDING_MARK = "↓"

/** The sort fields of the sort menu, in the order of the UI spec. */
private val SORT_FIELDS =
    listOf(
        SortField.Name to R.string.files_sort_name,
        SortField.UpdatedAt to R.string.files_sort_date,
        SortField.Size to R.string.files_sort_size,
    )

/** The category chips in the order of the UI spec. */
private val CATEGORY_FILTERS =
    listOf(
        DriveCategory.Image to R.string.files_category_images,
        DriveCategory.Video to R.string.files_category_videos,
        DriveCategory.Audio to R.string.files_category_audio,
        DriveCategory.Document to R.string.files_category_documents,
        DriveCategory.Archive to R.string.files_category_archives,
        DriveCategory.Other to R.string.files_category_other,
    )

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
            SearchField(query = FolderQuery(search = "report"), onSearchChanged = {})
            SortControl(
                query = FolderQuery(sortField = SortField.Size, ascending = false),
                onSortChanged = { _, _ -> },
            )
            CategoryFilterRow(
                selected = setOf(DriveCategory.Image, DriveCategory.Video),
                onCategoryToggled = {},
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
