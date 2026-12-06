package io.github.mndl27.teldrive.core.storage

import android.content.Context
import android.util.AtomicFile
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.TinkProtoKeysetFormat
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.aead.PredefinedAeadParameters
import com.google.crypto.tink.integration.android.AndroidKeystoreKmsClient
import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

interface AeadProvider {
    suspend fun getOrCreateAead(): Aead

    suspend fun reset()
}

class AndroidTinkAeadProvider(
    private val context: Context,
    private val dispatchers: DispatcherProvider,
) : AeadProvider {
    private val mutex = Mutex()
    private var cachedAead: Aead? = null

    override suspend fun getOrCreateAead(): Aead =
        withContext(dispatchers.io) {
            mutex.withLock {
                cachedAead
                    ?: try {
                        loadAead().also { cachedAead = it }
                    } catch (e: IOException) {
                        throw GeneralSecurityException("Unable to load the credential keyset", e)
                    } catch (e: ProviderException) {
                        throw GeneralSecurityException("Android Keystore unavailable", e)
                    }
            }
        }

    private fun loadAead(): Aead {
        val config = registry
        val masterAead = AndroidKeystoreKmsClient.getOrGenerateNewAeadKey(MASTER_KEY_URI)
        val file = keysetFile()
        val handle =
            if (file.exists()) {
                TinkProtoKeysetFormat.parseEncryptedKeyset(
                    file.readFully(),
                    masterAead,
                    KEYSET_ASSOCIATED_DATA,
                    config,
                )
            } else {
                val newHandle =
                    KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM, config)
                val ciphertext =
                    TinkProtoKeysetFormat.serializeEncryptedKeyset(
                        newHandle,
                        masterAead,
                        KEYSET_ASSOCIATED_DATA,
                        config,
                    )
                val output = file.startWrite()
                try {
                    output.write(ciphertext)
                    file.finishWrite(output)
                } catch (e: Exception) {
                    file.failWrite(output)
                    throw e
                }
                newHandle
            }
        return handle.getPrimitive(config, Aead::class.java)
    }

    override suspend fun reset() {
        withContext(dispatchers.io) {
            mutex.withLock {
                cachedAead = null
                val file = keysetFile()
                file.delete()
                if (file.exists())
                    throw GeneralSecurityException("Unable to remove the credential keyset")
                val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                keyStore.deleteEntry(MASTER_KEY_ALIAS)
            }
        }
    }

    private fun AtomicFile.exists() = baseFile.exists() || File(baseFile.path + ".bak").exists()

    private fun keysetFile() = AtomicFile(File(context.filesDir, "tink/credentials.keyset"))

    private companion object {
        const val MASTER_KEY_ALIAS = "teldrive_credentials"
        const val MASTER_KEY_URI = "android-keystore://$MASTER_KEY_ALIAS"
        val KEYSET_ASSOCIATED_DATA = "teldrive/credentials/keyset/v1".encodeToByteArray()
        val registry by lazy {
            AeadConfig.register()
            RegistryConfiguration.get()
        }
    }
}
