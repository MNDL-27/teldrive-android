package io.github.mndl27.teldrive.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.zxing.WriterException
import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import io.github.mndl27.teldrive.core.session.ActiveRequestSnapshot
import io.github.mndl27.teldrive.core.session.SessionManager
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.core.ui.QrMatrix
import io.github.mndl27.teldrive.core.ui.encodeQrMatrix
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.AuthQrEvent
import io.github.mndl27.teldrive.data.model.AuthResult
import io.github.mndl27.teldrive.data.model.PersonalCredentialType
import io.github.mndl27.teldrive.data.repository.LegacyAuthRepository
import io.github.mndl27.teldrive.data.repository.LegacyQrSessionHandle
import io.github.mndl27.teldrive.data.repository.ModernAuthRepository
import java.io.IOException
import java.net.URI
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class LoginTab {
    Telegram,
    KeyOrToken,
}

internal enum class QrFailureStage {
    Starting,
    WaitingForApproval,
    TwoFactor,
}

internal sealed interface QrLoginUiState {
    data object Idle : QrLoginUiState

    data object Connecting : QrLoginUiState

    data class QrReady(
        val qrUrl: String,
        val matrix: QrMatrix,
        val isScanning: Boolean,
        val missingTelegramClient: Boolean = false,
        val linkCopied: Boolean = false,
    ) : QrLoginUiState

    data class TwoFactor(
        val flowId: String?,
        val password: String = "",
        val isPasswordVisible: Boolean = false,
        val isSubmitting: Boolean = false,
        val inlineError: AuthFailure? = null,
    ) : QrLoginUiState

    data class Failed(
        val failure: AuthFailure,
        val isExpired: Boolean,
        val stage: QrFailureStage,
    ) : QrLoginUiState
}

internal data class PersonalCredentialUiState(
    val type: PersonalCredentialType = PersonalCredentialType.ApiKey,
    val secret: String = "",
    val isSecretVisible: Boolean = false,
    val isVerifying: Boolean = false,
    val inlineError: AuthFailure? = null,
)

internal data class LoginUiState(
    val profile: ServerProfile,
    val showSessionExpiredNotice: Boolean = false,
    val selectedTab: LoginTab = LoginTab.Telegram,
    val qrState: QrLoginUiState = QrLoginUiState.Idle,
    val personalState: PersonalCredentialUiState = PersonalCredentialUiState(),
)

internal class LoginViewModel(
    private val profile: ServerProfile,
    initialSessionExpiredNotice: Boolean,
    private val modernAuthRepository: ModernAuthRepository,
    private val legacyAuthRepository: LegacyAuthRepository,
    private val sessionManager: SessionManager,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {
    private val state = MutableStateFlow(LoginUiState(profile, initialSessionExpiredNotice))
    val uiState = state.asStateFlow()

    private class QrAttempt(val snapshot: ActiveRequestSnapshot, val scope: CoroutineScope) {
        var legacyHandle: LegacyQrSessionHandle? = null
    }

    private var qrAttempt: QrAttempt? = null
    private var personalJob: Job? = null

    init {
        if (initialSessionExpiredNotice) sessionManager.consumeSessionExpiredNotice()
    }

    fun selectTab(tab: LoginTab) {
        val current = state.value
        if (
            profile.apiFamily != ServerApiFamily.Modern ||
                current.selectedTab == tab ||
                current.personalState.isVerifying
        )
            return
        if (tab == LoginTab.KeyOrToken) cancelQrSignIn()
        state.update { it.copy(selectedTab = tab) }
    }

    fun startQrSignIn() {
        val current = state.value
        if (
            current.selectedTab != LoginTab.Telegram ||
                (current.qrState != QrLoginUiState.Idle &&
                    current.qrState !is QrLoginUiState.Failed)
        )
            return
        val snapshot =
            loginSnapshot()
                ?: run {
                    setQr(
                        QrLoginUiState.Failed(
                            AuthFailure.StorageError,
                            false,
                            QrFailureStage.Starting,
                        ),
                    )
                    return
                }
        val attemptScope =
            CoroutineScope(
                viewModelScope.coroutineContext +
                    SupervisorJob(viewModelScope.coroutineContext[Job]) +
                    dispatchers.main,
            )
        val attempt = QrAttempt(snapshot, attemptScope)
        qrAttempt = attempt
        setQr(QrLoginUiState.Connecting)

        when (profile.apiFamily) {
            ServerApiFamily.Modern ->
                attemptScope.launch {
                    when (
                        val result = modernAuthRepository.startQrSession(snapshot.profileGeneration)
                    ) {
                        is AuthResult.Success ->
                            modernAuthRepository
                                .observeQrAuth(result.value, snapshot.profileGeneration)
                                .collect { onQrEvent(attempt, it) }
                        is AuthResult.Failure -> failQr(result.failure)
                    }
                }
            ServerApiFamily.Legacy183 -> {
                attempt.legacyHandle =
                    legacyAuthRepository.startQrSession(attemptScope, snapshot) { event ->
                        withContext(dispatchers.main) { onQrEvent(attempt, event) }
                    }
            }
        }
    }

    private suspend fun onQrEvent(attempt: QrAttempt, event: AuthQrEvent) {
        if (qrAttempt !== attempt) return
        when (event) {
            is AuthQrEvent.QrReady -> {
                val previous = state.value.qrState as? QrLoginUiState.QrReady
                val matrix =
                    if (previous != null && event.qrUrl == previous.qrUrl) previous.matrix
                    else qrMatrix(event.qrUrl)
                if (qrAttempt !== attempt) return
                if (matrix == null) {
                    failQr(AuthFailure.NetworkError)
                } else {
                    val latest = state.value.qrState as? QrLoginUiState.QrReady
                    setQr(
                        QrLoginUiState.QrReady(
                            event.qrUrl,
                            matrix,
                            event.isScanning,
                            missingTelegramClient = latest?.missingTelegramClient == true,
                            linkCopied =
                                latest != null && latest.qrUrl == event.qrUrl && latest.linkCopied,
                        ),
                    )
                }
            }
            is AuthQrEvent.TwoFactorRequired -> setQr(QrLoginUiState.TwoFactor(event.flowId))
            is AuthQrEvent.TwoFactorRejected ->
                updateTwoFactor { it.copy(isSubmitting = false, inlineError = event.failure) }
            is AuthQrEvent.Completed -> {
                val failure = persist(attempt.snapshot, event.credential)
                if (qrAttempt !== attempt) return
                if (failure == null) {
                    cancelActiveQr()
                    state.value = LoginUiState(profile)
                } else failQr(failure)
            }
            is AuthQrEvent.Failed -> failQr(event.failure, event.isExpired)
        }
    }

    private suspend fun qrMatrix(url: String): QrMatrix? {
        if (!isTelegramLoginUrl(url)) return null
        return try {
            encodeQrMatrix(url, dispatchers)
        } catch (_: WriterException) {
            null
        }
    }

    fun onTwoFactorPasswordChanged(password: String) {
        updateTwoFactor {
            if (it.isSubmitting) it else it.copy(password = password, inlineError = null)
        }
    }

    fun toggleTwoFactorPasswordVisibility() {
        updateTwoFactor { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun submitTwoFactorPassword() {
        val form = state.value.qrState as? QrLoginUiState.TwoFactor ?: return
        val attempt = qrAttempt ?: return
        if (form.isSubmitting) return
        if (form.password.isBlank()) {
            setQr(form.copy(inlineError = AuthFailure.BlankInput))
            return
        }
        setQr(form.copy(isSubmitting = true, inlineError = null))
        when (profile.apiFamily) {
            ServerApiFamily.Legacy183 -> {
                val handle = attempt.legacyHandle
                if (handle == null) failQr(AuthFailure.ConnectionLost)
                else handle.submitTwoFactorPassword(form.password)?.let { failQr(it) }
            }
            ServerApiFamily.Modern -> {
                val flowId =
                    form.flowId
                        ?: run {
                            failQr(AuthFailure.NetworkError)
                            return
                        }
                attempt.scope.launch {
                    when (
                        val result =
                            modernAuthRepository.verifyTwoFactorPassword(
                                flowId,
                                form.password,
                                attempt.snapshot.profileGeneration,
                            )
                    ) {
                        is AuthResult.Success ->
                            onQrEvent(attempt, AuthQrEvent.Completed(result.value))
                        is AuthResult.Failure -> {
                            if (qrAttempt !== attempt) return@launch
                            if (result.failure == AuthFailure.InvalidTwoFactorPassword) {
                                updateTwoFactor {
                                    it.copy(isSubmitting = false, inlineError = result.failure)
                                }
                            } else failQr(result.failure)
                        }
                    }
                }
            }
        }
    }

    fun cancelQrSignIn() {
        cancelActiveQr()
        setQr(QrLoginUiState.Idle)
    }

    fun onOpenInTelegramFailed() {
        val current = state.value.qrState as? QrLoginUiState.QrReady ?: return
        setQr(current.copy(missingTelegramClient = true))
    }

    fun onLoginLinkCopied(url: String) {
        val current = state.value.qrState as? QrLoginUiState.QrReady ?: return
        if (current.qrUrl == url) setQr(current.copy(linkCopied = true))
    }

    fun selectPersonalType(type: PersonalCredentialType) {
        state.update {
            val form = it.personalState
            if (form.isVerifying || form.type == type) it
            else
                it.copy(
                    personalState =
                        form.copy(type = type, inlineError = null, isSecretVisible = false),
                )
        }
    }

    fun onPersonalSecretChanged(secret: String) {
        state.update {
            val form = it.personalState
            if (form.isVerifying) it
            else it.copy(personalState = form.copy(secret = secret, inlineError = null))
        }
    }

    fun togglePersonalSecretVisibility() {
        val form = state.value.personalState
        setPersonal(form.copy(isSecretVisible = !form.isSecretVisible))
    }

    fun submitPersonalCredential() {
        val current = state.value
        val form = current.personalState
        if (
            profile.apiFamily != ServerApiFamily.Modern ||
                current.selectedTab != LoginTab.KeyOrToken ||
                form.isVerifying
        )
            return
        if (form.secret.isBlank()) {
            setPersonal(form.copy(inlineError = AuthFailure.BlankInput))
            return
        }
        cancelQrSignIn()
        val snapshot =
            loginSnapshot()
                ?: run {
                    setPersonal(form.copy(inlineError = AuthFailure.StorageError))
                    return
                }
        setPersonal(form.copy(isVerifying = true, inlineError = null))
        personalJob =
            viewModelScope.launch(dispatchers.main) {
                val failure =
                    when (
                        val result =
                            modernAuthRepository.verifyPersonalCredential(
                                form.type,
                                form.secret,
                                snapshot.profileGeneration,
                            )
                    ) {
                        is AuthResult.Success -> persist(snapshot, result.value)
                        is AuthResult.Failure -> result.failure
                    }
                if (failure == null) state.value = LoginUiState(profile)
                else
                    setPersonal(
                        state.value.personalState.copy(isVerifying = false, inlineError = failure),
                    )
            }
    }

    fun leaveForServerSetup() {
        cancelActiveQr()
        personalJob?.cancel()
        personalJob = null
        state.value = LoginUiState(profile)
    }

    private fun loginSnapshot(): ActiveRequestSnapshot? =
        sessionManager.requestSnapshot()?.takeIf { it.profile == profile && it.credential == null }

    private suspend fun persist(
        snapshot: ActiveRequestSnapshot,
        credential: Credential,
    ): AuthFailure? {
        return try {
            if (
                sessionManager.saveCredential(
                    profile.profileId,
                    snapshot.profileGeneration,
                    credential,
                    snapshot.credentialGeneration,
                )
            )
                null
            else AuthFailure.StorageError
        } catch (_: IOException) {
            AuthFailure.StorageError
        }
    }

    private fun failQr(
        failure: AuthFailure,
        isExpired: Boolean = failure == AuthFailure.QrExpired,
    ) {
        val stage =
            when (state.value.qrState) {
                is QrLoginUiState.TwoFactor -> QrFailureStage.TwoFactor
                is QrLoginUiState.QrReady -> QrFailureStage.WaitingForApproval
                else -> QrFailureStage.Starting
            }
        cancelActiveQr()
        setQr(QrLoginUiState.Failed(failure, isExpired, stage))
    }

    private fun cancelActiveQr() {
        val active = qrAttempt
        qrAttempt = null
        active?.scope?.cancel()
    }

    private fun setQr(qr: QrLoginUiState) {
        state.update { it.copy(qrState = qr) }
    }

    private fun setPersonal(form: PersonalCredentialUiState) {
        state.update { it.copy(personalState = form) }
    }

    private fun updateTwoFactor(update: (QrLoginUiState.TwoFactor) -> QrLoginUiState.TwoFactor) {
        val form = state.value.qrState as? QrLoginUiState.TwoFactor ?: return
        setQr(update(form))
    }
}

internal fun isTelegramLoginUrl(url: String): Boolean {
    val uri =
        try {
            URI.create(url)
        } catch (_: IllegalArgumentException) {
            return false
        }
    return uri.scheme.equals("tg", ignoreCase = true) &&
        uri.host.equals("login", ignoreCase = true) &&
        uri.userInfo == null &&
        uri.port == -1 &&
        uri.fragment == null &&
        uri.path.orEmpty().isEmpty() &&
        uri.rawQuery?.split('&')?.any { it.startsWith("token=") && it.length > "token=".length } ==
            true
}
