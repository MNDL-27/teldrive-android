package io.github.mndl27.teldrive

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.mndl27.teldrive.core.storage.ThemeMode
import io.github.mndl27.teldrive.core.storage.UserSettings
import io.github.mndl27.teldrive.core.ui.theme.TeldriveTheme
import io.github.mndl27.teldrive.navigation.TeldriveNavHost
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.retryWhen

/**
 * The single launcher activity of the application (D-25).
 *
 * The activity stays deliberately thin: it turns on edge-to-edge drawing, syncs system bar icon
 * contrast whenever the persisted theme overrides dark/light mode, and hands the window to
 * [TeldriveTheme] and [TeldriveNavHost].
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as TeldriveApp).container
        setContent {
            val settingsFlow =
                remember(container) {
                    container.settingsStore.settings.retryWhen { cause, _ ->
                        if (cause is IOException) {
                            emit(UserSettings())
                            delay(1_000L)
                            true
                        } else {
                            false
                        }
                    }
                }
            val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = UserSettings())
            val systemDark = isSystemInDarkTheme()
            val darkTheme =
                when (settings.themeMode) {
                    ThemeMode.System -> systemDark
                    ThemeMode.Light -> false
                    ThemeMode.Dark -> true
                }
            DisposableEffect(darkTheme) {
                val barStyle =
                    if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
                onDispose {}
            }
            TeldriveTheme(
                darkTheme = darkTheme,
                dynamicColor = settings.dynamicColor,
            ) {
                TeldriveNavHost(container)
            }
        }
    }
}
