package com.epubforge.ui.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

/** A named light/dark colour pair plus the status colours Material 3 does not define. */
@Immutable
data class Brand(
    val name: String,
    val light: ColorScheme,
    val dark: ColorScheme,
    val extended: ExtendedColors,
    val extendedDark: ExtendedColors,
)

@Immutable
data class ExtendedColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    /** 1 dp edge of cards, the search field and tiles (see AppCard). */
    val cardOutline: Color,
    /** Top-edge highlight blended into the card outline (dark only; transparent in light). */
    val cardHighlight: Color,
    /** Tint of the card shadow (ink in light, black in dark). */
    val cardShadow: Color,
)

/**
 * EpubForge follows the wallpaper (Material You) by default. These are the fallback colours for Android 8 to 11 and for
 * people who turn wallpaper colours off: indigo ink with a warm amber accent, dark-first.
 */
object ForgeColors {
    val Indigo = Color(0xFF8FA2FF)
    val IndigoDeep = Color(0xFF3F51B5)
    val Amber = Color(0xFFF4B43A)
    val AmberDeep = Color(0xFF8A5A00)
    val Ink = Color(0xFF151A2E)
    val Night = Color(0xFF0B0E1A)
}

val EpubForgeBrand = Brand(
    name = "EpubForge",
    light = lightColorScheme(
        primary = ForgeColors.IndigoDeep, onPrimary = Color.White,
        primaryContainer = Color(0xFFDDE1FF), onPrimaryContainer = Color(0xFF001257),
        secondary = ForgeColors.AmberDeep, onSecondary = Color.White,
        secondaryContainer = Color(0xFFFFE3B0), onSecondaryContainer = Color(0xFF2B1A00),
        tertiary = Color(0xFF006A62), onTertiary = Color.White,
        tertiaryContainer = Color(0xFF9EF2E6), onTertiaryContainer = Color(0xFF00201D),
        error = Color(0xFFB3261E), onError = Color.White,
        errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
        background = Color(0xFFF3F4F9), onBackground = ForgeColors.Ink,
        surface = Color(0xFFF3F4F9), onSurface = ForgeColors.Ink,
        surfaceVariant = Color(0xFFE6E8F2), onSurfaceVariant = Color(0xFF555B72),
        surfaceTint = ForgeColors.IndigoDeep,
        surfaceDim = Color(0xFFDADCE6), surfaceBright = Color(0xFFFAFAFE),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
        surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFEDEEF5),
        surfaceContainerHighest = Color(0xFFE6E8F2),
        outline = Color(0xFF747A92), outlineVariant = Color(0xFFD4D7E4),
        inverseSurface = ForgeColors.Ink, inverseOnSurface = Color.White,
        inversePrimary = ForgeColors.Indigo, scrim = Color.Black,
    ),
    dark = darkColorScheme(
        primary = ForgeColors.Indigo, onPrimary = Color(0xFF0E1A66),
        primaryContainer = Color(0xFF26338A), onPrimaryContainer = Color(0xFFDDE1FF),
        secondary = ForgeColors.Amber, onSecondary = Color(0xFF3A2700),
        secondaryContainer = Color(0xFF4A3510), onSecondaryContainer = Color(0xFFFFE0A8),
        tertiary = Color(0xFF82D5CA), onTertiary = Color(0xFF003732),
        tertiaryContainer = Color(0xFF005049), onTertiaryContainer = Color(0xFF9EF2E6),
        error = Color(0xFFFF8A7A), onError = Color(0xFF4A0D06),
        errorContainer = Color(0xFF4A1C17), onErrorContainer = Color(0xFFFFDAD4),
        background = ForgeColors.Night, onBackground = Color(0xFFE9EBF5),
        surface = ForgeColors.Night, onSurface = Color(0xFFE9EBF5),
        surfaceVariant = Color(0xFF1C2238), onSurfaceVariant = Color(0xFF9AA2BE),
        surfaceTint = ForgeColors.Indigo,
        surfaceDim = ForgeColors.Night, surfaceBright = Color(0xFF262C44),
        surfaceContainerLowest = Color(0xFF06080F), surfaceContainerLow = Color(0xFF12172A),
        surfaceContainer = Color(0xFF12172A), surfaceContainerHigh = Color(0xFF181E34),
        surfaceContainerHighest = Color(0xFF1D2440),
        outline = Color(0xFF6A7290), outlineVariant = Color(0xFF262D47),
        inverseSurface = Color(0xFFE9EBF5), inverseOnSurface = ForgeColors.Ink,
        inversePrimary = ForgeColors.IndigoDeep, scrim = Color.Black,
    ),
    extended = lightExtended(ForgeColors.Ink),
    extendedDark = darkExtended(Color(0xFF9AA8D8)),
)

/** Status colours and card edges for a light scheme; [ink] is the scheme's text colour (the shadow and hairline tint). */
fun lightExtended(ink: Color) = ExtendedColors(
    success = Color(0xFF187346), onSuccess = Color.White,
    successContainer = Color(0xFFDDEFE5), onSuccessContainer = Color(0xFF0B3D24),
    warning = Color(0xFF8A5A00), onWarning = Color.White,
    warningContainer = Color(0xFFFCEBC8), onWarningContainer = Color(0xFF3D2700),
    // Ink at 6 %: a hairline that separates white cards from the page, with the shadow.
    cardOutline = ink.copy(alpha = 0.06f),
    cardHighlight = Color.Transparent,
    cardShadow = ink,
)

/** Status colours and card edges for a dark scheme; [edge] is a light tint of the scheme (the outline at 16 %). */
fun darkExtended(edge: Color) = ExtendedColors(
    success = Color(0xFF5BD69B), onSuccess = Color(0xFF04301C),
    successContainer = Color(0xFF163A2C), onSuccessContainer = Color(0xFFA6F0C9),
    warning = Color(0xFFF4B43A), onWarning = Color(0xFF3A2700),
    warningContainer = Color(0xFF3E3115), onWarningContainer = Color(0xFFFFE0A8),
    cardOutline = edge.copy(alpha = 0.16f),
    cardHighlight = Color.White.copy(alpha = 0.07f),
    cardShadow = Color.Black,
)

/**
 * Maps a wallpaper (dynamic) scheme onto the Odin surface ladder: dark = deep page, cards one step lighter, bars another
 * step; light = pale tinted page with white cards and bars.
 */
fun ColorScheme.odinSurfaces(dark: Boolean): ColorScheme = if (dark) {
    copy(
        background = surfaceContainerLowest, surface = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainer, surfaceContainer = surfaceContainer,
    )
} else {
    val page = surfaceContainer
    copy(
        background = page, surface = page,
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
        surfaceContainer = Color.White.copy(alpha = 0.6f).compositeOver(page),
    )
}

/** Pure black page for OLED screens, keeping the card and bar steps above it. */
fun ColorScheme.pureBlack(): ColorScheme = copy(
    background = Color.Black, surface = Color.Black, surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0E0E10), surfaceContainer = Color(0xFF0E0E10),
    surfaceContainerHigh = Color(0xFF16161A), surfaceContainerHighest = Color(0xFF1C1C21),
)
