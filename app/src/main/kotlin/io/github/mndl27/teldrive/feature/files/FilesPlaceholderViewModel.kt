package io.github.mndl27.teldrive.feature.files

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import io.github.mndl27.teldrive.core.session.SessionManager
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.data.model.AuthResult
import io.github.mndl27.teldrive.data.repository.LegacyAuthRepository
import io.github.mndl27.teldrive.data.repository.ModernAuthRepository
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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

internal data class FilesPlaceholderUiState(
    val isCheckingSession: Boolean = false,
    val isSigningOut: Boolean = false,
    val activeDialog: FilesConfirmationDialog? = null,
    val feedback: FilesSessionFeedback? = null,
) {
    val isBusy: Boolean
        get() = isCheckingSession || isSigningOut
}

internal class FilesPlaceholderViewModel(
    private val profile: ServerProfile,
    private val modernAuthRepository: ModernAuthRepository,
    private val legacyAuthRepository: LegacyAuthRepository,
    private val sessionManager: SessionManager,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {
    private val state = MutableStateFlow(FilesPlaceholderUiState())
    val uiState = state.asStateFlow()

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
        state.update { it.copy(activeDialog = null, isSigningOut = true, feedback = null) }
        viewModelScope.launch(dispatchers.main) {
            try {
                withTimeoutOrNull(8_000) {
                    when (profile.apiFamily) {
                        ServerApiFamily.Modern ->
                            modernAuthRepository.bestEffortLogout(
                                credential,
                                snapshot.profileGeneration,
                            )
                        ServerApiFamily.Legacy183 -> legacyAuthRepository.bestEffortLogout(snapshot)
                    }
                }
                when (dialog) {
                    FilesConfirmationDialog.SignOut ->
                        sessionManager.signOut(profile.profileId, snapshot.profileGeneration)
                    FilesConfirmationDialog.ResetServer ->
                        sessionManager.resetServer(profile.profileId, snapshot.profileGeneration)
                }
            } catch (_: IOException) {
                state.update { it.copy(feedback = FilesSessionFeedback.StorageFailed) }
            } finally {
                state.update { it.copy(isSigningOut = false) }
            }
        }
    }
}
