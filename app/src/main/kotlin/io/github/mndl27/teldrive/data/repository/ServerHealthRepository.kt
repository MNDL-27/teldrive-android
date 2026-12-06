package io.github.mndl27.teldrive.data.repository

import io.github.mndl27.teldrive.BuildConfig
import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import io.github.mndl27.teldrive.core.network.NormalizedServerUrl
import io.github.mndl27.teldrive.core.network.ServerUrlNormalizer
import io.github.mndl27.teldrive.data.remote.generated.api.SystemApi
import io.github.mndl27.teldrive.data.remote.generated.model.HealthStatus
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.UnknownHostException
import java.security.cert.CertPathValidatorException
import javax.net.ssl.SSLException
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import retrofit2.Response
import retrofit2.Retrofit

sealed interface ProbeResult {
    data class Ok(val version: String) : ProbeResult

    data class Warning(
        val version: String?,
        val isDegraded: Boolean,
        val isUnknownVersion: Boolean,
    ) : ProbeResult

    data class RedirectSuggested(val canonicalBaseUrl: String) : ProbeResult

    data class Error(val error: ProbeError) : ProbeResult
}

sealed interface ProbeError {
    data class IncompatibleVersion(val actualVersion: String, val minVersion: String) : ProbeError

    data object NotFound404 : ProbeError

    data object InvalidResponse : ProbeError

    data object DnsFailure : ProbeError

    data object ConnectionRefused : ProbeError

    data object Timeout : ProbeError

    data class TlsCertificateError(val isLocalHost: Boolean) : ProbeError

    data object BlockedRedirect : ProbeError

    data object CleartextConsentRequired : ProbeError

    data class OtherHttpOrNetwork(val statusCode: Int? = null) : ProbeError
}

class ServerHealthRepository(
    private val createProbeRetrofit: (String) -> Retrofit,
    private val dispatchers: DispatcherProvider,
) {
    suspend fun probe(
        normalized: NormalizedServerUrl,
        allowCleartext: Boolean = false,
    ): ProbeResult =
        withContext(dispatchers.io) {
            if (normalized.requiresCleartextConsent && !allowCleartext) {
                return@withContext ProbeResult.Error(ProbeError.CleartextConsentRequired)
            }
            try {
                val api = createProbeRetrofit(normalized.probeBaseUrl).create(SystemApi::class.java)
                evaluate(api.healthLive())
            } catch (_: SerializationException) {
                ProbeResult.Error(ProbeError.InvalidResponse)
            } catch (_: UnknownHostException) {
                ProbeResult.Error(ProbeError.DnsFailure)
            } catch (_: ConnectException) {
                ProbeResult.Error(ProbeError.ConnectionRefused)
            } catch (_: InterruptedIOException) {
                ProbeResult.Error(ProbeError.Timeout)
            } catch (_: SSLException) {
                ProbeResult.Error(ProbeError.TlsCertificateError(normalized.isLocalHost))
            } catch (_: CertPathValidatorException) {
                ProbeResult.Error(ProbeError.TlsCertificateError(normalized.isLocalHost))
            } catch (_: IOException) {
                ProbeResult.Error(ProbeError.OtherHttpOrNetwork())
            }
        }

    private fun evaluate(response: Response<HealthStatus>): ProbeResult {
        response.errorBody()?.close()
        val status = response.code()
        if (status in 300..399) {
            val target =
                ServerUrlNormalizer.normalizeRedirectTarget(
                    response.headers()["Location"],
                    response.raw().request.url,
                )
            return if (target == null) ProbeResult.Error(ProbeError.BlockedRedirect)
            else ProbeResult.RedirectSuggested(target.baseUrl)
        }
        if (status == 404) return ProbeResult.Error(ProbeError.NotFound404)
        if (!response.isSuccessful) return ProbeResult.Error(ProbeError.OtherHttpOrNetwork(status))
        val health = response.body() ?: return ProbeResult.Error(ProbeError.InvalidResponse)
        val version = health.version.trim()
        val parsed = versionComponents(version)
        if (parsed != null && compareVersions(parsed, minimum) < 0) {
            return ProbeResult.Error(
                ProbeError.IncompatibleVersion(version, BuildConfig.MIN_TELDRIVE_VERSION),
            )
        }
        val degraded = health.status == HealthStatus.Status.DEGRADED
        return if (degraded || parsed == null) {
            ProbeResult.Warning(version.ifEmpty { null }, degraded, parsed == null)
        } else ProbeResult.Ok(version)
    }

    private companion object {
        val versionPattern =
            Regex(
                """[vV]?([0-9]+)\.([0-9]+)\.([0-9]+)(?:-[0-9A-Za-z.-]+)?(?:\+[0-9A-Za-z.-]+)?""",
            )
        val minimum = requireNotNull(versionComponents(BuildConfig.MIN_TELDRIVE_VERSION))

        fun versionComponents(version: String): List<String>? =
            versionPattern.matchEntire(version)?.groupValues?.drop(1)?.map {
                it.trimStart('0').ifEmpty { "0" }
            }

        fun compareVersions(left: List<String>, right: List<String>): Int {
            for (index in left.indices) {
                val length = left[index].length.compareTo(right[index].length)
                if (length != 0) return length
                val order = left[index].compareTo(right[index])
                if (order != 0) return order
            }
            return 0
        }
    }
}
