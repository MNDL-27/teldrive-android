package io.github.mndl27.teldrive.core.network.interceptors

import io.github.mndl27.teldrive.core.dispatchers.DefaultDispatcherProvider
import io.github.mndl27.teldrive.core.network.NetworkConfig
import io.github.mndl27.teldrive.core.session.ActiveRequestSnapshot
import io.github.mndl27.teldrive.core.session.SessionState
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.core.storage.TestAeadProvider
import io.github.mndl27.teldrive.di.DefaultAppContainer
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DynamicBaseUrlInterceptorTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun failsBeforeNetworkWithoutServerOrPublicHttpConsent() = runBlocking {
        val container = networkTestContainer(temporary)
        val session = container.sessionManager
        session.sessionState.first { it == SessionState.NeedsServerSetup }
        val client = container.authenticatedOkHttpClient
        val failure =
            assertThrows(IOException::class.java) { client.newCall(runtimeRequest()).execute() }
        assertEquals("No Teldrive server configured", failure.message)
        session.saveProfile(
            ServerProfile(baseUrl = "http://public.example:80", updatedAtEpochMs = 1),
        )
        val cleartext =
            assertThrows(IOException::class.java) { client.newCall(runtimeRequest()).execute() }
        assertEquals("Remote cleartext HTTP requires consent for this server", cleartext.message)
    }

    @Test
    fun rewritesOnlyPlaceholderApiAndPreservesEncodingAndCoherentTag() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val container = networkTestContainer(temporary)
            val profile =
                ServerProfile(baseUrl = server.url("/Tel%20Drive").toString(), updatedAtEpochMs = 1)
            container.sessionManager.saveProfile(profile)
            lateinit var actual: ActiveRequestSnapshot
            val client =
                container.authenticatedOkHttpClient
                    .newBuilder()
                    .addInterceptor { chain ->
                        actual =
                            requireNotNull(chain.request().tag(ActiveRequestSnapshot::class.java))
                        chain.proceed(chain.request())
                    }
                    .build()
            server.enqueue(MockResponse())
            client.newCall(runtimeRequest("v1/files/A%2FB?q=a%2Bb")).execute().close()
            assertEquals(
                "/Tel%20Drive/api/v1/files/A%2FB?q=a%2Bb",
                server.takeRequest(2, TimeUnit.SECONDS)?.target,
            )
            assertEquals(container.sessionManager.requestSnapshot(), actual)
            assertThrows(IOException::class.java) {
                client.newCall(Request.Builder().url(server.url("/api/v1/files")).build()).execute()
            }
            assertEquals(1, server.requestCount)
        }
    }
}

internal fun networkTestContainer(temporary: TemporaryFolder) =
    DefaultAppContainer(
        dispatchers = DefaultDispatcherProvider(),
        debug = false,
        storageDirProvider = { temporary.root },
        aeadProvider = TestAeadProvider(),
    )

internal fun runtimeRequest(path: String = "v1/files") =
    Request.Builder().url(NetworkConfig.AUTHENTICATED_BASE_URL + path).build()
