package io.github.mndl27.teldrive.core.storage

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.FileStorage
import androidx.datastore.tink.AeadSerializer
import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.ProviderException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

data class CredentialSnapshot(val credential: Credential?, val generation: Long)

class CredentialStore(
    private val produceFile: () -> File,
    private val json: Json,
    private val aeadProvider: AeadProvider,
    private val dispatchers: DispatcherProvider,
    private val parentJob: Job? = null,
) {
    private val mutex = Mutex()
    private val updates = MutableStateFlow<CredentialSnapshot?>(null)
    private var store: Pair<DataStore<StoredCredentials>, Job>? = null
    private var generation = 0L
    private var recoveryFailure: Exception? = null

    val snapshot: Flow<CredentialSnapshot> = flow {
        emit(readSnapshot())
        emitAll(updates.filterNotNull())
    }

    internal suspend fun readSnapshot(): CredentialSnapshot =
        withContext(dispatchers.io) {
            mutex.withLock {
                if (store == null && !produceFile().exists())
                    return@withLock publish(StoredCredentials())
                try {
                    publish(dataStore().data.first())
                } catch (e: GeneralSecurityException) {
                    recover(e)
                } catch (e: CorruptionException) {
                    recover(e)
                }
            }
        }

    suspend fun save(profileId: String, credential: Credential): Long =
        modify(requireEncryption = true) { current ->
                current.copy(
                    credentials = current.credentials + (profileId to credential),
                    generations = current.generations + (profileId to nextGeneration()),
                )
            }
            .generations
            .getValue(profileId)

    suspend fun clear(profileId: String = DEFAULT_PROFILE_ID) {
        modify { current -> current.withoutCredential(profileId) }
    }

    suspend fun clearIfMatches(
        profileId: String,
        expectedCredential: Credential,
        expectedGeneration: Long,
    ): Boolean {
        var matched = false
        val result = modify { current ->
            matched =
                current.credentials[profileId] == expectedCredential &&
                    current.generations[profileId] == expectedGeneration
            if (matched) current.withoutCredential(profileId) else current
        }
        return matched && result.generations[profileId] != null
    }

    suspend fun reset() =
        withContext(dispatchers.io) {
            mutex.withLock {
                withContext(NonCancellable) {
                    discardStore()
                    publish(StoredCredentials())
                    recoveryFailure?.let {
                        throw IOException("Unable to reset credential storage", it)
                    }
                }
            }
        }

    private suspend fun modify(
        requireEncryption: Boolean = false,
        transform: (StoredCredentials) -> StoredCredentials,
    ): StoredCredentials =
        withContext(dispatchers.io) {
            mutex.withLock {
                if (!requireEncryption && store == null && !produceFile().exists()) {
                    return@withLock StoredCredentials()
                }
                try {
                    dataStore()
                        .updateData { current ->
                            trackGeneration(current)
                            transform(current)
                        }
                        .also { publish(it) }
                } catch (e: GeneralSecurityException) {
                    recover(e)
                    if (requireEncryption || recoveryFailure != null)
                        throw IOException("Credential storage unavailable", e)
                    StoredCredentials()
                } catch (e: CorruptionException) {
                    recover(e)
                    if (requireEncryption || recoveryFailure != null)
                        throw IOException("Credential storage unavailable", e)
                    StoredCredentials()
                }
            }
        }

    private fun StoredCredentials.withoutCredential(profileId: String): StoredCredentials {
        if (profileId !in credentials) return this
        return copy(
            credentials = credentials - profileId,
            generations = generations + (profileId to nextGeneration()),
        )
    }

    private fun nextGeneration() = ++generation

    private fun trackGeneration(data: StoredCredentials) {
        data.generations.values.maxOrNull()?.let { generation = maxOf(generation, it) }
    }

    private fun publish(data: StoredCredentials): CredentialSnapshot {
        trackGeneration(data)
        return CredentialSnapshot(
                data.credentials[DEFAULT_PROFILE_ID],
                data.generations[DEFAULT_PROFILE_ID] ?: generation,
            )
            .also { updates.value = it }
    }

    private suspend fun dataStore(): DataStore<StoredCredentials> {
        store?.let {
            return it.first
        }
        recoveryFailure?.let { throw GeneralSecurityException("Credential reset failed", it) }
        val serializer =
            AeadSerializer(
                aeadProvider.getOrCreateAead(),
                JsonDataSerializer(json, StoredCredentials.serializer(), StoredCredentials()),
                "teldrive/credentials/v1".encodeToByteArray(),
            )
        val job = SupervisorJob(parentJob)
        return DataStore.Builder(
                FileStorage(serializer = serializer, produceFile = produceFile),
                dispatchers.io + job,
            )
            .build()
            .also { store = it to job }
    }

    private suspend fun recover(cause: Exception): CredentialSnapshot =
        withContext(NonCancellable) {
            if (recoveryFailure == null) {
                discardStore()
                recoveryFailure?.addSuppressed(cause)
            }
            publish(StoredCredentials())
        }

    private suspend fun discardStore() {
        store?.second?.cancelAndJoin()
        store = null
        nextGeneration()
        val file = produceFile()
        recoveryFailure =
            try {
                if (!file.delete() && file.exists())
                    throw IOException("Unable to remove credential data")
                aeadProvider.reset()
                null
            } catch (e: GeneralSecurityException) {
                e
            } catch (e: IOException) {
                e
            } catch (e: ProviderException) {
                e
            }
    }
}
