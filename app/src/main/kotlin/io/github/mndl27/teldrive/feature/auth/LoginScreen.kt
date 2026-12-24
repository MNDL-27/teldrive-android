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
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import io.github.mndl27.teldrive.core.ui.IosSegmentedControl
import io.github.mndl27.teldrive.core.ui.OledGroupedCard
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
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    ServerFlowLayout(modifier) {
        Text(
            text = stringResource(R.string.login_title),
            modifier = Modifier.semantics { heading() },
            style = type.largeTitle,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(16.dp))
        if (uiState.showSessionExpiredNotice) {
            SessionNotice(stringResource(R.string.login_session_expired), isError = true)
            Spacer(Modifier.height(16.dp))
        }
        ServerSummary(uiState.profile.baseUrl, uiState.profile.lastVerifiedVersion) {
            OutlinedButton(
                onClick = onChangeServer,
                shape = CircleShape,
                border = BorderStroke(0.5.dp, colors.divider),
                colors =
                    ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.surfaceElevated,
                        contentColor = colors.accentOnElevated,
                    ),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) {
                Text(stringResource(R.string.setup_edit_title))
            }
        }
        Spacer(Modifier.height(20.dp))
        val availableTabs =
            if (uiState.profile.apiFamily == ServerApiFamily.Modern) {
                listOf(LoginTab.Telegram, LoginTab.PhoneCode, LoginTab.KeyOrToken)
            } else {
                listOf(LoginTab.Telegram, LoginTab.PhoneCode)
            }
        val tabLabels = availableTabs.associateWith { tab ->
            stringResource(
                when (tab) {
                    LoginTab.Telegram -> R.string.login_telegram
                    LoginTab.PhoneCode -> R.string.login_phone_code
                    LoginTab.KeyOrToken -> R.string.login_key_or_token
                },
            )
        }
        IosSegmentedControl(
            options = availableTabs,
            selected = uiState.selectedTab,
            onSelect = model::selectTab,
            label = { tab -> tabLabels[tab].orEmpty() },
            enabled = !uiState.personalState.isVerifying,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        OledGroupedCard {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                when (uiState.selectedTab) {
                    LoginTab.Telegram ->
                        TelegramSignIn(uiState.qrState, uiState.profile.baseUrl, model)
                    LoginTab.PhoneCode -> PhoneSignIn(uiState.phoneState, model)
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
    }
}

@Composable
private fun TelegramSignIn(state: QrLoginUiState, baseUrl: String, model: LoginViewModel) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (state) {
            QrLoginUiState.Idle -> {
                Text(
                    stringResource(R.string.login_telegram_heading),
                    style = type.titleMedium,
                    color = colors.textPrimary,
                )
                Text(
                    stringResource(R.string.login_telegram_help),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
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
                    password = state.password,
                    onPasswordChanged = model::onTwoFactorPasswordChanged,
                    isPasswordVisible = state.isPasswordVisible,
                    onToggleVisibility = model::toggleTwoFactorPasswordVisibility,
                    onSubmit = model::submitTwoFactorPassword,
                    onCancel = model::cancelQrSignIn,
                    isSubmitting = state.isSubmitting,
                    inlineError = state.inlineError,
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
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    // Telegram on Android deliberately refuses to approve a tg://login link from the
    // same device, so QR sign-in needs a second screen to scan. Same-device users
    // should use the Phone code tab instead.
    Text(
        stringResource(R.string.login_telegram_scan_or),
        style = type.titleMedium,
        color = colors.textPrimary,
    )
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TelegramQrCode(qr.matrix) }
    val status =
        if (qr.isScanning) R.string.login_telegram_scanning else R.string.login_telegram_waiting
    InlineProgress(stringResource(status))
    Text(
        stringResource(R.string.login_telegram_scan_tip),
        color = colors.textSecondary,
        style = type.bodySecondary,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = { if (!launchTelegramScanner(context)) onMissingClient() },
            shape = CircleShape,
            border = BorderStroke(0.5.dp, colors.divider),
            colors =
                ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.surfaceElevated,
                    contentColor = colors.accentOnElevated,
                ),
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
            Text(stringResource(R.string.login_telegram_open_scanner))
        }
        OutlinedButton(
            onClick = { if (copyLoginLink(context, qr.qrUrl)) onLinkCopied(qr.qrUrl) },
            shape = CircleShape,
            border = BorderStroke(0.5.dp, colors.divider),
            colors =
                ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.surfaceElevated,
                    contentColor = colors.accentOnElevated,
                ),
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
            Text(stringResource(R.string.login_copy_link))
        }
        TextButton(
            onCancel,
            colors = ButtonDefaults.textButtonColors(contentColor = colors.accent),
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
            Text(stringResource(R.string.login_cancel))
        }
    }
    if (qr.linkCopied) {
        Text(
            stringResource(R.string.login_link_copied),
            Modifier.announceChanges(),
            style = type.bodySecondary,
            color = colors.green,
        )
    }
    if (qr.missingTelegramClient) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceElevated)
                    .padding(16.dp)
                    .announceChanges(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                stringResource(R.string.login_telegram_missing),
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
            )
            Text(
                stringResource(R.string.login_telegram_missing_help),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun TelegramQrCode(matrix: QrMatrix) {
    val description = stringResource(R.string.login_telegram_qr)
    Surface(
        modifier = Modifier.widthIn(max = 240.dp).fillMaxWidth().aspectRatio(1f),
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(0.5.dp, Color(0x1F000000)),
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
    password: String,
    onPasswordChanged: (String) -> Unit,
    isPasswordVisible: Boolean,
    onToggleVisibility: () -> Unit,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
    isSubmitting: Boolean,
    inlineError: AuthFailure?,
) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    Text(
        stringResource(R.string.login_two_factor_title),
        Modifier.announceChanges(),
        style = type.titleMedium,
        color = colors.textPrimary,
    )
    Text(
        stringResource(R.string.login_two_factor_help),
        style = MaterialTheme.typography.bodyMedium,
        color = colors.textSecondary,
    )
    SecretField(
        password,
        onPasswordChanged,
        stringResource(R.string.login_password),
        isPasswordVisible,
        onToggleVisibility,
        onSubmit,
        enabled = !isSubmitting,
        error =
            inlineError?.let { error ->
                stringResource(
                    when (error) {
                        AuthFailure.BlankInput -> R.string.login_error_password_blank
                        AuthFailure.ConnectionLost -> R.string.login_error_connection
                        else -> R.string.login_error_password_rejected
                    },
                )
            },
        showDescription = stringResource(R.string.login_show_password),
        hideDescription = stringResource(R.string.login_hide_password),
    )
    QrActions(onCancel) {
        SignInButton(
            stringResource(R.string.login_verify_password),
            onSubmit,
            busyLabel =
                if (isSubmitting) stringResource(R.string.login_verifying_password) else null,
        )
    }
}

@Composable
private fun PhoneSignIn(state: PhoneLoginUiState, model: LoginViewModel) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (state) {
            is PhoneLoginUiState.EnterPhone -> {
                Text(
                    stringResource(R.string.login_phone_heading),
                    style = type.titleMedium,
                    color = colors.textPrimary,
                )
                Text(
                    stringResource(R.string.login_phone_help),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                OutlinedTextField(
                    value = state.number,
                    onValueChange = model::onPhoneNumberChanged,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isSending,
                    label = { Text(stringResource(R.string.login_phone_number)) },
                    isError = state.inlineError != null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = loginTextFieldColors(),
                    textStyle = type.bodyPrimary.copy(textDirection = TextDirection.Ltr),
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Done,
                        ),
                    keyboardActions = KeyboardActions(onDone = { model.submitPhoneNumber() }),
                    supportingText = {
                        if (state.inlineError != null) {
                            Text(
                                stringResource(phoneNumberError(state.inlineError)),
                                Modifier.announceChanges(),
                                color = colors.red,
                            )
                        } else {
                            Text(
                                stringResource(R.string.login_phone_helper),
                                color = colors.textSecondary,
                            )
                        }
                    },
                )
                SignInButton(
                    stringResource(R.string.login_phone_send),
                    model::submitPhoneNumber,
                    busyLabel =
                        if (state.isSending) stringResource(R.string.login_phone_sending) else null,
                )
            }
            is PhoneLoginUiState.EnterCode -> {
                Text(
                    stringResource(R.string.login_phone_code_title),
                    style = type.titleMedium,
                    color = colors.textPrimary,
                )
                Text(
                    stringResource(R.string.login_phone_code_help, state.phoneNumber),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                OutlinedTextField(
                    value = state.code,
                    onValueChange = model::onPhoneCodeChanged,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isSubmitting,
                    label = { Text(stringResource(R.string.login_phone_code_label)) },
                    isError = state.inlineError != null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = loginTextFieldColors(),
                    textStyle = type.bodyPrimary.copy(textDirection = TextDirection.Ltr),
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                    keyboardActions = KeyboardActions(onDone = { model.submitPhoneCode() }),
                    supportingText = {
                        if (state.inlineError != null) {
                            Text(
                                stringResource(phoneCodeError(state.inlineError)),
                                Modifier.announceChanges(),
                                color = colors.red,
                            )
                        }
                    },
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SignInButton(
                        stringResource(R.string.login_phone_verify),
                        model::submitPhoneCode,
                        busyLabel =
                            if (state.isSubmitting) stringResource(R.string.login_phone_verifying)
                            else null,
                    )
                    TextButton(
                        onClick = model::resendPhoneCode,
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.accent),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        enabled = !state.isSubmitting,
                    ) {
                        Text(
                            stringResource(
                                if (state.inlineError == AuthFailure.ConnectionLost)
                                    R.string.login_phone_reconnect_resend
                                else R.string.login_phone_resend,
                            ),
                        )
                    }
                    TextButton(
                        onClick = model::useDifferentPhoneNumber,
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.accent),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        enabled = !state.isSubmitting,
                    ) {
                        Text(stringResource(R.string.login_phone_different_number))
                    }
                }
            }
            is PhoneLoginUiState.PasswordRequired ->
                TwoFactorForm(
                    password = state.password,
                    onPasswordChanged = model::onPhonePasswordChanged,
                    isPasswordVisible = state.isPasswordVisible,
                    onToggleVisibility = model::togglePhonePasswordVisibility,
                    onSubmit = model::submitPhonePassword,
                    onCancel = model::useDifferentPhoneNumber,
                    isSubmitting = state.isSubmitting,
                    inlineError = state.inlineError,
                )
        }
    }
}

private fun phoneNumberError(error: AuthFailure): Int =
    when (error) {
        AuthFailure.QrExpired -> R.string.login_error_code_expired
        AuthFailure.InvalidCredential -> R.string.login_error_phone_invalid
        AuthFailure.ConnectionLost -> R.string.login_error_connection
        else -> R.string.login_error_phone_send_failed
    }

private fun phoneCodeError(error: AuthFailure): Int =
    when (error) {
        AuthFailure.BlankInput -> R.string.login_error_code_blank
        AuthFailure.InvalidCredential -> R.string.login_error_code_rejected
        AuthFailure.QrExpired -> R.string.login_error_code_expired
        AuthFailure.ConnectionLost -> R.string.login_error_connection
        else -> R.string.login_error_phone_send_failed
    }

@Composable
private fun PersonalSignIn(
    state: PersonalCredentialUiState,
    onTypeSelected: (PersonalCredentialType) -> Unit,
    onSecretChanged: (String) -> Unit,
    onToggleVisibility: () -> Unit,
    onSubmit: () -> Unit,
) {
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    val apiKey = state.type == PersonalCredentialType.ApiKey
    val apiKeyLabel = stringResource(R.string.login_api_key_option)
    val bearerLabel = stringResource(R.string.login_bearer_option)
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            stringResource(R.string.login_personal_heading),
            style = type.titleMedium,
            color = colors.textPrimary,
        )
        Text(
            stringResource(R.string.login_personal_help),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary,
        )
        IosSegmentedControl(
            options = PersonalCredentialType.entries,
            selected = state.type,
            onSelect = onTypeSelected,
            label = { option ->
                if (option == PersonalCredentialType.ApiKey) apiKeyLabel else bearerLabel
            },
            enabled = !state.isVerifying,
            modifier = Modifier.fillMaxWidth(),
        )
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
    val colors = TeldriveTheme.colors
    val type = TeldriveTheme.typography
    OutlinedTextField(
        value = value,
        onValueChange = onValueChanged,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        label = { Text(label) },
        isError = error != null,
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = loginTextFieldColors(),
        textStyle =
            if (forceLtr) type.bodyPrimary.copy(textDirection = TextDirection.Ltr)
            else type.bodyPrimary,
        visualTransformation =
            if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions =
            KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onSubmit() }),
        trailingIcon = {
            val description = if (visible) hideDescription else showDescription
            TextButton(
                onClick = onToggleVisibility,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.accent),
                modifier =
                    Modifier.defaultMinSize(minHeight = 48.dp).semantics {
                        contentDescription = description
                    },
            ) {
                Text(
                    text =
                        stringResource(
                            if (visible) R.string.login_hide else R.string.login_show,
                        ),
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        },
        supportingText =
            if (error == null && helper == null) null
            else {
                {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (helper != null) Text(helper, color = colors.textSecondary)
                        if (error != null)
                            Text(error, Modifier.announceChanges(), color = colors.red)
                    }
                }
            },
    )
}

@Composable
private fun loginTextFieldColors() =
    with(TeldriveTheme.colors) {
        OutlinedTextFieldDefaults.colors(
            focusedContainerColor = surfaceElevated,
            unfocusedContainerColor = surfaceElevated,
            disabledContainerColor = surfaceElevated,
            focusedBorderColor = accent,
            unfocusedBorderColor = divider,
            errorBorderColor = red,
            cursorColor = accent,
        )
    }

@Composable
private fun SignInButton(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busyLabel: String? = null,
) {
    val colors = TeldriveTheme.colors
    Button(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
        shape = CircleShape,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = colors.accentFill,
                contentColor = colors.onAccent,
                disabledContainerColor = colors.surfaceElevated,
                disabledContentColor = colors.textSecondary,
            ),
        enabled = enabled && busyLabel == null,
    ) {
        if (busyLabel == null) Text(title) else InlineProgress(busyLabel)
    }
}

@Composable
private fun QrActions(onCancel: () -> Unit, primaryAction: @Composable () -> Unit) {
    val colors = TeldriveTheme.colors
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        primaryAction()
        TextButton(
            onCancel,
            colors = ButtonDefaults.textButtonColors(contentColor = colors.accent),
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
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

private fun launchTelegramScanner(context: Context): Boolean {
    // tg://scanqr opens Telegram's own QR-login scanner (Settings > Devices > Link
    // Desktop Device). Opening a tg://login link instead only shows Telegram's
    // "scan the code" notice, so it can never approve a sign-in from this device.
    val uri = "tg://scanqr".toUri().normalizeScheme()
    if (startTelegramActivity(context, Intent(Intent.ACTION_VIEW, uri))) return true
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
