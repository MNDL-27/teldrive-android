package io.github.mndl27.teldrive.feature.files

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import io.github.mndl27.teldrive.core.session.SessionManager
import io.github.mndl27.teldrive.core.storage.DownloadedFile
import io.github.mndl27.teldrive.core.storage.DownloadsWriter
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.data.download.StreamDownloader
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.AuthResult
import io.github.mndl27.teldrive.data.model.DriveCategory
import io.github.mndl27.teldrive.data.model.DriveEntry
import io.github.mndl27.teldrive.data.model.DriveEntryKind
import io.github.mndl27.teldrive.data.model.FilePage
import io.github.mndl27.teldrive.data.model.FolderQuery
import io.github.mndl27.teldrive.data.model.SearchScope
import io.github.mndl27.teldrive.data.model.SortField
import io.github.mndl27.teldrive.data.repository.FileRepository
import io.github.mndl27.teldrive.data.repository.LegacyAuthRepository
import io.github.mndl27.teldrive.data.repository.LegacyFileRepository
import io.github.mndl27.teldrive.data.repository.ModernAuthRepository
import io.github.mndl27.teldrive.data.repository.ModernFileRepository
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal enum class FilesConfirmationDialog {
    SignOut,
    ResetServer,
}

internal sealed interface FilesSessionFeedback {
    data class Active(val accountLabel: String?) : FilesSessionFeedback

    data object VerifyFailed : FilesSessionFeedback

    data object StorageFailed : FilesSessionFeedback
}

/** One stop in the breadcrumb stack; the root sentinel has `id == null`. */
internal data class FolderRef(
    val id: String?,
    val name: String,
)

internal sealed interface DownloadUiState {
    val entryId: String

    data class Running(
        override val entryId: String,
        val bytesCopied: Long,
        val totalBytes: Long?,
        val bytesPerSecond: Long? = null,
    ) : DownloadUiState

    data class NeedsPermission(
        val entry: DriveEntry,
    ) : DownloadUiState {
        override val entryId: String
            get() = entry.id
    }

    data class Completed(
        override val entryId: String,
        val file: DownloadedFile,
    ) : DownloadUiState

    data class Failed(
        override val entryId: String,
        val failure: AuthFailure,
    ) : DownloadUiState
}

internal data class FilesUiState(
    val breadcrumbs: List<FolderRef> = listOf(FolderRef(id = null, name = "")),
    val entries: List<DriveEntry> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
    val loadFailure: AuthFailure? = null,
    val loadMoreFailure: AuthFailure? = null,
    val download: DownloadUiState? = null,
    val isCheckingSession: Boolean = false,
    val isSigningOut: Boolean = false,
    val activeDialog: FilesConfirmationDialog? = null,
    val feedback: FilesSessionFeedback? = null,
    val query: FolderQuery = FolderQuery(),
) {
    val isBusy: Boolean
        get() = isCheckingSession || isSigningOut

    /**
     * True when the listing is narrowed by a search text or by category chips.
     *
     * The screen uses the flag to tell "nothing matches your filter" apart from "this folder is
     * empty" (`D-03`).
     */
    val hasActiveQuery: Boolean
        get() = query.search.isNotBlank() || query.categories.isNotEmpty()
}

internal class FilesViewModel(
    private val profile: ServerProfile,
    modernFileRepository: ModernFileRepository,
    legacyFileRepository: LegacyFileRepository,
    private val writerFactory: (DriveEntry) -> DownloadsWriter,
    private val modernAuthRepository: ModernAuthRepository,
    private val legacyAuthRepository: LegacyAuthRepository,
    private val sessionManager: SessionManager,
    private val dispatchers: DispatcherProvider,
    private val hasLegacyStoragePermission: () -> Boolean = { true },
    private val isLegacyStorageDevice: () -> Boolean = { Build.VERSION.SDK_INT < 29 },
) : ViewModel() {
    private val state = MutableStateFlow(FilesUiState())
    val uiState = state.asStateFlow()

    private val fileRepository: FileRepository =
        if (profile.apiFamily == ServerApiFamily.Modern) modernFileRepository
        else legacyFileRepository
    private val downloader = StreamDownloader(fileRepository, writerFactory, dispatchers)

    private var started = false
    private var lastFailureWasRefresh = false
    private var nextPageToken: String? = null
    // The Legacy server identifies the root listing's children by this folder id.
    // Learned from unfiltered root entries' parentId so root ThisFolder searches don't use the
    // literal root row's `nil` parent (which returns no matches for real text).
    private var rootFolderId: String? = null
    private var loadGeneration = 0
    private var queryGeneration = 0
    private var downloadJob: Job? = null
    private var searchDebounceJob: Job? = null

    /** Begins browsing (idempotent; the screen calls this once per composition entry). */
    fun start() {
        if (started) return
        started = true
        loadCurrentPage(append = false, isRefresh = false)
    }

    /**
     * Applies a new search text to the current folder listing.
     *
     * The text reaches the state immediately so the field stays responsive, while the request is
     * debounced by [SEARCH_DEBOUNCE_MS]: only the last edit inside the window issues a page-1
     * request, and that request replaces the previous listing instead of extending it (`D-03`).
     */
    fun onSearchChanged(text: String) {
        if (text == state.value.query.search) return
        val generation = ++queryGeneration
        dropInFlightListing()
        nextPageToken = null
        lastFailureWasRefresh = false
        // Reset pagination/error/entries right away so stale results or cursors cannot mix across
        // queries while the debounce timer is pending.
        state.update {
            it.copy(
                query = it.query.copy(search = text),
                entries = emptyList(),
                isLoading = true,
                endReached = false,
                loadFailure = null,
                loadMoreFailure = null,
            )
        }
        searchDebounceJob?.cancel()
        searchDebounceJob =
            viewModelScope.launch(dispatchers.main) {
                delay(SEARCH_DEBOUNCE_MS)
                if (generation != queryGeneration) return@launch
                loadCurrentPage(append = false, isRefresh = false)
            }
    }

    /** Changes whether a non-blank text search covers this folder or the whole drive. */
    fun onSearchScopeChanged(scope: SearchScope) {
        if (state.value.query.search.isBlank()) {
            state.update { it.copy(query = it.query.copy(scope = scope)) }
            return
        }
        applyQueryChange { it.copy(scope = scope) }
    }

    /** Restarts the listing at page 1 with the chosen sort field and direction. */
    fun onSortChanged(field: SortField, ascending: Boolean) {
        applyQueryChange { it.copy(sortField = field, ascending = ascending) }
    }

    /** Adds or removes one category filter and restarts the listing at page 1. */
    fun onCategoryToggled(category: DriveCategory) {
        applyQueryChange { query ->
            val categories = query.categories.toMutableSet()
            if (!categories.add(category)) categories.remove(category)
            query.copy(categories = categories)
        }
    }

    /** Clears all active category filters (`All` pill) and restarts at page 1. */
    fun clearCategories() {
        if (state.value.query.categories.isEmpty()) return
        applyQueryChange { it.copy(categories = emptySet()) }
    }

    /**
     * Applies a query change that restarts the listing at page 1 immediately.
     *
     * A pending search debounce is dropped because the restart already carries the current search
     * text, and the page token is cleared so pagination can never mix two queries.
     */
    private fun applyQueryChange(transform: (FolderQuery) -> FolderQuery) {
        queryGeneration++
        searchDebounceJob?.cancel()
        searchDebounceJob = null
        dropInFlightListing()
        nextPageToken = null
        lastFailureWasRefresh = false
        state.update {
            it.copy(
                query = transform(it.query),
                entries = emptyList(),
                endReached = false,
                loadFailure = null,
                loadMoreFailure = null,
            )
        }
        loadCurrentPage(append = false, isRefresh = false)
    }

    /**
     * Invalidates the in-flight listing so a response for the previous query cannot overwrite the
     * results of the new one (`D-03`).
     */
    private fun dropInFlightListing() {
        loadGeneration++
    }

    /**
     * Clears the search text when the folder changes.
     *
     * A new folder starts with an unfiltered search while the sort and category choices stay in
     * place, so the discovery controls keep their meaning along the browse stack.
     */
    private fun clearSearchText() {
        queryGeneration++
        searchDebounceJob?.cancel()
        searchDebounceJob = null
        dropInFlightListing()
        state.update { it.copy(query = it.query.copy(search = "")) }
    }

    fun openFolder(entry: DriveEntry) {
        if (entry.kind != DriveEntryKind.Folder) return
        clearSearchText()
        state.update {
            it.copy(
                breadcrumbs = it.breadcrumbs + FolderRef(id = entry.id, name = entry.name),
                entries = emptyList(),
                endReached = false,
                loadFailure = null,
                loadMoreFailure = null,
            )
        }
        nextPageToken = null
        loadCurrentPage(append = false, isRefresh = false)
    }

    fun goBack() {
        if (state.value.breadcrumbs.size <= 1) return
        popTo(state.value.breadcrumbs.size - 2)
    }

    fun popTo(index: Int) {
        val current = state.value.breadcrumbs
        if (index < 0 || index >= current.size - 1) return
        clearSearchText()
        state.update {
            it.copy(
                breadcrumbs = current.take(index + 1),
                entries = emptyList(),
                endReached = false,
                loadFailure = null,
                loadMoreFailure = null,
            )
        }
        nextPageToken = null
        loadCurrentPage(append = false, isRefresh = false)
    }

    fun refresh() {
        if (state.value.isRefreshing) return
        // The refresh already carries the current query, so a pending search debounce would only
        // repeat the same request.
        searchDebounceJob?.cancel()
        searchDebounceJob = null
        loadCurrentPage(append = false, isRefresh = true)
    }

    fun loadMore() {
        loadCurrentPage(append = true, isRefresh = false)
    }

    fun retryLoadMore() {
        if (lastFailureWasRefresh) {
            state.update { it.copy(loadMoreFailure = null) }
            refresh()
            return
        }
        if (state.value.loadMoreFailure == null) return
        state.update { it.copy(loadMoreFailure = null) }
        loadCurrentPage(append = true, isRefresh = false)
    }

    fun retry() {
        when {
            state.value.entries.isEmpty() -> loadCurrentPage(append = false, isRefresh = false)
            lastFailureWasRefresh -> refresh()
            else -> retryLoadMore()
        }
    }

    fun download(entry: DriveEntry) {
        val active = state.value.download
        if (active is DownloadUiState.Running || active is DownloadUiState.NeedsPermission) return
        if (isLegacyStorageDevice() && !hasLegacyStoragePermission()) {
            state.update { it.copy(download = DownloadUiState.NeedsPermission(entry)) }
            return
        }
        startDownload(entry)
    }

    fun onStoragePermissionResult(granted: Boolean) {
        val needs = state.value.download as? DownloadUiState.NeedsPermission ?: return
        if (granted) {
            startDownload(needs.entry)
        } else {
            state.update {
                it.copy(
                    download = DownloadUiState.Failed(needs.entry.id, AuthFailure.StorageError),
                )
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        state.update { it.copy(download = null) }
    }

    /**
     * Clears the in-memory download marker of the current folder view (`D-06`).
     *
     * Only the completion state is dropped: a running download keeps going, no file is deleted and
     * the downloads writer is never touched.
     */
    fun clearDownloadRecords() {
        if (state.value.download is DownloadUiState.Running) return
        state.update { it.copy(download = null) }
    }

    private fun startDownload(entry: DriveEntry) {
        val snapshot =
            sessionManager.requestSnapshot()?.takeIf { it.profile == profile }
                ?: run {
                    state.update {
                        it.copy(
                            download = DownloadUiState.Failed(entry.id, AuthFailure.StorageError),
                        )
                    }
                    return
                }
        state.update {
            it.copy(
                download = DownloadUiState.Running(entry.id, 0L, entry.sizeBytes),
            )
        }
        downloadJob =
            viewModelScope.launch(dispatchers.main) {
                val result =
                    downloader.download(entry, snapshot.profileGeneration) { progress ->
                        state.update { current ->
                            val running = current.download as? DownloadUiState.Running
                            if (running != null && running.entryId == entry.id) {
                                current.copy(
                                    download =
                                        DownloadUiState.Running(
                                            entry.id,
                                            progress.bytesCopied,
                                            progress.totalBytes,
                                            progress.bytesPerSecond,
                                        ),
                                )
                            } else {
                                current
                            }
                        }
                    }
                when (result) {
                    is AuthResult.Success ->
                        state.update {
                            it.copy(download = DownloadUiState.Completed(entry.id, result.value))
                        }
                    is AuthResult.Failure ->
                        state.update {
                            it.copy(download = DownloadUiState.Failed(entry.id, result.failure))
                        }
                }
            }
    }

    private fun loadCurrentPage(append: Boolean, isRefresh: Boolean) {
        val current = state.value
        if (append) {
            if (current.isLoading || current.isRefreshing || current.isLoadingMore) return
            if (current.endReached || nextPageToken == null) return
        }
        // Non-append loads always proceed: the generation increment below supersedes
        // any in-flight load, so navigating/refreshing mid-load cannot drop the request.
        val snapshot =
            sessionManager.requestSnapshot()?.takeIf { it.profile == profile }
                ?: run {
                    if (!append) {
                        state.update {
                            it.copy(
                                isLoading = false,
                                isRefreshing = false,
                                isLoadingMore = false,
                                loadFailure = AuthFailure.StorageError,
                            )
                        }
                    } else {
                        state.update {
                            it.copy(
                                isLoadingMore = false,
                                loadMoreFailure = AuthFailure.StorageError,
                            )
                        }
                    }
                    return
                }
        val folderId = current.breadcrumbs.lastOrNull()?.id
        val token = if (append) nextPageToken else null
        val query = current.query
        val needsLegacyRootFolderId =
            profile.apiFamily == ServerApiFamily.Legacy183 &&
                folderId == null &&
                query.scope == SearchScope.ThisFolder &&
                query.search.isNotBlank() &&
                rootFolderId == null
        val effectiveFolderId =
            if (
                profile.apiFamily == ServerApiFamily.Legacy183 &&
                    folderId == null &&
                    query.scope == SearchScope.ThisFolder &&
                    query.search.isNotBlank()
            ) {
                rootFolderId
            } else {
                folderId
            }
        // Only learn rootFolderId from an unfiltered root listing so WholeDrive searches or
        // deep category queries never overwrite it with a nested subfolder's parentId.
        val canLearnRootFolderId =
            folderId == null && query.search.isBlank() && query.categories.isEmpty()
        val generation = ++loadGeneration
        state.update {
            when {
                append -> it.copy(isLoadingMore = true, loadMoreFailure = null)
                isRefresh -> it.copy(isRefreshing = true, loadFailure = null)
                else -> it.copy(isLoading = true, loadFailure = null)
            }
        }
        viewModelScope.launch(dispatchers.main) {
            val requestFolderId =
                if (needsLegacyRootFolderId) {
                    val rootResult =
                        fileRepository.listFolder(
                            folderId = null,
                            pageToken = null,
                            query = FolderQuery(),
                            profileGeneration = snapshot.profileGeneration,
                        )
                    if (generation != loadGeneration) return@launch
                    when (rootResult) {
                        is AuthResult.Success -> {
                            learnRootFolderId(rootResult.value)
                            rootFolderId
                        }
                        is AuthResult.Failure -> {
                            onPageFailed(rootResult.failure, append, isRefresh)
                            return@launch
                        }
                    }
                } else {
                    effectiveFolderId
                }
            val result =
                fileRepository.listFolder(
                    folderId = requestFolderId,
                    pageToken = token,
                    query = query,
                    profileGeneration = snapshot.profileGeneration,
                )
            if (generation != loadGeneration) return@launch
            when (result) {
                is AuthResult.Success -> onPageLoaded(result.value, append, canLearnRootFolderId)
                is AuthResult.Failure -> onPageFailed(result.failure, append, isRefresh)
            }
        }
    }

    private fun onPageLoaded(page: FilePage, append: Boolean, canLearnRootFolderId: Boolean) {
        lastFailureWasRefresh = false
        if (canLearnRootFolderId && state.value.breadcrumbs.size == 1) {
            learnRootFolderId(page)
        }
        nextPageToken = page.nextPageToken
        state.update {
            val merged =
                if (append) (it.entries + page.entries).distinctBy(DriveEntry::id) else page.entries
            it.copy(
                entries = merged,
                isLoading = false,
                isRefreshing = false,
                isLoadingMore = false,
                endReached = page.nextPageToken == null,
                loadFailure = null,
                loadMoreFailure = null,
            )
        }
    }

    private fun learnRootFolderId(page: FilePage) {
        rootFolderId =
            page.entries.firstNotNullOfOrNull { entry ->
                entry.parentId?.takeIf { it.isNotBlank() }
            } ?: rootFolderId
    }

    private fun onPageFailed(failure: AuthFailure, append: Boolean, isRefresh: Boolean) {
        lastFailureWasRefresh = isRefresh && state.value.entries.isNotEmpty()
        state.update {
            val firstPageFailure = !append && (!isRefresh || it.entries.isEmpty())
            it.copy(
                isLoading = false,
                isRefreshing = false,
                isLoadingMore = false,
                loadFailure = if (firstPageFailure) failure else it.loadFailure,
                loadMoreFailure = if (firstPageFailure) it.loadMoreFailure else failure,
            )
        }
    }

    fun verifySession() {
        if (state.value.isBusy || state.value.activeDialog != null) return
        val snapshot = sessionManager.requestSnapshot()?.takeIf { it.profile == profile } ?: return
        if (snapshot.credential == null) return
        state.update { it.copy(isCheckingSession = true, feedback = null) }
        viewModelScope.launch(dispatchers.main) {
            val result =
                when (profile.apiFamily) {
                    ServerApiFamily.Modern ->
                        modernAuthRepository.verifyActiveSession(snapshot.profileGeneration)
                    ServerApiFamily.Legacy183 -> legacyAuthRepository.verifyActiveSession(snapshot)
                }
            val feedback =
                when (result) {
                    is AuthResult.Success ->
                        FilesSessionFeedback.Active(
                            result.value.displayName?.takeIf(String::isNotBlank)
                                ?: result.value.username?.takeIf(String::isNotBlank),
                        )
                    is AuthResult.Failure -> FilesSessionFeedback.VerifyFailed
                }
            state.update { it.copy(isCheckingSession = false, feedback = feedback) }
        }
    }

    fun requestDialog(dialog: FilesConfirmationDialog) {
        if (!state.value.isBusy) state.update { it.copy(activeDialog = dialog) }
    }

    fun dismissDialog() {
        state.update { it.copy(activeDialog = null) }
    }

    fun confirmDialog() {
        val dialog = state.value.activeDialog ?: return
        if (state.value.isBusy) return
        val snapshot = sessionManager.requestSnapshot()?.takeIf { it.profile == profile } ?: return
        val credential = snapshot.credential ?: return
        cancelDownload()
        state.update { it.copy(activeDialog = null, isSigningOut = true, feedback = null) }
        viewModelScope.launch(dispatchers.main) {
            withContext(NonCancellable) {
                try {
                    withTimeoutOrNull(8_000) {
                        when (profile.apiFamily) {
                            ServerApiFamily.Modern ->
                                modernAuthRepository.bestEffortLogout(
                                    credential,
                                    snapshot.profileGeneration,
                                )
                            ServerApiFamily.Legacy183 ->
                                legacyAuthRepository.bestEffortLogout(snapshot)
                        }
                    }
                    when (dialog) {
                        FilesConfirmationDialog.SignOut ->
                            sessionManager.signOut(profile.profileId, snapshot.profileGeneration)
                        FilesConfirmationDialog.ResetServer ->
                            sessionManager.resetServer(
                                profile.profileId,
                                snapshot.profileGeneration,
                            )
                    }
                } catch (_: IOException) {
                    state.update { it.copy(feedback = FilesSessionFeedback.StorageFailed) }
                } finally {
                    state.update { it.copy(isSigningOut = false) }
                }
            }
        }
    }

    override fun onCleared() {
        downloadJob?.cancel()
        downloadJob = null
        searchDebounceJob?.cancel()
        searchDebounceJob = null
        super.onCleared()
    }

    private companion object {
        /** Debounce window for the search field (`D-03`). */
        const val SEARCH_DEBOUNCE_MS = 400L
    }
}
