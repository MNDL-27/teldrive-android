package io.github.mndl27.teldrive.data.repository

import io.github.mndl27.teldrive.core.network.TokenRefreshResult
import io.github.mndl27.teldrive.core.network.interceptors.networkTestContainer
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.AuthResult
import io.github.mndl27.teldrive.data.model.PersonalCredentialType
import io.github.mndl27.teldrive.data.model.VerifiedSessionUser
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import mockwebserver3.SocketEffect
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.Retrofit

class ModernAuthRepositoryTest {
    @get:Rule val temporary = TemporaryFolder()
    private val container by lazy { networkTestContainer(temporary) }

    @Test
    fun verifiesTheSelectedCredentialHeaderWithoutReplacingStoredCredentials() = runBlocking {
        MockWebServer().use { server ->
            saveServer(server, Credential.TokenPair("stored"))
            val before = container.credentialStore.readSnapshot()
            val repository = repository()

            server.enqueue(MockResponse(body = USER_PROFILE))
            assertEquals(
                AuthResult.Success(Credential.ApiKey("jwt.like.value")),
                repository.verifyPersonalCredential(
                    PersonalCredentialType.ApiKey,
                    " jwt.like.value ",
                ),
            )
            val keyRequest = server.expectRequest("GET", "/Proxy%20Path/api/v1/me")
            assertEquals("jwt.like.value", keyRequest.headers["X-Api-Key"])
            assertNull(keyRequest.headers["Authorization"])
            assertNull(keyRequest.headers["Cookie"])

            server.enqueue(MockResponse(body = USER_PROFILE))
            assertEquals(
                AuthResult.Success(Credential.TokenPair("key-like-value")),
                repository.verifyPersonalCredential(
                    PersonalCredentialType.BearerJwt,
                    " key-like-value ",
                ),
            )
            val bearerRequest = server.expectRequest("GET", "/Proxy%20Path/api/v1/me")
            assertEquals("Bearer key-like-value", bearerRequest.headers["Authorization"])
            assertNull(bearerRequest.headers["X-Api-Key"])
            assertNull(bearerRequest.headers["Cookie"])
            assertEquals(before, container.credentialStore.readSnapshot())
        }
    }

    @Test
    fun rejectsBlankAndInvalidHeaderInputBeforeCreatingAClient() = runBlocking {
        val repository = repository(createAuthenticatedRetrofit = { error("Unexpected client") })
        for (type in PersonalCredentialType.entries) {
            assertEquals(
                AuthResult.Failure(AuthFailure.BlankInput),
                repository.verifyPersonalCredential(type, " \t\n "),
            )
            assertEquals(
                AuthResult.Failure(AuthFailure.InvalidCredential),
                repository.verifyPersonalCredential(type, "bad\r\nsecret"),
            )
        }
    }

    @Test
    fun classifiesPersonalCredentialFailuresWithoutFollowingRedirectsOrClearingSession() =
        runBlocking {
            MockWebServer().use { server ->
                saveServer(server, Credential.ApiKey("stored"))
                val before = container.sessionManager.requestSnapshot()
                val repository = repository()
                val cases =
                    listOf(
                        MockResponse(code = 401) to AuthFailure.InvalidCredential,
                        MockResponse(code = 403) to AuthFailure.InvalidCredential,
                        redirect() to AuthFailure.BlockedRedirect,
                        MockResponse(body = USER_PROFILE.replace("owner", "unknown")) to
                            AuthFailure.NetworkError,
                    )

                for ((response, failure) in cases) {
                    server.enqueue(response)
                    assertEquals(
                        AuthResult.Failure(failure),
                        repository.verifyPersonalCredential(
                            PersonalCredentialType.BearerJwt,
                            "candidate",
                        ),
                    )
                    val request = server.expectRequest("GET", "/Proxy%20Path/api/v1/me")
                    assertEquals("Bearer candidate", request.headers["Authorization"])
                    assertNull(request.headers["X-Api-Key"])
                }
                assertEquals(cases.size, server.requestCount)
                assertEquals(before, container.sessionManager.requestSnapshot())
            }
        }

    @Test
    fun classifiesUntrustedServerCertificate() = runBlocking {
        MockWebServer().use { server ->
            val certificate =
                HeldCertificate.Builder().addSubjectAlternativeName("localhost").build()
            val certificates = HandshakeCertificates.Builder().heldCertificate(certificate).build()
            server.useHttps(certificates.sslSocketFactory())
            saveServer(server)

            val result =
                repository().verifyPersonalCredential(PersonalCredentialType.ApiKey, "candidate")
            assertTrue(
                result is AuthResult.Failure && result.failure is AuthFailure.TlsCertificateError,
            )
        }
    }

    @Test
    fun refreshPostsOnlyTheRefreshTokenToTheExplicitApiSubpath() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val baseUrl = server.url("/Proxy%20Path/").toString()
            server.enqueue(MockResponse(body = TOKEN_PAIR))

            assertEquals(
                TokenRefreshResult.Success(ROTATED_CREDENTIAL),
                repository(
                        createAuthenticatedRetrofit = { error("Refresh must use its own client") },
                    )
                    .refresh(baseUrl, allowCleartext = false, refreshToken = "old-refresh"),
            )
            val request = server.expectRequest("POST", "/Proxy%20Path/api/v1/auth/refresh")
            assertEquals("""{"refreshToken":"old-refresh"}""", request.body?.utf8())
            assertNull(request.headers["Authorization"])
            assertNull(request.headers["X-Api-Key"])
            assertNull(request.headers["Cookie"])
        }
    }

    @Test
    fun classifiesRefreshRejectionsAndFailuresWithoutFollowingRedirects() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val baseUrl = server.url("/").toString()
            val repository = repository()
            val cases =
                listOf(
                    MockResponse(code = 401) to TokenRefreshResult.Rejected,
                    MockResponse(code = 403) to TokenRefreshResult.Rejected,
                    redirect() to TokenRefreshResult.Failed,
                    MockResponse(code = 500) to TokenRefreshResult.Failed,
                    MockResponse(code = 204) to TokenRefreshResult.Failed,
                    MockResponse(body = "not JSON") to TokenRefreshResult.Failed,
                    MockResponse(body = """{"accessToken":"missing-the-rest"}""") to
                        TokenRefreshResult.Failed,
                )

            for ((response, expected) in cases) {
                server.enqueue(response)
                assertEquals(expected, repository.refresh(baseUrl, false, "old-refresh"))
                server.expectRequest("POST", "/api/v1/auth/refresh")
            }
            assertEquals(cases.size, server.requestCount)
        }
    }

    @Test
    fun refusesInvalidAndUnconsentedRemoteRefreshUrlsBeforeCreatingAClient() = runBlocking {
        val repository = repository(createRefreshRetrofit = { error("Unexpected refresh client") })
        for (baseUrl in listOf("http://drive.example.com/prefix", "ftp://localhost", "not a URL")) {
            assertEquals(
                TokenRefreshResult.Failed,
                repository.refresh(baseUrl, false, "old-refresh"),
            )
        }
    }

    @Test
    fun activeSessionUsesStoredCredentialAndLogoutUsesExplicitBearerWithoutClearingIt() =
        runBlocking {
            MockWebServer().use { server ->
                saveServer(server, Credential.TokenPair("stored", "stored-refresh"))
                val before = container.sessionManager.requestSnapshot()
                val repository = repository()
                server.enqueue(MockResponse(body = USER_PROFILE))

                assertEquals(
                    AuthResult.Success(VerifiedSessionUser("Example User", "example")),
                    repository.verifyActiveSession(),
                )
                val verify = server.expectRequest("GET", "/Proxy%20Path/api/v1/me")
                assertEquals("Bearer stored", verify.headers["Authorization"])

                server.enqueue(MockResponse(code = 401, body = "revoked"))
                repository.bestEffortLogout(Credential.TokenPair("logout"))
                val logout = server.expectRequest("POST", "/Proxy%20Path/api/v1/auth/logout")
                assertEquals("Bearer logout", logout.headers["Authorization"])
                assertNull(logout.headers["X-Api-Key"])
                assertNull(logout.headers["Cookie"])

                repository.bestEffortLogout(Credential.ApiKey("skip-logout"))
                assertEquals(2, server.requestCount)
                assertEquals(before, container.sessionManager.requestSnapshot())
            }
        }

    @Test
    fun classifiesDisconnectedRequestsAndKeepsLogoutBestEffort() = runBlocking {
        MockWebServer().use { server ->
            saveServer(server)
            val disconnect =
                MockResponse.Builder().onResponseStart(SocketEffect.CloseSocket()).build()
            val repository = repository()

            server.enqueue(disconnect)
            assertEquals(
                AuthResult.Failure(AuthFailure.NetworkError),
                repository.verifyPersonalCredential(PersonalCredentialType.ApiKey, "candidate"),
            )
            server.expectRequest("GET", "/Proxy%20Path/api/v1/me")

            server.enqueue(disconnect)
            assertEquals(
                TokenRefreshResult.Failed,
                repository.refresh(server.url("/").toString(), false, "old-refresh"),
            )
            server.expectRequest("POST", "/api/v1/auth/refresh")

            server.enqueue(disconnect)
            repository.bestEffortLogout(Credential.TokenPair("logout"))
            server.expectRequest("POST", "/Proxy%20Path/api/v1/auth/logout")
            assertEquals(3, server.requestCount)
        }
    }

    private suspend fun saveServer(server: MockWebServer, credential: Credential? = null) {
        server.start()
        val profile =
            ServerProfile(baseUrl = server.url("/Proxy%20Path").toString(), updatedAtEpochMs = 1)
        val session = container.sessionManager
        session.saveProfile(profile)
        if (credential != null) {
            assertTrue(
                session.saveCredential(
                    profile.profileId,
                    requireNotNull(session.requestSnapshot()).profileGeneration,
                    credential,
                ),
            )
        }
    }

    private fun repository(
        createAuthenticatedRetrofit: () -> Retrofit = container::createAuthenticatedRetrofit,
        createRefreshRetrofit: (String) -> Retrofit = container::createProbeRetrofit,
    ) =
        ModernAuthRepository(
            createAuthenticatedRetrofit,
            createRefreshRetrofit,
            container.json,
            container.dispatchers,
            clockMillis = { NOW },
        )

    private fun MockWebServer.expectRequest(method: String, path: String): RecordedRequest {
        val request = requireNotNull(takeRequest(2, TimeUnit.SECONDS))
        assertEquals(method, request.method)
        assertEquals(path, request.target)
        return request
    }

    private fun redirect() =
        MockResponse.Builder().code(302).addHeader("Location", "/redirected").build()

    private companion object {
        const val NOW = 1_000L
        const val USER_PROFILE =
            """{"userId":1,"premium":false,"role":"owner","capabilities":[],"createdAt":"2026-12-10T00:00:00Z","displayName":"Example User","username":"example"}"""
        const val TOKEN_PAIR =
            """{"accessToken":"rotated-access","refreshToken":"rotated-refresh","tokenType":"Bearer","expiresIn":60}"""
        val ROTATED_CREDENTIAL =
            Credential.TokenPair("rotated-access", "rotated-refresh", NOW + 60_000L)
    }
}
