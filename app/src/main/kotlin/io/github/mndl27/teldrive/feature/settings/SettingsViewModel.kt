package io.github.mndl27.teldrive.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import io.github.mndl27.teldrive.core.session.SessionManager
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.core.storage.SettingsStore
import io.github.mndl27.teldrive.core.storage.ThemeMode
import io.github.mndl27.teldrive.core.storage.UserSettings
import io.github.mndl27.teldrive.data.model.AuthResult
import io.github.mndl27.teldrive.data.repository.LegacyAuthRepository
import io.github.mndl27.teldrive.data.repository.ModernAuthRepository
import java.io.IOException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal enum class SettingsConfirmationDialog {
    SignOut,
    ResetServer,
    ClearDownloadRecords,
}

internal sealed interface SettingsSessionFeedback {
    data class SessionActive(val accountLabel: String?) : SettingsSessionFeedback

    data object VerifyFailed : SettingsSessionFeedback

    data object StorageFailed : SettingsSessionFeedback
}

internal data class SettingsUiState(
    val isVerifyingSession: Boolean = false,
    val isSigningOut: Boolean = false,
    val activeDialog: SettingsConfirmationDialog? = null,
    val feedback: SettingsSessionFeedback? = null,
) {
    val isBusy: Boolean
        get() = isVerifyingSession || isSigningOut
}

/**
 * State for the Settings screen (D-06/D-08).
 *
 * Exposes the persisted theme preference from [SettingsStore], session verification from the Server
 * hero card, and the active profile actions. Sign-out/reset confirmation semantics match the Files
 * ViewModel: the session snapshot (and its profile generation) is captured at confirm time, server
 * logout is best-effort with an 8-second timeout, local session clearing runs under
 * [NonCancellable] so navigating away cannot leave credentials partially cleared, and an
 * [IOException] surfaces as [SettingsSessionFeedback.StorageFailed].
 */
internal class SettingsViewModel(
    val profile: ServerProfile,
    private val settingsStore: SettingsStore,
    private val modernAuthRepository: ModernAuthRepository,
    private val legacyAuthRepository: LegacyAuthRepository,
    private val sessionManager: SessionManager,
    private val dispatchers: DispatcherProvider,
    private val clearDownloadRecordsAction: () -> Unit,
    private val cancelDownloadsAction: () -> Unit = {},
) : ViewModel() {
    private val state = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = state.asStateFlow()

    private val settingsState = MutableStateFlow(UserSettings())

    /** The persisted theme preference, mirrored from [SettingsStore.settings]. */
    val settings: StateFlow<UserSettings> = settingsState.asStateFlow()

    init {
        viewModelScope.launch(dispatchers.main) {
            try {
                settingsStore.settings.collect { settingsState.value = it }
            } catch (_: IOException) {
                state.update { it.copy(feedback = SettingsSessionFeedback.StorageFailed) }
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch(dispatchers.main) {
            try {
                settingsStore.setThemeMode(mode)
            } catch (_: IOException) {
                state.update { it.copy(feedback = SettingsSessionFeedback.StorageFailed) }
            }
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch(dispatchers.main) {
            try {
                settingsStore.setDynamicColor(enabled)
            } catch (_: IOException) {
                state.update { it.copy(feedback = SettingsSessionFeedback.StorageFailed) }
            }
        }
    }

    fun verifySession() {
        if (state.value.isBusy || state.value.activeDialog != null) return
        val snapshot = sessionManager.requestSnapshot()?.takeIf { it.profile == profile } ?: return
        if (snapshot.credential == null) return
        state.update { it.copy(isVerifyingSession = true, feedback = null) }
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
                        SettingsSessionFeedback.SessionActive(
                            result.value.displayName?.takeIf(String::isNotBlank)
                                ?: result.value.username?.takeIf(String::isNotBlank),
                        )
                    is AuthResult.Failure -> SettingsSessionFeedback.VerifyFailed
                }
            state.update { it.copy(isVerifyingSession = false, feedback = feedback) }
        }
    }

    /** Delegates to the active Files ViewModel via the injected action; never touches files. */
    fun clearDownloadRecords() {
        clearDownloadRecordsAction()
    }

    fun requestDialog(dialog: SettingsConfirmationDialog) {
        if (!state.value.isBusy) state.update { it.copy(activeDialog = dialog) }
    }

    fun dismissDialog() {
        state.update { it.copy(activeDialog = null) }
    }

    fun confirmDialog() {
        val dialog = state.value.activeDialog ?: return
        if (dialog == SettingsConfirmationDialog.ClearDownloadRecords) {
            state.update { it.copy(activeDialog = null) }
            clearDownloadRecords()
            return
        }
        if (state.value.isBusy) return
        val snapshot = sessionManager.requestSnapshot()?.takeIf { it.profile == profile } ?: return
        val credential = snapshot.credential ?: return
        state.update { it.copy(activeDialog = null, isSigningOut = true, feedback = null) }
        // Match Files' sign-out behavior: stop any active transfer before clearing credentials.
        cancelDownloadsAction()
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
                        SettingsConfirmationDialog.SignOut ->
                            sessionManager.signOut(profile.profileId, snapshot.profileGeneration)
                        SettingsConfirmationDialog.ResetServer ->
                            sessionManager.resetServer(
                                profile.profileId,
                                snapshot.profileGeneration,
                            )
                        SettingsConfirmationDialog.ClearDownloadRecords -> Unit
                    }
                } catch (_: IOException) {
                    state.update { it.copy(feedback = SettingsSessionFeedback.StorageFailed) }
                } finally {
                    state.update { it.copy(isSigningOut = false) }
                }
            }
        }
    }
}
