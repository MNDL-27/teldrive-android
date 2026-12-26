package io.github.mndl27.teldrive.navigation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.mndl27.teldrive.R
import io.github.mndl27.teldrive.core.keepalive.AuthKeepAliveService
import io.github.mndl27.teldrive.core.session.SessionState
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.DownloadsWriterFactory
import io.github.mndl27.teldrive.core.ui.announceChanges
import io.github.mndl27.teldrive.core.ui.theme.TeldriveTheme
import io.github.mndl27.teldrive.di.AppContainer
import io.github.mndl27.teldrive.feature.auth.LoginScreen
import io.github.mndl27.teldrive.feature.auth.LoginViewModel
import io.github.mndl27.teldrive.feature.files.FilesScreen
import io.github.mndl27.teldrive.feature.files.FilesViewModel
import io.github.mndl27.teldrive.feature.settings.SettingsScreen
import io.github.mndl27.teldrive.feature.settings.SettingsViewModel
import io.github.mndl27.teldrive.feature.setup.ServerSetupScreen
import io.github.mndl27.teldrive.feature.setup.ServerSetupViewModel
import io.github.mndl27.teldrive.feature.setup.SetupNavigationEvent

@Composable
fun TeldriveNavHost(container: AppContainer, modifier: Modifier = Modifier) {
    // Live Files ViewModels keyed by profile id, registered by the Files entry so the Settings
    // entry can delegate clear-download-records to the already-created instance instead of
    // making a duplicate. Registration is a SideEffect (not DisposableEffect) because the Files
    // entry leaves composition while Settings is on top, but its ViewModel is retained; stale
    // entries are cleared below whenever the session gate leaves Authenticated.
    val filesViewModels = remember { mutableMapOf<String, FilesViewModel>() }
    val sessionManager = container.sessionManager
    val state by sessionManager.sessionState.collectAsStateWithLifecycle()
    val gate = state
    if (gate == SessionState.Loading) {
        RestoringSession(modifier)
        return
    }

    val backStack = rememberNavBackStack(initialRouteFor(gate))
    val replacement = reconcileNavigationStack(backStack, gate)
    LaunchedEffect(gate, replacement) {
        if (replacement != null) {
            Snapshot.withMutableSnapshot {
                backStack.clear()
                backStack.addAll(replacement)
            }
        }
    }
    LaunchedEffect(gate) {
        val activeProfileId = (gate as? SessionState.Authenticated)?.profile?.profileId
        if (activeProfileId == null) {
            filesViewModels.clear()
        } else {
            filesViewModels.keys.retainAll(setOf(activeProfileId))
        }
    }
    // A restored stack must agree with the persisted session before any destination can render.
    if (replacement != null) {
        RestoringSession(modifier)
        return
    }

    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        entryDecorators =
            listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
        transitionSpec = {
            (slideIntoContainer(
                AnimatedContentTransitionScope.SlideDirection.Start,
                tween(NAV_TRANSITION_MS),
            ) + fadeIn(tween(NAV_TRANSITION_MS))) togetherWith
                (slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.Start,
                    tween(NAV_TRANSITION_MS),
                ) { fullWidth ->
                    fullWidth / 3
                } + fadeOut(tween(NAV_FADE_MS)))
        },
        popTransitionSpec = {
            (slideIntoContainer(
                AnimatedContentTransitionScope.SlideDirection.End,
                tween(NAV_TRANSITION_MS),
            ) { fullWidth ->
                fullWidth / 3
            } + fadeIn(tween(NAV_FADE_MS))) togetherWith
                (slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.End,
                    tween(NAV_TRANSITION_MS),
                ) + fadeOut(tween(NAV_TRANSITION_MS)))
        },
        predictivePopTransitionSpec = { _ ->
            (slideIntoContainer(
                AnimatedContentTransitionScope.SlideDirection.End,
                tween(NAV_TRANSITION_MS),
            ) { fullWidth ->
                fullWidth / 3
            } + fadeIn(tween(NAV_FADE_MS))) togetherWith
                (slideOutOfContainer(
                    AnimatedContentTransitionScope.SlideDirection.End,
                    tween(NAV_TRANSITION_MS),
                ) + fadeOut(tween(NAV_TRANSITION_MS)))
        },
        entryProvider =
            entryProvider {
                entry<AppRoute.Setup> { route ->
                    val editBase =
                        if (route.isEdit)
                            (gate as? SessionState.NeedsAuth)?.profile?.baseUrl.orEmpty()
                        else ""
                    val setup =
                        viewModel<ServerSetupViewModel>(key = "setup_${route.isEdit}") {
                            ServerSetupViewModel(
                                editBase,
                                route.isEdit,
                                container.serverHealthRepository,
                                sessionManager,
                                container.dispatchers,
                            )
                        }
                    val uiState by setup.uiState.collectAsStateWithLifecycle()
                    BackHandler(enabled = uiState.isSaving && route.isEdit) {}
                    LaunchedEffect(setup) {
                        setup.navigationEvents.collect { event ->
                            when (event) {
                                SetupNavigationEvent.EditSaved -> {
                                    if (backStack.lastOrNull() == route)
                                        backStack.removeLastOrNull()
                                }
                                SetupNavigationEvent.FirstSetupSaved ->
                                    Snapshot.withMutableSnapshot {
                                        if (backStack.lastOrNull() == route) {
                                            backStack.clear()
                                            backStack.add(AppRoute.Login)
                                        }
                                    }
                            }
                        }
                    }
                    ServerSetupScreen(
                        uiState = uiState,
                        onUrlChanged = setup::onRawUrlChanged,
                        onConnect = setup::submit,
                        onCancel = setup::cancelProbe,
                        onConfirm = setup::confirmDecision,
                    )
                }
                entry<AppRoute.Login> {
                    val login = gate as? SessionState.NeedsAuth
                    if (login != null) {
                        val context = LocalContext.current
                        val model =
                            viewModel<LoginViewModel>(key = "login_${login.profile}") {
                                LoginViewModel(
                                    login.profile,
                                    login.sessionExpiredNotice,
                                    container.modernAuthRepository,
                                    container.legacyAuthRepository,
                                    sessionManager,
                                    container.dispatchers,
                                    keepAwake = { active ->
                                        if (active) AuthKeepAliveService.start(context)
                                        else AuthKeepAliveService.stop(context)
                                    },
                                )
                            }
                        val uiState by model.uiState.collectAsStateWithLifecycle()
                        LoginScreen(
                            model = model,
                            uiState = uiState,
                            onChangeServer = {
                                if (backStack.lastOrNull() == AppRoute.Login) {
                                    model.leaveForServerSetup()
                                    backStack.add(AppRoute.Setup(isEdit = true))
                                }
                            },
                        )
                    }
                }
                entry<AppRoute.Files> {
                    val files = gate as? SessionState.Authenticated
                    if (files != null) {
                        val context = LocalContext.current
                        val model =
                            viewModel<FilesViewModel>(key = "files_${files.profile}") {
                                FilesViewModel(
                                    files.profile,
                                    container.modernFileRepository,
                                    container.legacyFileRepository,
                                    writerFactory = { entry ->
                                        DownloadsWriterFactory.create(
                                            context.applicationContext,
                                            entry,
                                        )
                                    },
                                    container.modernAuthRepository,
                                    container.legacyAuthRepository,
                                    sessionManager,
                                    container.dispatchers,
                                    hasLegacyStoragePermission = {
                                        ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.WRITE_EXTERNAL_STORAGE,
                                        ) == PackageManager.PERMISSION_GRANTED
                                    },
                                )
                            }
                        SideEffect { filesViewModels[files.profile.profileId] = model }
                        val uiState by model.uiState.collectAsStateWithLifecycle()
                        FilesScreen(
                            model = model,
                            uiState = uiState,
                            serverBaseUrl = files.profile.baseUrl,
                            onOpenSettings = {
                                if (backStack.lastOrNull() == AppRoute.Files) {
                                    backStack.add(AppRoute.Settings)
                                }
                            },
                        )
                    }
                }
                entry<AppRoute.Settings> {
                    val settings = gate as? SessionState.Authenticated
                    if (settings != null) {
                        val model =
                            viewModel<SettingsViewModel>(key = "settings_${settings.profile}") {
                                SettingsViewModel(
                                    settings.profile,
                                    container.settingsStore,
                                    container.modernAuthRepository,
                                    container.legacyAuthRepository,
                                    sessionManager,
                                    container.dispatchers,
                                    clearDownloadRecordsAction = {
                                        filesViewModels[settings.profile.profileId]
                                            ?.clearDownloadRecords()
                                    },
                                    cancelDownloadsAction = {
                                        filesViewModels[settings.profile.profileId]
                                            ?.cancelDownload()
                                    },
                                )
                            }
                        val uiState by model.uiState.collectAsStateWithLifecycle()
                        val userSettings by model.settings.collectAsStateWithLifecycle()
                        SettingsScreen(
                            model = model,
                            uiState = uiState,
                            userSettings = userSettings,
                            serverBaseUrl = settings.profile.baseUrl,
                            lastVerifiedVersion = settings.profile.lastVerifiedVersion,
                            authMethodLabel =
                                stringResource(authMethodLabelRes(settings.credential)),
                            onBack = {
                                if (backStack.lastOrNull() == AppRoute.Settings) {
                                    backStack.removeLastOrNull()
                                }
                            },
                        )
                    }
                }
            },
    )
}

private const val NAV_TRANSITION_MS = 280
private const val NAV_FADE_MS = 220

internal fun authMethodLabelRes(credential: Credential): Int =
    when (credential) {
        is Credential.ApiKey -> R.string.files_auth_api_key
        is Credential.LegacySessionCookie -> R.string.files_auth_telegram
        is Credential.TokenPair ->
            if (credential.refreshToken != null || credential.expiresAtEpochMs != null)
                R.string.files_auth_telegram
            else R.string.files_auth_bearer
    }

internal fun initialRouteFor(state: SessionState): AppRoute =
    when (state) {
        SessionState.Loading -> error("Session has not restored")
        SessionState.NeedsServerSetup -> AppRoute.Setup()
        is SessionState.NeedsAuth -> AppRoute.Login
        is SessionState.Authenticated -> AppRoute.Files
    }

internal fun reconcileNavigationStack(current: List<NavKey>, state: SessionState): List<AppRoute>? {
    if (state == SessionState.Loading) return null
    val root = initialRouteFor(state)
    if (current.firstOrNull() != root) return listOf(root)
    if (current.size == 1) return null
    // Compare route keys directly because NavBackStack uses identity equality.
    if (
        root == AppRoute.Login && current.size == 2 && current[1] == AppRoute.Setup(isEdit = true)
    ) {
        return null
    }
    // Settings is a leaf pushed above Files (D-08); it is only valid while the session stays
    // authenticated. Sign-out/reset change the gate root, so [Files, Settings] collapses to
    // Login/Setup through the first-route check above.
    if (root == AppRoute.Files && current.size == 2 && current[1] == AppRoute.Settings) {
        return null
    }
    return listOf(root)
}

@Composable
private fun RestoringSession(modifier: Modifier) {
    Surface(
        modifier.fillMaxSize(),
        color = TeldriveTheme.colors.background,
        contentColor = TeldriveTheme.colors.textPrimary,
    ) {
        Column(
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.clearAndSetSemantics {},
                color = TeldriveTheme.colors.accent,
            )
            Text(
                stringResource(R.string.session_loading),
                Modifier.announceChanges(),
                style = MaterialTheme.typography.bodyMedium,
                color = TeldriveTheme.colors.textSecondary,
            )
        }
    }
}
