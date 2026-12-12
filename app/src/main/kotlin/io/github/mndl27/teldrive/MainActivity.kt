package io.github.mndl27.teldrive

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mndl27.teldrive.core.storage.ThemeMode
import io.github.mndl27.teldrive.core.storage.UserSettings
import io.github.mndl27.teldrive.core.ui.theme.TeldriveTheme
import io.github.mndl27.teldrive.navigation.TeldriveNavHost

/**
 * The single launcher activity of the application (D-25).
 *
 * The activity stays deliberately thin: it turns on edge-to-edge drawing and hands the window to
 * [TeldriveTheme] and [TeldriveNavHost]. All navigation state lives in the Compose hierarchy, so
 * the Activity survives recreation without carrying any state of its own.
 *
 * The [io.github.mndl27.teldrive.TeldriveApp] application has already created the
 * [io.github.mndl27.teldrive.di.AppContainer] in `onCreate()` before this Activity starts, so the
 * container is available to every screen. No server state and no network access live here.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as TeldriveApp).container
        setContent {
            // The persisted preference starts at the Phase 4 defaults (system theme, dynamic
            // color) and updates once the store emits, so the first frame matches prior behavior.
            val settings by
                container.settingsStore.settings.collectAsStateWithLifecycle(
                    initialValue = UserSettings(),
                )
            val systemDark = isSystemInDarkTheme()
            TeldriveTheme(
                darkTheme =
                    when (settings.themeMode) {
                        ThemeMode.System -> systemDark
                        ThemeMode.Light -> false
                        ThemeMode.Dark -> true
                    },
                dynamicColor = settings.dynamicColor,
            ) {
                TeldriveNavHost(container)
            }
        }
    }
}
