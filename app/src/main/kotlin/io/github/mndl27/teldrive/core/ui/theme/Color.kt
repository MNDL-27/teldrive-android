package io.github.mndl27.teldrive.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// --- iOS OLED Dark Palette ------------------------------------------------------------------
val OledBackground = Color(0xFF000000)
val OledSurfaceGrouped = Color(0xFF161618)
val OledSurfaceElevated = Color(0xFF242426)
val OledFloatingBar = Color(0xEB1C1C1E)
val OledFloatingBarBorder = Color(0x1FFFFFFF)
val OledDivider = Color(0x14FFFFFF)
val OledTextPrimary = Color(0xFFF5F5F7)
val OledTextSecondary = Color(0xFF8E8E93)
val IosBlue = Color(0xFF0A84FF)
val IosBlueFillDark = Color(0xFF006BE0)
val IosGreen = Color(0xFF30D158)
val IosOrange = Color(0xFFFF9F0A)
val IosRed = Color(0xFFFF453A)

// --- iOS Grouped Light Counterpart ----------------------------------------------------------
val LightBackground = Color(0xFFF2F2F7)
val LightSurfaceGrouped = Color(0xFFFFFFFF)
val LightSurfaceElevated = Color(0xFFE5E5EA)
val LightFloatingBar = Color(0xEBFFFFFF)
val LightFloatingBarBorder = Color(0x1F000000)
val LightDivider = Color(0x14000000)
val LightTextPrimary = Color(0xFF000000)
val LightTextSecondary = Color(0xFF636368)
val IosBlueLight = Color(0xFF005BB8)
val IosGreenLight = Color(0xFF1A752E)
val IosOrangeLight = Color(0xFFD97706)
val IosRedLight = Color(0xFFC40013)

/**
 * Semantic iOS-OLED tokens layered on top of Material 3 so surfaces remain pure OLED black / iOS
 * grouped light even when Dynamic Color overrides the accent tint.
 */
@Immutable
data class TeldriveColors(
    val background: Color,
    val surfaceGrouped: Color,
    val surfaceElevated: Color,
    val floatingBar: Color,
    val floatingBarBorder: Color,
    val bottomScrim: Color,
    val divider: Color,
    val buttonBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentOnElevated: Color,
    val accentFill: Color,
    val onAccent: Color,
    val green: Color,
    val orange: Color,
    val red: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val segmentedTrack: Color,
    val segmentedThumb: Color,
    val switchTrackUnchecked: Color,
    val switchBorderUnchecked: Color,
    val filterSelectedBg: Color,
    val filterSelectedFg: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color,
    val isDark: Boolean,
)

internal val OledTeldriveColors =
    TeldriveColors(
        background = OledBackground,
        surfaceGrouped = OledSurfaceGrouped,
        surfaceElevated = OledSurfaceElevated,
        floatingBar = OledFloatingBar,
        floatingBarBorder = OledFloatingBarBorder,
        bottomScrim = Color(0xD9000000),
        divider = OledDivider,
        buttonBorder = Color(0x14FFFFFF),
        textPrimary = OledTextPrimary,
        textSecondary = OledTextSecondary,
        accent = IosBlue,
        accentOnElevated = Color(0xFF389BFF),
        accentFill = IosBlueFillDark,
        onAccent = Color.White,
        green = IosGreen,
        orange = IosOrange,
        red = IosRed,
        errorContainer = Color(0xFF2C1214),
        onErrorContainer = Color(0xFFFFB4AB),
        segmentedTrack = Color(0xFF0D0D0F),
        segmentedThumb = OledSurfaceElevated,
        switchTrackUnchecked = Color(0xFF39393D),
        switchBorderUnchecked = Color(0xFF636366),
        filterSelectedBg = OledTextPrimary,
        filterSelectedFg = OledBackground,
        shimmerBase = OledSurfaceElevated,
        shimmerHighlight = Color(0xFF343438),
        isDark = true,
    )

internal val LightTeldriveColors =
    TeldriveColors(
        background = LightBackground,
        surfaceGrouped = LightSurfaceGrouped,
        surfaceElevated = LightSurfaceElevated,
        floatingBar = LightFloatingBar,
        floatingBarBorder = LightFloatingBarBorder,
        bottomScrim = Color(0xE6F2F2F7),
        divider = LightDivider,
        buttonBorder = Color(0x14000000),
        textPrimary = LightTextPrimary,
        textSecondary = LightTextSecondary,
        accent = IosBlueLight,
        accentOnElevated = IosBlueLight,
        accentFill = IosBlueLight,
        onAccent = Color.White,
        green = IosGreenLight,
        orange = IosOrangeLight,
        red = IosRedLight,
        errorContainer = Color(0xFFFFEAE8),
        onErrorContainer = Color(0xFF9E000E),
        segmentedTrack = LightSurfaceElevated,
        segmentedThumb = LightSurfaceGrouped,
        switchTrackUnchecked = Color(0xFFE9E9EA),
        switchBorderUnchecked = Color(0xFF8E8E93),
        filterSelectedBg = LightTextPrimary,
        filterSelectedFg = LightSurfaceGrouped,
        shimmerBase = LightSurfaceElevated,
        shimmerHighlight = Color(0xFFF5F5FA),
        isDark = false,
    )

internal val LocalTeldriveColors = staticCompositionLocalOf { OledTeldriveColors }

/** iOS Grouped Light Material 3 scheme used for M3 controls, sheets, and dialogs. */
val LightColorScheme =
    lightColorScheme(
        primary = IosBlueLight,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE0F0FF),
        onPrimaryContainer = Color(0xFF003266),
        secondary = IosGreenLight,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFDDF5E4),
        onSecondaryContainer = Color(0xFF0B3B17),
        tertiary = IosOrangeLight,
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFEED9),
        onTertiaryContainer = Color(0xFF452400),
        background = LightBackground,
        onBackground = LightTextPrimary,
        surface = LightBackground,
        onSurface = LightTextPrimary,
        surfaceVariant = LightSurfaceElevated,
        onSurfaceVariant = LightTextSecondary,
        surfaceContainerLowest = LightSurfaceGrouped,
        surfaceContainerLow = LightSurfaceGrouped,
        surfaceContainer = LightSurfaceGrouped,
        surfaceContainerHigh = LightBackground,
        surfaceContainerHighest = LightSurfaceElevated,
        outline = Color(0xFFC7C7CC),
        outlineVariant = Color(0xFFD1D1D6),
        surfaceTint = Color.Transparent,
        error = IosRedLight,
        onError = Color.White,
        errorContainer = Color(0xFFFFEAE8),
        onErrorContainer = Color(0xFF9E000E),
    )

/** True OLED Dark Material 3 scheme used for M3 controls, sheets, and dialogs. */
val DarkColorScheme =
    darkColorScheme(
        primary = IosBlue,
        onPrimary = Color.White,
        primaryContainer = Color(0xFF0D2847),
        onPrimaryContainer = Color(0xFF99C8FF),
        secondary = IosGreen,
        onSecondary = Color.Black,
        secondaryContainer = Color(0xFF0F361A),
        onSecondaryContainer = Color(0xFF8EF0A6),
        tertiary = IosOrange,
        onTertiary = Color.Black,
        tertiaryContainer = Color(0xFF3E2600),
        onTertiaryContainer = Color(0xFFFFD085),
        background = OledBackground,
        onBackground = OledTextPrimary,
        surface = OledBackground,
        onSurface = OledTextPrimary,
        surfaceVariant = OledSurfaceElevated,
        onSurfaceVariant = OledTextSecondary,
        surfaceContainerLowest = OledBackground,
        surfaceContainerLow = OledSurfaceGrouped,
        surfaceContainer = OledSurfaceGrouped,
        surfaceContainerHigh = Color(0xFF1C1C1E),
        surfaceContainerHighest = OledSurfaceElevated,
        outline = Color(0xFF3A3A3C),
        outlineVariant = Color(0xFF2C2C2E),
        surfaceTint = Color.Transparent,
        error = IosRed,
        onError = Color.White,
        errorContainer = Color(0xFF2C1214),
        onErrorContainer = Color(0xFFFFB4AB),
    )
