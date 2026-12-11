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
import io.github.mndl27.teldrive.data.repository.LegacyPhoneSessionHandle
import io.github.mndl27.teldrive.data.repository.LegacyQrSessionHandle
import io.github.mndl27.teldrive.data.repository.ModernAuthRepository
import io.github.mndl27.teldrive.data.repository.ModernPhoneVerifyStep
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
    PhoneCode,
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

internal sealed interface PhoneLoginUiState {
    data class EnterPhone(
        val number: String = "",
        val inlineError: AuthFailure? = null,
        val isSending: Boolean = false,
    ) : PhoneLoginUiState

    data class EnterCode(
        val phoneNumber: String,
        val phoneCodeHash: String? = null,
        val code: String = "",
        val inlineError: AuthFailure? = null,
        val isSubmitting: Boolean = false,
    ) : PhoneLoginUiState

    data class PasswordRequired(
        val password: String = "",
        val isPasswordVisible: Boolean = false,
        val isSubmitting: Boolean = false,
        val inlineError: AuthFailure? = null,
    ) : PhoneLoginUiState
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
    val phoneState: PhoneLoginUiState = PhoneLoginUiState.EnterPhone(),
    val personalState: PersonalCredentialUiState = PersonalCredentialUiState(),
)

internal class LoginViewModel(
    private val profile: ServerProfile,
    initialSessionExpiredNotice: Boolean,
    private val modernAuthRepository: ModernAuthRepository,
    private val legacyAuthRepository: LegacyAuthRepository,
    private val sessionManager: SessionManager,
    private val dispatchers: DispatcherProvider,
    private val keepAwake: (Boolean) -> Unit = {},
) : ViewModel() {
    private val state = MutableStateFlow(LoginUiState(profile, initialSessionExpiredNotice))
    val uiState = state.asStateFlow()

    private class QrAttempt(val snapshot: ActiveRequestSnapshot, val scope: CoroutineScope) {
        var legacyHandle: LegacyQrSessionHandle? = null
    }

    private var qrAttempt: QrAttempt? = null

    private class PhoneAttempt(val snapshot: ActiveRequestSnapshot, val scope: CoroutineScope) {
        var legacyHandle: LegacyPhoneSessionHandle? = null
        var phoneNumber: String = ""
        var flowId: String? = null
    }

    private var phoneAttempt: PhoneAttempt? = null
    private var personalJob: Job? = null

    init {
        if (initialSessionExpiredNotice) sessionManager.consumeSessionExpiredNotice()
    }

    override fun onCleared() {
        keepAwake(false)
        super.onCleared()
    }

    fun selectTab(tab: LoginTab) {
        val current = state.value
        if (profile.apiFamily != ServerApiFamily.Modern && tab == LoginTab.KeyOrToken) return
        if (current.selectedTab == tab || current.personalState.isVerifying) return
        if (tab != LoginTab.Telegram) cancelQrSignIn()
        if (tab != LoginTab.PhoneCode) {
            val number = phoneNumberFrom(current.phoneState)
            cancelActivePhone()
            setPhone(PhoneLoginUiState.EnterPhone(number = number))
        }
        state.update { it.copy(selectedTab = tab) }
    }

    private fun phoneNumberFrom(phoneState: PhoneLoginUiState): String =
        when (phoneState) {
            is PhoneLoginUiState.EnterPhone -> phoneState.number
            is PhoneLoginUiState.EnterCode -> phoneState.phoneNumber
            is PhoneLoginUiState.PasswordRequired -> phoneAttempt?.phoneNumber.orEmpty()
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
        keepAwake(true)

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
            is AuthQrEvent.PhoneCodeSent,
            is AuthQrEvent.PhoneCodeRejected -> Unit // phone mode only; handled by onPhoneEvent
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

    fun onPhoneNumberChanged(number: String) {
        val form = state.value.phoneState as? PhoneLoginUiState.EnterPhone ?: return
        if (!form.isSending) setPhone(form.copy(number = number, inlineError = null))
    }

    fun submitPhoneNumber() {
        val current = state.value
        val form = current.phoneState as? PhoneLoginUiState.EnterPhone ?: return
        if (form.isSending || current.selectedTab != LoginTab.PhoneCode) return
        val normalized = normalizePhoneNumber(form.number)
        if (!isValidPhoneNumber(normalized)) {
            setPhone(form.copy(inlineError = AuthFailure.InvalidCredential))
            return
        }
        val snapshot =
            loginSnapshot()
                ?: run {
                    setPhone(form.copy(inlineError = AuthFailure.StorageError))
                    return
                }
        setPhone(
            PhoneLoginUiState.EnterPhone(
                number = normalized,
                inlineError = null,
                isSending = true,
            ),
        )
        requestPhoneCode(snapshot, normalized)
    }

    fun onPhoneCodeChanged(code: String) {
        val form = state.value.phoneState as? PhoneLoginUiState.EnterCode ?: return
        if (!form.isSubmitting) {
            setPhone(
                form.copy(
                    code = code.filter { it.isDigit() }.take(MAX_PHONE_CODE_LENGTH),
                    inlineError = null,
                ),
            )
        }
    }

    fun submitPhoneCode() {
        val form = state.value.phoneState as? PhoneLoginUiState.EnterCode ?: return
        if (form.isSubmitting) return
        if (form.code.isBlank()) {
            setPhone(form.copy(inlineError = AuthFailure.BlankInput))
            return
        }
        val attempt = phoneAttempt ?: return
        setPhone(form.copy(isSubmitting = true, inlineError = null))
        when (profile.apiFamily) {
            ServerApiFamily.Legacy183 -> {
                val handle = attempt.legacyHandle
                val hash = form.phoneCodeHash
                if (handle == null || hash == null) {
                    setPhone(
                        form.copy(isSubmitting = false, inlineError = AuthFailure.ConnectionLost),
                    )
                    return
                }
                handle.submitLoginCode(form.phoneNumber, form.code, hash)?.let { failure ->
                    setPhone(form.copy(isSubmitting = false, inlineError = failure))
                }
            }
            ServerApiFamily.Modern -> {
                val flowId = attempt.flowId
                if (flowId == null) {
                    setPhone(
                        form.copy(isSubmitting = false, inlineError = AuthFailure.NetworkError),
                    )
                    return
                }
                attempt.scope.launch {
                    val step =
                        modernAuthRepository.verifyPhoneCodeStep(
                            flowId,
                            form.code,
                            attempt.snapshot.profileGeneration,
                        )
                    if (phoneAttempt !== attempt) return@launch
                    when (step) {
                        is ModernPhoneVerifyStep.Completed ->
                            onPhoneEvent(attempt, AuthQrEvent.Completed(step.credential))
                        is ModernPhoneVerifyStep.PasswordRequired -> {
                            attempt.flowId = step.flowId
                            setPhone(PhoneLoginUiState.PasswordRequired())
                        }
                        ModernPhoneVerifyStep.CodeRejected ->
                            setPhone(
                                form.copy(
                                    code = "",
                                    isSubmitting = false,
                                    inlineError = AuthFailure.InvalidCredential,
                                ),
                            )
                        ModernPhoneVerifyStep.Expired -> expirePhoneCode(attempt)
                        is ModernPhoneVerifyStep.Failed ->
                            setPhone(form.copy(isSubmitting = false, inlineError = step.failure))
                    }
                }
            }
        }
    }

    fun resendPhoneCode() {
        val form = state.value.phoneState as? PhoneLoginUiState.EnterCode ?: return
        if (form.isSubmitting) return
        val number = form.phoneNumber
        val snapshot =
            loginSnapshot()
                ?: run {
                    setPhone(form.copy(inlineError = AuthFailure.StorageError))
                    return
                }
        cancelActivePhone()
        setPhone(PhoneLoginUiState.EnterPhone(number = number, isSending = true))
        requestPhoneCode(snapshot, number)
    }

    fun useDifferentPhoneNumber() {
        val number = phoneNumberFrom(state.value.phoneState)
        cancelActivePhone()
        setPhone(PhoneLoginUiState.EnterPhone(number = number))
    }

    fun onPhonePasswordChanged(password: String) {
        val form = state.value.phoneState as? PhoneLoginUiState.PasswordRequired ?: return
        if (!form.isSubmitting) setPhone(form.copy(password = password, inlineError = null))
    }

    fun togglePhonePasswordVisibility() {
        val form = state.value.phoneState as? PhoneLoginUiState.PasswordRequired ?: return
        setPhone(form.copy(isPasswordVisible = !form.isPasswordVisible))
    }

    fun submitPhonePassword() {
        val form = state.value.phoneState as? PhoneLoginUiState.PasswordRequired ?: return
        if (form.isSubmitting) return
        if (form.password.isBlank()) {
            setPhone(form.copy(inlineError = AuthFailure.BlankInput))
            return
        }
        val attempt = phoneAttempt ?: return
        setPhone(form.copy(isSubmitting = true, inlineError = null))
        when (profile.apiFamily) {
            ServerApiFamily.Legacy183 -> {
                val handle = attempt.legacyHandle
                if (handle == null) {
                    setPhone(
                        form.copy(isSubmitting = false, inlineError = AuthFailure.ConnectionLost),
                    )
                    return
                }
                handle.submitTwoFactorPassword(form.password)?.let { failure ->
                    setPhone(form.copy(isSubmitting = false, inlineError = failure))
                }
            }
            ServerApiFamily.Modern -> {
                val flowId = attempt.flowId
                if (flowId == null) {
                    setPhone(
                        form.copy(isSubmitting = false, inlineError = AuthFailure.NetworkError),
                    )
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
                            onPhoneEvent(attempt, AuthQrEvent.Completed(result.value))
                        is AuthResult.Failure -> {
                            if (phoneAttempt !== attempt) return@launch
                            if (result.failure == AuthFailure.QrExpired) expirePhoneCode(attempt)
                            else
                                setPhone(
                                    form.copy(
                                        isSubmitting = false,
                                        inlineError = result.failure,
                                    ),
                                )
                        }
                    }
                }
            }
        }
    }

    private fun requestPhoneCode(snapshot: ActiveRequestSnapshot, phoneNumber: String) {
        cancelActivePhone()
        val attemptScope =
            CoroutineScope(
                viewModelScope.coroutineContext +
                    SupervisorJob(viewModelScope.coroutineContext[Job]) +
                    dispatchers.main,
            )
        val attempt = PhoneAttempt(snapshot, attemptScope)
        attempt.phoneNumber = phoneNumber
        phoneAttempt = attempt
        keepAwake(true)
        when (profile.apiFamily) {
            ServerApiFamily.Legacy183 -> {
                val handle =
                    legacyAuthRepository.startPhoneSession(
                        attemptScope,
                        snapshot,
                        phoneNumber,
                    ) { event ->
                        withContext(dispatchers.main) { onPhoneEvent(attempt, event) }
                    }
                attempt.legacyHandle = handle
            }
            ServerApiFamily.Modern -> {
                attemptScope.launch {
                    when (
                        val result =
                            modernAuthRepository.startPhoneSession(
                                phoneNumber,
                                snapshot.profileGeneration,
                            )
                    ) {
                        is AuthResult.Success -> {
                            if (phoneAttempt !== attempt) return@launch
                            attempt.flowId = result.value.flowId
                            setPhone(
                                PhoneLoginUiState.EnterCode(
                                    phoneNumber = phoneNumber,
                                    phoneCodeHash = null,
                                ),
                            )
                        }
                        is AuthResult.Failure -> {
                            if (phoneAttempt === attempt) {
                                setPhone(
                                    PhoneLoginUiState.EnterPhone(
                                        number = phoneNumber,
                                        inlineError = result.failure,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private suspend fun onPhoneEvent(attempt: PhoneAttempt, event: AuthQrEvent) {
        if (phoneAttempt !== attempt) return
        when (event) {
            is AuthQrEvent.PhoneCodeSent ->
                setPhone(
                    PhoneLoginUiState.EnterCode(
                        phoneNumber = attempt.phoneNumber,
                        phoneCodeHash = event.phoneCodeHash,
                    ),
                )
            is AuthQrEvent.PhoneCodeRejected -> {
                val form = state.value.phoneState as? PhoneLoginUiState.EnterCode
                if (form != null) {
                    setPhone(
                        form.copy(
                            code = "",
                            isSubmitting = false,
                            inlineError = AuthFailure.InvalidCredential,
                        ),
                    )
                }
            }
            is AuthQrEvent.TwoFactorRequired -> setPhone(PhoneLoginUiState.PasswordRequired())
            is AuthQrEvent.TwoFactorRejected -> {
                val form = state.value.phoneState as? PhoneLoginUiState.PasswordRequired
                if (form != null) {
                    setPhone(form.copy(isSubmitting = false, inlineError = event.failure))
                }
            }
            is AuthQrEvent.Completed -> {
                val failure = persist(attempt.snapshot, event.credential)
                if (phoneAttempt !== attempt) return
                if (failure == null) {
                    cancelActivePhone()
                    state.value = LoginUiState(profile, selectedTab = LoginTab.PhoneCode)
                } else {
                    failPhoneEvent(attempt, failure, isExpired = false)
                }
            }
            is AuthQrEvent.Failed -> failPhoneEvent(attempt, event.failure, event.isExpired)
            is AuthQrEvent.QrReady -> Unit // not expected in phone mode
        }
    }

    private fun failPhoneEvent(attempt: PhoneAttempt, failure: AuthFailure, isExpired: Boolean) {
        if (phoneAttempt !== attempt) return
        if (isExpired || failure == AuthFailure.QrExpired) {
            expirePhoneCode(attempt)
            return
        }
        when (val current = state.value.phoneState) {
            is PhoneLoginUiState.EnterCode ->
                setPhone(current.copy(isSubmitting = false, inlineError = failure))
            is PhoneLoginUiState.PasswordRequired ->
                setPhone(current.copy(isSubmitting = false, inlineError = failure))
            is PhoneLoginUiState.EnterPhone ->
                setPhone(current.copy(isSending = false, inlineError = failure))
        }
    }

    private fun expirePhoneCode(attempt: PhoneAttempt) {
        if (phoneAttempt !== attempt) return
        val number = attempt.phoneNumber
        cancelActivePhone()
        setPhone(
            PhoneLoginUiState.EnterPhone(
                number = number,
                inlineError = AuthFailure.QrExpired,
            ),
        )
    }

    private fun cancelActivePhone() {
        val active = phoneAttempt
        phoneAttempt = null
        active?.legacyHandle?.close()
        active?.scope?.cancel()
        keepAwake(false)
    }

    private fun setPhone(phoneState: PhoneLoginUiState) {
        state.update { it.copy(phoneState = phoneState) }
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
        cancelActivePhone()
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
        cancelActivePhone()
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
        keepAwake(false)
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

private const val MAX_PHONE_CODE_LENGTH = 8

internal fun normalizePhoneNumber(raw: String): String = raw.filterNot {
    it == ' ' || it == '-' || it == '(' || it == ')'
}

internal fun isValidPhoneNumber(normalized: String): Boolean =
    Regex("^\\+[1-9][0-9]{7,14}$").matches(normalized)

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
