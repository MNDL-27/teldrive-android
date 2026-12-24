package io.github.mndl27.teldrive.di

import io.github.mndl27.teldrive.BuildConfig
import io.github.mndl27.teldrive.core.network.NetworkConfig
import io.github.mndl27.teldrive.core.network.NetworkConfig.originKey
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.DEFAULT_PROFILE_ID
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.core.storage.TestAeadProvider
import io.github.mndl27.teldrive.data.remote.generated.api.FilesApi
import io.github.mndl27.teldrive.data.remote.generated.api.SystemApi
import io.github.mndl27.teldrive.data.remote.generated.model.FileKind
import io.github.mndl27.teldrive.data.remote.generated.model.HealthStatus
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Headers.Companion.headersOf
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Pure-JVM contract tests for the production [DefaultAppContainer].
 *
 * The container is constructed with the very same defaults the application ships, so these tests
 * exercise the real `Json` configuration, the real OkHttp client and the real generated Retrofit
 * interfaces instead of stand-ins.
 *
 * Retrofit 3 closes the raw response body itself once the converter has consumed it, so only the
 * direct OkHttp calls close their response explicitly.
 */
class DefaultAppContainerTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun productionClientsApplyRedirectPolicyAndRedactInjectedCredentials() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val log = RecordingLogger()
            var storageReads = 0
            val container =
                DefaultAppContainer(
                    debug = true,
                    logger = log,
                    aeadProvider = TestAeadProvider(),
                    storageDirProvider = {
                        storageReads++
                        temporary.root
                    },
                )
            assertEquals(0, storageReads)
            assertTrue(container.baseOkHttpClient.followRedirects)
            assertTrue(container.baseOkHttpClient.followSslRedirects)
            val probe = container.probeOkHttpClient
            assertFalse(probe.followRedirects)
            assertFalse(probe.followSslRedirects)
            assertEquals(10000, probe.callTimeoutMillis)
            assertEquals(0, storageReads)
            val socket = container.webSocketOkHttpClient
            assertEquals(0, socket.readTimeoutMillis)
            assertEquals(25_000, socket.pingIntervalMillis)
            assertFalse(socket.followRedirects)
            assertFalse(socket.followSslRedirects)
            assertEquals(CookieJar.NO_COOKIES, socket.cookieJar)
            val auth = container.authenticatedOkHttpClient
            assertFalse(auth.followRedirects)
            assertFalse(auth.followSslRedirects)
            assertEquals(
                NetworkConfig.AUTHENTICATED_BASE_URL,
                container.createAuthenticatedRetrofit().baseUrl().toString(),
            )
            val session = container.sessionManager
            session.saveProfile(
                ServerProfile(baseUrl = server.url("/proxy").toString(), updatedAtEpochMs = 1),
            )
            val generation = requireNotNull(session.requestSnapshot()).profileGeneration
            for ((credential, header, value) in
                listOf(
                    Triple(Credential.ApiKey("derived-key"), "X-Api-Key", "derived-key"),
                    Triple(
                        Credential.TokenPair("derived-token"),
                        "Authorization",
                        "Bearer derived-token",
                    ),
                )) {
                assertTrue(session.saveCredential(DEFAULT_PROFILE_ID, generation, credential))
                server.enqueue(MockResponse(body = FILES_BODY))
                val response = container.createAuthenticatedApi<FilesApi>().listFiles()
                assertTrue(response.isSuccessful)
                val request = server.takeRequestWithin()
                assertEquals("/proxy/api/v1/files", request.url.encodedPath)
                assertEquals(value, request.headers[header])
                assertTrue(log.text().contains("$header: ██"))
                assertFalse(log.text().contains(value))
            }
            assertTrue(log.text().contains("/proxy/api/v1/files"))

            session.saveProfile(
                ServerProfile(
                    baseUrl = server.url("/proxy").toString(),
                    updatedAtEpochMs = 1,
                    apiFamily = ServerApiFamily.Legacy183,
                ),
            )
            val legacy =
                Credential.LegacySessionCookie("legacy-secret", server.url("/").originKey())
            val legacyGeneration = checkNotNull(session.requestSnapshot()).profileGeneration
            assertTrue(session.saveCredential(DEFAULT_PROFILE_ID, legacyGeneration, legacy))
            server.enqueue(MockResponse(body = "{}"))
            server.enqueue(MockResponse(code = 204))
            container.legacyAuthRepository.verifyActiveSession(
                checkNotNull(session.requestSnapshot()),
            )
            assertEquals("access_token=legacy-secret", server.takeRequestWithin().headers["Cookie"])
            assertEquals("access_token=legacy-secret", server.takeRequestWithin().headers["Cookie"])
            assertTrue(log.text().contains("Cookie: ██"))
            assertFalse(log.text().contains("legacy-secret"))
        }
    }

    @Test
    fun production401RotatesTokensAndRejectsRefreshRedirects() = runBlocking {
        MockWebServer().use { server ->
            MockWebServer().use { destination ->
                server.start()
                destination.start()
                val container = authContainer(server)
                val files = container.createAuthenticatedApi<FilesApi>()
                server.enqueue(MockResponse(code = 401))
                server.enqueue(MockResponse(body = REFRESH_BODY))
                server.enqueue(MockResponse(body = FILES_BODY))

                assertTrue(files.listFiles().isSuccessful)
                assertEquals(
                    "Bearer old-token",
                    server.takeRequestWithin().headers["Authorization"],
                )
                val refresh = server.takeRequestWithin()
                assertEquals("/proxy/api/v1/auth/refresh", refresh.target)
                assertEquals("""{"refreshToken":"old-refresh"}""", refresh.body?.utf8())
                assertNull(refresh.headers["Authorization"])
                assertEquals(
                    "Bearer renewed-token",
                    server.takeRequestWithin().headers["Authorization"],
                )
                assertEquals(
                    "renewed-refresh",
                    (container.sessionManager.requestSnapshot()?.credential as Credential.TokenPair)
                        .refreshToken,
                )

                server.enqueue(MockResponse(code = 401))
                server.enqueue(
                    MockResponse(
                        code = 302,
                        headers = headersOf("Location", destination.url("/").toString()),
                    ),
                )
                assertEquals(401, files.listFiles().code())
                assertEquals("/proxy/api/v1/files", server.takeRequestWithin().url.encodedPath)
                assertEquals("/proxy/api/v1/auth/refresh", server.takeRequestWithin().target)
                assertEquals(0, destination.requestCount)
                assertNull(container.sessionManager.requestSnapshot()?.credential)
                assertEquals(
                    server.url("/proxy").toString(),
                    container.sessionManager.requestSnapshot()?.profile?.baseUrl,
                )
            }
        }
    }

    @Test
    fun simultaneous401sShareOneRefresh() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val container = authContainer(server)
            val oldRequests = CountDownLatch(2)
            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse =
                        when {
                            request.url.encodedPath == "/proxy/api/v1/auth/refresh" -> {
                                check(oldRequests.await(5, TimeUnit.SECONDS))
                                MockResponse(body = REFRESH_BODY)
                            }
                            request.headers["Authorization"] == "Bearer old-token" -> {
                                oldRequests.countDown()
                                MockResponse(code = 401)
                            }
                            request.headers["Authorization"] == "Bearer renewed-token" ->
                                MockResponse(body = FILES_BODY)
                            else -> MockResponse(code = 400)
                        }
                }
            val files = container.createAuthenticatedApi<FilesApi>()
            val first = async { files.listFiles() }
            val second = async { files.listFiles() }
            assertTrue(first.await().isSuccessful)
            assertTrue(second.await().isSuccessful)
            val requests = List(5) { server.takeRequestWithin() }
            assertEquals(1, requests.count { it.url.encodedPath.endsWith("/auth/refresh") })
            assertEquals(5, server.requestCount)
        }
    }

    @Test
    fun anInFlightRefreshCannotRestoreCredentialsAfterSignOut() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val container = authContainer(server)
            val releaseRefresh = CountDownLatch(1)
            server.dispatcher =
                object : Dispatcher() {
                    override fun dispatch(request: RecordedRequest): MockResponse {
                        if (request.target?.endsWith("/auth/refresh") == true) {
                            check(releaseRefresh.await(5, TimeUnit.SECONDS))
                            return MockResponse(body = REFRESH_BODY)
                        }
                        return MockResponse(code = 401)
                    }
                }
            val request = async { container.createAuthenticatedApi<FilesApi>().listFiles() }
            try {
                val refresh =
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        assertEquals(
                            "/proxy/api/v1/files",
                            server.takeRequestWithin().url.encodedPath,
                        )
                        server.takeRequestWithin()
                    }
                assertEquals("/proxy/api/v1/auth/refresh", refresh.target)
                container.sessionManager.signOut()
            } finally {
                releaseRefresh.countDown()
            }
            assertEquals(401, request.await().code())
            assertNull(container.sessionManager.requestSnapshot()?.credential)
            assertEquals(2, server.requestCount)
        }
    }

    private suspend fun authContainer(server: MockWebServer): DefaultAppContainer {
        val container =
            DefaultAppContainer(
                debug = false,
                storageDirProvider = { temporary.root },
                aeadProvider = TestAeadProvider(),
            )
        val session = container.sessionManager
        session.saveProfile(
            ServerProfile(baseUrl = server.url("/proxy").toString(), updatedAtEpochMs = 1),
        )
        assertTrue(
            session.saveCredential(
                DEFAULT_PROFILE_ID,
                checkNotNull(session.requestSnapshot()).profileGeneration,
                Credential.TokenPair("old-token", "old-refresh"),
            ),
        )
        return container
    }

    @Test
    fun jsonIgnoresUnknownKeysAndCoercesAnUnknownEnumValueToItsDefault() {
        val container = DefaultAppContainer()

        val decoded =
            container.json.decodeFromString<JsonFixture>(
                """{"note":"keep-me","mode":"not-a-known-mode","unexpected":"ignored"}""",
            )

        assertEquals("keep-me", decoded.note)
        assertEquals(JsonFixtureMode.STANDARD, decoded.mode)
    }

    @Test
    fun jsonOmitsANullFieldWhenEncoding() {
        val container = DefaultAppContainer()

        val encoded =
            container.json.encodeToString(
                JsonFixture.serializer(),
                JsonFixture(note = null, mode = JsonFixtureMode.ADVANCED),
            )

        assertFalse("A null field must not be written: $encoded", encoded.contains("\"note\""))
        assertTrue("A populated field must be written: $encoded", encoded.contains("\"mode\""))
    }

    @Test
    fun generatedSystemApiDecodesHealthAndSendsTheProductionUserAgent() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse(code = 200, body = HEALTH_BODY))
            val container = DefaultAppContainer()
            val api = container.createApi<SystemApi>(server.url("/api/").toString())

            val response = api.healthLive()
            assertEquals(200, response.code())
            val body = requireNotNull(response.body())
            assertEquals("2.0.14", body.version)
            assertEquals(HealthStatus.Status.OK, body.status)

            val request = server.takeRequestWithin()
            assertEquals("/api/health/live", request.url.encodedPath)
            val userAgent = requireNotNull(request.headers["User-Agent"])
            assertEquals(NetworkConfig.userAgent(BuildConfig.VERSION_NAME), userAgent)
            assertTrue(
                "Unexpected User-Agent: $userAgent",
                userAgent.startsWith("TeldriveAndroid/"),
            )
        } finally {
            server.close()
        }
    }

    @Test
    fun generatedSystemApiDoesNotReplayAServerCookieOnTheNextRequest() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse(
                    code = 200,
                    headers = headersOf("Set-Cookie", SYNTHETIC_RESPONSE_COOKIE),
                    body = HEALTH_BODY,
                ),
            )
            server.enqueue(MockResponse(code = 200, body = HEALTH_BODY))
            val container = DefaultAppContainer()
            val api = container.createApi<SystemApi>(server.url("/api/").toString())

            api.healthLive()
            api.healthLive()

            val firstRequest = server.takeRequestWithin()
            assertEquals("/api/health/live", firstRequest.url.encodedPath)
            assertNull(firstRequest.headers["Cookie"])

            val secondRequest = server.takeRequestWithin()
            assertEquals("/api/health/live", secondRequest.url.encodedPath)
            assertNull(
                "The base client must not replay the cookie set by the first response",
                secondRequest.headers["Cookie"],
            )
        } finally {
            server.close()
        }
    }

    @Test
    fun theServerCookieFixtureIsReplayableByACookieStoringClient() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse(
                    code = 200,
                    headers = headersOf("Set-Cookie", SYNTHETIC_RESPONSE_COOKIE),
                    body = HEALTH_BODY,
                ),
            )
            server.enqueue(MockResponse(code = 200, body = HEALTH_BODY))
            val client = OkHttpClient.Builder().cookieJar(StoringCookieJar()).build()

            client.newCall(plainRequest(server)).execute().use { response ->
                assertEquals(200, response.code)
            }
            client.newCall(plainRequest(server)).execute().use { response ->
                assertEquals(200, response.code)
            }

            val firstRequest = server.takeRequestWithin()
            assertNull(
                "The very first request cannot carry a cookie yet",
                firstRequest.headers["Cookie"],
            )

            val secondRequest = server.takeRequestWithin()
            assertNotNull(
                "The Set-Cookie fixture must be replayable, otherwise the cookie assertion is vacuous",
                secondRequest.headers["Cookie"],
            )
            assertTrue(
                "Unexpected replayed cookie: ${secondRequest.headers["Cookie"]}",
                secondRequest.headers["Cookie"]!!.contains(SYNTHETIC_SET_COOKIE_SECRET),
            )
        } finally {
            server.close()
        }
    }

    @Test
    fun generatedFilesApiDecodesAFolderAndTheOpaqueNextCursor() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse(code = 200, body = FILES_BODY))
            val container = DefaultAppContainer()
            val api = container.createApi<FilesApi>(server.url("/api/").toString())

            val response = api.listFiles()
            assertEquals(200, response.code())
            val body = requireNotNull(response.body())
            assertEquals(1, body.items.size)
            val folder = body.items.single()
            assertEquals("folder-id", folder.id)
            assertEquals("Documents", folder.name)
            assertEquals(FileKind.FOLDER, folder.kind)
            assertEquals("opaque-next-cursor", body.nextCursor)

            val request = server.takeRequestWithin()
            assertEquals("/api/v1/files", request.url.encodedPath)
        } finally {
            server.close()
        }
    }

    @Test
    fun debugLoggingRedactsEverySensitiveHeaderValue() {
        val sink = RecordingLogger()
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(sensitiveResponse())
            val container = DefaultAppContainer(debug = true, logger = sink)

            container.baseOkHttpClient.newCall(sensitiveRequest(server)).execute().use { response ->
                assertEquals(200, response.code)
            }

            val log = sink.text()
            assertTrue("Authorization was not redacted:\n$log", log.contains("Authorization: ██"))
            assertTrue("X-Api-Key was not redacted:\n$log", log.contains("X-Api-Key: ██"))
            assertTrue("Cookie was not redacted:\n$log", log.contains("Cookie: ██"))
            assertTrue("Set-Cookie was not redacted:\n$log", log.contains("Set-Cookie: ██"))
            assertFalse(log.contains(SYNTHETIC_AUTHORIZATION_SECRET))
            assertFalse(log.contains(SYNTHETIC_API_KEY_SECRET))
            assertFalse(log.contains(SYNTHETIC_COOKIE_SECRET))
            assertFalse(log.contains(SYNTHETIC_SET_COOKIE_SECRET))
        } finally {
            server.close()
        }
    }

    @Test
    fun releaseLoggingReceivesNothingAtAll() {
        val sink = RecordingLogger()
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(sensitiveResponse())
            val container = DefaultAppContainer(debug = false, logger = sink)

            container.baseOkHttpClient.newCall(sensitiveRequest(server)).execute().use { response ->
                assertEquals(200, response.code)
            }

            assertTrue(
                "The release client must not log anything: ${sink.text()}",
                sink.messages.isEmpty(),
            )
        } finally {
            server.close()
        }
    }

    @Test
    fun fileRepositoriesAttachFamilyScopedCredentialsThroughTheContainer() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val container =
                DefaultAppContainer(
                    aeadProvider = TestAeadProvider(),
                    storageDirProvider = { temporary.root },
                )
            val session = container.sessionManager

            session.saveProfile(
                ServerProfile(baseUrl = server.url("/proxy").toString(), updatedAtEpochMs = 1),
            )
            val modernGeneration = requireNotNull(session.requestSnapshot()).profileGeneration
            assertTrue(
                session.saveCredential(
                    DEFAULT_PROFILE_ID,
                    modernGeneration,
                    Credential.TokenPair("tok-modern"),
                ),
            )
            server.enqueue(MockResponse(body = FILES_BODY))
            val modernResult =
                container.modernFileRepository.listFolder(
                    null,
                    null,
                    profileGeneration = modernGeneration,
                )
            assertTrue(modernResult is io.github.mndl27.teldrive.data.model.AuthResult.Success)
            val modernRequest = server.takeRequestWithin()
            assertEquals("Bearer tok-modern", modernRequest.headers["Authorization"])
            assertNull(modernRequest.headers["Cookie"])

            session.saveProfile(
                ServerProfile(
                    baseUrl = server.url("/proxy").toString(),
                    updatedAtEpochMs = 2,
                    apiFamily = ServerApiFamily.Legacy183,
                ),
            )
            val legacyGeneration = requireNotNull(session.requestSnapshot()).profileGeneration
            assertTrue(
                session.saveCredential(
                    DEFAULT_PROFILE_ID,
                    legacyGeneration,
                    Credential.LegacySessionCookie("tok-legacy", server.url("/").originKey()),
                ),
            )
            server.enqueue(
                MockResponse(
                    body = """{"items":[],"meta":{"count":0,"totalPages":0,"currentPage":1}}""",
                ),
            )
            val legacyResult =
                container.legacyFileRepository.listFolder(
                    null,
                    null,
                    profileGeneration = legacyGeneration,
                )
            assertTrue(legacyResult is io.github.mndl27.teldrive.data.model.AuthResult.Success)
            val legacyRequest = server.takeRequestWithin()
            assertEquals("access_token=tok-legacy", legacyRequest.headers["Cookie"])
            assertNull(legacyRequest.headers["Authorization"])
        }
    }

    private fun plainRequest(server: MockWebServer): Request =
        Request.Builder().url(server.url("/api/health/live")).build()

    private fun sensitiveRequest(server: MockWebServer): Request =
        Request.Builder()
            .url(server.url("/api/health/live"))
            .header("Authorization", "Bearer $SYNTHETIC_AUTHORIZATION_SECRET")
            .header("X-Api-Key", SYNTHETIC_API_KEY_SECRET)
            .header("Cookie", SYNTHETIC_REQUEST_COOKIE)
            .build()

    private fun sensitiveResponse(): MockResponse =
        MockResponse(
            code = 200,
            headers = headersOf("Set-Cookie", SYNTHETIC_RESPONSE_COOKIE),
            body = HEALTH_BODY,
        )

    private companion object {
        const val REFRESH_BODY =
            """{"accessToken":"renewed-token","refreshToken":"renewed-refresh","tokenType":"Bearer","expiresIn":3600}"""
        const val HEALTH_BODY = """{"status":"ok","version":"2.0.14"}"""

        const val FILES_BODY =
            """
            {
              "items": [
                {
                  "id": "folder-id",
                  "name": "Documents",
                  "kind": "folder",
                  "encryption": false,
                  "status": "active",
                  "modTime": "2026-12-04T00:00:00Z",
                  "generation": 1,
                  "createdAt": "2026-12-04T00:00:00Z",
                  "updatedAt": "2026-12-04T00:00:00Z"
                }
              ],
              "nextCursor": "opaque-next-cursor"
            }
            """

        const val SYNTHETIC_AUTHORIZATION_SECRET = "synthetic-authorization-secret"
        const val SYNTHETIC_API_KEY_SECRET = "synthetic-api-key-secret"
        const val SYNTHETIC_COOKIE_SECRET = "synthetic-cookie-secret"
        const val SYNTHETIC_SET_COOKIE_SECRET = "synthetic-set-cookie-secret"

        const val SYNTHETIC_REQUEST_COOKIE = "synthetic-session=$SYNTHETIC_COOKIE_SECRET"
        const val SYNTHETIC_RESPONSE_COOKIE =
            "synthetic-session=$SYNTHETIC_SET_COOKIE_SECRET; Path=/"
    }
}

/** Fixture with a required nullable field without a default and an enum with a default value. */
@Serializable
private data class JsonFixture(
    val note: String?,
    val mode: JsonFixtureMode = JsonFixtureMode.STANDARD,
)

@Serializable
private enum class JsonFixtureMode {
    @SerialName("standard") STANDARD,
    @SerialName("advanced") ADVANCED,
}

/** Collects the lines the production [HttpLoggingInterceptor] writes. */
private class RecordingLogger : HttpLoggingInterceptor.Logger {
    val messages = mutableListOf<String>()

    override fun log(message: String) {
        messages += message
    }

    fun text(): String = messages.joinToString(separator = "\n")
}

/** Stores every cookie the server sends so a replay can be proven. */
private class StoringCookieJar : CookieJar {
    private val cookies = mutableListOf<Cookie>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        this.cookies += cookies
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = cookies.filter { it.matches(url) }
}

/** Waits for a recorded request with a bounded timeout so a missing request fails the test. */
private fun MockWebServer.takeRequestWithin(
    timeout: Long = 5,
    unit: TimeUnit = TimeUnit.SECONDS,
): RecordedRequest =
    takeRequest(timeout, unit) ?: error("No request was recorded within $timeout $unit")
