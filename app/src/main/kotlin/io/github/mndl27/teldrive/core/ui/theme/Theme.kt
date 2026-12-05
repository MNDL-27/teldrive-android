package io.github.mndl27.teldrive.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * The application theme (D-25).
 *
 * On Android 12+ (`Build.VERSION_CODES.S`) and above, the wallpaper-derived Dynamic Color scheme is
 * used when [dynamicColor] is enabled. Everywhere else — and whenever Dynamic Color is turned off,
 * as it is in the Compose previews — the Teldrive cloud-blue/teal fallback palette from
 * [LightColorScheme] / [DarkColorScheme] is used instead.
 *
 * [darkTheme] follows the system setting by default, so the app follows the device's light/dark
 * preference without any extra plumbing.
 *
 * The launch window keeps the platform `@style/Theme.Teldrive`; this composable owns everything
 * that is rendered once the Activity's content is set.
 */
@Composable
fun TeldriveTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            darkTheme -> DarkColorScheme
            else -> LightColorScheme
        }

    MaterialTheme(colorScheme = colorScheme, typography = TeldriveTypography, content = content)
}
