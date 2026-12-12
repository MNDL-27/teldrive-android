package io.github.mndl27.teldrive.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute : NavKey {
    @Serializable data class Setup(val isEdit: Boolean = false) : AppRoute

    @Serializable data object Login : AppRoute

    @Serializable data object Files : AppRoute

    @Serializable data object Settings : AppRoute
}
