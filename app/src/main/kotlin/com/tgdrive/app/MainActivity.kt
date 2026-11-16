package com.tgdrive.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.tgdrive.app.api.TeldriveClient
import com.tgdrive.app.auth.QrLoginScreen
import com.tgdrive.app.auth.TokenStore
import com.tgdrive.app.data.TeldriveFile
import kotlinx.serialization.json.Json

class MainActivity : ComponentActivity() {

    // ── Your teldrive instance ─────────────────────────────────────────────
    private val tdHost = "172.19.0.10"   // LAN IP; use tunnel hostname for remote
    private val tdPort = 8080
    private val tdApiBase = "http://$tdHost:$tdPort/api"
    // ───────────────────────────────────────────────────────────────────────

    private lateinit var tokenStore: TokenStore
    private val json = Json { ignoreUnknownKeys = true }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tokenStore = TokenStore(this)
        setContent {
            MaterialTheme {
                val client = TeldriveClient(tdApiBase) { tokenStore.load() }
                val loggedIn = tokenStore.load() != null
                var onboardingDone by remember { mutableStateOf(false) }

                when {
                    loggedIn -> {
                        FilesScreen(
                            client = client,
                            json = json,
                            onLogout = {
                                tokenStore.clear()
                            },
                        )
                    }
                    !onboardingDone -> {
                        OnboardingScreen(context = this@MainActivity) {
                            onboardingDone = true
                        }
                    }
                    else -> {
                        QrLoginScreen(
                            host = tdHost,
                            port = tdPort,
                            onToken = { token ->
                                tokenStore.save(token)
                            },
                        )
                    }
                }
            }
        }
    }
}
