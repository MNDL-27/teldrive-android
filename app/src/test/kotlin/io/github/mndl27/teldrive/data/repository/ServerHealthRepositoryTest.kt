package io.github.mndl27.teldrive.data.repository

import io.github.mndl27.teldrive.core.network.NormalizationResult
import io.github.mndl27.teldrive.core.network.ServerUrlNormalizer
import io.github.mndl27.teldrive.core.network.interceptors.networkTestContainer
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.di.DefaultAppContainer
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLHandshakeException
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ServerHealthRepositoryTest {
    @get:Rule val temporary = TemporaryFolder()
    private val container = DefaultAppContainer(debug = false)

    @Test
    fun probesConfiguredApiSubpathAndComparesVersionsWithoutOverflow() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val base = normalized(server.url("/Proxy%20Path").toString())
            val cases =
                listOf(
                    Triple("ok", "2.0.14", ProbeResult.Ok("2.0.14", ServerApiFamily.Modern)),
                    Triple(
                        "ok",
                        "v2.0.14-rc1+build",
                        ProbeResult.Ok("v2.0.14-rc1+build", ServerApiFamily.Modern),
                    ),
                    Triple(
                        "ok",
                        "2147483648.0.0",
                        ProbeResult.Ok("2147483648.0.0", ServerApiFamily.Modern),
                    ),
                    Triple(
                        "ok",
                        "2.0.13",
                        ProbeResult.Error(ProbeError.IncompatibleVersion("2.0.13", "2.0.14")),
                    ),
                    Triple(
                        "ok",
                        "2.0.9",
                        ProbeResult.Error(ProbeError.IncompatibleVersion("2.0.9", "2.0.14")),
                    ),
                    Triple("ok", "dev", ProbeResult.Warning("dev", false, true)),
                    Triple("degraded", "2.0.14", ProbeResult.Warning("2.0.14", true, false)),
                    Triple("degraded", "dev", ProbeResult.Warning("dev", true, true)),
                )
            for ((status, version, expected) in cases) {
                server.enqueue(MockResponse(body = """{"status":"$status","version":"$version"}"""))
                assertEquals(expected, container.serverHealthRepository.probe(base))
                server.assertProbeRequest("/Proxy%20Path/api/health/live")
            }
            assertEquals(cases.size, server.requestCount)
        }
    }

    @Test
    fun fallbackUsesTheSameEncodedSubpathAndSendsNoCredentialsOrCookies() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val container = networkTestContainer(temporary)
            val base = normalized(server.url("/Proxy%20Path/api/").toString())
            val profile = ServerProfile(baseUrl = base.baseUrl, updatedAtEpochMs = 1)
            val session = container.sessionManager
            session.saveProfile(profile)
            val cases =
                listOf(
                    Credential.ApiKey("fixture") to "1.8.3",
                    Credential.TokenPair("fixture") to "v1.8.3",
                    Credential.ApiKey("fixture") to "V1.8.3",
                )
            for ((credential, version) in cases) {
                assertTrue(
                    session.saveCredential(
                        profile.profileId,
                        requireNotNull(session.requestSnapshot()).profileGeneration,
                        credential,
                    ),
                )
                server.enqueue(
                    MockResponse.Builder()
                        .code(404)
                        .addHeader("Set-Cookie", "access_token=fixture; Path=/")
                        .body("health route missing")
                        .build(),
                )
                server.enqueue(
                    MockResponse(body = """{"version":"$version","commitSHA":"patched"}"""),
                )

                assertEquals(
                    ProbeResult.Ok(version, ServerApiFamily.Legacy183),
                    container.serverHealthRepository.probe(base),
                )
                server.assertProbeRequest("/Proxy%20Path/api/health/live")
                server.assertProbeRequest("/Proxy%20Path/api/version")
            }
            assertEquals(cases.size * 2, server.requestCount)
        }
    }

    @Test
    fun fallbackRejectsMissingMalformedAndUnsupportedVersions() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val base = normalized(server.url("/").toString())
            val invalid = ProbeError.InvalidResponse
            val cases =
                listOf(
                    MockResponse(code = 404) to ProbeError.NotFound404,
                    MockResponse(code = 503) to ProbeError.OtherHttpOrNetwork(503),
                    MockResponse(code = 204) to invalid,
                    MockResponse(body = "") to invalid,
                    MockResponse(body = "not JSON") to invalid,
                    MockResponse(body = """{"commitSHA":"patched"}""") to invalid,
                    MockResponse(body = """{"version":null}""") to invalid,
                    MockResponse(body = """{"version":1.83}""") to invalid,
                    MockResponse(body = """{"version":""}""") to invalid,
                    MockResponse(body = """{"version":"1.8"}""") to invalid,
                    MockResponse(body = """{"version":" v1.8.3"}""") to invalid,
                ) +
                    listOf("1.8.2", "1.8.4", "1.08.3", "1.8.3-rc.1", "1.8.3+build", "2.0.14").map {
                        version ->
                        MockResponse(body = """{"version":"$version"}""") to
                            ProbeError.UnsupportedLegacyVersion(version)
                    }
            for ((legacyResponse, error) in cases) {
                server.enqueue(MockResponse(code = 404))
                server.enqueue(legacyResponse)
                assertEquals(ProbeResult.Error(error), container.serverHealthRepository.probe(base))
                server.assertProbeRequest("/api/health/live")
                server.assertProbeRequest("/api/version")
            }
            assertEquals(cases.size * 2, server.requestCount)
        }
    }

    @Test
    fun classifiesHttpErrorsAndDoesNotFollowRedirects() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val base = normalized(server.url("/").toString())
            val upgrade = server.url("/Proxy/api/health/live/").newBuilder().scheme("https").build()
            server.enqueue(
                MockResponse.Builder().code(308).addHeader("Location", upgrade.toString()).build(),
            )
            assertEquals(
                ProbeResult.RedirectSuggested(
                    "${upgrade.scheme}://${upgrade.host}:${upgrade.port}/Proxy",
                ),
                container.serverHealthRepository.probe(base),
            )
            server.enqueue(
                MockResponse.Builder()
                    .code(302)
                    .addHeader("Location", "https://example.org/sign-in")
                    .build(),
            )
            assertEquals(
                ProbeResult.Error(ProbeError.BlockedRedirect),
                container.serverHealthRepository.probe(base),
            )
            for (status in listOf(401, 403, 410, 500)) {
                server.enqueue(MockResponse(code = status))
                assertEquals(
                    ProbeResult.Error(ProbeError.OtherHttpOrNetwork(status)),
                    container.serverHealthRepository.probe(base),
                )
            }
            server.enqueue(MockResponse(body = "not JSON"))
            assertEquals(
                ProbeResult.Error(ProbeError.InvalidResponse),
                container.serverHealthRepository.probe(base),
            )
            assertEquals(7, server.requestCount)
        }
    }

    @Test
    fun legacyRedirectsRequireConfirmationAndRejectTheSameBaseAndDowngrades() = runBlocking {
        MockWebServer().use { server ->
            val localhost = HeldCertificate.Builder().addSubjectAlternativeName("localhost").build()
            val serverCertificates =
                HandshakeCertificates.Builder().heldCertificate(localhost).build()
            val clientCertificates =
                HandshakeCertificates.Builder().addTrustedCertificate(localhost.certificate).build()
            server.useHttps(serverCertificates.sslSocketFactory())
            server.start()
            val client =
                container.probeOkHttpClient
                    .newBuilder()
                    .sslSocketFactory(
                        clientCertificates.sslSocketFactory(),
                        clientCertificates.trustManager,
                    )
                    .build()
            val repository =
                ServerHealthRepository(
                    { url ->
                        container.createProbeRetrofit(url).newBuilder().client(client).build()
                    },
                    container.dispatchers,
                )
            val base = normalized(server.url("/original").toString())
            val moved = server.url("/Proxy%20Path").toString()
            val downgraded = server.url("/proxy/api/version").newBuilder().scheme("http").build()
            val blocked = ProbeResult.Error(ProbeError.BlockedRedirect)
            val cases =
                listOf(
                    "/Proxy%20Path/api/version/" to ProbeResult.RedirectSuggested(moved),
                    "/original/api/version/" to blocked,
                    downgraded.toString() to blocked,
                )
            for ((location, expected) in cases) {
                server.enqueue(MockResponse(code = 404))
                server.enqueue(
                    MockResponse.Builder().code(308).addHeader("Location", location).build(),
                )
                assertEquals(expected, repository.probe(base))
                server.assertProbeRequest("/original/api/health/live")
                server.assertProbeRequest("/original/api/version")
            }
            assertEquals(cases.size * 2, server.requestCount)
        }
    }

    @Test
    fun classifiesTransportErrorsAndRequiresPublicHttpConsentBeforeCallingFactory() = runBlocking {
        val failures =
            listOf(
                UnknownHostException() to ProbeError.DnsFailure,
                ConnectException() to ProbeError.ConnectionRefused,
                SocketTimeoutException() to ProbeError.Timeout,
                SSLHandshakeException("test") to ProbeError.TlsCertificateError(false),
                IOException() to ProbeError.OtherHttpOrNetwork(),
            )
        for ((failure, expected) in failures) {
            val repository = ServerHealthRepository({ throw failure }, container.dispatchers)
            assertEquals(
                ProbeResult.Error(expected),
                repository.probe(normalized("https://drive.example.com")),
            )
        }
        val repository =
            ServerHealthRepository(
                { error("A probe was created before consent") },
                container.dispatchers,
            )
        assertEquals(
            ProbeResult.Error(ProbeError.CleartextConsentRequired),
            repository.probe(normalized("http://drive.example.com")),
        )
    }

    @Test
    fun allowsSiblingHttpsRedirectAndRejectsDowngradeAndRedirectQuery() {
        val request = "https://drive.example.com/api/health/live".toHttpUrl()
        assertEquals(
            "https://cloud.example.com/proxy",
            ServerUrlNormalizer.normalizeRedirectTarget(
                    "https://cloud.example.com/proxy/api/health/live",
                    request,
                )
                ?.baseUrl,
        )
        assertNull(
            ServerUrlNormalizer.normalizeRedirectTarget("http://drive.example.com/", request),
        )
        assertNull(ServerUrlNormalizer.normalizeRedirectTarget("/sign-in?next=%2Fapi", request))
    }

    private fun normalized(input: String) =
        (ServerUrlNormalizer.normalize(input) as NormalizationResult.Valid).normalized

    private fun MockWebServer.assertProbeRequest(path: String) {
        val request = requireNotNull(takeRequest(2, TimeUnit.SECONDS))
        assertEquals("GET", request.method)
        assertEquals(path, request.target)
        assertNull(request.headers["Cookie"])
        assertNull(request.headers["Authorization"])
        assertNull(request.headers["X-Api-Key"])
    }
}
