package io.github.mndl27.teldrive.core.network.interceptors

import io.github.mndl27.teldrive.core.network.HostClassifier
import io.github.mndl27.teldrive.core.network.NetworkConfig
import io.github.mndl27.teldrive.core.session.ActiveRequestSnapshot
import io.github.mndl27.teldrive.core.session.SessionManager
import java.io.IOException
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response

class DynamicBaseUrlInterceptor(private val sessionManager: SessionManager) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val snapshot =
            sessionManager.requestSnapshot()
                ?: throw IOException("The Teldrive session is still loading")
        val profile = snapshot.profile ?: throw IOException("No Teldrive server configured")
        val pinnedProfile = request.tag(ProfileRequestTag::class.java)
        if (pinnedProfile != null && pinnedProfile.generation != snapshot.profileGeneration) {
            throw IOException("The configured Teldrive server changed")
        }
        if (
            !placeholder.isSameOrigin(request.url) || !request.url.encodedPath.startsWith("/api/")
        ) {
            throw IOException("Runtime requests must use the configured Teldrive API")
        }
        val base =
            profile.baseUrl.toHttpUrlOrNull()
                ?: throw IOException("Invalid saved Teldrive server URL")
        if (!base.isHttps && !HostClassifier.isLocalHost(base.host) && !profile.allowCleartext) {
            throw CleartextConsentRequiredException()
        }

        val url =
            request.url
                .newBuilder()
                .scheme(base.scheme)
                .host(base.host)
                .port(base.port)
                .encodedPath(base.encodedPath.trimEnd('/') + request.url.encodedPath)
                .build()
        return chain.proceed(
            request.newBuilder().url(url).tag(ActiveRequestSnapshot::class.java, snapshot).build(),
        )
    }

    private companion object {
        val placeholder = NetworkConfig.AUTHENTICATED_BASE_URL.toHttpUrl()
    }
}

/** Pins a sign-in or session operation to the profile that started it. */
internal data class ProfileRequestTag(val generation: Long)

internal class CleartextConsentRequiredException :
    IOException("Remote cleartext HTTP requires consent for this server")

internal fun HttpUrl.isSameOrigin(other: HttpUrl): Boolean =
    scheme == other.scheme && host == other.host && port == other.port
