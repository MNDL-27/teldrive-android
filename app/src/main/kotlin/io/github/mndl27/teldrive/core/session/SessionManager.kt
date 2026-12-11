package io.github.mndl27.teldrive.core.session

import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.CredentialSnapshot
import io.github.mndl27.teldrive.core.storage.CredentialStore
import io.github.mndl27.teldrive.core.storage.DEFAULT_PROFILE_ID
import io.github.mndl27.teldrive.core.storage.ProfileStore
import io.github.mndl27.teldrive.core.storage.ServerProfile
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class SessionManager(
    private val profileStore: ProfileStore,
    private val credentialStore: CredentialStore,
    private val dispatchers: DispatcherProvider,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.io),
) {
    private data class Projection(
        val request: ActiveRequestSnapshot? = null,
        val notice: Boolean = false,
    ) {
        fun state(): SessionState {
            val snapshot = request ?: return SessionState.Loading
            val profile = snapshot.profile ?: return SessionState.NeedsServerSetup
            val credential = snapshot.credential
            return if (credential == null) SessionState.NeedsAuth(profile, notice)
            else SessionState.Authenticated(profile, credential)
        }
    }

    private val sessionMutex = Mutex()
    private val projection = MutableStateFlow(Projection())
    val sessionState: StateFlow<SessionState> =
        projection.map { it.state() }.stateIn(scope, SharingStarted.Eagerly, SessionState.Loading)

    init {
        scope.launch(dispatchers.io) {
            // Observations wake the reducer. Re-read committed values under the same lock used
            // for mutations so a queued observation cannot combine different server sessions.
            combine(profileStore.snapshot, credentialStore.snapshot) { _, _ -> Unit }
                .collect { sessionMutex.withLock { refresh() } }
        }
    }

    fun requestSnapshot(): ActiveRequestSnapshot? = projection.value.request

    suspend fun saveProfile(profile: ServerProfile) =
        withContext(dispatchers.io) {
            require(profile.profileId == DEFAULT_PROFILE_ID)
            sessionMutex.withLock {
                val existing = profileStore.readSnapshot().profile
                try {
                    if (
                        existing == null ||
                            existing.baseUrl != profile.baseUrl ||
                            existing.apiFamily != profile.apiFamily
                    ) {
                        credentialStore.clear(profile.profileId)
                        consumeSessionExpiredNotice()
                    }
                    profileStore.save(profile)
                    Unit
                } finally {
                    withContext(NonCancellable) { refresh() }
                }
            }
        }

    suspend fun saveCredential(
        profileId: String,
        expectedProfileGeneration: Long,
        credential: Credential,
        expectedCredentialGeneration: Long? = null,
    ): Boolean =
        withContext(dispatchers.io) {
            sessionMutex.withLock {
                val current = profileStore.readSnapshot()
                if (
                    current.profile?.profileId != profileId ||
                        current.generation != expectedProfileGeneration ||
                        (expectedCredentialGeneration != null &&
                            credentialStore.readSnapshot().generation !=
                                expectedCredentialGeneration)
                ) {
                    return@withLock false
                }
                try {
                    credentialStore.save(profileId, credential)
                    consumeSessionExpiredNotice()
                    true
                } finally {
                    withContext(NonCancellable) { refresh() }
                }
            }
        }

    /** Clears the stored credential but keeps the server profile, so the gate asks for sign-in. */
    suspend fun signOut(
        profileId: String = DEFAULT_PROFILE_ID,
        expectedProfileGeneration: Long? = null,
    ) =
        withContext(dispatchers.io) {
            sessionMutex.withLock {
                if (!matchesProfile(profileId, expectedProfileGeneration)) return@withLock
                try {
                    credentialStore.clear(profileId)
                    consumeSessionExpiredNotice()
                } finally {
                    withContext(NonCancellable) { refresh() }
                }
            }
        }

    /** Clears both the credential and the server profile, returning the app to server setup. */
    suspend fun resetServer(
        profileId: String = DEFAULT_PROFILE_ID,
        expectedProfileGeneration: Long? = null,
    ) =
        withContext(dispatchers.io) {
            sessionMutex.withLock {
                if (!matchesProfile(profileId, expectedProfileGeneration)) return@withLock
                try {
                    credentialStore.clear(profileId)
                    profileStore.clear(profileId)
                    consumeSessionExpiredNotice()
                } finally {
                    withContext(NonCancellable) { refresh() }
                }
            }
        }

    suspend fun onUnauthorized(
        profileId: String,
        sentCredential: Credential,
        expectedCredentialGeneration: Long,
        expectedProfileGeneration: Long,
    ) =
        withContext(dispatchers.io) {
            sessionMutex.withLock {
                val current = profileStore.readSnapshot()
                if (
                    current.profile?.profileId == profileId &&
                        current.generation == expectedProfileGeneration
                ) {
                    val cleared =
                        credentialStore.clearIfMatches(
                            profileId,
                            sentCredential,
                            expectedCredentialGeneration,
                        )
                    if (cleared) refresh(expired = true)
                }
            }
        }

    fun consumeSessionExpiredNotice() {
        projection.update { it.copy(notice = false) }
    }

    private suspend fun matchesProfile(profileId: String, expectedGeneration: Long?): Boolean {
        if (expectedGeneration == null) return true
        val current = profileStore.readSnapshot()
        return current.profile?.profileId == profileId && current.generation == expectedGeneration
    }

    private suspend fun refresh(expired: Boolean = false) {
        val profile = profileStore.readSnapshot()
        var credential = credentialStore.readSnapshot()
        if (profile.profile == null && credential.credential != null) {
            try {
                credentialStore.clear()
                credential = credentialStore.readSnapshot()
            } catch (_: IOException) {
                // An unreadable vault may fail to clear. Keep the gate signed out and
                // require a successful clear before any new profile can be activated.
                credential = CredentialSnapshot(null, credential.generation)
            }
        }
        val request =
            ActiveRequestSnapshot(
                profile.profile,
                profile.generation,
                credential.credential,
                credential.generation,
            )
        projection.update {
            Projection(
                request,
                profile.profile != null && credential.credential == null && (expired || it.notice),
            )
        }
    }
}
