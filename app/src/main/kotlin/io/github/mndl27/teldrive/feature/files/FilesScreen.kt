package io.github.mndl27.teldrive.feature.files

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hintText
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import io.github.mndl27.teldrive.R
import io.github.mndl27.teldrive.core.network.HostClassifier
import io.github.mndl27.teldrive.core.storage.DownloadedFile
import io.github.mndl27.teldrive.core.ui.InlineProgress
import io.github.mndl27.teldrive.core.ui.OledGroupedCard
import io.github.mndl27.teldrive.core.ui.OledInsetDivider
import io.github.mndl27.teldrive.core.ui.OledShimmerList
import io.github.mndl27.teldrive.core.ui.SessionNotice
import io.github.mndl27.teldrive.core.ui.announceChanges
import io.github.mndl27.teldrive.core.ui.isolatedUrl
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
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val noAppMessage = stringResource(R.string.files_no_app_to_open)
    val noShareAppMessage = stringResource(R.string.files_no_app_to_share)

    var actionTargetId by rememberSaveable { mutableStateOf<String?>(null) }
    val (transientNotice, showTransientNotice) = rememberTransientNotice()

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

    BackHandler(enabled = uiState.breadcrumbs.size > 1) { model.goBack() }

    FilesScreenContent(
        uiState = uiState,
        serverBaseUrl = serverBaseUrl,
        transientNotice = transientNotice,
        onOpenSettings = onOpenSettings,
        onGoBack = model::goBack,
        onSearchChanged = model::onSearchChanged,
        onSearchScopeChanged = model::onSearchScopeChanged,
        onSortChanged = model::onSortChanged,
        onClearCategories = model::clearCategories,
        onCategoryToggled = model::onCategoryToggled,
        onOpenFolder = model::openFolder,
        onFileTap = { entry -> actionTargetId = entry.id },
        onDownload = model::download,
        onCancelDownload = model::cancelDownload,
        onOpenDownloaded = { file, mime ->
            if (!openDownloaded(context, file, mime)) {
                showTransientNotice(noAppMessage)
            }
        },
        onShareDownloaded = { file, mime ->
            if (!shareDownloaded(context, file, mime)) {
                showTransientNotice(noShareAppMessage)
            }
        },
        onRetry = model::retry,
        onRetryLoadMore = model::retryLoadMore,
        onLoadMore = model::loadMore,
        onRefresh = model::refresh,
        modifier = modifier,
    )

    val actionEntry = uiState.entries.firstOrNull { it.id == actionTargetId }
    if (actionEntry != null) {
        val colors = TeldriveTheme.colors
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { actionTargetId = null },
            sheetState = sheetState,
            containerColor = colors.surfaceElevated,
            contentColor = colors.textPrimary,
        ) {
            FileActionSheet(
                entry = actionEntry,
                activeDownload = uiState.download,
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
                        showTransientNotice(noAppMessage)
                    }
                    actionTargetId = null
                },
                onShare = { file ->
                    if (!shareDownloaded(context, file, actionEntry.mimeType)) {
                        showTransientNotice(noShareAppMessage)
                    }
                    actionTargetId = null
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilesScreenContent(
    uiState: FilesUiState,
    serverBaseUrl: String,
    transientNotice: String?,
    onOpenSettings: () -> Unit,
    onGoBack: () -> Unit,
    onSearchChanged: (String) -> Unit,
    onSearchScopeChanged: (SearchScope) -> Unit,
    onSortChanged: (SortField, Boolean) -> Unit,
    onClearCategories: () -> Unit,
    onCategoryToggled: (DriveCategory) -> Unit,
    onOpenFolder: (DriveEntry) -> Unit,
    onFileTap: (DriveEntry) -> Unit,
    onDownload: (DriveEntry) -> Unit,
    onCancelDownload: () -> Unit,
    onOpenDownloaded: (DownloadedFile, String?) -> Unit,
    onShareDownloaded: (DownloadedFile, String?) -> Unit,
    onRetry: () -> Unit,
    onRetryLoadMore: () -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    val density = LocalDensity.current
    val isLargeFontScale = LocalConfiguration.current.fontScale >= 1.3f
    var floatingBarHeightPx by remember { mutableIntStateOf(0) }
    val listBottomPadding =
        with(density) { floatingBarHeightPx.toDp() }.coerceAtLeast(96.dp) + 12.dp

    Surface(
        modifier = modifier.fillMaxSize(),
        color = colors.background,
        contentColor = colors.textPrimary,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier =
                    Modifier.fillMaxSize()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                            ),
                        ),
            ) {
                FilesTopUtilityRow(
                    breadcrumbs = uiState.breadcrumbs,
                    serverBaseUrl = serverBaseUrl,
                    query = uiState.query,
                    isRefreshing = uiState.isRefreshing,
                    onGoBack = onGoBack,
                    onSortChanged = onSortChanged,
                    onRefresh = onRefresh,
                    onOpenSettings = onOpenSettings,
                )

                val currentTitle =
                    uiState.breadcrumbs.lastOrNull()?.takeIf { uiState.breadcrumbs.size > 1 }?.name
                        ?: stringResource(R.string.files_title)
                Text(
                    text = currentTitle,
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .semantics { heading() },
                    style = type.largeTitle,
                    color = colors.textPrimary,
                    maxLines = if (isLargeFontScale) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))

                CategoryFilterRow(
                    selected = uiState.query.categories,
                    onSelectAll = onClearCategories,
                    onCategoryToggled = onCategoryToggled,
                )

                val completed = uiState.download as? DownloadUiState.Completed
                if (completed != null && uiState.entries.any { it.id == completed.entryId }) {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        SessionNotice(
                            stringResource(
                                R.string.files_download_completed,
                                completed.file.displayName,
                            ),
                        )
                    }
                }
                if (transientNotice != null) {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        SessionNotice(transientNotice, isError = true)
                    }
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        uiState.isLoading && uiState.entries.isEmpty() ->
                            Column(
                                modifier =
                                    Modifier.fillMaxSize()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                OledShimmerList(stringResource(R.string.files_loading))
                            }
                        uiState.loadFailure != null && uiState.entries.isEmpty() ->
                            Column(
                                modifier =
                                    Modifier.fillMaxSize()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                SessionNotice(
                                    stringResource(loadFailureMessageRes(uiState.loadFailure)),
                                    isError = true,
                                )
                                Button(
                                    onClick = onRetry,
                                    shape = CircleShape,
                                    colors =
                                        ButtonDefaults.buttonColors(
                                            containerColor = colors.accentFill,
                                            contentColor = colors.onAccent,
                                        ),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Text(stringResource(R.string.files_retry))
                                }
                            }
                        uiState.entries.isEmpty() ->
                            EmptyFolderContainer(
                                isRefreshing = uiState.isRefreshing,
                                hasActiveQuery = uiState.hasActiveQuery,
                                bottomPadding = listBottomPadding,
                                onRefresh = onRefresh,
                            )
                        else ->
                            EntryList(
                                uiState = uiState,
                                bottomPadding = listBottomPadding,
                                onOpenFolder = onOpenFolder,
                                onFileTap = onFileTap,
                                onDownload = onDownload,
                                onCancelDownload = onCancelDownload,
                                onOpenDownloaded = onOpenDownloaded,
                                onShareDownloaded = onShareDownloaded,
                                onRetryLoadMore = onRetryLoadMore,
                                onLoadMore = onLoadMore,
                                onRefresh = onRefresh,
                            )
                    }
                }
            }

            FloatingBottomSearchBar(
                query = uiState.query,
                onSearchChanged = onSearchChanged,
                onSearchScopeChanged = onSearchScopeChanged,
                onSortChanged = onSortChanged,
                onBarHeightChanged = { floatingBarHeightPx = it },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun FilesTopUtilityRow(
    breadcrumbs: List<FolderRef>,
    serverBaseUrl: String,
    query: FolderQuery,
    isRefreshing: Boolean,
    onGoBack: () -> Unit,
    onSortChanged: (SortField, Boolean) -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isLargeFontScale = LocalConfiguration.current.fontScale >= 1.3f
    var moreMenuExpanded by remember { mutableStateOf(false) }

    val moreOptionsLabel = stringResource(R.string.files_more_options)
    val settingsLabel = stringResource(R.string.files_settings_action)

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(start = 16.dp, end = 10.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (breadcrumbs.size <= 1) {
                val parsed = remember(serverBaseUrl) { parseServerEndpoint(serverBaseUrl) }
                val statusText =
                    when (parsed.kind) {
                        EndpointKind.Lan ->
                            stringResource(
                                R.string.files_status_lan,
                                parsed.host.isolatedUrl(isRtl),
                            )
                        EndpointKind.Https ->
                            stringResource(
                                R.string.files_status_https,
                                parsed.host.isolatedUrl(isRtl),
                            )
                        EndpointKind.Http ->
                            stringResource(
                                R.string.files_status_http,
                                parsed.host.isolatedUrl(isRtl),
                            )
                    }
                val prefixSpoken =
                    stringResource(
                        when (parsed.kind) {
                            EndpointKind.Lan -> R.string.files_status_lan_prefix
                            EndpointKind.Https -> R.string.files_status_https_prefix
                            EndpointKind.Http -> R.string.files_status_http_prefix
                        },
                    )
                val statusCd =
                    stringResource(R.string.files_status_connected_cd, prefixSpoken, parsed.host)
                Row(
                    modifier =
                        Modifier.semantics(mergeDescendants = true) {
                            contentDescription = statusCd
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier =
                            Modifier.size(8.dp)
                                .background(colors.green, CircleShape)
                                .clearAndSetSemantics {},
                    )
                    Text(
                        text = statusText,
                        style = type.monoMeta.copy(textDirection = TextDirection.Ltr),
                        color = colors.textSecondary,
                        maxLines = if (isLargeFontScale) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                val parentLabel =
                    breadcrumbs[breadcrumbs.lastIndex - 1].name.ifBlank {
                        stringResource(R.string.files_title)
                    }
                val backCd = stringResource(R.string.files_back_action, parentLabel)
                Row(
                    modifier =
                        Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(role = Role.Button, onClick = onGoBack)
                            .padding(end = 8.dp)
                            .semantics { contentDescription = backCd },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_left),
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp).clearAndSetSemantics {},
                    )
                    Text(
                        text = parentLabel,
                        modifier = Modifier.clearAndSetSemantics {},
                        style = type.bodyPrimary,
                        color = colors.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                CircularHeaderIconButton(
                    iconRes = R.drawable.ic_more_horiz,
                    description = moreOptionsLabel,
                    onClick = { moreMenuExpanded = true },
                )
                DropdownMenu(
                    expanded = moreMenuExpanded,
                    onDismissRequest = { moreMenuExpanded = false },
                    shape = RoundedCornerShape(14.dp),
                    containerColor = colors.surfaceElevated,
                    border = BorderStroke(0.5.dp, colors.divider),
                ) {
                    MenuSectionTitle(stringResource(R.string.files_sort_label))
                    val directionSpoken =
                        stringResource(
                            if (query.ascending) R.string.files_sort_asc
                            else R.string.files_sort_desc,
                        )
                    SORT_FIELDS.forEach { (field, labelRes) ->
                        val isSelected = query.sortField == field
                        val label = stringResource(labelRes)
                        val itemCd = if (isSelected) "$label, $directionSpoken" else label
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = label,
                                        color =
                                            if (isSelected) colors.accentOnElevated
                                            else colors.textPrimary,
                                        style = type.bodyPrimary,
                                    )
                                    if (isSelected) {
                                        val arrow =
                                            if (query.ascending) SORT_ASCENDING_MARK
                                            else SORT_DESCENDING_MARK
                                        Text(
                                            text = arrow,
                                            modifier = Modifier.clearAndSetSemantics {},
                                            color = colors.accentOnElevated,
                                            style = type.bodyPrimary,
                                        )
                                    }
                                }
                            },
                            trailingIcon =
                                if (isSelected) {
                                    {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_check),
                                            contentDescription = null,
                                            tint = colors.accentOnElevated,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                } else {
                                    null
                                },
                            modifier =
                                Modifier.semantics {
                                    selected = isSelected
                                    role = Role.RadioButton
                                    contentDescription = itemCd
                                },
                            onClick = {
                                moreMenuExpanded = false
                                val nextAscending =
                                    if (isSelected) !query.ascending else query.ascending
                                onSortChanged(field, nextAscending)
                            },
                        )
                    }
                    OledInsetDivider(startIndent = 12.dp, endIndent = 12.dp)
                    MenuSectionTitle(stringResource(R.string.files_sort_order_label))
                    SortDirectionMenuItems(
                        ascending = query.ascending,
                        onSelectAscending = { asc ->
                            moreMenuExpanded = false
                            onSortChanged(query.sortField, asc)
                        },
                    )
                    OledInsetDivider(startIndent = 12.dp, endIndent = 12.dp)
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.files_refresh),
                                color =
                                    if (isRefreshing) colors.textSecondary else colors.textPrimary,
                                style = type.bodyPrimary,
                            )
                        },
                        enabled = !isRefreshing,
                        onClick = {
                            moreMenuExpanded = false
                            onRefresh()
                        },
                    )
                }
            }

            CircularHeaderIconButton(
                iconRes = R.drawable.ic_settings,
                description = settingsLabel,
                onClick = onOpenSettings,
            )
        }
    }
}

@Composable
private fun CircularHeaderIconButton(
    @DrawableRes iconRes: Int,
    description: String,
    onClick: () -> Unit,
) {
    val colors = TeldriveTheme.colors
    Box(
        modifier =
            Modifier.size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier.size(36.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceElevated)
                    .border(0.5.dp, colors.buttonBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = colors.textPrimary,
                modifier = Modifier.size(18.dp).clearAndSetSemantics {},
            )
        }
    }
}

@Composable
private fun CategoryFilterRow(
    selected: Set<DriveCategory>,
    onSelectAll: () -> Unit,
    onCategoryToggled: (DriveCategory) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "cat-all") {
            CategoryPill(
                label = stringResource(R.string.files_category_all),
                isSelected = selected.isEmpty(),
                onClick = {
                    if (selected.isNotEmpty()) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectAll()
                    }
                },
            )
        }
        items(CATEGORY_FILTERS, key = { (cat, _) -> cat.name }) { (category, labelRes) ->
            val isSelected = category in selected
            CategoryPill(
                label = stringResource(labelRes),
                isSelected = isSelected,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCategoryToggled(category)
                },
            )
        }
    }
}

@Composable
private fun CategoryPill(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = TeldriveTheme.colors
    // Outer 48dp hit target keeps the visual 32dp pill effortless to tap without altering height.
    Box(
        modifier =
            Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .clip(CircleShape)
                .selectable(selected = isSelected, role = Role.Checkbox, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier.heightIn(min = 32.dp)
                    .background(
                        color = if (isSelected) colors.filterSelectedBg else colors.surfaceGrouped,
                        shape = CircleShape,
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = if (isSelected) colors.filterSelectedFg else colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmptyFolderContainer(
    isRefreshing: Boolean,
    hasActiveQuery: Boolean,
    bottomPadding: Dp,
    onRefresh: () -> Unit,
) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
        ) {
            item(key = "empty-folder-card") {
                OledGroupedCard(Modifier.padding(horizontal = 16.dp)) {
                    Column(
                        modifier =
                            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_folder_open),
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(48.dp).clearAndSetSemantics {},
                        )
                        Text(
                            text =
                                stringResource(
                                    if (hasActiveQuery) R.string.files_no_results
                                    else R.string.files_empty_folder,
                                ),
                            color = colors.textSecondary,
                            style = type.bodyPrimary,
                            modifier = Modifier.announceChanges(),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryList(
    uiState: FilesUiState,
    bottomPadding: Dp,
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
    val colors = TeldriveTheme.colors
    val listState = rememberLazyListState()
    val hasFooter = uiState.isLoadingMore || uiState.loadMoreFailure != null

    LaunchedEffect(listState, uiState.entries.size, uiState.loadMoreFailure) {
        snapshotFlow {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && last >= total - 4 && uiState.loadMoreFailure == null
        }
            .collect { nearEnd -> if (nearEnd) onLoadMore() }
    }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
            modifier = Modifier.fillMaxSize().announceChanges(),
        ) {
            itemsIndexed(uiState.entries, key = { _, entry -> entry.id }) { index, entry ->
                val isFirst = index == 0
                val isLast = index == uiState.entries.lastIndex && !hasFooter
                val shape =
                    RoundedCornerShape(
                        topStart = if (isFirst) 18.dp else 0.dp,
                        topEnd = if (isFirst) 18.dp else 0.dp,
                        bottomStart = if (isLast) 18.dp else 0.dp,
                        bottomEnd = if (isLast) 18.dp else 0.dp,
                    )
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    shape = shape,
                    color = colors.surfaceGrouped,
                    contentColor = colors.textPrimary,
                    shadowElevation = 0.dp,
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        EntryRow(
                            entry = entry,
                            download = uiState.download?.takeIf { it.entryId == entry.id },
                            downloadBusy = uiState.download.isInProgress,
                            onOpenFolder = onOpenFolder,
                            onFileTap = onFileTap,
                            onDownload = onDownload,
                            onCancelDownload = onCancelDownload,
                            onOpenDownloaded = onOpenDownloaded,
                            onShareDownloaded = onShareDownloaded,
                        )
                        if (index < uiState.entries.lastIndex || hasFooter) {
                            OledInsetDivider(startIndent = 60.dp)
                        }
                    }
                }
            }
            if (uiState.isLoadingMore) {
                item(key = "load-more-spinner") {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp),
                        color = colors.surfaceGrouped,
                        contentColor = colors.textSecondary,
                        shadowElevation = 0.dp,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            InlineProgress(stringResource(R.string.files_loading))
                        }
                    }
                }
            }
            if (uiState.loadMoreFailure != null) {
                item(key = "load-more-error") {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp),
                        color = colors.surfaceGrouped,
                        contentColor = colors.textPrimary,
                        shadowElevation = 0.dp,
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text =
                                    stringResource(
                                        loadFailureMessageRes(uiState.loadMoreFailure),
                                    ),
                                color = colors.red,
                                style = TeldriveTheme.typography.bodySecondary,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = onRetryLoadMore,
                                colors =
                                    ButtonDefaults.textButtonColors(contentColor = colors.accent),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text(stringResource(R.string.files_retry))
                            }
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
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    val isLargeFontScale = LocalConfiguration.current.fontScale >= 1.3f
    val isFolder = entry.kind == DriveEntryKind.Folder
    val subtitle = entrySubtitle(entry)
    val openFolderLabel = stringResource(R.string.files_open_folder_action)
    val fileDetailsLabel = stringResource(R.string.files_file_details_action)
    val folderKindLabel = stringResource(R.string.files_folder_kind)

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clickable(
                        onClickLabel = if (isFolder) openFolderLabel else fileDetailsLabel,
                    ) {
                        if (isFolder) onOpenFolder(entry) else onFileTap(entry)
                    }
                    .then(
                        if (isFolder) {
                            Modifier.semantics { stateDescription = folderKindLabel }
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EntryKindIcon(entry = entry)

            Column(
                modifier = Modifier.weight(1f).padding(start = 14.dp, end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = entry.name,
                    style = type.bodyPrimary,
                    color = colors.textPrimary,
                    maxLines = if (isLargeFontScale) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = type.bodySecondary,
                        color = colors.textSecondary,
                        maxLines = if (isLargeFontScale) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (isFolder) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = colors.textSecondary.copy(alpha = 0.75f),
                    modifier = Modifier.size(18.dp).clearAndSetSemantics {},
                )
            } else {
                EntryTrailingAction(
                    entry = entry,
                    download = download,
                    downloadBusy = downloadBusy,
                    onDownload = onDownload,
                    onCancelDownload = onCancelDownload,
                    onFileTap = onFileTap,
                )
            }
        }

        val running = download as? DownloadUiState.Running
        val failed = download as? DownloadUiState.Failed
        val completed = download as? DownloadUiState.Completed
        if (completed != null) {
            Row(
                modifier =
                    Modifier.fillMaxWidth().padding(start = 60.dp, end = 14.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val actionSize = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                val openForCd = stringResource(R.string.files_open_for, entry.name)
                val shareForCd = stringResource(R.string.files_share_for, entry.name)
                TextButton(
                    onClick = { onOpenDownloaded(completed.file, entry.mimeType) },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.accent),
                    modifier = actionSize.semantics { contentDescription = openForCd },
                ) {
                    Text(
                        text = stringResource(R.string.files_open),
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
                TextButton(
                    onClick = { onShareDownloaded(completed.file, entry.mimeType) },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.accent),
                    modifier = actionSize.semantics { contentDescription = shareForCd },
                ) {
                    Text(
                        text = stringResource(R.string.files_share),
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
            }
        } else if (running != null || failed != null) {
            Column(
                modifier =
                    Modifier.fillMaxWidth().padding(start = 60.dp, end = 14.dp, bottom = 10.dp),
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
                            color = colors.accent,
                            trackColor = colors.surfaceElevated,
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
                            color = colors.textSecondary,
                            style = type.bodySecondary,
                        )
                    } else {
                        LinearProgressIndicator(
                            color = colors.accent,
                            trackColor = colors.surfaceElevated,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        running.bytesPerSecond?.let { speed ->
                            Text(
                                formatSize(speed) + "/s",
                                color = colors.textSecondary,
                                style = type.bodySecondary,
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
                        color = colors.red,
                        style = type.bodySecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun EntryKindIcon(entry: DriveEntry) {
    val colors = TeldriveTheme.colors
    val (iconRes, tint) =
        if (entry.kind == DriveEntryKind.Folder) {
            R.drawable.ic_folder_solid to colors.accent
        } else {
            fileIconAndTint(entry)
        }
    Box(
        modifier = Modifier.size(32.dp).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(28.dp),
        )
    }
}

@Composable
private fun fileIconAndTint(entry: DriveEntry): Pair<Int, Color> {
    val colors = TeldriveTheme.colors
    val mime = entry.mimeType.orEmpty().lowercase(Locale.ROOT)
    val ext = entry.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return when {
        mime.startsWith("image/") || ext in IMAGE_EXTENSIONS ->
            R.drawable.ic_file_image to colors.accent
        mime.startsWith("video/") || ext in VIDEO_EXTENSIONS ->
            R.drawable.ic_file_video to colors.orange
        mime.startsWith("audio/") || ext in AUDIO_EXTENSIONS ->
            R.drawable.ic_file_audio to colors.green
        ext in ARCHIVE_EXTENSIONS ||
            mime.contains("zip") ||
            mime.contains("tar") ||
            mime.contains("rar") ||
            mime.contains("7z") ||
            mime.contains("compressed") -> R.drawable.ic_file_archive to colors.orange
        mime.startsWith("text/") ||
            mime.contains("pdf") ||
            mime.contains("document") ||
            mime.contains("spreadsheet") ||
            mime.contains("presentation") ||
            ext in DOC_EXTENSIONS -> R.drawable.ic_file_doc to colors.textSecondary
        else -> R.drawable.ic_file_generic to colors.textSecondary
    }
}

@Composable
private fun EntryTrailingAction(
    entry: DriveEntry,
    download: DownloadUiState?,
    downloadBusy: Boolean,
    onDownload: (DriveEntry) -> Unit,
    onCancelDownload: () -> Unit,
    onFileTap: (DriveEntry) -> Unit,
) {
    val colors = TeldriveTheme.colors
    when (download) {
        is DownloadUiState.Running -> {
            val cancelCd = stringResource(R.string.files_cancel_download_for, entry.name)
            IconButton(
                onClick = onCancelDownload,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_clear),
                    contentDescription = cancelCd,
                    tint = colors.red,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        is DownloadUiState.Completed -> {
            val detailsCd = stringResource(R.string.files_file_details_action)
            IconButton(
                onClick = { onFileTap(entry) },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_check_circle),
                    contentDescription = detailsCd,
                    tint = colors.green,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        is DownloadUiState.NeedsPermission -> {
            IconButton(
                onClick = {},
                enabled = false,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_download),
                    contentDescription = stringResource(R.string.files_download_for, entry.name),
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        else -> {
            IconButton(
                onClick = { onDownload(entry) },
                enabled = !downloadBusy,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_download),
                    contentDescription = stringResource(R.string.files_download_for, entry.name),
                    tint =
                        if (downloadBusy) colors.textSecondary.copy(alpha = 0.45f)
                        else colors.accent,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun FloatingBottomSearchBar(
    query: FolderQuery,
    onSearchChanged: (String) -> Unit,
    onSearchScopeChanged: (SearchScope) -> Unit,
    onSortChanged: (SortField, Boolean) -> Unit,
    onBarHeightChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    val focusManager = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current
    var tuneMenuExpanded by remember { mutableStateOf(false) }

    val searchHint = stringResource(R.string.files_search_hint)
    val clearSearchCd = stringResource(R.string.files_clear_search)
    val tuneCd = stringResource(R.string.files_search_options)
    val scopeLabel =
        stringResource(
            if (query.scope == SearchScope.ThisFolder) R.string.files_search_scope_folder
            else R.string.files_search_scope_drive,
        )
    val sortLabel = stringResource(sortFieldLabelRes(query.sortField))
    val orderLabel =
        stringResource(if (query.ascending) R.string.files_sort_asc else R.string.files_sort_desc)
    val tuneStateDesc = "$scopeLabel, $sortLabel $orderLabel"
    val hasNonDefaultOptions =
        query.scope == SearchScope.ThisFolder ||
            query.sortField != SortField.Name ||
            !query.ascending

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .onSizeChanged { onBarHeightChanged(it.height) }
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, colors.bottomScrim),
                    ),
                ),
    ) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars
                            .union(WindowInsets.ime)
                            .union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = CircleShape,
                color = colors.floatingBar,
                border = BorderStroke(0.5.dp, colors.floatingBarBorder),
                shadowElevation = if (colors.isDark) 0.dp else 4.dp,
            ) {
                Row(
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(
                                start = 14.dp,
                                end = if (query.search.isNotEmpty()) 2.dp else 14.dp,
                            ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp).clearAndSetSemantics {},
                    )
                    Spacer(Modifier.width(10.dp))
                    BasicTextField(
                        value = query.search,
                        onValueChange = onSearchChanged,
                        modifier =
                            Modifier.weight(1f).padding(vertical = 10.dp).semantics {
                                hintText = searchHint
                            },
                        singleLine = true,
                        textStyle =
                            type.bodyPrimary.copy(
                                color = colors.textPrimary,
                                textDirection = TextDirection.Ltr,
                            ),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (query.search.isEmpty()) {
                                    Text(
                                        text = searchHint,
                                        color = colors.textSecondary,
                                        style = type.bodyPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                innerTextField()
                            }
                        },
                    )
                    if (query.search.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSearchChanged("")
                            },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_clear),
                                contentDescription = clearSearchCd,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Box {
                Surface(
                    modifier =
                        Modifier.size(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { tuneMenuExpanded = true }
                            .semantics {
                                contentDescription = tuneCd
                                stateDescription = tuneStateDesc
                            },
                    shape = CircleShape,
                    color = colors.floatingBar,
                    border = BorderStroke(0.5.dp, colors.floatingBarBorder),
                    shadowElevation = if (colors.isDark) 0.dp else 4.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_tune),
                            contentDescription = null,
                            tint = if (hasNonDefaultOptions) colors.accent else colors.textPrimary,
                            modifier = Modifier.size(20.dp).clearAndSetSemantics {},
                        )
                    }
                }

                DropdownMenu(
                    expanded = tuneMenuExpanded,
                    onDismissRequest = { tuneMenuExpanded = false },
                    shape = RoundedCornerShape(14.dp),
                    containerColor = colors.surfaceElevated,
                    border = BorderStroke(0.5.dp, colors.divider),
                ) {
                    MenuSectionTitle(stringResource(R.string.files_search_scope_label))
                    SearchScope.entries.forEach { option ->
                        val isSelected = query.scope == option
                        val label =
                            stringResource(
                                if (option == SearchScope.ThisFolder) {
                                    R.string.files_search_scope_folder
                                } else {
                                    R.string.files_search_scope_drive
                                },
                            )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label,
                                    color =
                                        if (isSelected) colors.accentOnElevated
                                        else colors.textPrimary,
                                    style = type.bodyPrimary,
                                )
                            },
                            trailingIcon =
                                if (isSelected) {
                                    {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_check),
                                            contentDescription = null,
                                            tint = colors.accentOnElevated,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                } else {
                                    null
                                },
                            modifier =
                                Modifier.semantics {
                                    selected = isSelected
                                    role = Role.RadioButton
                                },
                            onClick = {
                                tuneMenuExpanded = false
                                onSearchScopeChanged(option)
                            },
                        )
                    }

                    OledInsetDivider(startIndent = 12.dp, endIndent = 12.dp)
                    MenuSectionTitle(stringResource(R.string.files_sort_label))
                    SORT_FIELDS.forEach { (field, labelRes) ->
                        val isSelected = query.sortField == field
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(labelRes),
                                    color =
                                        if (isSelected) colors.accentOnElevated
                                        else colors.textPrimary,
                                    style = type.bodyPrimary,
                                )
                            },
                            trailingIcon =
                                if (isSelected) {
                                    {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_check),
                                            contentDescription = null,
                                            tint = colors.accentOnElevated,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                } else {
                                    null
                                },
                            modifier =
                                Modifier.semantics {
                                    selected = isSelected
                                    role = Role.RadioButton
                                },
                            onClick = {
                                tuneMenuExpanded = false
                                onSortChanged(field, query.ascending)
                            },
                        )
                    }

                    OledInsetDivider(startIndent = 12.dp, endIndent = 12.dp)
                    MenuSectionTitle(stringResource(R.string.files_sort_order_label))
                    SortDirectionMenuItems(
                        ascending = query.ascending,
                        onSelectAscending = { asc ->
                            tuneMenuExpanded = false
                            onSortChanged(query.sortField, asc)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuSectionTitle(title: String) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    val locale = LocalLocale.current.platformLocale
    Text(
        text = title.uppercase(locale),
        style = type.sectionHeader,
        color = colors.textSecondary,
        modifier =
            Modifier.padding(horizontal = 16.dp, vertical = 6.dp).semantics {
                heading()
                contentDescription = title
            },
    )
}

@Composable
private fun SortDirectionMenuItems(
    ascending: Boolean,
    onSelectAscending: (Boolean) -> Unit,
) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    val directions =
        listOf(
            true to R.string.files_sort_asc,
            false to R.string.files_sort_desc,
        )
    directions.forEach { (isAsc, labelRes) ->
        val isSelected = ascending == isAsc
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(labelRes),
                    color = if (isSelected) colors.accentOnElevated else colors.textPrimary,
                    style = type.bodyPrimary,
                )
            },
            trailingIcon =
                if (isSelected) {
                    {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = colors.accentOnElevated,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    null
                },
            modifier =
                Modifier.semantics {
                    selected = isSelected
                    role = Role.RadioButton
                },
            onClick = { onSelectAscending(isAsc) },
        )
    }
}

@Composable
private fun FileActionSheet(
    entry: DriveEntry,
    activeDownload: DownloadUiState?,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onOpen: (DownloadedFile) -> Unit,
    onShare: (DownloadedFile) -> Unit,
) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    val actionSize = Modifier.defaultMinSize(minHeight = 48.dp)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier =
                Modifier.widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                EntryKindIcon(entry = entry)
                Text(
                    text = entry.name,
                    style = type.titleMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f).announceChanges(),
                )
                if (entry.encrypted) {
                    Icon(
                        painter = painterResource(R.drawable.ic_lock),
                        contentDescription = stringResource(R.string.files_encrypted_badge),
                        tint = colors.accentOnElevated,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // The details block only renders what the listing already knows about the entry; no
            // extra
            // request is issued for it (`D-05`).
            FileDetails(entry)

            when (val download = activeDownload?.takeIf { it.entryId == entry.id }) {
                is DownloadUiState.Running -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (download.totalBytes != null && download.totalBytes > 0) {
                            LinearProgressIndicator(
                                progress = {
                                    (download.bytesCopied.toFloat() / download.totalBytes).coerceIn(
                                        0f,
                                        1f,
                                    )
                                },
                                color = colors.accent,
                                trackColor = colors.surfaceGrouped,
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
                                style = type.bodySecondary,
                                color = colors.textSecondary,
                            )
                        } else {
                            LinearProgressIndicator(
                                color = colors.accent,
                                trackColor = colors.surfaceGrouped,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            download.bytesPerSecond?.let { speed ->
                                Text(
                                    formatSize(speed) + "/s",
                                    style = type.bodySecondary,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                        TextButton(
                            onClick = onCancel,
                            colors = ButtonDefaults.textButtonColors(contentColor = colors.red),
                            modifier = actionSize,
                        ) {
                            Text(stringResource(R.string.files_cancel_download))
                        }
                    }
                }
                is DownloadUiState.Completed -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = { onOpen(download.file) },
                            shape = CircleShape,
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = colors.accentFill,
                                    contentColor = colors.onAccent,
                                ),
                            modifier = actionSize.weight(1f),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_open_in_new),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp).clearAndSetSemantics {},
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.files_open))
                        }
                        OutlinedButton(
                            onClick = { onShare(download.file) },
                            shape = CircleShape,
                            border = BorderStroke(0.5.dp, colors.divider),
                            colors =
                                ButtonDefaults.outlinedButtonColors(
                                    containerColor = colors.surfaceGrouped,
                                    contentColor = colors.accent,
                                ),
                            modifier = actionSize.weight(1f),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_share),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp).clearAndSetSemantics {},
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.files_share))
                        }
                    }
                }
                is DownloadUiState.Failed -> {
                    Text(
                        stringResource(
                            if (download.failure == AuthFailure.StorageError)
                                R.string.files_storage_permission_denied
                            else R.string.files_download_failed,
                        ),
                        color = colors.red,
                        style = type.bodySecondary,
                    )
                    Button(
                        onClick = onDownload,
                        enabled = !activeDownload.isInProgress,
                        shape = CircleShape,
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = colors.accentFill,
                                contentColor = colors.onAccent,
                            ),
                        modifier = actionSize.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.files_download))
                    }
                }
                else -> {
                    Button(
                        onClick = onDownload,
                        enabled = !activeDownload.isInProgress,
                        shape = CircleShape,
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = colors.accentFill,
                                contentColor = colors.onAccent,
                            ),
                        modifier = actionSize.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.files_download))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/**
 * The metadata block of the file action sheet (`D-05`).
 *
 * Everything shown here comes from the listing entry, so opening the sheet never triggers another
 * request. The location row only appears when the server supplied a parent id.
 */
@Composable
private fun FileDetails(entry: DriveEntry) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val rows = buildList {
        val kindLabel =
            when (entry.kind) {
                DriveEntryKind.Folder -> stringResource(R.string.files_folder_kind)
                DriveEntryKind.File -> stringResource(R.string.files_file_kind)
            }
        add(stringResource(R.string.files_detail_kind) to kindLabel)
        if (entry.kind == DriveEntryKind.File) {
            entry.sizeBytes?.let { bytes ->
                add(stringResource(R.string.files_detail_size) to formatSizeDetail(bytes))
            }
        }
        val mimeValue =
            entry.mimeType?.takeIf { it.isNotBlank() }?.isolatedUrl(isRtl)
                ?: stringResource(R.string.files_detail_mime_unknown)
        add(stringResource(R.string.files_detail_mime) to mimeValue)
        add(
            stringResource(R.string.files_detail_encryption) to
                stringResource(
                    if (entry.encrypted) R.string.files_detail_encrypted_yes
                    else R.string.files_detail_encrypted_no,
                ),
        )
        formatDate(entry.modifiedAtEpochMs)?.let { modified ->
            add(stringResource(R.string.files_detail_modified) to modified)
        }
        entry.parentId
            ?.takeIf { it.isNotBlank() }
            ?.let { location ->
                add(stringResource(R.string.files_detail_location) to location.isolatedUrl(isRtl))
            }
    }

    OledGroupedCard(containerColor = TeldriveTheme.colors.surfaceGrouped) {
        rows.forEachIndexed { index, (label, value) ->
            DetailItem(label = label, value = value)
            if (index < rows.lastIndex) {
                OledInsetDivider(startIndent = 16.dp)
            }
        }
    }
}

@Composable
private fun DetailItem(label: String, value: String) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    val isLargeFontScale = LocalConfiguration.current.fontScale >= 1.3f
    if (isLargeFontScale) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = label, color = colors.textSecondary, style = type.bodySecondary)
            Text(
                text = value,
                color = colors.textPrimary,
                style = type.bodySecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = colors.textSecondary,
                style = type.bodySecondary,
            )
            Text(
                text = value,
                color = colors.textPrimary,
                style = type.bodySecondary,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun rememberTransientNotice(): Pair<String?, (String) -> Unit> {
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var nonce by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(nonce) {
        if (message != null) {
            delay(4_000)
            message = null
        }
    }
    return message to
        { text ->
            message = text
            nonce += 1
        }
}

private enum class EndpointKind {
    Lan,
    Https,
    Http,
}

private data class ParsedEndpoint(
    val kind: EndpointKind,
    val host: String,
)

private fun parseServerEndpoint(serverBaseUrl: String): ParsedEndpoint {
    val uri = runCatching { serverBaseUrl.toUri() }.getOrNull()
    val rawHost = uri?.host
    val hostDisplay =
        if (rawHost == null || uri == null) {
            serverBaseUrl
        } else if (uri.port != -1) {
            "$rawHost:${uri.port}"
        } else {
            rawHost
        }
    val kind =
        when {
            rawHost != null && HostClassifier.isLocalHost(rawHost) -> EndpointKind.Lan
            uri?.scheme.equals("https", ignoreCase = true) -> EndpointKind.Https
            else -> EndpointKind.Http
        }
    return ParsedEndpoint(kind = kind, host = hostDisplay)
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
    if (entry.kind != DriveEntryKind.Folder) {
        formatSize(entry.sizeBytes)?.let { parts += it }
    }
    formatDate(entry.modifiedAtEpochMs)?.let { parts += it }
    if (entry.encrypted) parts += stringResource(R.string.files_encrypted_badge)
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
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
    val uri = parseContentUri(file.uri) ?: return false
    val safeMime = resolveSafeMimeType(context, uri, mimeType, file.displayName)
    val intent =
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, safeMime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }
}

private fun shareDownloaded(context: Context, file: DownloadedFile, mimeType: String?): Boolean {
    val uri = parseContentUri(file.uri) ?: return false
    val safeMime = resolveSafeMimeType(context, uri, mimeType, file.displayName)
    val intent =
        Intent(Intent.ACTION_SEND).apply {
            type = safeMime
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, file.displayName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    val chooser =
        Intent.createChooser(intent, null).apply {
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    return try {
        context.startActivity(chooser)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }
}

private fun parseContentUri(rawUri: String): Uri? {
    val uri = runCatching { rawUri.toUri() }.getOrNull() ?: return null
    return uri.takeIf { it.scheme == ContentResolver.SCHEME_CONTENT }
}

private fun resolveSafeMimeType(
    context: Context,
    uri: Uri,
    rawMime: String?,
    displayName: String,
): String {
    val normalizedServer = sanitizeMimeType(rawMime)
    if (normalizedServer != null && normalizedServer != FALLBACK_MIME) return normalizedServer

    val resolverMime =
        sanitizeMimeType(runCatching { context.contentResolver.getType(uri) }.getOrNull())
    if (resolverMime != null && resolverMime != FALLBACK_MIME) return resolverMime

    val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
    val extMime =
        if (ext.isNotEmpty()) {
            sanitizeMimeType(MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext))
        } else {
            null
        }
    return extMime ?: normalizedServer ?: FALLBACK_MIME
}

private fun sanitizeMimeType(raw: String?): String? {
    val candidate = raw?.substringBefore(';')?.trim()?.let(Intent::normalizeMimeType) ?: return null
    if (!MIME_TYPE_REGEX.matches(candidate)) return null
    if (candidate.startsWith("*/") || candidate.endsWith("/*")) return null
    return candidate
}

private const val FALLBACK_MIME = "application/octet-stream"
private val MIME_TYPE_REGEX = Regex("^[a-z0-9!#$&^_.+-]+/[a-z0-9!#$&^_.+-]+$")

private val DownloadUiState?.isInProgress: Boolean
    get() = this is DownloadUiState.Running || this is DownloadUiState.NeedsPermission

/** Visual direction marks inside the sort menu; never exposed without a spoken label. */
private const val SORT_ASCENDING_MARK = "↑"
private const val SORT_DESCENDING_MARK = "↓"

private val IMAGE_EXTENSIONS =
    setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "bmp", "svg")
private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "mov", "webm", "avi", "m4v", "ts")
private val AUDIO_EXTENSIONS = setOf("mp3", "flac", "wav", "m4a", "ogg", "aac", "opus")
private val ARCHIVE_EXTENSIONS = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "zst")
private val DOC_EXTENSIONS =
    setOf("pdf", "doc", "docx", "txt", "md", "rtf", "odt", "xls", "xlsx", "ppt", "pptx", "csv")

private val SORT_FIELDS =
    listOf(
        SortField.Name to R.string.files_sort_name,
        SortField.UpdatedAt to R.string.files_sort_date,
        SortField.Size to R.string.files_sort_size,
    )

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
        FilesScreenContent(
            uiState =
                FilesUiState(
                    entries =
                        listOf(
                            DriveEntry(
                                id = "folder-1",
                                name = "Documents",
                                kind = DriveEntryKind.Folder,
                                modifiedAtEpochMs = 1_780_876_800_000L,
                            ),
                            DriveEntry(
                                id = "file-1",
                                name = "report.pdf",
                                kind = DriveEntryKind.File,
                                sizeBytes = 14_889_779L,
                                mimeType = "application/pdf",
                                modifiedAtEpochMs = 1_780_876_800_000L,
                                encrypted = true,
                            ),
                        ),
                ),
            serverBaseUrl = "http://192.168.10.250:8080",
            transientNotice = null,
            onOpenSettings = {},
            onGoBack = {},
            onSearchChanged = {},
            onSearchScopeChanged = {},
            onSortChanged = { _, _ -> },
            onClearCategories = {},
            onCategoryToggled = {},
            onOpenFolder = {},
            onFileTap = {},
            onDownload = {},
            onCancelDownload = {},
            onOpenDownloaded = { _, _ -> },
            onShareDownloaded = { _, _ -> },
            onRetry = {},
            onRetryLoadMore = {},
            onLoadMore = {},
            onRefresh = {},
        )
    }
}
