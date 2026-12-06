package io.github.mndl27.teldrive.feature.auth

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.mndl27.teldrive.R
import io.github.mndl27.teldrive.core.ui.ServerFlowLayout
import io.github.mndl27.teldrive.core.ui.announceChanges
import io.github.mndl27.teldrive.core.ui.theme.TeldriveTheme

@Composable
internal fun LoginPlaceholderScreen(
    serverBaseUrl: String,
    lastVerifiedVersion: String?,
    showSessionExpiredNotice: Boolean,
    onChangeServer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ServerFlowLayout(modifier) {
        Text(
            stringResource(R.string.login_title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(16.dp))
        if (showSessionExpiredNotice) {
            Card(
                modifier = Modifier.fillMaxWidth().announceChanges(),
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
            ) {
                Text(
                    stringResource(R.string.login_session_expired),
                    Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(16.dp))
        }
        Text(stringResource(R.string.setup_server_url), style = MaterialTheme.typography.labelLarge)
        Text(
            serverBaseUrl,
            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
        )
        if (lastVerifiedVersion != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.login_version),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(lastVerifiedVersion, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(24.dp))
        Button(onClick = onChangeServer, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
            Text(stringResource(R.string.setup_edit_title))
        }
    }
}

@PreviewLightDark
@Composable
private fun LoginPreview() {
    TeldriveTheme(dynamicColor = false) {
        LoginPlaceholderScreen("https://drive.example.com/proxy", "2.0.14", true, {})
    }
}
