package io.github.mndl27.teldrive.feature.setup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.mndl27.teldrive.BuildConfig
import io.github.mndl27.teldrive.R
import io.github.mndl27.teldrive.core.network.NormalizedServerUrl
import io.github.mndl27.teldrive.core.network.UrlValidationError
import io.github.mndl27.teldrive.core.ui.OledGroupedCard
import io.github.mndl27.teldrive.core.ui.ServerFlowLayout
import io.github.mndl27.teldrive.core.ui.SettingsIconBadge
import io.github.mndl27.teldrive.core.ui.announceChanges
import io.github.mndl27.teldrive.core.ui.isolatedUrl
import io.github.mndl27.teldrive.core.ui.theme.TeldriveTheme
import io.github.mndl27.teldrive.data.repository.ProbeError
import io.github.mndl27.teldrive.data.repository.SUPPORTED_LEGACY_VERSION

@Composable
internal fun ServerSetupScreen(
    modifier: Modifier = Modifier,
    uiState: ServerSetupUiState = ServerSetupUiState(),
    onUrlChanged: (String) -> Unit = {},
    onConnect: () -> Unit = {},
    onCancel: () -> Unit = {},
    onConfirm: () -> Unit = {},
) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    ServerFlowLayout(modifier) {
        val edit = uiState.isEdit
        SettingsIconBadge(
            iconRes = R.drawable.ic_cloud_server,
            backgroundColor = colors.accentFill,
            iconTint = colors.onAccent,
            size = 48.dp,
            cornerRadius = 12.dp,
            iconSize = 26.dp,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(if (edit) R.string.setup_edit_title else R.string.setup_title),
            modifier = Modifier.semantics { heading() },
            style = type.largeTitle,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(if (edit) R.string.setup_edit_helper else R.string.setup_helper),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(24.dp))

        val errorText = uiState.inlineError?.let { setupErrorMessage(it) }
        val label = stringResource(R.string.setup_server_url)
        OutlinedTextField(
            value = uiState.rawInput,
            onValueChange = onUrlChanged,
            modifier =
                Modifier.fillMaxWidth().semantics { if (errorText != null) error(errorText) },
            enabled = !uiState.isSaving,
            label = { Text(label) },
            isError = uiState.inlineError is SetupInlineError.Validation,
            shape = RoundedCornerShape(14.dp),
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceGrouped,
                    unfocusedContainerColor = colors.surfaceGrouped,
                    disabledContainerColor = colors.surfaceGrouped,
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.divider,
                    errorBorderColor = colors.red,
                    cursorColor = colors.accent,
                ),
            textStyle = type.bodyPrimary.copy(textDirection = TextDirection.Ltr),
            singleLine = true,
            keyboardOptions =
                KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onConnect() }),
        )
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        uiState.normalizedPreview?.let { url ->
            Text(
                text = stringResource(R.string.setup_preview, url.isolatedUrl(isRtl)),
                modifier = Modifier.padding(top = 6.dp),
                style = type.monoMeta.copy(textDirection = TextDirection.Ltr),
                color = colors.textSecondary,
            )
        }
        if (errorText != null) {
            Text(
                text = errorText,
                modifier = Modifier.padding(top = 6.dp).announceChanges(),
                style = type.bodySecondary,
                color = colors.red,
            )
        }
        Spacer(Modifier.height(16.dp))

        val decision = uiState.pendingDecision
        if (decision != null) {
            SetupDecisionCard(decision, onConfirm)
        } else {
            ConnectionActions(uiState, onConnect = onConnect, onCancel = onCancel)
        }
    }
}

@Composable
private fun ConnectionActions(
    state: ServerSetupUiState,
    onConnect: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = TeldriveTheme.colors
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = onConnect,
            enabled = state.isConnectEnabled,
            shape = CircleShape,
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = colors.accentFill,
                    contentColor = colors.onAccent,
                    disabledContainerColor = colors.surfaceElevated,
                    disabledContentColor = colors.textSecondary,
                ),
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
            if (state.isProbing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp).clearAndSetSemantics {},
                    color = LocalContentColor.current,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                stringResource(
                    if (state.isProbing) R.string.setup_checking else R.string.setup_connect,
                ),
                Modifier.weight(1f, fill = false)
                    .then(
                        if (state.isProbing) Modifier.announceChanges() else Modifier,
                    ),
            )
        }
        if (state.isProbing) {
            val cancelDescription = stringResource(R.string.setup_cancel_cd)
            TextButton(
                onClick = onCancel,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.accent),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(
                    stringResource(R.string.setup_cancel),
                    Modifier.clearAndSetSemantics { contentDescription = cancelDescription },
                )
            }
        }
    }
}

@Composable
private fun SetupDecisionCard(decision: PendingDecision, onConfirm: () -> Unit) {
    val colors = TeldriveTheme.colors
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isRedirect = decision is PendingDecision.RedirectPrompt
    val badgeColor = if (isRedirect) colors.accentFill else colors.orange
    val badgeIcon = if (isRedirect) R.drawable.ic_cloud_server else R.drawable.ic_warning
    val badgeTint = if (isRedirect) colors.onAccent else Color.White
    OledGroupedCard(
        modifier = Modifier.announceChanges(),
        border = BorderStroke(0.5.dp, badgeColor.copy(alpha = 0.4f)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SettingsIconBadge(
                    iconRes = badgeIcon,
                    backgroundColor = badgeColor,
                    iconTint = badgeTint,
                )
                Text(
                    text =
                        stringResource(
                            when (decision) {
                                is PendingDecision.PublicCleartextConsent ->
                                    R.string.setup_cleartext_title
                                is PendingDecision.CompatibilityWarning ->
                                    if (decision.isDegraded) R.string.setup_degraded_title
                                    else R.string.setup_unknown_title
                                is PendingDecision.RedirectPrompt -> R.string.setup_redirect_title
                            },
                        ),
                    style = TeldriveTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
            }
            when (decision) {
                is PendingDecision.PublicCleartextConsent ->
                    WarningReason(
                        null,
                        stringResource(
                            R.string.setup_cleartext_body,
                            decision.normalized.baseUrl.isolatedUrl(isRtl),
                        ),
                    )
                is PendingDecision.CompatibilityWarning -> {
                    if (decision.isDegraded)
                        WarningReason(
                            null,
                            stringResource(R.string.setup_degraded_body),
                        )
                    if (decision.isUnknownVersion)
                        WarningReason(
                            if (decision.isDegraded) stringResource(R.string.setup_unknown_title)
                            else null,
                            stringResource(R.string.setup_unknown_body),
                        )
                }
                is PendingDecision.RedirectPrompt ->
                    WarningReason(
                        null,
                        stringResource(
                            R.string.setup_redirect_body,
                            decision.suggestedUrl.isolatedUrl(isRtl),
                        ),
                    )
            }
            Button(
                onClick = onConfirm,
                shape = CircleShape,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = colors.accentFill,
                        contentColor = colors.onAccent,
                    ),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(
                    stringResource(
                        if (isRedirect) R.string.setup_redirect_action else R.string.setup_continue,
                    ),
                )
            }
        }
    }
}

@Composable
private fun WarningReason(title: String?, body: String) {
    val colors = TeldriveTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
            )
        }
        Text(body, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
    }
}

@Composable
private fun setupErrorMessage(error: SetupInlineError): String =
    when (error) {
        SetupInlineError.ProfileSaveFailure -> stringResource(R.string.setup_error_save)
        is SetupInlineError.Validation ->
            stringResource(
                when (error.error) {
                    UrlValidationError.Blank -> R.string.setup_error_blank
                    UrlValidationError.InvalidUrl -> R.string.setup_error_invalid_url
                    UrlValidationError.UnsupportedScheme -> R.string.setup_error_scheme
                    UrlValidationError.HasQueryOrFragmentOrUserInfo ->
                        R.string.setup_error_components
                    UrlValidationError.DeepApiPath -> R.string.setup_error_deep_path
                },
            )
        is SetupInlineError.Probe ->
            when (val failure = error.error) {
                ProbeError.DnsFailure -> stringResource(R.string.setup_error_dns)
                ProbeError.ConnectionRefused -> stringResource(R.string.setup_error_connection)
                ProbeError.Timeout -> stringResource(R.string.setup_error_timeout)
                ProbeError.NotFound404 ->
                    stringResource(
                        R.string.setup_error_not_found,
                        SUPPORTED_LEGACY_VERSION,
                        BuildConfig.MIN_TELDRIVE_VERSION,
                    )
                ProbeError.InvalidResponse ->
                    stringResource(
                        R.string.setup_error_response,
                        SUPPORTED_LEGACY_VERSION,
                        BuildConfig.MIN_TELDRIVE_VERSION,
                    )
                ProbeError.BlockedRedirect -> stringResource(R.string.setup_error_redirect)
                ProbeError.CleartextConsentRequired,
                is ProbeError.OtherHttpOrNetwork -> stringResource(R.string.setup_error_network)
                is ProbeError.IncompatibleVersion ->
                    stringResource(
                        R.string.setup_error_version,
                        failure.actualVersion,
                        failure.minVersion,
                    )
                is ProbeError.UnsupportedLegacyVersion ->
                    stringResource(
                        R.string.setup_error_legacy_version,
                        failure.actualVersion,
                        SUPPORTED_LEGACY_VERSION,
                        BuildConfig.MIN_TELDRIVE_VERSION,
                    )
                is ProbeError.TlsCertificateError -> {
                    val message = stringResource(R.string.setup_error_tls)
                    if (failure.isLocalHost)
                        "$message ${stringResource(R.string.setup_error_tls_local)}"
                    else message
                }
            }
    }

@PreviewLightDark
@Composable
private fun SetupPreview() {
    TeldriveTheme(dynamicColor = false) { ServerSetupScreen() }
}

@PreviewLightDark
@Composable
private fun SetupWarningPreview() {
    TeldriveTheme(dynamicColor = false) {
        ServerSetupScreen(
            uiState =
                ServerSetupUiState(
                    rawInput = "http://drive.example.com",
                    pendingDecision =
                        PendingDecision.PublicCleartextConsent(
                            NormalizedServerUrl("http://drive.example.com", false, false),
                        ),
                ),
        )
    }
}
