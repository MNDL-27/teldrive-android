package io.github.mndl27.teldrive.core.storage

import androidx.datastore.core.DataStore
import androidx.datastore.core.FileStorage
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val DEFAULT_PROFILE_ID = "default"

@Serializable
enum class ServerApiFamily {
    Modern,
    Legacy183,
}

@Serializable
data class ServerProfile(
    val profileId: String = DEFAULT_PROFILE_ID,
    val baseUrl: String,
    val allowCleartext: Boolean = false,
    val lastVerifiedVersion: String? = null,
    val updatedAtEpochMs: Long,
    val apiFamily: ServerApiFamily = ServerApiFamily.Modern,
)

@Serializable
internal data class StoredProfiles(
    val activeProfileId: String = DEFAULT_PROFILE_ID,
    val profiles: Map<String, ServerProfile> = emptyMap(),
    val generation: Long = 0,
)

data class ProfileSnapshot(
    val profile: ServerProfile?,
    val generation: Long,
    val corruptionEpoch: Long,
)

class ProfileStore
private constructor(
    private val dataStore: DataStore<StoredProfiles>,
    private val corruptionEpoch: () -> Long,
) {
    val snapshot: Flow<ProfileSnapshot> =
        dataStore.data.map {
            ProfileSnapshot(it.profiles[it.activeProfileId], it.generation, corruptionEpoch())
        }

    internal suspend fun readSnapshot(): ProfileSnapshot = snapshot.first()

    suspend fun save(profile: ServerProfile): Long =
        dataStore
            .updateData {
                it.copy(
                    activeProfileId = profile.profileId,
                    profiles = it.profiles + (profile.profileId to profile),
                    generation = it.generation + 1,
                )
            }
            .generation

    suspend fun clear(profileId: String = DEFAULT_PROFILE_ID): Long =
        dataStore
            .updateData {
                it.copy(profiles = it.profiles - profileId, generation = it.generation + 1)
            }
            .generation

    companion object {
        fun create(
            produceFile: () -> File,
            json: Json,
            dispatchers: DispatcherProvider,
            job: Job = SupervisorJob(),
        ): ProfileStore {
            // Keep the generation above every value observed or committed in this process.
            val generation = java.util.concurrent.atomic.AtomicLong()
            val epoch = java.util.concurrent.atomic.AtomicLong()
            val serializer = JsonDataSerializer(json, StoredProfiles.serializer(), StoredProfiles())
            val trackedSerializer =
                object : androidx.datastore.core.Serializer<StoredProfiles> by serializer {
                    override suspend fun readFrom(input: java.io.InputStream): StoredProfiles =
                        serializer.readFrom(input).also {
                            generation.accumulateAndGet(it.generation, ::maxOf)
                        }

                    override suspend fun writeTo(t: StoredProfiles, output: java.io.OutputStream) {
                        generation.accumulateAndGet(t.generation, ::maxOf)
                        serializer.writeTo(t, output)
                    }
                }
            val store =
                DataStore.Builder(
                        FileStorage(serializer = trackedSerializer, produceFile = produceFile),
                        dispatchers.io + job,
                    )
                    .setCorruptionHandler(
                        ReplaceFileCorruptionHandler {
                            epoch.incrementAndGet()
                            StoredProfiles(generation = generation.incrementAndGet())
                        },
                    )
                    .build()
            return ProfileStore(store, epoch::get)
        }
    }
}
