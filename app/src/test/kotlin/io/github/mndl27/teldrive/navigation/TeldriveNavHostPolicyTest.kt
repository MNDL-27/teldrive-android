package io.github.mndl27.teldrive.navigation

import androidx.navigation3.runtime.NavBackStack
import io.github.mndl27.teldrive.R
import io.github.mndl27.teldrive.core.session.SessionState
import io.github.mndl27.teldrive.core.storage.Credential
import io.github.mndl27.teldrive.core.storage.ServerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TeldriveNavHostPolicyTest {
    private val profile = ServerProfile(baseUrl = "https://drive.example.com", updatedAtEpochMs = 1)
    private val signedOut = SessionState.NeedsAuth(profile)
    private val signedIn = SessionState.Authenticated(profile, Credential.ApiKey("fixture"))
    private val editing = listOf(AppRoute.Login, AppRoute.Setup(isEdit = true))

    @Test
    fun offlineGateRoutesEachRestoredState() {
        assertEquals(AppRoute.Setup(), initialRouteFor(SessionState.NeedsServerSetup))
        assertEquals(AppRoute.Login, initialRouteFor(signedOut))
        assertEquals(AppRoute.Files, initialRouteFor(signedIn))
    }

    @Test
    fun invalidOrStaleBackStacksCollapseToCurrentSessionRoot() {
        assertEquals(
            listOf(AppRoute.Login),
            reconcileNavigationStack(listOf(AppRoute.Setup()), signedOut),
        )
        assertEquals(
            listOf(AppRoute.Login),
            reconcileNavigationStack(listOf(AppRoute.Files), signedOut),
        )
        assertEquals(
            listOf(AppRoute.Setup()),
            reconcileNavigationStack(editing, SessionState.NeedsServerSetup),
        )
        assertEquals(listOf(AppRoute.Files), reconcileNavigationStack(editing, signedIn))
        assertEquals(
            listOf(AppRoute.Setup()),
            reconcileNavigationStack(emptyList(), SessionState.NeedsServerSetup),
        )
    }

    @Test
    fun editRemainsOnStackUntilSavedOrPopped() {
        val updated = signedOut.copy(profile = profile.copy(lastVerifiedVersion = "2.0.14"))
        assertNull(reconcileNavigationStack(editing, signedOut))
        assertNull(reconcileNavigationStack(editing, updated))
        assertNull(reconcileNavigationStack(editing.dropLast(1), updated))
        assertNull(reconcileNavigationStack(editing.dropLast(1), signedOut))
    }

    @Test
    fun changeServerKeepsEditOnTheNavigationBackStack() {
        val backStack = NavBackStack<AppRoute>(AppRoute.Login)
        backStack.add(AppRoute.Setup(isEdit = true))
        assertNull(reconcileNavigationStack(backStack, signedOut))

        backStack.removeAt(backStack.lastIndex)
        assertNull(reconcileNavigationStack(backStack, signedOut))
    }

    @Test
    fun filesRoutesBackToLoginOnExpiryAndToSetupOnReset() {
        val files = listOf(AppRoute.Files)
        assertEquals(
            listOf(AppRoute.Login),
            reconcileNavigationStack(files, signedOut.copy(sessionExpiredNotice = true)),
        )
        assertEquals(listOf(AppRoute.Login), reconcileNavigationStack(files, signedOut))
        assertEquals(
            listOf(AppRoute.Setup()),
            reconcileNavigationStack(files, SessionState.NeedsServerSetup),
        )
    }

    @Test
    fun settingsStaysAboveFilesWhileAuthenticated() {
        val onSettings = listOf(AppRoute.Files, AppRoute.Settings)
        assertNull(reconcileNavigationStack(onSettings, signedIn))
        assertNull(reconcileNavigationStack(listOf(AppRoute.Files), signedIn))
    }

    @Test
    fun settingsCollapsesToLoginOnSignOutAndToSetupOnReset() {
        val onSettings = listOf(AppRoute.Files, AppRoute.Settings)
        assertEquals(listOf(AppRoute.Login), reconcileNavigationStack(onSettings, signedOut))
        assertEquals(
            listOf(AppRoute.Login),
            reconcileNavigationStack(
                onSettings,
                signedOut.copy(sessionExpiredNotice = true),
            ),
        )
        assertEquals(
            listOf(AppRoute.Setup()),
            reconcileNavigationStack(onSettings, SessionState.NeedsServerSetup),
        )
    }

    @Test
    fun settingsWithoutFilesBelowCollapsesToFilesWhenAuthenticated() {
        assertEquals(
            listOf(AppRoute.Files),
            reconcileNavigationStack(listOf(AppRoute.Settings), signedIn),
        )
        assertEquals(
            listOf(AppRoute.Login),
            reconcileNavigationStack(listOf(AppRoute.Settings), signedOut),
        )
    }

    @Test
    fun filesSummaryDistinguishesCredentialMethods() {
        assertEquals(R.string.files_auth_api_key, authMethodLabelRes(Credential.ApiKey("fixture")))
        assertEquals(
            R.string.files_auth_bearer,
            authMethodLabelRes(Credential.TokenPair("fixture")),
        )
        assertEquals(
            R.string.files_auth_telegram,
            authMethodLabelRes(Credential.TokenPair("fixture", "refresh")),
        )
        assertEquals(
            R.string.files_auth_telegram,
            authMethodLabelRes(Credential.TokenPair("fixture", expiresAtEpochMs = 1)),
        )
        assertEquals(
            R.string.files_auth_telegram,
            authMethodLabelRes(Credential.LegacySessionCookie("fixture", profile.baseUrl)),
        )
    }
}
