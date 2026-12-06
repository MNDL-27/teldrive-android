package io.github.mndl27.teldrive.core.storage

import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher

internal fun testDispatchers(dispatcher: CoroutineDispatcher) =
    object : DispatcherProvider {
        override val io = dispatcher
        override val default = dispatcher
        override val main = dispatcher
    }

internal class TestAeadProvider(private var aead: Aead = newTestAead()) : AeadProvider {
    var resets = 0
        private set

    override suspend fun getOrCreateAead(): Aead = aead

    override suspend fun reset() {
        resets++
        aead = newTestAead()
    }
}

internal fun newTestAead(): Aead {
    AeadConfig.register()
    val config = RegistryConfiguration.get()
    return KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM, config)
        .getPrimitive(config, Aead::class.java)
}
