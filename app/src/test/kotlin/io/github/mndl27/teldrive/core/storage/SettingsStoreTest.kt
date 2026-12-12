package io.github.mndl27.teldrive.core.storage

import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsStoreTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun freshStoreReportsPhase4Defaults() {
        runTest {
            val file = File(temporary.root, "settings.pb")
            val dispatchers = testDispatchers(StandardTestDispatcher(testScheduler))
            val job = SupervisorJob()
            try {
                val store = SettingsStore.create({ file }, Json, dispatchers, job)
                assertEquals(
                    UserSettings(themeMode = ThemeMode.System, dynamicColor = true),
                    store.settings.first(),
                )
            } finally {
                job.cancelAndJoin()
            }
        }
    }

    @Test
    fun themeModeAndDynamicColorPersistAcrossStoreInstances() {
        runTest {
            val file = File(temporary.root, "settings.pb")
            val dispatchers = testDispatchers(StandardTestDispatcher(testScheduler))
            val firstJob = SupervisorJob()
            val first = SettingsStore.create({ file }, Json, dispatchers, firstJob)
            first.setThemeMode(ThemeMode.Dark)
            first.setDynamicColor(false)
            assertEquals(
                UserSettings(themeMode = ThemeMode.Dark, dynamicColor = false),
                first.settings.first(),
            )
            firstJob.cancelAndJoin()

            val secondJob = SupervisorJob()
            val reopened = SettingsStore(file, CoroutineScope(secondJob + dispatchers.io))
            try {
                assertEquals(
                    UserSettings(themeMode = ThemeMode.Dark, dynamicColor = false),
                    reopened.settings.first(),
                )
            } finally {
                secondJob.cancelAndJoin()
            }
        }
    }

    @Test
    fun settingsFlowEmitsUpdates() {
        runTest {
            val file = File(temporary.root, "settings.pb")
            val dispatchers = testDispatchers(StandardTestDispatcher(testScheduler))
            val job = SupervisorJob()
            val store = SettingsStore.create({ file }, Json, dispatchers, job)
            val emissions = mutableListOf<UserSettings>()
            val collection = launch { store.settings.collect { emissions.add(it) } }
            try {
                advanceUntilIdle()
                assertEquals(listOf(UserSettings()), emissions)
                store.setThemeMode(ThemeMode.Dark)
                advanceUntilIdle()
                assertEquals(
                    listOf(
                        UserSettings(),
                        UserSettings(themeMode = ThemeMode.Dark, dynamicColor = true),
                    ),
                    emissions,
                )
                store.setDynamicColor(false)
                advanceUntilIdle()
                assertEquals(
                    listOf(
                        UserSettings(),
                        UserSettings(themeMode = ThemeMode.Dark, dynamicColor = true),
                        UserSettings(themeMode = ThemeMode.Dark, dynamicColor = false),
                    ),
                    emissions,
                )
            } finally {
                collection.cancelAndJoin()
                job.cancelAndJoin()
            }
        }
    }
}
