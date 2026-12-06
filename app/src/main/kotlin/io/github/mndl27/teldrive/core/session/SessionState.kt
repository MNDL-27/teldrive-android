package io.github.mndl27.teldrive.core.session

import androidx.compose.runtime.Immutable
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.ServerProfile

@Immutable
sealed interface SessionState {
    data object Loading : SessionState

    data object NeedsServerSetup : SessionState

    data class NeedsAuth(val profile: ServerProfile, val sessionExpiredNotice: Boolean = false) :
        SessionState

    data class Authenticated(val profile: ServerProfile, val credential: Credential) : SessionState
}

data class ActiveRequestSnapshot(
    val profile: ServerProfile?,
    val profileGeneration: Long,
    val credential: Credential?,
    val credentialGeneration: Long,
)
