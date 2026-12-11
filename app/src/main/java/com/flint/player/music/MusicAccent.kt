// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.music

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.flint.player.data.Prefs
import com.flint.player.ui.isAppDark
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme

/**
 * Gives everything inside the colors of the song's cover art, fading from the colors of the
 * song before. Does nothing when the setting is off or the cover has no color yet.
 */
@Composable
fun AccentTheme(song: Song?, content: @Composable () -> Unit) {
    val base = MaterialTheme.colorScheme
    val enabled = Prefs.musicAccent && song != null
    val art by rememberSongArt(song, 256)
    // The seed is stored when the cover is decoded. It is read straight from there, so a freshly
    // composed copy (the ghost card, the full player) has the right colors on its first frame
    // instead of flashing the default ones; the last seed is kept while the next cover loads.
    val found = remember(art, song?.artKey) { song?.let { MusicArt.seed(it) } }
    var kept by remember { mutableStateOf(found) }
    LaunchedEffect(found) { if (found != null) kept = found }
    val current = found ?: kept
    val active = enabled && current != null
    val seedColor = current ?: base.primary

    val dark = isAppDark()
    val target = rememberDynamicColorScheme(
        seedColor = seedColor,
        isDark = dark,
        isAmoled = dark && Prefs.pureBlack,
        style = PaletteStyle.Vibrant
    )

    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    var lastSeed by remember { mutableStateOf(seedColor) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(seedColor, dark) {
        if (seedColor != lastSeed) {
            from = lerpScheme(from, to, progress.value)
            lastSeed = seedColor
            to = target
            progress.snapTo(0f)
            progress.animateTo(1f, tween(650))
        } else {
            to = target
            from = target
        }
    }
    val shown = if (progress.value >= 1f) to else lerpScheme(from, to, progress.value)
    // One fixed tree whether or not the accent applies, so nothing below is ever rebuilt
    MaterialTheme(
        colorScheme = if (active) shown else base,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = content
    )
}

private fun lerpScheme(a: ColorScheme, b: ColorScheme, t: Float): ColorScheme {
    if (t <= 0f) return a
    if (t >= 1f) return b
    fun mix(x: Color, y: Color) = lerp(x, y, t)
    return a.copy(
        primary = mix(a.primary, b.primary),
        onPrimary = mix(a.onPrimary, b.onPrimary),
        primaryContainer = mix(a.primaryContainer, b.primaryContainer),
        onPrimaryContainer = mix(a.onPrimaryContainer, b.onPrimaryContainer),
        inversePrimary = mix(a.inversePrimary, b.inversePrimary),
        secondary = mix(a.secondary, b.secondary),
        onSecondary = mix(a.onSecondary, b.onSecondary),
        secondaryContainer = mix(a.secondaryContainer, b.secondaryContainer),
        onSecondaryContainer = mix(a.onSecondaryContainer, b.onSecondaryContainer),
        tertiary = mix(a.tertiary, b.tertiary),
        onTertiary = mix(a.onTertiary, b.onTertiary),
        tertiaryContainer = mix(a.tertiaryContainer, b.tertiaryContainer),
        onTertiaryContainer = mix(a.onTertiaryContainer, b.onTertiaryContainer),
        background = mix(a.background, b.background),
        onBackground = mix(a.onBackground, b.onBackground),
        surface = mix(a.surface, b.surface),
        onSurface = mix(a.onSurface, b.onSurface),
        surfaceVariant = mix(a.surfaceVariant, b.surfaceVariant),
        onSurfaceVariant = mix(a.onSurfaceVariant, b.onSurfaceVariant),
        surfaceTint = mix(a.surfaceTint, b.surfaceTint),
        inverseSurface = mix(a.inverseSurface, b.inverseSurface),
        inverseOnSurface = mix(a.inverseOnSurface, b.inverseOnSurface),
        outline = mix(a.outline, b.outline),
        outlineVariant = mix(a.outlineVariant, b.outlineVariant),
        surfaceBright = mix(a.surfaceBright, b.surfaceBright),
        surfaceDim = mix(a.surfaceDim, b.surfaceDim),
        surfaceContainer = mix(a.surfaceContainer, b.surfaceContainer),
        surfaceContainerHigh = mix(a.surfaceContainerHigh, b.surfaceContainerHigh),
        surfaceContainerHighest = mix(a.surfaceContainerHighest, b.surfaceContainerHighest),
        surfaceContainerLow = mix(a.surfaceContainerLow, b.surfaceContainerLow),
        surfaceContainerLowest = mix(a.surfaceContainerLowest, b.surfaceContainerLowest)
    )
}
