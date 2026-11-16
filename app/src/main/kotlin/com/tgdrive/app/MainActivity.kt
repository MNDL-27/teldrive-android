package com.tgdrive.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tgdrive.app.api.TeldriveClient
import com.tgdrive.app.auth.QrLoginScreen
import com.tgdrive.app.auth.TokenStore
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

                // First-run flag persisted on the device — onboarding shows
                // exactly once per install (or after a wipe of the app data).
                val prefs = remember { getSharedPreferences("td_onboard", Context.MODE_PRIVATE) }
                val onboardingShown = prefs.getBoolean("shown", false)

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
                    onboardingShown -> {
                        QrLoginScreen(host = tdHost, port = tdPort, onToken = { token ->
                            tokenStore.save(token)
                        })
                    }
                    else -> {
                        OnboardingScreen(context = this@MainActivity) {}
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(client: TeldriveClient, json: Json, onLogout: () -> Unit) {
    var files by remember { mutableStateOf<List<com.tgdrive.app.data.TeldriveFile>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        when (val r = client.listFiles(parentId = "0", path = "/")) {
            is TeldriveClient.Result.Ok -> {
                runCatching {
                    json.decodeFromString<com.tgdrive.app.data.TeldriveFilePage>(r.body).items
                }.onSuccess { files = it }
                    .onFailure { error = "parse: ${it.message}" }
                loading = false
            }
            TeldriveClient.Result.Unauthorized -> {
                error = "Session expired — log in again."
                loading = false
            }
            is TeldriveClient.Result.Error -> {
                error = r.message
                loading = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Teldrive") },
                actions = { TextButton(onClick = onLogout) { Text("Log out") } },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            when {
                loading -> Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.Center,
                ) { CircularProgressIndicator() }

                error != null -> Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(error ?: "", color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onLogout) { Text("Log out / Re-login") }
                }

                else -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                ) {
                    items(files) { f ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(f.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "• ${f.size / 1024 / 1024} MB",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
