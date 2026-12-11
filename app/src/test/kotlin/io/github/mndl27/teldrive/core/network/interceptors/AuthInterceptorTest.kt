package io.github.mndl27.teldrive.core.network.interceptors

import io.github.mndl27.teldrive.core.network.NetworkConfig.originKey
import io.github.mndl27.teldrive.core.session.ActiveRequestSnapshot
import io.github.mndl27.teldrive.core.session.SessionManager
import io.github.mndl27.teldrive.core.session.SessionState
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.DEFAULT_PROFILE_ID
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.core.storage.ServerProfile
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AuthInterceptorTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun injectsStoredCredentialsOnlyOnTaggedActiveServerRoutes() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val container = networkTestContainer(temporary)
            val session = container.sessionManager
            session.saveProfile(
                ServerProfile(baseUrl = server.url("/proxy").toString(), updatedAtEpochMs = 1),
            )
            install(session, Credential.TokenPair("fixture-bearer"))
            val client = container.authenticatedOkHttpClient
            enqueueAndExecute(server, client, runtimeRequest("v1/auth/logout"))
            assertEquals("Bearer fixture-bearer", server.take().headers["Authorization"])
            for (route in
                listOf(
                    "health/live",
                    "health/ready",
                    "v1/auth/telegram/qr/start",
                    "v1/auth/refresh",
                    "v1/auth/cookie/login",
                    "v1/public/share",
                )) {
                enqueueAndExecute(server, client, runtimeRequest(route))
                assertNull(route, server.take().headers["Authorization"])
            }
            val caller = runtimeRequest().newBuilder().header("X-Api-Key", "caller-key").build()
            enqueueAndExecute(server, client, caller, 401)
            val explicit = server.take()
            assertEquals("caller-key", explicit.headers["X-Api-Key"])
            assertNull(explicit.headers["Authorization"])
            assertEquals(
                Credential.TokenPair("fixture-bearer"),
                session.requestSnapshot()?.credential,
            )

            val authOnly = OkHttpClient.Builder().addInterceptor(AuthInterceptor(session)).build()
            val untagged = Request.Builder().url(server.url("/proxy/api/v1/files")).build()
            val tag = requireNotNull(session.requestSnapshot())
            for (request in
                listOf(
                    untagged,
                    untagged
                        .newBuilder()
                        .url(server.url("/other/api/v1/files"))
                        .tag(ActiveRequestSnapshot::class.java, tag)
                        .build(),
                    untagged
                        .newBuilder()
                        .tag(
                            ActiveRequestSnapshot::class.java,
                            tag.copy(
                                profile = tag.profile?.copy(baseUrl = "http://localhost:1/proxy"),
                            ),
                        )
                        .build(),
                )) {
                enqueueAndExecute(server, authOnly, request)
                assertNull(server.take().headers["Authorization"])
            }
        }
    }

    @Test
    fun runtimeDoesNotForwardEitherCredentialOnCrossOriginOrTlsDowngrade() = runBlocking {
        MockWebServer().use { tlsServer ->
            MockWebServer().use { destination ->
                val localhost =
                    HeldCertificate.Builder().addSubjectAlternativeName("localhost").build()
                val serverCertificates =
                    HandshakeCertificates.Builder().heldCertificate(localhost).build()
                val clientCertificates =
                    HandshakeCertificates.Builder()
                        .addTrustedCertificate(localhost.certificate)
                        .build()
                tlsServer.useHttps(serverCertificates.sslSocketFactory())
                tlsServer.start()
                destination.start()
                val container = networkTestContainer(temporary)
                val session = container.sessionManager
                val client =
                    container.authenticatedOkHttpClient
                        .newBuilder()
                        .sslSocketFactory(
                            clientCertificates.sslSocketFactory(),
                            clientCertificates.trustManager,
                        )
                        .build()
                val httpBase = destination.url("/").toString()
                val httpsBase = tlsServer.url("/").toString()
                for ((credential, header, value) in
                    listOf(
                        Triple(Credential.ApiKey("fixture-key"), "X-Api-Key", "fixture-key"),
                        Triple(
                            Credential.TokenPair("fixture-bearer"),
                            "Authorization",
                            "Bearer fixture-bearer",
                        ),
                    )) {
                    for ((source, target) in
                        listOf(tlsServer to httpBase, destination to httpsBase)) {
                        session.saveProfile(
                            ServerProfile(
                                baseUrl = source.url("/").toString(),
                                updatedAtEpochMs = 1,
                            ),
                        )
                        install(session, credential)
                        val before =
                            if (source === tlsServer) destination.requestCount
                            else tlsServer.requestCount
                        source.enqueue(
                            MockResponse.Builder().code(302).addHeader("Location", target).build(),
                        )
                        client.newCall(runtimeRequest()).execute().use {
                            assertEquals(302, it.code)
                        }
                        assertEquals(value, source.take().headers[header])
                        val after =
                            if (source === tlsServer) destination.requestCount
                            else tlsServer.requestCount
                        assertEquals(before, after)
                    }
                }
            }
        }
    }

    @Test
    fun legacyCookieStaysOnItsOriginAndApiFamily() = runBlocking {
        MockWebServer().use { server ->
            MockWebServer().use { destination ->
                server.start()
                destination.start()
                val container = networkTestContainer(temporary)
                val session = container.sessionManager
                val profile =
                    ServerProfile(
                        baseUrl = server.url("/proxy").toString(),
                        updatedAtEpochMs = 1,
                        apiFamily = ServerApiFamily.Legacy183,
                    )
                val cookie = Credential.LegacySessionCookie("fixture", server.url("/").originKey())
                session.saveProfile(profile)
                install(session, cookie)
                val client = container.authenticatedOkHttpClient
                server.enqueue(
                    MockResponse.Builder()
                        .code(302)
                        .addHeader("Location", destination.url("/").toString())
                        .build(),
                )
                client.newCall(runtimeRequest("files")).execute().use { assertEquals(302, it.code) }
                assertEquals("access_token=fixture", server.take().headers["Cookie"])
                assertEquals(0, destination.requestCount)
                for (path in listOf("version", "auth/ws", "auth/login")) {
                    enqueueAndExecute(server, client, runtimeRequest(path))
                    assertNull(server.take().headers["Cookie"])
                }

                session.saveProfile(profile.copy(baseUrl = destination.url("/proxy").toString()))
                install(session, cookie)
                enqueueAndExecute(destination, client, runtimeRequest("files"))
                assertNull(destination.take().headers["Cookie"])

                session.saveProfile(profile.copy(apiFamily = ServerApiFamily.Modern))
                install(session, cookie)
                enqueueAndExecute(server, client, runtimeRequest())
                assertNull(server.take().headers["Cookie"])
            }
        }
    }

    @Test
    fun tagged401ClearsOnlyTheCurrentGeneration() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val container = networkTestContainer(temporary)
            val session = container.sessionManager
            val profile = ServerProfile(baseUrl = server.url("/").toString(), updatedAtEpochMs = 1)
            session.saveProfile(profile)
            val credential = Credential.ApiKey("same-secret")
            install(session, credential)
            val stale = requireNotNull(session.requestSnapshot())
            install(session, credential)
            val client = OkHttpClient.Builder().addInterceptor(AuthInterceptor(session)).build()
            val call =
                Request.Builder()
                    .url(server.url("/api/v1/files"))
                    .tag(ActiveRequestSnapshot::class.java, stale)
                    .build()
            enqueueAndExecute(server, client, call, 401)
            assertEquals("same-secret", server.take().headers["X-Api-Key"])
            assertEquals(credential, session.requestSnapshot()?.credential)

            val staleProfile = requireNotNull(session.requestSnapshot())
            session.saveProfile(profile.copy(lastVerifiedVersion = "2.0.14"))
            enqueueAndExecute(
                server,
                client,
                call.newBuilder().tag(ActiveRequestSnapshot::class.java, staleProfile).build(),
                401,
            )
            server.take()
            assertEquals(credential, session.requestSnapshot()?.credential)

            enqueueAndExecute(server, container.authenticatedOkHttpClient, runtimeRequest(), 401)
            assertTrue(
                (session.sessionState.first {
                        it is SessionState.NeedsAuth && it.sessionExpiredNotice
                    } as SessionState.NeedsAuth)
                    .sessionExpiredNotice,
            )
        }
    }

    private suspend fun install(session: SessionManager, credential: Credential) {
        val generation = requireNotNull(session.requestSnapshot()).profileGeneration
        assertTrue(session.saveCredential(DEFAULT_PROFILE_ID, generation, credential))
    }

    private fun enqueueAndExecute(
        server: MockWebServer,
        client: OkHttpClient,
        request: Request,
        code: Int = 200,
    ) {
        server.enqueue(MockResponse(code = code))
        client.newCall(request).execute().use { assertEquals(code, it.code) }
    }

    private fun MockWebServer.take() = requireNotNull(takeRequest(2, TimeUnit.SECONDS))
}
