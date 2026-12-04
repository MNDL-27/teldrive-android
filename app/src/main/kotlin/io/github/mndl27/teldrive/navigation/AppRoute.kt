package io.github.mndl27.teldrive.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * The application's type-safe Navigation 3 destinations (D-24).
 *
 * The hierarchy is a sealed interface so that `kotlinx.serialization` can generate a closed
 * polymorphic serializer for it. That closed hierarchy is what makes the Android
 * `rememberNavBackStack` overload — which restores the back stack through the platform's reflective
 * serializer — safe to use: every key that can ever reach the back stack is known at compile time
 * and is annotated with [Serializable].
 *
 * Phase 1 ships the three destinations that the MVP-0 vertical slice needs. Only [AppRoute.Setup]
 * is reachable in this phase; [AppRoute.Login] and [AppRoute.Files] exist so that the navigation
 * contract is fixed before the authentication and browsing phases build their screens on top of it.
 *
 * This file intentionally references no generated OpenAPI types (ARCH-01): the navigation layer
 * deals in route keys, never in wire DTOs.
 */
@Serializable
sealed interface AppRoute : NavKey {

    /** The launch destination: the server setup and connection validation screen. */
    @Serializable data object Setup : AppRoute

    /** The authentication destination, owned by Phase 3. */
    @Serializable data object Login : AppRoute

    /** The file browser destination, owned by Phase 4. */
    @Serializable data object Files : AppRoute
}
