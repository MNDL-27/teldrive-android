package io.github.mndl27.teldrive.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.mndl27.teldrive.R

@Composable
internal fun ServerSummary(
    baseUrl: String,
    version: String?,
    description: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = colors.surfaceVariant,
                contentColor = colors.onSurfaceVariant,
            ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (description != null) Text(description, style = type.bodyMedium)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.setup_server_url), style = type.labelLarge)
                Text(
                    baseUrl.isolatedUrl(LocalLayoutDirection.current == LayoutDirection.Rtl),
                    style = type.bodyMedium.copy(textDirection = TextDirection.Ltr),
                )
            }
            if (version != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.login_version), style = type.labelLarge)
                    Text(version, style = type.bodyMedium)
                }
            }
            content()
        }
    }
}

@Composable
internal fun SessionNotice(message: String, isError: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth().announceChanges(),
        colors =
            CardDefaults.cardColors(
                containerColor = if (isError) colors.errorContainer else colors.surfaceVariant,
                contentColor = if (isError) colors.onErrorContainer else colors.onSurfaceVariant,
            ),
    ) {
        Text(message, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun InlineProgress(label: String) {
    Row(
        modifier = Modifier.announceChanges(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(Modifier.size(16.dp).clearAndSetSemantics {}, strokeWidth = 2.dp)
        Text(label)
    }
}
