package io.github.mndl27.teldrive.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mndl27.teldrive.BuildConfig
import io.github.mndl27.teldrive.R
import io.github.mndl27.teldrive.core.storage.ThemeMode
import io.github.mndl27.teldrive.core.storage.UserSettings
import io.github.mndl27.teldrive.core.ui.IosSegmentedControl
import io.github.mndl27.teldrive.core.ui.IosSwitch
import io.github.mndl27.teldrive.core.ui.OledGroupedCard
import io.github.mndl27.teldrive.core.ui.OledInsetDivider
import io.github.mndl27.teldrive.core.ui.SessionNotice
import io.github.mndl27.teldrive.core.ui.SettingsIconBadge
import io.github.mndl27.teldrive.core.ui.isolatedUrl
import io.github.mndl27.teldrive.core.ui.normalizeServerVersion
import io.github.mndl27.teldrive.core.ui.theme.IosBlue
import io.github.mndl27.teldrive.core.ui.theme.IosGreen
import io.github.mndl27.teldrive.core.ui.theme.IosOrange
import io.github.mndl27.teldrive.core.ui.theme.IosRed
import io.github.mndl27.teldrive.core.ui.theme.TeldriveTheme
import kotlinx.coroutines.delay

/**
 * iOS-OLED Settings screen (Spec Section 5), pushed above Files; `< Files` and system Back pop back
 * to Files with browse state intact.
 */
@Composable
internal fun SettingsScreen(
    model: SettingsViewModel,
    uiState: SettingsUiState,
    userSettings: UserSettings,
    serverBaseUrl: String,
    lastVerifiedVersion: String?,
    authMethodLabel: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var copiedNotice by rememberSaveable { mutableStateOf(false) }
    var copyNonce by rememberSaveable { mutableStateOf(0) }

    LaunchedEffect(copyNonce) {
        if (copiedNotice) {
            delay(3_000)
            copiedNotice = false
        }
    }

    SettingsContent(
        uiState = uiState,
        userSettings = userSettings,
        serverBaseUrl = serverBaseUrl,
        lastVerifiedVersion = lastVerifiedVersion,
        authMethodLabel = authMethodLabel,
        copiedNotice = copiedNotice,
        onBack = onBack,
        onCopyUrl = {
            if (copyServerUrl(context, serverBaseUrl)) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                copiedNotice = true
                copyNonce += 1
            }
        },
        onVerifySession = model::verifySession,
        onSelectThemeMode = model::setThemeMode,
        onToggleDynamicColor = model::setDynamicColor,
        onRequestDialog = model::requestDialog,
        modifier = modifier,
    )

    val dialog = uiState.activeDialog
    if (dialog != null) {
        SettingsConfirmationAlert(
            dialog = dialog,
            onConfirm = model::confirmDialog,
            onDismiss = model::dismissDialog,
        )
    }
}

@Composable
private fun SettingsContent(
    uiState: SettingsUiState,
    userSettings: UserSettings,
    serverBaseUrl: String,
    lastVerifiedVersion: String?,
    authMethodLabel: String,
    copiedNotice: Boolean,
    onBack: () -> Unit,
    onCopyUrl: () -> Unit,
    onVerifySession: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onRequestDialog: (SettingsConfirmationDialog) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    val haptic = LocalHapticFeedback.current
    val isLargeFontScale = LocalConfiguration.current.fontScale >= 1.3f

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { insets ->
        Column(
            modifier =
                Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets).imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier =
                    Modifier.widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
            ) {
                SettingsTopBackBar(onBack = onBack)
                Text(
                    text = stringResource(R.string.settings_title),
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .semantics { heading() },
                    style = type.largeTitle,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(12.dp))

                ServerConnectionHeroCard(
                    serverBaseUrl = serverBaseUrl,
                    lastVerifiedVersion = lastVerifiedVersion,
                    authMethodLabel = authMethodLabel,
                    isVerifying = uiState.isVerifyingSession,
                    isBusy = uiState.isBusy,
                    onCopyUrl = onCopyUrl,
                    onVerify = onVerifySession,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )

                val feedbackMessage =
                    when (val feedback = uiState.feedback) {
                        is SettingsSessionFeedback.SessionActive ->
                            feedback.accountLabel?.let {
                                stringResource(R.string.files_session_active_for, it)
                            } ?: stringResource(R.string.files_session_active)
                        SettingsSessionFeedback.VerifyFailed ->
                            stringResource(R.string.files_verify_failed)
                        SettingsSessionFeedback.StorageFailed ->
                            stringResource(R.string.files_storage_failed)
                        null -> null
                    }
                val isErrorFeedback =
                    uiState.feedback == SettingsSessionFeedback.VerifyFailed ||
                        uiState.feedback == SettingsSessionFeedback.StorageFailed
                if (feedbackMessage != null) {
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        SessionNotice(feedbackMessage, isError = isErrorFeedback)
                    }
                }
                if (copiedNotice) {
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        SessionNotice(
                            stringResource(R.string.settings_server_url_copied),
                            isError = false,
                        )
                    }
                }

                SettingsSectionHeader(stringResource(R.string.settings_appearance))
                val themeLabels =
                    ThemeMode.entries.associateWith { mode ->
                        stringResource(themeModeLabelRes(mode))
                    }
                OledGroupedCard(Modifier.padding(horizontal = 16.dp)) {
                    val themeLabel = stringResource(R.string.settings_theme_label)
                    if (isLargeFontScale) {
                        Column(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(themeLabel, style = type.bodyPrimary, color = colors.textPrimary)
                            IosSegmentedControl(
                                options = ThemeMode.entries,
                                selected = userSettings.themeMode,
                                onSelect = onSelectThemeMode,
                                label = { mode -> themeLabels[mode].orEmpty() },
                                enabled = !uiState.isBusy,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        Row(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = themeLabel,
                                modifier = Modifier.padding(end = 12.dp),
                                style = type.bodyPrimary,
                                color = colors.textPrimary,
                            )
                            IosSegmentedControl(
                                options = ThemeMode.entries,
                                selected = userSettings.themeMode,
                                onSelect = onSelectThemeMode,
                                label = { mode -> themeLabels[mode].orEmpty() },
                                enabled = !uiState.isBusy,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        OledInsetDivider(startIndent = 58.dp)
                        val dynamicColorLabel = stringResource(R.string.settings_dynamic_color)
                        Row(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .toggleable(
                                        value = userSettings.dynamicColor,
                                        enabled = !uiState.isBusy,
                                        role = Role.Switch,
                                        onValueChange = { enabled ->
                                            haptic.performHapticFeedback(
                                                HapticFeedbackType.TextHandleMove,
                                            )
                                            onToggleDynamicColor(enabled)
                                        },
                                    )
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SettingsIconBadge(
                                iconRes = R.drawable.ic_palette,
                                backgroundBrush =
                                    Brush.linearGradient(
                                        listOf(IosBlue, IosGreen, IosOrange, IosRed),
                                    ),
                            )
                            Text(
                                text = dynamicColorLabel,
                                modifier = Modifier.weight(1f).padding(start = 12.dp, end = 12.dp),
                                style = type.bodyPrimary,
                                color = colors.textPrimary,
                            )
                            IosSwitch(
                                checked = userSettings.dynamicColor,
                                onCheckedChange = {},
                                enabled = !uiState.isBusy,
                                decorative = true,
                            )
                        }
                    }
                }

                SettingsSectionHeader(stringResource(R.string.settings_local_data))
                OledGroupedCard(Modifier.padding(horizontal = 16.dp)) {
                    SettingsActionRow(
                        label = stringResource(R.string.settings_clear_download_records),
                        iconRes = R.drawable.ic_trash,
                        badgeColor = colors.orange,
                        enabled = !uiState.isBusy,
                        onClick = {
                            onRequestDialog(SettingsConfirmationDialog.ClearDownloadRecords)
                        },
                    )
                }

                SettingsSectionHeader(stringResource(R.string.settings_account))
                OledGroupedCard(Modifier.padding(horizontal = 16.dp)) {
                    SettingsActionRow(
                        label = stringResource(R.string.setup_edit_title),
                        iconRes = R.drawable.ic_server_stack,
                        badgeColor = colors.accentFill,
                        iconTint = colors.onAccent,
                        enabled = !uiState.isBusy,
                        onClick = { onRequestDialog(SettingsConfirmationDialog.ResetServer) },
                    )
                    OledInsetDivider(startIndent = 58.dp)
                    Row(
                        modifier =
                            Modifier.fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable(
                                    enabled = !uiState.isBusy,
                                    role = Role.Button,
                                    onClick = {
                                        onRequestDialog(SettingsConfirmationDialog.SignOut)
                                    },
                                )
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(30.dp).clearAndSetSemantics {},
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_logout),
                                contentDescription = null,
                                tint = colors.red,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            text = stringResource(R.string.files_sign_out),
                            modifier = Modifier.weight(1f).padding(start = 12.dp),
                            style = type.bodyPrimary,
                            color = colors.red,
                        )
                    }
                }

                val versionLabel = BuildConfig.VERSION_NAME.substringBefore('-')
                Text(
                    text = stringResource(R.string.settings_footer, versionLabel),
                    modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
                    textAlign = TextAlign.Center,
                    style = type.monoMeta,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun SettingsTopBackBar(onBack: () -> Unit) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    val backDescription = stringResource(R.string.settings_back_to_files)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onBack)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .semantics { contentDescription = backDescription },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_left),
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(20.dp).clearAndSetSemantics {},
            )
            Text(
                text = stringResource(R.string.files_title),
                modifier = Modifier.clearAndSetSemantics {},
                style = type.bodyPrimary,
                color = colors.accent,
            )
        }
    }
}

@Composable
private fun ServerConnectionHeroCard(
    serverBaseUrl: String,
    lastVerifiedVersion: String?,
    authMethodLabel: String,
    isVerifying: Boolean,
    isBusy: Boolean,
    onCopyUrl: () -> Unit,
    onVerify: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val copyLabel = stringResource(R.string.settings_copy_server_url)
    val verifyLabel = stringResource(R.string.settings_verify)
    val verifyingLabel = stringResource(R.string.settings_verifying)

    OledGroupedCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SettingsIconBadge(
                iconRes = R.drawable.ic_cloud_server,
                backgroundColor = colors.accentFill,
                iconTint = colors.onAccent,
                size = 48.dp,
                cornerRadius = 12.dp,
                iconSize = 26.dp,
            )
            Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
                Text(
                    text = stringResource(R.string.settings_server_card_title),
                    style = type.titleMedium,
                    color = colors.textPrimary,
                )
                Box(
                    modifier =
                        Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(
                                role = Role.Button,
                                onClickLabel = copyLabel,
                                onClick = onCopyUrl,
                            ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = serverBaseUrl.isolatedUrl(isRtl),
                        style = type.monoMeta.copy(textDirection = TextDirection.Ltr),
                        color = colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    modifier =
                        Modifier.padding(top = 2.dp)
                            .background(colors.green.copy(alpha = 0.16f), CircleShape)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier =
                            Modifier.size(6.dp)
                                .background(colors.green, CircleShape)
                                .clearAndSetSemantics {},
                    )
                    Text(
                        text =
                            if (lastVerifiedVersion != null) {
                                stringResource(
                                    R.string.settings_connected_version,
                                    normalizeServerVersion(lastVerifiedVersion),
                                )
                            } else {
                                stringResource(R.string.settings_connected)
                            },
                        style =
                            type.monoMeta.copy(
                                fontWeight = FontWeight.Medium,
                                textDirection = TextDirection.Ltr,
                            ),
                        color = colors.green,
                    )
                }
            }
        }
        OledInsetDivider(startIndent = 16.dp, endIndent = 16.dp)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = authMethodLabel,
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp, end = 12.dp),
                style = type.bodySecondary,
                color = colors.textSecondary,
            )
            Box(
                modifier =
                    Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .clip(CircleShape)
                        .clickable(
                            enabled = !isBusy,
                            role = Role.Button,
                            onClick = onVerify,
                        )
                        .semantics {
                            contentDescription = if (isVerifying) verifyingLabel else verifyLabel
                        },
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    modifier =
                        Modifier.heightIn(min = 30.dp)
                            .background(
                                if (isBusy && !isVerifying) colors.surfaceElevated
                                else colors.accentFill,
                                CircleShape,
                            )
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isVerifying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp).clearAndSetSemantics {},
                            color = colors.onAccent,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(
                            text = verifyLabel,
                            modifier = Modifier.clearAndSetSemantics {},
                            color = if (isBusy) colors.textSecondary else colors.onAccent,
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    val locale = LocalLocale.current.platformLocale
    Text(
        text = title.uppercase(locale),
        modifier =
            Modifier.fillMaxWidth()
                .padding(start = 28.dp, end = 16.dp, top = 22.dp, bottom = 8.dp)
                .semantics {
                    heading()
                    contentDescription = title
                },
        style = type.sectionHeader,
        color = colors.textSecondary,
    )
}

@Composable
private fun SettingsActionRow(
    label: String,
    iconRes: Int,
    badgeColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    iconTint: Color = Color.White,
) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = 52.dp)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIconBadge(
            iconRes = iconRes,
            backgroundColor = badgeColor,
            iconTint = iconTint,
        )
        Text(
            text = label,
            modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp),
            style = type.bodyPrimary,
            color = colors.textPrimary,
        )
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = colors.textSecondary.copy(alpha = 0.75f),
            modifier = Modifier.size(18.dp).clearAndSetSemantics {},
        )
    }
}

@Composable
private fun SettingsConfirmationAlert(
    dialog: SettingsConfirmationDialog,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = TeldriveTheme.colors
    val actionSize = Modifier.defaultMinSize(minHeight = 48.dp)
    val clearRecords = dialog == SettingsConfirmationDialog.ClearDownloadRecords
    val title =
        when (dialog) {
            SettingsConfirmationDialog.SignOut -> R.string.files_sign_out_title
            SettingsConfirmationDialog.ResetServer -> R.string.files_change_server_title
            SettingsConfirmationDialog.ClearDownloadRecords ->
                R.string.settings_clear_download_records
        }
    val body =
        when (dialog) {
            SettingsConfirmationDialog.SignOut -> R.string.files_sign_out_body
            SettingsConfirmationDialog.ResetServer -> R.string.files_change_server_body
            SettingsConfirmationDialog.ClearDownloadRecords ->
                R.string.settings_clear_download_records_body
        }
    val confirm =
        when (dialog) {
            SettingsConfirmationDialog.SignOut -> R.string.files_sign_out
            SettingsConfirmationDialog.ResetServer -> R.string.files_reset_server
            SettingsConfirmationDialog.ClearDownloadRecords ->
                R.string.settings_clear_download_records
        }
    val dismiss =
        when (dialog) {
            SettingsConfirmationDialog.SignOut -> R.string.files_keep_signed_in
            SettingsConfirmationDialog.ResetServer -> R.string.files_stay_signed_in
            SettingsConfirmationDialog.ClearDownloadRecords -> R.string.setup_cancel
        }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(body)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = actionSize,
                colors =
                    ButtonDefaults.textButtonColors(
                        contentColor = if (clearRecords) colors.accent else colors.red,
                    ),
            ) {
                Text(stringResource(confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = actionSize,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
            ) {
                Text(stringResource(dismiss))
            }
        },
    )
}

private fun copyServerUrl(context: Context, url: String): Boolean {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
    clipboard.setPrimaryClip(
        ClipData.newPlainText(context.getString(R.string.setup_server_url), url),
    )
    return true
}

private fun themeModeLabelRes(mode: ThemeMode): Int =
    when (mode) {
        ThemeMode.System -> R.string.settings_theme_system
        ThemeMode.Light -> R.string.settings_theme_light
        ThemeMode.Dark -> R.string.settings_theme_dark
    }

@PreviewLightDark
@Composable
private fun SettingsPreview() {
    TeldriveTheme(dynamicColor = false) {
        SettingsContent(
            uiState = SettingsUiState(),
            userSettings = UserSettings(themeMode = ThemeMode.Dark, dynamicColor = false),
            serverBaseUrl = "http://192.168.10.250:8080",
            lastVerifiedVersion = "1.8.3",
            authMethodLabel = stringResource(R.string.files_auth_telegram),
            copiedNotice = false,
            onBack = {},
            onCopyUrl = {},
            onVerifySession = {},
            onSelectThemeMode = {},
            onToggleDynamicColor = {},
            onRequestDialog = {},
        )
    }
}
