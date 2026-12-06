package io.github.mndl27.teldrive.data.repository

import io.github.mndl27.teldrive.core.network.NormalizationResult
import io.github.mndl27.teldrive.core.network.ServerUrlNormalizer
import io.github.mndl27.teldrive.di.DefaultAppContainer
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerHealthRepositoryTest {
    private val container = DefaultAppContainer(debug = false)

    @Test
    fun probesConfiguredApiSubpathAndComparesVersionsWithoutOverflow() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val base = normalized(server.url("/Proxy%20Path").toString())
            val cases =
                listOf(
                    Triple("ok", "2.0.14", ProbeResult.Ok("2.0.14")),
                    Triple("ok", "v2.0.14-rc1+build", ProbeResult.Ok("v2.0.14-rc1+build")),
                    Triple("ok", "2147483648.0.0", ProbeResult.Ok("2147483648.0.0")),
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
                val request = server.takeRequest()
                assertEquals("/Proxy%20Path/api/health/live", request.target)
                assertNull(request.headers["Authorization"])
                assertNull(request.headers["X-Api-Key"])
            }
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
            server.enqueue(MockResponse(code = 404))
            assertEquals(
                ProbeResult.Error(ProbeError.NotFound404),
                container.serverHealthRepository.probe(base),
            )
            server.enqueue(MockResponse(body = "not JSON"))
            assertEquals(
                ProbeResult.Error(ProbeError.InvalidResponse),
                container.serverHealthRepository.probe(base),
            )
            assertEquals(4, server.requestCount)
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
}
