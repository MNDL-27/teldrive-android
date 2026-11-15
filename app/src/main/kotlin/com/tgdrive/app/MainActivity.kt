package com.tgdrive.app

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
import com.tgdrive.app.auth.QrLogin
import com.tgdrive.app.auth.TokenStore
import com.tgdrive.app.data.TeldriveFile
import kotlinx.coroutines.launch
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
                var loggedIn by remember { mutableStateOf(tokenStore.load() != null) }

                if (loggedIn) {
                    FilesScreen(
                        client = client,
                        json = json,
                        onLogout = {
                            tokenStore.clear()
                            loggedIn = false
                        },
                    )
                } else {
                    QrLoginScreen(
                        host = tdHost,
                        port = tdPort,
                        onToken = { token ->
                            tokenStore.save(token)
                            loggedIn = true
                        },
                    )
                }
            }
        }
    }
}

// ── QR login screen ──────────────────────────────────────────────────────────

@Composable
fun QrLoginScreen(host: String, port: Int, onToken: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val qrLogin = remember { QrLogin(host, port) }
    val state by qrLogin.state.collectAsState()

    LaunchedEffect(Unit) { qrLogin.run(scope) }
    LaunchedEffect(state) {
        (state as? QrLogin.State.Authenticated)?.let { onToken(it.token) }
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(24.dp).fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Teldrive Login", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(16.dp))
            Text(
                "Connect to: $host:$port",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))

            when (val s = state) {
                QrLogin.State.Idle -> CircularProgressIndicator()
                QrLogin.State.Connecting -> {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(8.dp))
                    Text("Connecting…", style = MaterialTheme.typography.bodyMedium)
                }
                is QrLogin.State.QrReady -> {
                    Text("Scanning QR…", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        s.payload.take(400),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                QrLogin.State.Scanning -> {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Waiting for Telegram confirmation…\nScan the QR code with the Telegram app on your phone.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
                is QrLogin.State.Authenticated -> Unit
                is QrLogin.State.Failed -> {
                    Text(
                        "Failed: ${s.reason}",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { qrLogin.run(scope) }) { Text("Retry") }
                }
            }
        }
    }
}

// ── Files screen ──────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(client: TeldriveClient, json: Json, onLogout: () -> Unit) {
    var files by remember { mutableStateOf<List<TeldriveFile>>(emptyList()) }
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
                                        "${f.size / 1024 / 1024} MB · ${f.mimeType}",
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
