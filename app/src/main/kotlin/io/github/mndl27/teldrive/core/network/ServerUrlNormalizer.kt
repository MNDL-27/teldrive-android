package io.github.mndl27.teldrive.core.network

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

data class NormalizedServerUrl(
    val baseUrl: String,
    val isLocalHost: Boolean,
    val wasNormalized: Boolean,
) {
    val probeBaseUrl: String
        get() = "$baseUrl/api/"

    val requiresCleartextConsent: Boolean
        get() = baseUrl.startsWith("http://") && !isLocalHost
}

enum class UrlValidationError {
    Blank,
    UnsupportedScheme,
    HasQueryOrFragmentOrUserInfo,
    DeepApiPath,
    InvalidUrl,
}

sealed interface NormalizationResult {
    data class Valid(val normalized: NormalizedServerUrl) : NormalizationResult

    data class Invalid(val error: UrlValidationError) : NormalizationResult
}

object ServerUrlNormalizer {
    private val schemePrefix = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")
    private val nonWebScheme = Regex("^(mailto|javascript|data|file|ftp):", RegexOption.IGNORE_CASE)
    private val portPattern = Regex("[0-9]+")
    private const val HEALTH_SUFFIX = "/api/health/live"
    private const val VERSION_SUFFIX = "/api/version"

    fun normalize(rawInput: String): NormalizationResult {
        val text = rawInput.trim()
        if (text.isEmpty()) return invalid(UrlValidationError.Blank)
        if ('?' in text || '#' in text)
            return invalid(UrlValidationError.HasQueryOrFragmentOrUserInfo)
        if (text.any { it == '\\' || it.isISOControl() })
            return invalid(UrlValidationError.InvalidUrl)

        if (
            nonWebScheme.containsMatchIn(text) &&
                !text.substringAfter(':').substringBefore('/').matches(portPattern)
        ) {
            return invalid(UrlValidationError.UnsupportedScheme)
        }
        val separator = text.indexOf("://").takeIf { it == text.indexOf('/') - 1 } ?: -1
        val explicit = if (separator >= 0) text.take(separator).lowercase() else null
        if (explicit != null && explicit !in setOf("http", "https")) {
            return invalid(UrlValidationError.UnsupportedScheme)
        }
        val remainder = if (explicit == null) text else text.substring(separator + 3)
        val authority = remainder.substringBefore('/')
        if ('@' in authority) return invalid(UrlValidationError.HasQueryOrFragmentOrUserInfo)
        if (authority.isEmpty() || authority.any(Char::isWhitespace)) {
            return invalid(UrlValidationError.InvalidUrl)
        }

        val bareIpv6 = !authority.startsWith('[') && authority.count { it == ':' } > 1
        val bracketed =
            if (bareIpv6) {
                if (HostClassifier.ipv6(authority) == null)
                    return invalid(UrlValidationError.InvalidUrl)
                "[$authority]"
            } else authority
        val portText =
            if (bracketed.startsWith('[')) {
                bracketed.substringAfter(']', "").takeIf { it.startsWith(':') }?.drop(1)
            } else bracketed.substringAfter(':', "").takeIf { ':' in bracketed }
        if (
            explicit == null &&
                !bareIpv6 &&
                !bracketed.startsWith('[') &&
                portText != null &&
                !portText.matches(portPattern) &&
                schemePrefix.containsMatchIn(authority)
        ) {
            return invalid(UrlValidationError.UnsupportedScheme)
        }

        val path = remainder.drop(authority.length)
        val parsed =
            "${explicit ?: "https"}://$bracketed$path".toHttpUrlOrNull()
                ?: return invalid(UrlValidationError.InvalidUrl)
        if (parsed.hasUnsupportedComponents())
            return invalid(UrlValidationError.HasQueryOrFragmentOrUserInfo)
        val local = HostClassifier.isLocalHost(parsed.host)
        val scheme =
            explicit
                ?: when (portText?.toIntOrNull()) {
                    80 -> "http"
                    443 -> "https"
                    else -> if (local) "http" else "https"
                }
        val url =
            "$scheme://$bracketed$path".toHttpUrlOrNull()
                ?: return invalid(UrlValidationError.InvalidUrl)

        val segments = url.encodedPathSegments.dropLastWhile(String::isEmpty)
        val decoded = url.pathSegments.take(segments.size)
        if ("api" in decoded.dropLast(1)) return invalid(UrlValidationError.DeepApiPath)
        val canonicalSegments =
            if (decoded.lastOrNull() == "api") segments.dropLast(1) else segments
        val baseUrl =
            url.newBuilder()
                .encodedPath("/" + canonicalSegments.joinToString("/"))
                .build()
                .toString()
                .trimEnd('/')
        return NormalizationResult.Valid(NormalizedServerUrl(baseUrl, local, rawInput != baseUrl))
    }

    fun normalizeRedirectTarget(location: String?, requestUrl: HttpUrl): NormalizedServerUrl? {
        if (location.isNullOrBlank() || '\\' in location || location.any(Char::isISOControl))
            return null
        // Resolve the Location before applying the same URL restrictions as user-entered addresses.
        val target = requestUrl.resolve(location) ?: return null
        if (!target.isHttps || target.hasUnsupportedComponents()) return null
        if (target.host != requestUrl.host && !sameRegistrableDomain(target, requestUrl)) {
            return null
        }
        val probeSuffix =
            if (requestUrl.encodedPath.endsWith(VERSION_SUFFIX)) VERSION_SUFFIX else HEALTH_SUFFIX
        val path = target.encodedPath.trimEnd('/').removeSuffix(probeSuffix)
        val candidate = target.newBuilder().encodedPath(path.ifEmpty { "/" }).build().toString()
        return (normalize(candidate) as? NormalizationResult.Valid)?.normalized
    }

    private fun sameRegistrableDomain(target: HttpUrl, origin: HttpUrl): Boolean =
        try {
            val domain = origin.topPrivateDomain()
            domain != null && target.topPrivateDomain() == domain
        } catch (_: IllegalStateException) {
            // If the suffix database cannot load, only an exact hostname is eligible.
            false
        }

    private fun HttpUrl.hasUnsupportedComponents() =
        encodedUsername.isNotEmpty() ||
            encodedPassword.isNotEmpty() ||
            query != null ||
            fragment != null

    private fun invalid(error: UrlValidationError) = NormalizationResult.Invalid(error)
}
