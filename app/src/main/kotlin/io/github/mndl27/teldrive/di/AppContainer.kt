package io.github.mndl27.teldrive.di

import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import io.github.mndl27.teldrive.core.network.NetworkConfig
import io.github.mndl27.teldrive.core.session.SessionManager
import io.github.mndl27.teldrive.core.storage.CredentialStore
import io.github.mndl27.teldrive.core.storage.ProfileStore
import io.github.mndl27.teldrive.core.storage.SettingsStore
import io.github.mndl27.teldrive.data.repository.LegacyAuthRepository
import io.github.mndl27.teldrive.data.repository.LegacyFileRepository
import io.github.mndl27.teldrive.data.repository.ModernAuthRepository
import io.github.mndl27.teldrive.data.repository.ModernFileRepository
import io.github.mndl27.teldrive.data.repository.ServerHealthRepository
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import retrofit2.Retrofit

/**
 * Root of the manual dependency-injection graph.
 *
 * The interface is the DI contract locked by decision `D-21`. Phases 2-4 consume it from the
 * [io.github.mndl27.teldrive.TeldriveApp] application instance instead of a `CompositionLocal`, so
 * repositories and ViewModels receive their collaborators through constructor injection.
 *
 * The container owns the process-wide [Json] instance, the shared base [OkHttpClient], the
 * [DispatcherProvider], and the factories that turn a server base URL into a configured Retrofit
 * instance or a generated API interface.
 */
interface AppContainer {

    /** Shared `kotlinx.serialization` configuration used by every generated DTO. */
    val json: Json

    /**
     * Shared base HTTP client.
     *
     * The client is unauthenticated: it carries no credentials and stores no cookies. The
     * authenticated client uses the saved server and credential policy.
     */
    val baseOkHttpClient: OkHttpClient

    /** Coroutine dispatchers available to repositories and ViewModels. */
    val dispatchers: DispatcherProvider

    val profileStore: ProfileStore
    val credentialStore: CredentialStore
    val settingsStore: SettingsStore
    val sessionManager: SessionManager
    val serverHealthRepository: ServerHealthRepository
    val authenticatedOkHttpClient: OkHttpClient
    val probeOkHttpClient: OkHttpClient
    val webSocketOkHttpClient: OkHttpClient
    val modernAuthRepository: ModernAuthRepository
    val legacyAuthRepository: LegacyAuthRepository
    val modernFileRepository: ModernFileRepository
    val legacyFileRepository: LegacyFileRepository

    fun createProbeRetrofit(baseUrl: String): Retrofit

    fun createAuthenticatedRetrofit(): Retrofit

    fun <T> createAuthenticatedApi(serviceClass: Class<T>): T

    /**
     * Creates a Retrofit instance for [baseUrl].
     *
     * @param baseUrl the configured Teldrive server base. A missing trailing slash is added
     *   automatically because Retrofit requires a base URL that ends with `/`.
     */
    fun createRetrofit(baseUrl: String = NetworkConfig.PLACEHOLDER_BASE_URL): Retrofit

    /**
     * Creates a generated Retrofit API implementation for [serviceClass].
     *
     * @param serviceClass the generated Retrofit interface to instantiate.
     * @param baseUrl the configured Teldrive server base.
     */
    fun <T> createApi(
        serviceClass: Class<T>,
        baseUrl: String = NetworkConfig.PLACEHOLDER_BASE_URL,
    ): T
}

/**
 * Reified convenience overload of [AppContainer.createApi].
 *
 * ```kotlin
 * val api = container.createApi<SystemApi>("https://teldrive.example/api/")
 * ```
 *
 * @param baseUrl the configured Teldrive server base.
 */
inline fun <reified T> AppContainer.createApi(
    baseUrl: String = NetworkConfig.PLACEHOLDER_BASE_URL,
): T = createApi(T::class.java, baseUrl)

inline fun <reified T> AppContainer.createAuthenticatedApi(): T =
    createAuthenticatedApi(T::class.java)
