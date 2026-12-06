package io.github.mndl27.teldrive

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
        setContent { TeldriveTheme { TeldriveNavHost(container) } }
    }
}
