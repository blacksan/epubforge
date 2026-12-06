package com.epubforge.ui.designsystem.theme

import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

val LocalExtendedColors = staticCompositionLocalOf { EpubForgeBrand.extended }

/**
 * Material 3 Expressive theme in the Odin design language. Wallpaper colours (Material You) are on by default on
 * Android 12+; elsewhere, or with them off, the [EpubForgeBrand] colours are used.
 *
 * @param themeMode 0 = follow the system, 1 = light, 2 = dark.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppTheme(
    themeMode: Int = 0,
    dynamicColor: Boolean = true,
    pureBlack: Boolean = false,
    brand: Brand = EpubForgeBrand,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val dynamic = dynamicColor && supportsDynamicTheming()
    val scheme = remember(dark, dynamic, pureBlack, context.resources.configuration) {
        var s = if (dynamic) {
            (if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).odinSurfaces(dark)
        } else {
            if (dark) brand.dark else brand.light
        }
        if (dark && pureBlack) s = s.pureBlack()
        s
    }
    val extended = when {
        !dynamic -> if (dark) brand.extendedDark else brand.extended
        dark -> darkExtended(scheme.onSurfaceVariant)
        else -> lightExtended(scheme.onSurface)
    }
    CompositionLocalProvider(LocalExtendedColors provides extended) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            shapes = AppShapes,
            typography = AppTypography,
            content = content,
        )
    }
}

object AppTheme {
    val extended: ExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalExtendedColors.current
}

@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
fun supportsDynamicTheming(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
