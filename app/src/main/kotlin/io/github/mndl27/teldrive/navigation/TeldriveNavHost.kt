package io.github.mndl27.teldrive.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.mndl27.teldrive.feature.setup.ServerSetupScreen

/**
 * The Navigation 3 host for the whole application (D-24).
 *
 * The back stack starts at [AppRoute.Setup] and is remembered with [rememberNavBackStack], so it
 * survives Activity recreation and process death. Two entry decorators are installed:
 *
 * - [rememberSaveableStateHolderNavEntryDecorator] scopes the saved state of every entry to its own
 *   [androidx.compose.runtime.saveable.SaveableStateHolder].
 * - [rememberViewModelStoreNavEntryDecorator] scopes a `ViewModelStore` to every entry, so a
 *   screen's `ViewModel` lives exactly as long as its destination and can read a `SavedStateHandle`
 *   (which requires the saveable-state decorator to be present as well).
 *
 * `onBack` and `sceneStrategies` are left at their active-overload defaults: the default `onBack`
 * pops the mutable back stack, and the default scene strategy is the single-pane strategy. The
 * single `sceneStrategy` parameter of the older `NavDisplay` overload is deprecated at
 * `DeprecationLevel.HIDDEN` in `navigation3-ui` 1.2.2, so it must not be used.
 *
 * [AppRoute.Login] and [AppRoute.Files] are registered as unreachable placeholders that reuse the
 * setup shell. They introduce no navigation action and no user-facing screen in this phase; the
 * authentication and browsing phases replace them with their real destinations.
 *
 * This file intentionally references no generated OpenAPI types (ARCH-01).
 */
@Composable
fun TeldriveNavHost(modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(AppRoute.Setup)

    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        entryDecorators =
            listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
        entryProvider =
            entryProvider {
                entry<AppRoute.Setup> { ServerSetupScreen() }
                entry<AppRoute.Login> { ServerSetupScreen() }
                entry<AppRoute.Files> { ServerSetupScreen() }
            },
    )
}
