package io.github.mndl27.teldrive.feature.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import io.github.mndl27.teldrive.core.network.NormalizationResult
import io.github.mndl27.teldrive.core.network.NormalizedServerUrl
import io.github.mndl27.teldrive.core.network.ServerUrlNormalizer
import io.github.mndl27.teldrive.core.network.UrlValidationError
import io.github.mndl27.teldrive.core.session.SessionManager
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.data.repository.ProbeError
import io.github.mndl27.teldrive.data.repository.ProbeResult
import io.github.mndl27.teldrive.data.repository.ServerHealthRepository
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

internal sealed interface SetupInlineError {
    data class Validation(val error: UrlValidationError) : SetupInlineError

    data class Probe(val error: ProbeError) : SetupInlineError

    data object ProfileSaveFailure : SetupInlineError
}

internal sealed interface PendingDecision {
    data class PublicCleartextConsent(val normalized: NormalizedServerUrl) : PendingDecision

    data class CompatibilityWarning(
        val normalized: NormalizedServerUrl,
        val verifiedVersion: String?,
        val isDegraded: Boolean,
        val isUnknownVersion: Boolean,
    ) : PendingDecision

    data class RedirectPrompt(val suggestedUrl: String) : PendingDecision
}

internal data class ServerSetupUiState(
    val rawInput: String = "",
    val normalizedPreview: String? = null,
    val isEdit: Boolean = false,
    val isProbing: Boolean = false,
    val isSaving: Boolean = false,
    val inlineError: SetupInlineError? = null,
    val pendingDecision: PendingDecision? = null,
) {
    val isConnectEnabled: Boolean
        get() = rawInput.isNotBlank() && !isProbing && !isSaving && pendingDecision == null
}

internal enum class SetupNavigationEvent {
    FirstSetupSaved,
    EditSaved,
}

internal class ServerSetupViewModel(
    initialUrl: String,
    isEdit: Boolean,
    private val serverHealthRepository: ServerHealthRepository,
    private val sessionManager: SessionManager,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {
    private val state =
        MutableStateFlow(
            ServerSetupUiState(
                rawInput = initialUrl,
                normalizedPreview = preview(initialUrl),
                isEdit = isEdit,
            ),
        )
    val uiState = state.asStateFlow()

    // Keep a completed save available while the destination's collector is being recreated.
    private val events = Channel<SetupNavigationEvent>(Channel.BUFFERED)
    val navigationEvents = events.receiveAsFlow()
    private var activeProbeJob: Job? = null
    private var probeGeneration = 0L
    private var saveCompleted = false

    fun onRawUrlChanged(rawInput: String) {
        val current = state.value
        if (current.isSaving || saveCompleted || rawInput == current.rawInput) return
        cancelActiveProbe()
        state.value =
            current.copy(
                rawInput = rawInput,
                normalizedPreview = preview(rawInput),
                isProbing = false,
                inlineError = null,
                pendingDecision = null,
            )
    }

    fun cancelProbe() {
        val current = state.value
        if (!current.isProbing) return
        cancelActiveProbe()
        state.value = current.copy(isProbing = false)
    }

    fun submit() {
        val current = state.value
        if (
            current.isProbing ||
                current.isSaving ||
                current.pendingDecision != null ||
                saveCompleted
        )
            return
        when (val result = ServerUrlNormalizer.normalize(current.rawInput)) {
            is NormalizationResult.Invalid ->
                state.value = current.copy(inlineError = SetupInlineError.Validation(result.error))
            is NormalizationResult.Valid -> {
                val normalized = result.normalized
                if (normalized.requiresCleartextConsent) {
                    state.value =
                        current.copy(
                            inlineError = null,
                            pendingDecision = PendingDecision.PublicCleartextConsent(normalized),
                        )
                } else {
                    probe(normalized)
                }
            }
        }
    }

    fun confirmDecision() {
        val decision = state.value.pendingDecision ?: return
        state.value = state.value.copy(pendingDecision = null)
        when (decision) {
            is PendingDecision.PublicCleartextConsent -> probe(decision.normalized)
            is PendingDecision.CompatibilityWarning -> {
                state.value = state.value.copy(isSaving = true)
                viewModelScope.launch(dispatchers.main) {
                    save(decision.normalized, decision.verifiedVersion, ServerApiFamily.Modern)
                }
            }
            is PendingDecision.RedirectPrompt -> {
                onRawUrlChanged(decision.suggestedUrl)
                submit()
            }
        }
    }

    private fun probe(normalized: NormalizedServerUrl) {
        val generation = ++probeGeneration
        state.value = state.value.copy(isProbing = true, inlineError = null)
        activeProbeJob =
            viewModelScope.launch(dispatchers.main) {
                val result =
                    serverHealthRepository.probe(
                        normalized,
                        allowCleartext = normalized.requiresCleartextConsent,
                    )
                if (generation != probeGeneration) return@launch
                val current = state.value.copy(isProbing = false)
                when (result) {
                    is ProbeResult.Ok -> {
                        state.value = current.copy(isSaving = true)
                        save(normalized, result.version, result.apiFamily)
                    }
                    is ProbeResult.Warning -> {
                        state.value =
                            current.copy(
                                pendingDecision =
                                    PendingDecision.CompatibilityWarning(
                                        normalized,
                                        result.version,
                                        result.isDegraded,
                                        result.isUnknownVersion,
                                    ),
                            )
                    }
                    is ProbeResult.RedirectSuggested -> {
                        state.value =
                            current.copy(
                                pendingDecision =
                                    PendingDecision.RedirectPrompt(result.canonicalBaseUrl),
                            )
                    }
                    is ProbeResult.Error ->
                        state.value =
                            current.copy(inlineError = SetupInlineError.Probe(result.error))
                }
            }
    }

    private suspend fun save(
        normalized: NormalizedServerUrl,
        version: String?,
        apiFamily: ServerApiFamily,
    ) {
        try {
            sessionManager.saveProfile(
                ServerProfile(
                    baseUrl = normalized.baseUrl,
                    allowCleartext = normalized.requiresCleartextConsent,
                    lastVerifiedVersion = version,
                    updatedAtEpochMs = System.currentTimeMillis(),
                    apiFamily = apiFamily,
                ),
            )
            saveCompleted = true
            val event =
                if (state.value.isEdit) SetupNavigationEvent.EditSaved
                else SetupNavigationEvent.FirstSetupSaved
            events.trySend(event)
        } catch (_: IOException) {
            state.value =
                state.value.copy(
                    isSaving = false,
                    inlineError = SetupInlineError.ProfileSaveFailure,
                )
        }
    }

    private fun cancelActiveProbe() {
        probeGeneration++
        activeProbeJob?.cancel()
        activeProbeJob = null
    }

    private fun preview(raw: String): String? =
        (ServerUrlNormalizer.normalize(raw) as? NormalizationResult.Valid)
            ?.normalized
            ?.takeIf { it.wasNormalized }
            ?.baseUrl
}
