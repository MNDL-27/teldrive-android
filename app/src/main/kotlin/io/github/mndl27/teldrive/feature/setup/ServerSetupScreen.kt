package io.github.mndl27.teldrive.feature.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.mndl27.teldrive.BuildConfig
import io.github.mndl27.teldrive.R
import io.github.mndl27.teldrive.core.ui.theme.TeldriveTheme

/**
 * The launch screen of the application (D-25, D-26).
 *
 * Phase 1 ships a placeholder shell only: the server setup and connection validation arrive in
 * Phase 2. The screen therefore renders the app identity, the running version, the targeted backend
 * contract and an explicit notice about what is still to come, so a device launch is verifiable
 * before any networking exists.
 *
 * The screen is deliberately stateless and context-free: it reads no `Context`, touches no
 * `SharedPreferences`, performs no network access and references no generated OpenAPI types
 * (ARCH-01). Every value it shows comes from the resource table, `BuildConfig` or a literal that
 * the Phase 2 flow will replace.
 */
@Composable
fun ServerSetupScreen(modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Target: Teldrive v2.0.14+",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Server setup & connection validation will arrive in Phase 2.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/**
 * Renders the setup shell in both the light and the dark variant of the Teldrive palette.
 *
 * Dynamic Color is disabled here so that the preview always shows the app's own fallback palette
 * instead of the IDE's wallpaper-derived scheme. The preview needs neither the Application nor a
 * network client.
 */
@PreviewLightDark
@Composable
private fun ServerSetupScreenPreview() {
    TeldriveTheme(dynamicColor = false) { ServerSetupScreen() }
}
