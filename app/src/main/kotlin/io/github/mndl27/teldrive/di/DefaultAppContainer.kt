package io.github.mndl27.teldrive.di

import io.github.mndl27.teldrive.BuildConfig
import io.github.mndl27.teldrive.core.dispatchers.DefaultDispatcherProvider
import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import io.github.mndl27.teldrive.core.network.NetworkConfig
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.CookieJar
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Production [AppContainer] owning the shared JSON, HTTP and Retrofit configuration.
 *
 * The container is deliberately context-free: Android and pure-JVM unit tests construct the very
 * same instance with the same defaults, so the behaviour exercised by the JVM tests is the
 * behaviour the application ships. An Android `Context` is introduced only when the first
 * Android-backed dependency needs one.
 *
 * @param dispatchers the coroutine dispatchers handed to repositories and ViewModels.
 * @param debug when `true`, requests and responses are logged at
 *   [HttpLoggingInterceptor.Level.HEADERS] with every sensitive header redacted.
 * @param logger the sink for the debug HTTP log. Tests pass a capturing logger to observe the
 *   redaction, and `debug = false` exercises the release branch.
 */
class DefaultAppContainer
internal constructor(
    override val dispatchers: DispatcherProvider = DefaultDispatcherProvider(),
    debug: Boolean = BuildConfig.DEBUG,
    logger: HttpLoggingInterceptor.Logger = HttpLoggingInterceptor.Logger.DEFAULT,
) : AppContainer {

    /**
     * Shared `kotlinx.serialization` configuration for every generated DTO.
     *
     * `ignoreUnknownKeys` keeps a newer server from breaking the client, `explicitNulls = false`
     * omits null fields instead of writing them, and `coerceInputValues` accepts a null in place of
     * a default value.
     */
    override val json: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    /**
     * Shared unauthenticated HTTP client.
     *
     * The client stores no cookies, follows redirects, and applies the shared timeouts. It is
     * created lazily so that launching the application does not initialize the TLS providers or
     * open a connection.
     */
    override val baseOkHttpClient: OkHttpClient by lazy {
        val userAgentInterceptor = Interceptor { chain ->
            chain.proceed(
                chain
                    .request()
                    .newBuilder()
                    .header("User-Agent", NetworkConfig.userAgent(BuildConfig.VERSION_NAME))
                    .build(),
            )
        }
        OkHttpClient.Builder()
            .cookieJar(CookieJar.NO_COOKIES)
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(NetworkConfig.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(NetworkConfig.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(NetworkConfig.WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor(userAgentInterceptor)
            .apply {
                if (debug) {
                    addInterceptor(
                        HttpLoggingInterceptor(logger).apply {
                            level = HttpLoggingInterceptor.Level.HEADERS
                            NetworkConfig.REDACTED_HEADERS.forEach { redactHeader(it) }
                        },
                    )
                }
            }
            .build()
    }

    /**
     * Creates a Retrofit instance for [baseUrl].
     *
     * The base URL is parsed as an [okhttp3.HttpUrl] so that only a well-formed HTTP or HTTPS URL
     * is accepted, and a missing trailing slash is added because Retrofit requires a base URL that
     * ends with `/`.
     *
     * @param baseUrl the configured Teldrive server base.
     */
    override fun createRetrofit(baseUrl: String): Retrofit {
        val url = baseUrl.toHttpUrl()
        require(url.query == null) {
            "The Teldrive server base must not contain a query string: $baseUrl"
        }
        require(url.fragment == null) {
            "The Teldrive server base must not contain a fragment: $baseUrl"
        }
        val normalized =
            if (url.encodedPath.endsWith("/")) {
                url
            } else {
                url.newBuilder().addPathSegment("").build()
            }
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(baseOkHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    /**
     * Creates a generated Retrofit API implementation for [serviceClass].
     *
     * The generated interfaces are instantiated directly through [retrofit2.Retrofit.create]; the
     * generator's own `ApiClient` auth wrappers are deliberately not used.
     */
    override fun <T> createApi(serviceClass: Class<T>, baseUrl: String): T =
        createRetrofit(baseUrl).create(serviceClass)
}
