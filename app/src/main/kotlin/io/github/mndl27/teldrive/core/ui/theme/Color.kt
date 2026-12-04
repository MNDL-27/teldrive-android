package io.github.mndl27.teldrive.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Teldrive's cloud-blue/teal Material 3 fallback palette (D-25).
 *
 * These schemes are only rendered when Android 12+ Dynamic Color is unavailable or explicitly
 * disabled by [TeldriveTheme]. On Android 12+ the wallpaper-derived system palette replaces them
 * entirely, so the seeds below are a baseline that keeps the app recognisable on every device and
 * in every preview.
 *
 * The light scheme is seeded from a cloud blue (`#006494`) with a teal secondary (`#006A6A`); the
 * dark scheme is its Material 3 tonal inverse, so contrast ratios stay inside the M3 spec.
 */
val LightColorScheme =
    lightColorScheme(
        primary = Color(0xFF006494),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFCBE6FF),
        onPrimaryContainer = Color(0xFF001E30),
        secondary = Color(0xFF006A6A),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFF6FF7F6),
        onSecondaryContainer = Color(0xFF002020),
        tertiary = Color(0xFF3D5F90),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFD8E2FF),
        onTertiaryContainer = Color(0xFF001B3D),
        background = Color(0xFFF8F9FF),
        onBackground = Color(0xFF191C20),
        surface = Color(0xFFF8F9FF),
        onSurface = Color(0xFF191C20),
        surfaceVariant = Color(0xFFDDE3EA),
        onSurfaceVariant = Color(0xFF41474D),
        outline = Color(0xFF71787E),
        outlineVariant = Color(0xFFC1C7CE),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
    )

/**
 * Dark counterpart of [LightColorScheme], used on Android versions without Dynamic Color and in the
 * dark half of the `@PreviewLightDark` pair (D-25).
 */
val DarkColorScheme =
    darkColorScheme(
        primary = Color(0xFF8BCEFF),
        onPrimary = Color(0xFF003450),
        primaryContainer = Color(0xFF004B70),
        onPrimaryContainer = Color(0xFFCBE6FF),
        secondary = Color(0xFF4CDADA),
        onSecondary = Color(0xFF003737),
        secondaryContainer = Color(0xFF004F4F),
        onSecondaryContainer = Color(0xFF6FF7F6),
        tertiary = Color(0xFFACC7FF),
        onTertiary = Color(0xFF143258),
        tertiaryContainer = Color(0xFF2C4878),
        onTertiaryContainer = Color(0xFFD8E2FF),
        background = Color(0xFF101418),
        onBackground = Color(0xFFE1E2E8),
        surface = Color(0xFF101418),
        onSurface = Color(0xFFE1E2E8),
        surfaceVariant = Color(0xFF41474D),
        onSurfaceVariant = Color(0xFFC1C7CE),
        outline = Color(0xFF8B9198),
        outlineVariant = Color(0xFF41474D),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
    )
