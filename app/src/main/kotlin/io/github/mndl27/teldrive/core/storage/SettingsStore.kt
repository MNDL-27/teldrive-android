package io.github.mndl27.teldrive.core.storage

import androidx.datastore.core.DataStore
import androidx.datastore.core.FileStorage
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import java.io.File
import kotlinx.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class ThemeMode {
    @SerialName("system") System,
    @SerialName("light") Light,
    @SerialName("dark") Dark,
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = true,
)

@Serializable
internal data class StoredSettings(
    @SerialName("theme_mode") val themeMode: ThemeMode = ThemeMode.System,
    @SerialName("dynamic_color") val dynamicColor: Boolean = true,
)

/**
 * Persists the theme preference (D-07) over DataStore, following the [ProfileStore] pattern.
 *
 * Only `theme_mode` and `dynamic_color` are stored — no credentials or other secrets. The defaults
 * match the Phase 4 behavior: follow the system theme and allow dynamic color.
 */
class SettingsStore
private constructor(
    private val dataStore: DataStore<StoredSettings>,
) {
    constructor(
        file: File,
        scope: CoroutineScope,
    ) : this(settingsDataStore({ file }, settingsJson(), scope.coroutineContext))

    val settings: Flow<UserSettings> =
        dataStore.data.map {
            UserSettings(themeMode = it.themeMode, dynamicColor = it.dynamicColor)
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.updateData { it.copy(themeMode = mode) }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.updateData { it.copy(dynamicColor = enabled) }
    }

    companion object {
        fun create(
            produceFile: () -> File,
            json: Json,
            dispatchers: DispatcherProvider,
            job: Job = SupervisorJob(),
        ): SettingsStore = SettingsStore(settingsDataStore(produceFile, json, dispatchers.io + job))
    }
}

private fun settingsJson(): Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}

private fun settingsDataStore(
    produceFile: () -> File,
    json: Json,
    context: CoroutineContext,
): DataStore<StoredSettings> =
    DataStore.Builder(
            FileStorage(
                serializer =
                    JsonDataSerializer(json, StoredSettings.serializer(), StoredSettings()),
                produceFile = produceFile,
            ),
            context,
        )
        .setCorruptionHandler(ReplaceFileCorruptionHandler { StoredSettings() })
        .build()
