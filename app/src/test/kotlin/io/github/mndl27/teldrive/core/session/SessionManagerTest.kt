package io.github.mndl27.teldrive.core.session

import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.CredentialStore
import io.github.mndl27.teldrive.core.storage.DEFAULT_PROFILE_ID
import io.github.mndl27.teldrive.core.storage.ProfileStore
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.core.storage.TestAeadProvider
import io.github.mndl27.teldrive.core.storage.testDispatchers
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SessionManagerTest {
    @get:Rule val temporary = TemporaryFolder()
    private val profile = ServerProfile(baseUrl = "https://first.example", updatedAtEpochMs = 10)
    private val key = Credential.ApiKey("fixture")
    private val provider = TestAeadProvider()
    private val profilesFile
        get() = File(temporary.root, "profiles.pb")

    private val credentialsFile
        get() = File(temporary.root, "credentials.pb")

    @Test
    fun derivesAllGateStatesOfflineAcrossRestarts() = runTest {
        withSession { session, _ ->
            assertEquals(SessionState.Loading, session.sessionState.value)
            assertNull(session.requestSnapshot())
            session.await<SessionState.NeedsServerSetup>()
            session.saveProfile(profile)
            assertEquals(SessionState.NeedsAuth(profile), session.await<SessionState.NeedsAuth>())
        }
        withSession { session, _ ->
            assertEquals(SessionState.NeedsAuth(profile), session.await<SessionState.NeedsAuth>())
            assertTrue(
                session.saveCredential(
                    DEFAULT_PROFILE_ID,
                    session.requestSnapshot()!!.profileGeneration,
                    key,
                ),
            )
            assertEquals(
                SessionState.Authenticated(profile, key),
                session.await<SessionState.Authenticated>(),
            )
        }
        withSession { session, _ ->
            assertEquals(
                SessionState.Authenticated(profile, key),
                session.await<SessionState.Authenticated>(),
            )
        }
    }

    @Test
    fun profileCorruptionClearsOrphanedCredentialsBeforePublishingSetup() = runTest {
        withSession { session, _ ->
            session.saveProfile(profile)
            installKey(session)
        }
        profilesFile.writeText("bad JSON")
        withSession { session, credentials ->
            session.await<SessionState.NeedsServerSetup>()
            assertNull(credentials.snapshot.first().credential)
            assertNull(session.requestSnapshot()!!.credential)
        }
    }

    @Test
    fun changingServerClearsCredentialsButMetadataEditsPreserveThem() = runTest {
        withSession { session, _ ->
            session.saveProfile(profile)
            val original = installKey(session)
            val metadata = profile.copy(lastVerifiedVersion = "dev")
            session.saveProfile(metadata)
            assertEquals(key, session.requestSnapshot()!!.credential)
            session.onUnauthorized(original)
            assertEquals(key, session.requestSnapshot()!!.credential)

            val different = metadata.copy(baseUrl = "${profile.baseUrl}/proxy")
            session.saveProfile(different)
            assertEquals(SessionState.NeedsAuth(different), session.await<SessionState.NeedsAuth>())
            assertFalse(session.saveCredential(DEFAULT_PROFILE_ID, original.profileGeneration, key))
        }
    }

    @Test
    fun changingApiFamilyAtSameUrlInvalidatesPreviousSessionAcrossRestarts() = runTest {
        val legacy =
            profile.copy(lastVerifiedVersion = "v1.8.3", apiFamily = ServerApiFamily.Legacy183)
        withSession { session, credentials ->
            session.saveProfile(profile)
            val original = installKey(session)
            session.saveProfile(legacy)

            assertEquals(SessionState.NeedsAuth(legacy), session.await<SessionState.NeedsAuth>())
            assertNull(credentials.snapshot.first().credential)
            assertNotEquals(
                original.profileGeneration,
                session.requestSnapshot()!!.profileGeneration,
            )
            assertFalse(session.saveCredential(DEFAULT_PROFILE_ID, original.profileGeneration, key))
        }
        withSession { session, _ ->
            assertEquals(SessionState.NeedsAuth(legacy), session.await<SessionState.NeedsAuth>())
        }
    }

    @Test
    fun failedProfileWriteLeavesExistingProfileSignedOut() = runTest {
        withSession { session, _ ->
            session.saveProfile(profile)
            installKey(session)
            // A directory at the storage scratch path keeps the existing profile readable.
            assertTrue(File(profilesFile.path + ".tmp").mkdir())
            try {
                session.saveProfile(profile.copy(baseUrl = "https://second.example"))
                fail("The profile write should fail")
            } catch (_: IOException) {
                assertEquals(
                    SessionState.NeedsAuth(profile),
                    session.await<SessionState.NeedsAuth>(),
                )
                assertNull(session.requestSnapshot()!!.credential)
            }
        }
    }

    @Test
    fun staleConcurrent401CannotRemoveIdenticalReinstalledCredential() = runTest {
        withSession { session, _ ->
            session.saveProfile(profile)
            val old = installKey(session)
            val current = installKey(session)
            assertNotEquals(old.credentialGeneration, current.credentialGeneration)
            session.onUnauthorized(old)
            assertEquals(key, session.requestSnapshot()!!.credential)
            val responses = List(2) { async { session.onUnauthorized(current) } }
            responses.forEach { it.await() }
            assertTrue(session.await<SessionState.NeedsAuth>().sessionExpiredNotice)
            session.consumeSessionExpiredNotice()
            assertEquals(
                SessionState.NeedsAuth(profile),
                session.sessionState.first { it == SessionState.NeedsAuth(profile) },
            )
            session.onUnauthorized(current)
            assertEquals(SessionState.NeedsAuth(profile), session.sessionState.value)
        }
    }

    @Test
    fun signOutKeepsProfileAndResetServerReturnsToSetup() = runTest {
        withSession { session, credentials ->
            session.saveProfile(profile)
            installKey(session)
            session.signOut()
            assertEquals(SessionState.NeedsAuth(profile), session.await<SessionState.NeedsAuth>())
            assertNull(credentials.snapshot.first().credential)

            assertTrue(
                session.saveCredential(
                    DEFAULT_PROFILE_ID,
                    session.requestSnapshot()!!.profileGeneration,
                    key,
                ),
            )
            session.await<SessionState.Authenticated>()
            session.resetServer()
            session.await<SessionState.NeedsServerSetup>()
            assertNull(session.requestSnapshot()!!.profile)
            assertNull(credentials.snapshot.first().credential)
        }
        withSession { session, _ -> session.await<SessionState.NeedsServerSetup>() }
    }

    private suspend fun installKey(session: SessionManager): ActiveRequestSnapshot {
        val before = session.requestSnapshot()!!
        assertTrue(session.saveCredential(DEFAULT_PROFILE_ID, before.profileGeneration, key))
        return session.requestSnapshot()!!
    }

    private suspend fun SessionManager.onUnauthorized(snapshot: ActiveRequestSnapshot) =
        onUnauthorized(
            DEFAULT_PROFILE_ID,
            key,
            snapshot.credentialGeneration,
            snapshot.profileGeneration,
        )

    private suspend inline fun <reified T : SessionState> SessionManager.await(): T =
        sessionState.first { it is T } as T

    private suspend fun TestScope.withSession(
        block: suspend (SessionManager, CredentialStore) -> Unit,
    ) {
        val dispatchers = testDispatchers(StandardTestDispatcher(testScheduler))
        val job = SupervisorJob()
        val scope = CoroutineScope(dispatchers.io + job)
        val profiles = ProfileStore.create({ profilesFile }, Json, dispatchers, SupervisorJob(job))
        val credentials = CredentialStore({ credentialsFile }, Json, provider, dispatchers, job)
        val session = SessionManager(profiles, credentials, dispatchers, scope)
        try {
            block(session, credentials)
        } finally {
            job.cancelAndJoin()
        }
    }
}
