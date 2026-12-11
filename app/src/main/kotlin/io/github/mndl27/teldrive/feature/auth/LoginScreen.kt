package io.github.mndl27.teldrive.feature.auth

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.mndl27.teldrive.R
import io.github.mndl27.teldrive.core.storage.ServerApiFamily
import io.github.mndl27.teldrive.core.storage.ServerProfile
import io.github.mndl27.teldrive.core.ui.InlineProgress
import io.github.mndl27.teldrive.core.ui.QrMatrix
import io.github.mndl27.teldrive.core.ui.ServerFlowLayout
import io.github.mndl27.teldrive.core.ui.ServerSummary
import io.github.mndl27.teldrive.core.ui.SessionNotice
import io.github.mndl27.teldrive.core.ui.announceChanges
import io.github.mndl27.teldrive.core.ui.buildQrMatrix
import io.github.mndl27.teldrive.core.ui.isolatedUrl
import io.github.mndl27.teldrive.core.ui.theme.TeldriveTheme
import io.github.mndl27.teldrive.data.model.AuthFailure
import io.github.mndl27.teldrive.data.model.PersonalCredentialType
import kotlin.math.floor

@Composable
internal fun LoginScreen(
    model: LoginViewModel,
    uiState: LoginUiState,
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
        if (uiState.showSessionExpiredNotice) {
            SessionNotice(stringResource(R.string.login_session_expired))
            Spacer(Modifier.height(16.dp))
        }
        ServerSummary(uiState.profile.baseUrl, uiState.profile.lastVerifiedVersion) {
            OutlinedButton(onChangeServer, Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text(stringResource(R.string.setup_edit_title))
            }
        }
        Spacer(Modifier.height(24.dp))
        if (uiState.profile.apiFamily == ServerApiFamily.Modern) {
            LoginTabs(
                uiState.selectedTab,
                enabled = !uiState.personalState.isVerifying,
                onSelect = model::selectTab,
            )
            Spacer(Modifier.height(16.dp))
        }
        when (uiState.selectedTab) {
            LoginTab.Telegram -> TelegramSignIn(uiState.qrState, uiState.profile.baseUrl, model)
            LoginTab.KeyOrToken ->
                PersonalSignIn(
                    uiState.personalState,
                    model::selectPersonalType,
                    model::onPersonalSecretChanged,
                    model::togglePersonalSecretVisibility,
                    model::submitPersonalCredential,
                )
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun LoginTabs(selected: LoginTab, enabled: Boolean, onSelect: (LoginTab) -> Unit) {
    PrimaryTabRow(selectedTabIndex = selected.ordinal) {
        Tab(
            selected = selected == LoginTab.Telegram,
            onClick = { onSelect(LoginTab.Telegram) },
            enabled = enabled,
            text = { Text(stringResource(R.string.login_telegram), maxLines = 2) },
        )
        Tab(
            selected = selected == LoginTab.KeyOrToken,
            onClick = { onSelect(LoginTab.KeyOrToken) },
            enabled = enabled,
            text = { Text(stringResource(R.string.login_key_or_token), maxLines = 2) },
        )
    }
}

@Composable
private fun TelegramSignIn(state: QrLoginUiState, baseUrl: String, model: LoginViewModel) {
    val type = MaterialTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (state) {
            QrLoginUiState.Idle -> {
                Text(stringResource(R.string.login_telegram_heading), style = type.labelLarge)
                Text(stringResource(R.string.login_telegram_help), style = type.bodyMedium)
                SignInButton(stringResource(R.string.login_telegram_start), model::startQrSignIn)
            }
            QrLoginUiState.Connecting ->
                QrActions(model::cancelQrSignIn) {
                    SignInButton(
                        stringResource(R.string.login_telegram_start),
                        model::startQrSignIn,
                        busyLabel = stringResource(R.string.login_telegram_connecting),
                    )
                }
            is QrLoginUiState.QrReady ->
                QrReady(
                    state,
                    model::cancelQrSignIn,
                    model::onOpenInTelegramFailed,
                    model::onLoginLinkCopied,
                )
            is QrLoginUiState.TwoFactor ->
                TwoFactorForm(
                    state,
                    model::onTwoFactorPasswordChanged,
                    model::toggleTwoFactorPasswordVisibility,
                    model::submitTwoFactorPassword,
                    model::cancelQrSignIn,
                )
            is QrLoginUiState.Failed -> {
                SessionNotice(qrErrorMessage(state, baseUrl), isError = true)
                val retry =
                    if (state.isExpired && state.stage != QrFailureStage.TwoFactor)
                        R.string.login_new_qr
                    else R.string.login_retry_qr
                QrActions(model::cancelQrSignIn) {
                    SignInButton(stringResource(retry), model::startQrSignIn)
                }
            }
        }
    }
}

@Composable
private fun QrReady(
    qr: QrLoginUiState.QrReady,
    onCancel: () -> Unit,
    onMissingClient: () -> Unit,
    onLinkCopied: (String) -> Unit,
) {
    val context = LocalContext.current
    val type = MaterialTheme.typography
    // Same-device sign-in first: it is the common case and must stay above the QR code,
    // which alone needs a second device to scan it.
    Text(stringResource(R.string.login_telegram_same_device), style = type.labelLarge)
    Text(stringResource(R.string.login_telegram_same_device_help), style = type.bodyMedium)
    SignInButton(
        stringResource(R.string.login_telegram_open),
        { if (!launchTelegram(context, qr.qrUrl)) onMissingClient() },
        modifier = Modifier.fillMaxWidth(),
    )
    Text(stringResource(R.string.login_telegram_scan_or), style = type.labelLarge)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TelegramQrCode(qr.matrix) }
    val status =
        if (qr.isScanning) R.string.login_telegram_scanning else R.string.login_telegram_waiting
    InlineProgress(stringResource(status))
    Text(
        stringResource(R.string.login_telegram_scan_tip),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = type.bodySmall,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = { if (copyLoginLink(context, qr.qrUrl)) onLinkCopied(qr.qrUrl) },
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
            Text(stringResource(R.string.login_copy_link))
        }
        TextButton(onCancel, Modifier.defaultMinSize(minHeight = 48.dp)) {
            Text(stringResource(R.string.login_cancel))
        }
    }
    if (qr.linkCopied) {
        Text(
            stringResource(R.string.login_link_copied),
            Modifier.announceChanges(),
            style = type.bodySmall,
        )
    }
    if (qr.missingTelegramClient) {
        val colors = MaterialTheme.colorScheme
        Card(
            modifier = Modifier.fillMaxWidth().announceChanges(),
            colors =
                CardDefaults.cardColors(
                    containerColor = colors.surfaceVariant,
                    contentColor = colors.onSurfaceVariant,
                ),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.login_telegram_missing),
                    style = type.labelLarge,
                )
                Text(
                    stringResource(R.string.login_telegram_missing_help),
                    style = type.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun TelegramQrCode(matrix: QrMatrix) {
    val description = stringResource(R.string.login_telegram_qr)
    Surface(
        modifier = Modifier.widthIn(max = 240.dp).fillMaxWidth().aspectRatio(1f),
        color = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Canvas(
            Modifier.fillMaxSize().padding(16.dp).semantics {
                contentDescription = description
                role = Role.Image
            },
        ) {
            val module = floor(size.minDimension / (matrix.size + 8))
            if (module >= 1f) {
                val offsetX = floor((size.width - matrix.size * module) / 2)
                val offsetY = floor((size.height - matrix.size * module) / 2)
                val moduleSize = Size(module, module)
                for (y in 0 until matrix.size) {
                    for (x in 0 until matrix.size) {
                        if (matrix[x, y])
                            drawRect(
                                Color.Black,
                                Offset(offsetX + x * module, offsetY + y * module),
                                moduleSize,
                            )
                    }
                }
            }
        }
    }
}

@Composable
private fun TwoFactorForm(
    state: QrLoginUiState.TwoFactor,
    onPasswordChanged: (String) -> Unit,
    onToggleVisibility: () -> Unit,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
) {
    val type = MaterialTheme.typography
    Text(
        stringResource(R.string.login_two_factor_title),
        Modifier.announceChanges(),
        style = type.labelLarge,
    )
    Text(stringResource(R.string.login_two_factor_help), style = type.bodyMedium)
    SecretField(
        state.password,
        onPasswordChanged,
        stringResource(R.string.login_password),
        state.isPasswordVisible,
        onToggleVisibility,
        onSubmit,
        enabled = !state.isSubmitting,
        error =
            state.inlineError?.let { error ->
                if (error == AuthFailure.BlankInput)
                    stringResource(R.string.login_error_password_blank)
                else stringResource(R.string.login_error_password_rejected)
            },
        showDescription = stringResource(R.string.login_show_password),
        hideDescription = stringResource(R.string.login_hide_password),
    )
    QrActions(onCancel) {
        SignInButton(
            stringResource(R.string.login_verify_password),
            onSubmit,
            busyLabel =
                if (state.isSubmitting) stringResource(R.string.login_verifying_password) else null,
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun PersonalSignIn(
    state: PersonalCredentialUiState,
    onTypeSelected: (PersonalCredentialType) -> Unit,
    onSecretChanged: (String) -> Unit,
    onToggleVisibility: () -> Unit,
    onSubmit: () -> Unit,
) {
    val type = MaterialTheme.typography
    val apiKey = state.type == PersonalCredentialType.ApiKey
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(R.string.login_personal_heading), style = type.labelLarge)
        Text(stringResource(R.string.login_personal_help), style = type.bodyMedium)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            PersonalCredentialType.entries.forEachIndexed { index, option ->
                val label =
                    if (option == PersonalCredentialType.ApiKey) R.string.login_api_key_option
                    else R.string.login_bearer_option
                SegmentedButton(
                    selected = state.type == option,
                    onClick = { onTypeSelected(option) },
                    enabled = !state.isVerifying,
                    shape =
                        SegmentedButtonDefaults.itemShape(
                            index,
                            PersonalCredentialType.entries.size,
                        ),
                ) {
                    Text(stringResource(label), maxLines = 2)
                }
            }
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            SecretField(
                state.secret,
                onSecretChanged,
                stringResource(if (apiKey) R.string.login_api_key else R.string.login_bearer),
                state.isSecretVisible,
                onToggleVisibility,
                onSubmit,
                enabled = !state.isVerifying,
                error = state.inlineError?.let { stringResource(personalError(it, apiKey)) },
                showDescription = stringResource(R.string.login_show_credential),
                hideDescription = stringResource(R.string.login_hide_credential),
                helper =
                    stringResource(
                        if (apiKey) R.string.login_api_key_header else R.string.login_bearer_header,
                    ),
                forceLtr = true,
            )
        }
        SignInButton(
            stringResource(if (apiKey) R.string.login_with_api_key else R.string.login_with_bearer),
            onSubmit,
            enabled = state.secret.isNotBlank(),
            busyLabel =
                if (state.isVerifying) stringResource(R.string.login_verifying_credential)
                else null,
        )
    }
}

@Composable
private fun SecretField(
    value: String,
    onValueChanged: (String) -> Unit,
    label: String,
    visible: Boolean,
    onToggleVisibility: () -> Unit,
    onSubmit: () -> Unit,
    enabled: Boolean,
    error: String?,
    showDescription: String,
    hideDescription: String,
    helper: String? = null,
    forceLtr: Boolean = false,
) {
    val type = MaterialTheme.typography
    OutlinedTextField(
        value = value,
        onValueChange = onValueChanged,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(label) },
        isError = error != null,
        singleLine = true,
        textStyle =
            if (forceLtr) type.bodyLarge.copy(textDirection = TextDirection.Ltr)
            else type.bodyLarge,
        visualTransformation =
            if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions =
            KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onSubmit() }),
        trailingIcon = {
            val description = if (visible) hideDescription else showDescription
            TextButton(
                onClick = onToggleVisibility,
                modifier =
                    Modifier.defaultMinSize(minHeight = 48.dp).semantics {
                        contentDescription = description
                    },
            ) {
                Text(stringResource(if (visible) R.string.login_hide else R.string.login_show))
            }
        },
        supportingText =
            if (error == null && helper == null) null
            else {
                {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (helper != null)
                            Text(helper, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (error != null)
                            Text(
                                error,
                                Modifier.announceChanges(),
                                color = MaterialTheme.colorScheme.error,
                            )
                    }
                }
            },
    )
}

@Composable
private fun SignInButton(
    title: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    busyLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick,
        modifier.defaultMinSize(minHeight = 48.dp),
        enabled = enabled && busyLabel == null,
    ) {
        if (busyLabel == null) Text(title) else InlineProgress(busyLabel)
    }
}

@Composable
private fun QrActions(onCancel: () -> Unit, primaryAction: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        primaryAction()
        TextButton(onCancel, Modifier.defaultMinSize(minHeight = 48.dp)) {
            Text(stringResource(R.string.login_cancel))
        }
    }
}

@Composable
private fun qrErrorMessage(state: QrLoginUiState.Failed, baseUrl: String): String {
    val message =
        when {
            state.failure == AuthFailure.BlockedRedirect -> R.string.login_error_redirect
            state.failure is AuthFailure.TlsCertificateError -> R.string.login_error_tls
            state.failure == AuthFailure.CleartextConsentRequired -> R.string.login_error_cleartext
            state.failure == AuthFailure.StorageError -> R.string.login_error_storage
            state.failure == AuthFailure.InvalidCredential -> R.string.login_error_telegram_rejected
            state.isExpired && state.stage == QrFailureStage.TwoFactor ->
                R.string.login_error_password_expired
            state.isExpired -> R.string.login_error_qr_expired
            state.stage == QrFailureStage.Starting -> R.string.login_error_qr_start
            state.stage == QrFailureStage.WaitingForApproval -> R.string.login_error_qr_connection
            else -> R.string.login_error_network
        }
    return if (message == R.string.login_error_qr_start) {
        stringResource(
            message,
            baseUrl.isolatedUrl(LocalLayoutDirection.current == LayoutDirection.Rtl),
        )
    } else stringResource(message)
}

private fun personalError(failure: AuthFailure, apiKey: Boolean): Int =
    when (failure) {
        AuthFailure.BlankInput ->
            if (apiKey) R.string.login_error_api_key_blank else R.string.login_error_bearer_blank
        AuthFailure.InvalidCredential -> R.string.login_error_credential_rejected
        AuthFailure.BlockedRedirect -> R.string.login_error_redirect
        AuthFailure.CleartextConsentRequired -> R.string.login_error_cleartext
        is AuthFailure.TlsCertificateError -> R.string.login_error_tls
        AuthFailure.StorageError -> R.string.login_error_storage
        else -> R.string.login_error_network
    }

private val telegramPackages =
    listOf(
        "org.telegram.messenger",
        "org.telegram.messenger.web",
        "org.thunderdog.challegram",
    )

private fun launchTelegram(context: Context, url: String): Boolean {
    if (!isTelegramLoginUrl(url)) return false
    val uri = url.toUri().normalizeScheme()
    if (startTelegramActivity(context, Intent(Intent.ACTION_VIEW, uri))) return true
    // Fall back to the known Telegram apps explicitly, in case another app claims the
    // tg:// scheme or the implicit resolver cannot be used.
    return telegramPackages.any { pkg ->
        startTelegramActivity(context, Intent(Intent.ACTION_VIEW, uri).setPackage(pkg))
    }
}

private fun startTelegramActivity(context: Context, intent: Intent): Boolean =
    try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

private fun copyLoginLink(context: Context, url: String): Boolean {
    if (!isTelegramLoginUrl(url)) return false
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
    val clip = ClipData.newPlainText(context.getString(R.string.login_telegram_qr), url)
    val sensitiveKey =
        if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE
        else "android.content.extra.IS_SENSITIVE"
    clip.description.extras = PersistableBundle().apply { putBoolean(sensitiveKey, true) }
    clipboard.setPrimaryClip(clip)
    return true
}

@PreviewLightDark
@Composable
private fun PersonalSignInPreview() {
    TeldriveTheme(dynamicColor = false) {
        ServerFlowLayout {
            val profile =
                ServerProfile(
                    baseUrl = "https://drive.example.com/proxy",
                    lastVerifiedVersion = "2.0.14",
                    updatedAtEpochMs = 1,
                )
            ServerSummary(profile.baseUrl, profile.lastVerifiedVersion) {}
            Spacer(Modifier.height(16.dp))
            PersonalSignIn(PersonalCredentialUiState(), {}, {}, {}, {})
        }
    }
}

@PreviewLightDark
@Composable
private fun TelegramQrPreview() {
    TeldriveTheme(dynamicColor = false) {
        val url = "tg://login?token=preview"
        val matrix = remember { buildQrMatrix(url) }
        ServerFlowLayout {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                QrReady(QrLoginUiState.QrReady(url, matrix, false), {}, {}, {})
            }
        }
    }
}
