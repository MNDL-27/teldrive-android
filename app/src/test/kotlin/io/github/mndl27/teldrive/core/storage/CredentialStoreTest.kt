package io.github.mndl27.teldrive.core.storage

import com.google.crypto.tink.Aead
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CredentialStoreTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun encryptedPayloadRestoresBothCredentialTypesAndScopesClearToProfile() = runTest {
        val dispatchers = testDispatchers(StandardTestDispatcher(testScheduler))
        val file = File(temporary.root, "credentials.pb")
        val aeadProvider = TestAeadProvider()
        val firstJob = SupervisorJob()
        val first = CredentialStore({ file }, Json, aeadProvider, dispatchers, firstJob)
        val token = Credential.TokenPair("fixture-access", "fixture-refresh", 100)
        val key = Credential.ApiKey("fixture-personal-key")
        val generation = first.save(DEFAULT_PROFILE_ID, token)
        val otherGeneration = first.save("other", key)
        firstJob.cancelAndJoin()

        for (secret in listOf(token.accessToken, token.refreshToken!!, key.apiKey)) {
            assertFalse(file.readBytes().decodeToString().contains(secret))
        }
        val secondJob = SupervisorJob()
        val reopened = CredentialStore({ file }, Json, aeadProvider, dispatchers, secondJob)
        try {
            assertEquals(CredentialSnapshot(token, generation), reopened.snapshot.first())
            assertTrue(reopened.clearIfMatches(DEFAULT_PROFILE_ID, token, generation))
            assertFalse(reopened.clearIfMatches(DEFAULT_PROFILE_ID, token, generation))
            assertTrue(reopened.clearIfMatches("other", key, otherGeneration))
            val reinstalled = reopened.save(DEFAULT_PROFILE_ID, token)
            assertTrue(reinstalled > generation)
            assertFalse(reopened.clearIfMatches(DEFAULT_PROFILE_ID, token, generation))
            assertFalse(reopened.clearIfMatches(DEFAULT_PROFILE_ID, key, reinstalled))
            assertEquals(CredentialSnapshot(token, reinstalled), reopened.snapshot.first())
        } finally {
            secondJob.cancelAndJoin()
        }
    }

    @Test
    fun legacySessionCookieRoundTripsEncryptedAndKeepsLegacySerialNameStable() = runTest {
        val dispatchers = testDispatchers(StandardTestDispatcher(testScheduler))
        val file = File(temporary.root, "credentials.pb")
        val aeadProvider = TestAeadProvider()
        val cookie =
            Credential.LegacySessionCookie(
                accessToken = "fixture-legacy-cookie",
                boundOrigin = "https://legacy.example:8443",
            )
        val firstJob = SupervisorJob()
        val first = CredentialStore({ file }, Json, aeadProvider, dispatchers, firstJob)
        val generation = first.save(DEFAULT_PROFILE_ID, cookie)
        firstJob.cancelAndJoin()

        assertFalse(file.readBytes().decodeToString().contains(cookie.accessToken))
        assertEquals("LegacySessionCookie([redacted])", cookie.toString())
        val encoded = Json.encodeToString(Credential.serializer(), cookie)
        assertTrue(encoded, encoded.startsWith("""{"type":"legacy_cookie""""))
        val secondJob = SupervisorJob()
        val reopened = CredentialStore({ file }, Json, aeadProvider, dispatchers, secondJob)
        try {
            assertEquals(CredentialSnapshot(cookie, generation), reopened.snapshot.first())
            assertTrue(reopened.clearIfMatches(DEFAULT_PROFILE_ID, cookie, generation))
            assertFalse(reopened.clearIfMatches(DEFAULT_PROFILE_ID, cookie, generation))
        } finally {
            secondJob.cancelAndJoin()
        }
    }

    @Test
    fun recoversWhenCiphertextIsTamperedOrKeyChangesAndAcceptsFreshCredential() = runTest {
        val dispatchers = testDispatchers(StandardTestDispatcher(testScheduler))
        val credential = Credential.ApiKey("fixture-secret")
        for (wrongKey in listOf(false, true)) {
            val file = File(temporary.root, "credentials-$wrongKey.pb")
            val originalProvider = TestAeadProvider()
            val firstJob = SupervisorJob()
            val first = CredentialStore({ file }, Json, originalProvider, dispatchers, firstJob)
            first.save(DEFAULT_PROFILE_ID, credential)
            firstJob.cancelAndJoin()
            val provider = if (wrongKey) TestAeadProvider() else originalProvider
            if (!wrongKey)
                file.writeBytes(
                    file.readBytes().apply {
                        this[lastIndex] = (this[lastIndex].toInt() xor 1).toByte()
                    },
                )
            val secondJob = SupervisorJob()
            val reopened = CredentialStore({ file }, Json, provider, dispatchers, secondJob)
            try {
                assertNull(reopened.snapshot.first().credential)
                assertNull(reopened.snapshot.first().credential)
                assertEquals(1, provider.resets)
                assertTrue(reopened.save(DEFAULT_PROFILE_ID, credential) > 0)
                assertEquals(credential, reopened.snapshot.first().credential)
            } finally {
                secondJob.cancelAndJoin()
            }
        }
    }

    @Test
    fun unavailableProviderFailsClosedAndBoundsRecovery() = runTest {
        val dispatchers = testDispatchers(StandardTestDispatcher(testScheduler))
        val file = File(temporary.root, "credentials.pb").apply { writeText("unreadable") }
        var resets = 0
        val failing =
            object : AeadProvider {
                override suspend fun getOrCreateAead(): Aead =
                    throw GeneralSecurityException("unavailable")

                override suspend fun reset() {
                    resets++
                    throw GeneralSecurityException("unavailable")
                }
            }
        val store = CredentialStore({ file }, Json, failing, dispatchers)
        assertNull(store.snapshot.first().credential)
        assertNull(store.snapshot.first().credential)
        try {
            store.save(DEFAULT_PROFILE_ID, Credential.ApiKey("unpersisted"))
            fail("Saving without an AEAD succeeded")
        } catch (_: IOException) {
            assertFalse(file.exists())
            assertEquals(1, resets)
        }
    }
}
