package io.github.mndl27.teldrive.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.mndl27.teldrive.R
import io.github.mndl27.teldrive.core.ui.theme.TeldriveTheme

@Composable
internal fun ServerSummary(
    baseUrl: String,
    version: String?,
    description: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    OledGroupedCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsIconBadge(
                iconRes = R.drawable.ic_cloud_server,
                backgroundColor = colors.accentFill,
                iconTint = colors.onAccent,
                size = 44.dp,
                cornerRadius = 11.dp,
                iconSize = 24.dp,
            )
            Column(
                modifier = Modifier.weight(1f).padding(start = 14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_server_card_title),
                    style = type.titleMedium,
                    color = colors.textPrimary,
                )
                Text(
                    text = baseUrl.isolatedUrl(isRtl),
                    style = type.monoMeta.copy(textDirection = TextDirection.Ltr),
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (version != null) {
                    val normalizedVersion = normalizeServerVersion(version)
                    Text(
                        text =
                            stringResource(R.string.login_version_inline, normalizedVersion)
                                .isolatedUrl(isRtl),
                        style = type.monoMeta.copy(textDirection = TextDirection.Ltr),
                        color = colors.green,
                    )
                }
                if (description != null) {
                    Text(description, style = type.bodySecondary, color = colors.textSecondary)
                }
            }
        }
        OledInsetDivider(startIndent = 16.dp, endIndent = 16.dp)
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
internal fun SessionNotice(message: String, isError: Boolean = false) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    val containerColor = if (isError) colors.errorContainer else colors.surfaceGrouped
    val textColor = if (isError) colors.onErrorContainer else colors.textPrimary
    val dotColor = if (isError) colors.red else colors.green
    val borderColor = if (isError) colors.red.copy(alpha = 0.35f) else colors.divider
    OledGroupedCard(
        modifier = Modifier.announceChanges(),
        containerColor = containerColor,
        contentColor = textColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier.size(8.dp).background(dotColor, CircleShape).clearAndSetSemantics {},
            )
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                style = type.bodySecondary,
                color = textColor,
            )
        }
    }
}

@Composable
internal fun InlineProgress(label: String) {
    Row(
        modifier = Modifier.announceChanges(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp).clearAndSetSemantics {},
            color = LocalContentColor.current,
            strokeWidth = 2.dp,
        )
        Text(label)
    }
}
