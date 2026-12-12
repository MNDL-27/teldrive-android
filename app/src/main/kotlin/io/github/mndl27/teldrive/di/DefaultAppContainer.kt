package io.github.mndl27.teldrive.di

import android.content.Context
import io.github.mndl27.teldrive.BuildConfig
import io.github.mndl27.teldrive.core.dispatchers.DefaultDispatcherProvider
import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import io.github.mndl27.teldrive.core.network.NetworkConfig
import io.github.mndl27.teldrive.core.network.interceptors.AuthInterceptor
import io.github.mndl27.teldrive.core.network.interceptors.DynamicBaseUrlInterceptor
import io.github.mndl27.teldrive.core.session.SessionManager
import io.github.mndl27.teldrive.core.storage.AeadProvider
import io.github.mndl27.teldrive.core.storage.AndroidTinkAeadProvider
import io.github.mndl27.teldrive.core.storage.CredentialStore
import io.github.mndl27.teldrive.core.storage.ProfileStore
import io.github.mndl27.teldrive.core.storage.SettingsStore
import io.github.mndl27.teldrive.data.repository.LegacyAuthRepository
import io.github.mndl27.teldrive.data.repository.LegacyFileRepository
import io.github.mndl27.teldrive.data.repository.ModernAuthRepository
import io.github.mndl27.teldrive.data.repository.ModernFileRepository
import io.github.mndl27.teldrive.data.repository.ServerHealthRepository
import java.io.File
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
 * Android-backed dependencies and HTTP clients are initialized lazily.
 */
class DefaultAppContainer
internal constructor(
    override val dispatchers: DispatcherProvider = DefaultDispatcherProvider(),
    private val debug: Boolean = BuildConfig.DEBUG,
    private val logger: HttpLoggingInterceptor.Logger = HttpLoggingInterceptor.Logger.DEFAULT,
    private val storageDirProvider: () -> File = { error("Storage directory is unavailable") },
    private val aeadProvider: AeadProvider? = null,
) : AppContainer {
    constructor(
        applicationContext: Context,
        dispatchers: DispatcherProvider = DefaultDispatcherProvider(),
        debug: Boolean = BuildConfig.DEBUG,
        logger: HttpLoggingInterceptor.Logger = HttpLoggingInterceptor.Logger.DEFAULT,
    ) : this(
        dispatchers,
        debug,
        logger,
        { File(applicationContext.filesDir, "datastore") },
        AndroidTinkAeadProvider(applicationContext, dispatchers),
    )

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

    override val profileStore: ProfileStore by lazy {
        ProfileStore.create({ File(storageDirProvider(), "profiles.pb") }, json, dispatchers)
    }

    override val credentialStore: CredentialStore by lazy {
        CredentialStore(
            { File(storageDirProvider(), "credentials.pb") },
            json,
            requireNotNull(aeadProvider),
            dispatchers,
        )
    }

    override val settingsStore: SettingsStore by lazy {
        SettingsStore.create({ File(storageDirProvider(), "settings.pb") }, json, dispatchers)
    }

    override val sessionManager: SessionManager by lazy {
        SessionManager(profileStore, credentialStore, dispatchers)
    }

    override val serverHealthRepository: ServerHealthRepository by lazy {
        ServerHealthRepository(::createProbeRetrofit, dispatchers)
    }

    override val modernAuthRepository: ModernAuthRepository by lazy {
        ModernAuthRepository(
            ::createAuthenticatedRetrofit,
            ::createRefreshRetrofit,
            json,
            dispatchers,
        )
    }

    override val legacyAuthRepository: LegacyAuthRepository by lazy {
        LegacyAuthRepository(
            webSocketOkHttpClient,
            ::createAuthenticatedRetrofit,
            json,
            dispatchers,
        )
    }

    override val modernFileRepository: ModernFileRepository by lazy {
        ModernFileRepository(::createAuthenticatedRetrofit, dispatchers)
    }

    override val legacyFileRepository: LegacyFileRepository by lazy {
        LegacyFileRepository(::createAuthenticatedRetrofit, dispatchers)
    }

    override val baseOkHttpClient: OkHttpClient by lazy {
        baseClientBuilder().followRedirects(true).followSslRedirects(true).withLogging().build()
    }

    override val authenticatedOkHttpClient: OkHttpClient by lazy {
        baseClientBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor(DynamicBaseUrlInterceptor(sessionManager))
            .addInterceptor(AuthInterceptor(sessionManager, modernAuthRepository))
            .withLogging()
            .build()
    }

    override val webSocketOkHttpClient: OkHttpClient by lazy {
        authenticatedOkHttpClient
            .newBuilder()
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(25, TimeUnit.SECONDS)
            .build()
    }

    // Refresh runs while an authenticated call is waiting on its interceptor.
    private val refreshOkHttpClient: OkHttpClient by lazy {
        baseClientBuilder().followRedirects(false).followSslRedirects(false).withLogging().build()
    }

    override val probeOkHttpClient: OkHttpClient by lazy {
        val timeout = NetworkConfig.PROBE_TIMEOUT_SECONDS
        baseClientBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(timeout, TimeUnit.SECONDS)
            .readTimeout(timeout, TimeUnit.SECONDS)
            .writeTimeout(timeout, TimeUnit.SECONDS)
            .callTimeout(timeout, TimeUnit.SECONDS)
            .withLogging()
            .build()
    }

    private fun baseClientBuilder(): OkHttpClient.Builder =
        OkHttpClient.Builder()
            .cookieJar(CookieJar.NO_COOKIES)
            .connectTimeout(NetworkConfig.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(NetworkConfig.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(NetworkConfig.WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .addInterceptor(
                Interceptor { chain ->
                    val request =
                        chain
                            .request()
                            .newBuilder()
                            .header("User-Agent", NetworkConfig.userAgent(BuildConfig.VERSION_NAME))
                            .build()
                    chain.proceed(request)
                },
            )

    private fun OkHttpClient.Builder.withLogging(): OkHttpClient.Builder = apply {
        if (debug) {
            addInterceptor(
                HttpLoggingInterceptor(logger).apply {
                    level = HttpLoggingInterceptor.Level.HEADERS
                    NetworkConfig.REDACTED_HEADERS.forEach(::redactHeader)
                },
            )
        }
    }

    override fun createRetrofit(baseUrl: String): Retrofit =
        createRetrofit(baseUrl, baseOkHttpClient)

    override fun createProbeRetrofit(baseUrl: String): Retrofit =
        createRetrofit(baseUrl, probeOkHttpClient)

    private fun createRefreshRetrofit(baseUrl: String): Retrofit =
        createRetrofit(baseUrl, refreshOkHttpClient)

    private val authenticatedRetrofit by lazy {
        createRetrofit(NetworkConfig.AUTHENTICATED_BASE_URL, authenticatedOkHttpClient)
    }

    override fun createAuthenticatedRetrofit(): Retrofit = authenticatedRetrofit

    override fun <T> createAuthenticatedApi(serviceClass: Class<T>): T =
        createAuthenticatedRetrofit().create(serviceClass)

    private fun createRetrofit(baseUrl: String, client: OkHttpClient): Retrofit {
        val url = baseUrl.toHttpUrl()
        require(url.query == null) { "The Teldrive server base must not contain a query string" }
        require(url.fragment == null) { "The Teldrive server base must not contain a fragment" }
        require(url.encodedUsername.isEmpty() && url.encodedPassword.isEmpty()) {
            "The Teldrive server base must not contain sign-in details"
        }
        val normalized =
            if (url.encodedPath.endsWith("/")) url else url.newBuilder().addPathSegment("").build()
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(client)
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
