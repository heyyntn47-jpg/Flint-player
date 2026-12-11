// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.ui

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.flint.player.data.Prefs
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme

private val FlintShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(40.dp)
)

/** Used when haptic feedback is switched off in Settings. */
private object NoHaptics : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {}
}

/** True when the app is currently showing its dark theme. */
@Composable
fun isAppDark(): Boolean {
    val systemDark = isSystemInDarkTheme()
    return when (Prefs.themeMode) {
        1 -> false
        2 -> true
        else -> systemDark
    }
}

/*
 * Surface layers, from the back to the front (Material 3 tone steps):
 *   page          background                 the screen content sits on
 *   cards, rows   surfaceContainer           list items, settings groups
 *   bars          surfaceContainer           top bar and bottom bar, always the same color
 *   dialogs       surfaceContainerHigh       pop-ups and menus (they float over a dimmed scrim)
 *   fields, tracks surfaceContainerHighest   text fields, segmented controls, inactive tracks
 * Text uses onSurface (main) and onSurfaceVariant (secondary); accents use the primary family.
 * Every step is a different tone, so each layer stands out from the one behind it.
 */

/** Solid color of the top bar and the bottom bar. One value, so the two always match. */
@Composable
fun barColor(): Color {
    val scheme = MaterialTheme.colorScheme
    // The same shade as the cards, lighter than the page
    return if (isAppDark()) scheme.surfaceContainer else scheme.surfaceContainerHighest
}

/** Kept under this name for the screens that already use it. */
@Composable
fun topBarColor(): Color = barColor()

/** Bottom navigation bar: same color as the top bar. */
@Composable
fun navBarColor(): Color = barColor()

/**
 * Pure black (AMOLED) surfaces. Background and surface are true black; the container tokens
 * step up in plain neutral grays (about #0A0A0A, #121212, #1A1A1A, #222222), with no tint of the
 * theme color, so cards, sheets and bars stay separated from the page.
 */
fun ColorScheme.toPureBlack(): ColorScheme {
    fun step(gray: Float): Color = Color(gray, gray, gray)
    return copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceDim = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = step(0x0A / 255f),
        surfaceContainer = step(0x12 / 255f),
        surfaceContainerHigh = step(0x1A / 255f),
        surfaceContainerHighest = step(0x22 / 255f),
        surfaceBright = step(0x2A / 255f),
        surfaceVariant = step(0x1A / 255f),
        outlineVariant = Color(0xFF2C2C2C)
    )
}

/**
 * Google app surfaces (Gmail, Drive, Photos): neutral layers and text with no theme color in
 * them. The theme color only lives in the primary / secondary / tertiary families (buttons,
 * pills, filled cards, sliders), so a custom color never washes over the backgrounds.
 */
fun ColorScheme.withGoogleSurfaces(dark: Boolean): ColorScheme {
    val g = googleColorScheme(dark)
    return copy(
        background = g.background, onBackground = g.onBackground,
        surface = g.surface, onSurface = g.onSurface,
        surfaceVariant = g.surfaceVariant, onSurfaceVariant = g.onSurfaceVariant,
        // No elevation tint: raised surfaces use the container steps, not a primary overlay
        surfaceTint = Color.Transparent,
        inverseSurface = g.inverseSurface, inverseOnSurface = g.inverseOnSurface,
        outline = g.outline, outlineVariant = g.outlineVariant,
        scrim = g.scrim,
        surfaceDim = g.surfaceDim, surfaceBright = g.surfaceBright,
        surfaceContainerLowest = g.surfaceContainerLowest,
        surfaceContainerLow = g.surfaceContainerLow,
        surfaceContainer = g.surfaceContainer,
        surfaceContainerHigh = g.surfaceContainerHigh,
        surfaceContainerHighest = g.surfaceContainerHighest
    )
}

/** The page behind every screen: the plain neutral background. */
@Composable
fun Modifier.pageBackground(): Modifier = this.background(MaterialTheme.colorScheme.background)

/** Google blue. The default seed: picking it gives the hand-tuned [googleColorScheme]. */
val GoogleBlue = Color(0xFF0B57D0)

/**
 * The palette Google's own apps (Gmail, Drive, Photos) use: cool blue-gray surfaces with a
 * strong blue primary, blue-tinted containers and green / teal accents.
 */
fun googleColorScheme(dark: Boolean): ColorScheme = if (dark) {
    darkColorScheme(
        primary = Color(0xFFA8C7FA), onPrimary = Color(0xFF062E6F),
        primaryContainer = Color(0xFF0842A0), onPrimaryContainer = Color(0xFFD3E3FD),
        inversePrimary = Color(0xFF0B57D0),
        secondary = Color(0xFF7FCFFF), onSecondary = Color(0xFF003355),
        secondaryContainer = Color(0xFF004A77), onSecondaryContainer = Color(0xFFC2E7FF),
        tertiary = Color(0xFF6DD58C), onTertiary = Color(0xFF0A3818),
        tertiaryContainer = Color(0xFF0F5223), onTertiaryContainer = Color(0xFFC4EED0),
        error = Color(0xFFF2B8B5), onError = Color(0xFF601410),
        errorContainer = Color(0xFF8C1D18), onErrorContainer = Color(0xFFF9DEDC),
        background = Color(0xFF131314), onBackground = Color(0xFFE3E3E3),
        surface = Color(0xFF131314), onSurface = Color(0xFFE3E3E3),
        surfaceVariant = Color(0xFF444746), onSurfaceVariant = Color(0xFFC4C7C5),
        surfaceTint = Color.Transparent,
        inverseSurface = Color(0xFFE3E3E3), inverseOnSurface = Color(0xFF303030),
        outline = Color(0xFF8E918F), outlineVariant = Color(0xFF444746),
        scrim = Color.Black,
        surfaceDim = Color(0xFF131314), surfaceBright = Color(0xFF37393B),
        surfaceContainerLowest = Color(0xFF0E0E0E), surfaceContainerLow = Color(0xFF1B1B1B),
        surfaceContainer = Color(0xFF1E1F20), surfaceContainerHigh = Color(0xFF282A2C),
        surfaceContainerHighest = Color(0xFF333537)
    )
} else {
    lightColorScheme(
        primary = Color(0xFF0B57D0), onPrimary = Color.White,
        primaryContainer = Color(0xFFD3E3FD), onPrimaryContainer = Color(0xFF041E49),
        inversePrimary = Color(0xFFA8C7FA),
        secondary = Color(0xFF00639B), onSecondary = Color.White,
        secondaryContainer = Color(0xFFC2E7FF), onSecondaryContainer = Color(0xFF001D35),
        tertiary = Color(0xFF146C2E), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFC4EED0), onTertiaryContainer = Color(0xFF072711),
        error = Color(0xFFB3261E), onError = Color.White,
        errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
        background = Color(0xFFF8FAFD), onBackground = Color(0xFF1F1F1F),
        surface = Color(0xFFF8FAFD), onSurface = Color(0xFF1F1F1F),
        surfaceVariant = Color(0xFFE1E3E1), onSurfaceVariant = Color(0xFF444746),
        surfaceTint = Color.Transparent,
        inverseSurface = Color(0xFF303030), inverseOnSurface = Color(0xFFF2F2F2),
        outline = Color(0xFF747775), outlineVariant = Color(0xFFC4C7C5),
        scrim = Color.Black,
        surfaceDim = Color(0xFFD3DAE3), surfaceBright = Color(0xFFF8FAFD),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF3F6FC),
        surfaceContainer = Color(0xFFF0F4F9), surfaceContainerHigh = Color(0xFFE9EEF6),
        surfaceContainerHighest = Color(0xFFDDE3EA)
    )
}

/**
 * The scheme for a seed color (HCT, TonalSpot), or the Google palette when the seed is
 * [GoogleBlue]. Used by the theme and by the picker preview.
 */
@Composable
fun seedColorScheme(seed: Color, dark: Boolean, amoled: Boolean): ColorScheme {
    val base = rememberDynamicColorScheme(
        seedColor = seed,
        isDark = dark,
        isAmoled = amoled,
        style = PaletteStyle.TonalSpot
    )
    val google = remember(dark) { googleColorScheme(dark) }
    // A custom seed keeps only its accent roles; every surface and text color is Google's neutral
    val scheme = if (seed == GoogleBlue) google else base.withGoogleSurfaces(dark)
    return if (dark && amoled) scheme.toPureBlack() else scheme
}

@Composable
fun FlintTheme(content: @Composable () -> Unit) {
    val darkTheme = isAppDark()
    val context = LocalContext.current

    val useWallpaper = Build.VERSION.SDK_INT >= 31 && Prefs.dynamicColor
    val pureBlack = darkTheme && Prefs.pureBlack

    // Always composed (not only in one branch), and rebuilt whenever the saved color changes
    val customScheme = seedColorScheme(Color(Prefs.customColor), darkTheme, pureBlack)

    val scheme = if (useWallpaper) {
        val wallpaper = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        // Wallpaper colors go on buttons, pills and cards only; surfaces stay Google neutral
        val base = remember(wallpaper, darkTheme) { wallpaper.withGoogleSurfaces(darkTheme) }
        if (pureBlack) remember(base) { base.toPureBlack() } else base
    } else {
        customScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            // Edge to edge with see-through bars; the icons follow the theme
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= 29) {
                window.isNavigationBarContrastEnforced = false
                window.isStatusBarContrastEnforced = false
            }
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    val appContext = LocalContext.current.applicationContext
    val ownHaptics = remember(appContext) { FlintHaptics(appContext) }
    val haptics = if (Prefs.hapticsEnabled) ownHaptics else NoHaptics

    CompositionLocalProvider(LocalHapticFeedback provides haptics) {
        MaterialTheme(
            colorScheme = scheme,
            shapes = FlintShapes,
            typography = FlintTypography,
            content = content
        )
    }
}
