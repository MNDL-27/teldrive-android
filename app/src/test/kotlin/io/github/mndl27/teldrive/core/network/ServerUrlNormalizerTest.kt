package io.github.mndl27.teldrive.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerUrlNormalizerTest {
    @Test
    fun normalizesAddressesWithoutLosingEncodedSubpaths() {
        val cases =
            mapOf(
                "  NAS/Tel%20Drive/api/  " to "http://nas/Tel%20Drive",
                "HTTP://Drive.Example:80/Proxy/api" to "http://drive.example/Proxy",
                "HTTPS://HOST:443/" to "https://host",
                "drive.example:80" to "http://drive.example",
                "nas:443" to "https://nas",
                "drive.example:8080/Cloud/" to "https://drive.example:8080/Cloud",
                "fd01::1:8080" to "http://[fd01::1:8080]",
                "::1" to "http://[::1]",
                "[::1]:8080" to "http://[::1]:8080",
                "[2001:db8::1]" to "https://[2001:db8::1]",
                "server.example.ts.net" to "https://server.example.ts.net",
                "https://local.example/Upper%2FLower" to "https://local.example/Upper%2FLower",
            )
        cases.forEach { (raw, canonical) ->
            val url = (ServerUrlNormalizer.normalize(raw) as NormalizationResult.Valid).normalized
            assertEquals(raw, canonical, url.baseUrl)
            assertEquals("$canonical/api/", url.probeBaseUrl)
            assertEquals(raw != canonical, url.wasNormalized)
        }
    }

    @Test
    fun credentialLikeComponentsAndDeepApiPathsAreRejected() {
        val invalid =
            mapOf(
                "  " to UrlValidationError.Blank,
                "ftp://example.com" to UrlValidationError.UnsupportedScheme,
                "mailto:person@example.com" to UrlValidationError.UnsupportedScheme,
                "javascript:alert(1)" to UrlValidationError.UnsupportedScheme,
                "https://example.com/path?" to UrlValidationError.HasQueryOrFragmentOrUserInfo,
                "example.com/#" to UrlValidationError.HasQueryOrFragmentOrUserInfo,
                "https://user:pw@example.com" to UrlValidationError.HasQueryOrFragmentOrUserInfo,
                "user@example.com" to UrlValidationError.HasQueryOrFragmentOrUserInfo,
                "example.com/api/health/live" to UrlValidationError.DeepApiPath,
                "example.com/proxy/%61pi/v1/files" to UrlValidationError.DeepApiPath,
                "example.com:65536" to UrlValidationError.InvalidUrl,
                "https:///example.com" to UrlValidationError.InvalidUrl,
                "[fe80::1%eth0]" to UrlValidationError.InvalidUrl,
            )
        invalid.forEach { (raw, error) ->
            assertEquals(
                raw,
                NormalizationResult.Invalid(error),
                ServerUrlNormalizer.normalize(raw),
            )
        }
    }

    @Test
    fun consentAppliesOnlyToRemoteHttpAndCanonicalInputHasNoPreview() {
        fun url(raw: String) =
            (ServerUrlNormalizer.normalize(raw) as NormalizationResult.Valid).normalized
        assertTrue(url("http://example.com").requiresCleartextConsent)
        assertFalse(url("http://10.0.0.2").requiresCleartextConsent)
        assertFalse(url("https://example.com").requiresCleartextConsent)
        assertFalse(url("http://example.com").wasNormalized)
    }
}
