// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.player

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flint.player.ui.ExpressiveButton
import com.flint.player.ui.ExpressiveChip
import com.flint.player.ui.ExpressiveToggle
import com.flint.player.ui.ExpressiveLoader
import com.flint.player.ui.ExpressiveSlider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

// =====================================================================================
// Color adjustments
// =====================================================================================

/** A one-tap look. Applied on top of a reset picture. */
private class PicturePreset(val name: String, val value: ColorAdjust)

private val PicturePresets = listOf(
    PicturePreset("Original", ColorAdjust()),
    PicturePreset("Vivid", ColorAdjust(contrast = 110, saturation = 130)),
    PicturePreset("Cinema", ColorAdjust(contrast = 108, saturation = 90, warmth = 12)),
    PicturePreset("Night", ColorAdjust(brightness = 15, contrast = 90, warmth = 25)),
    PicturePreset("Cool", ColorAdjust(warmth = -30, saturation = 105)),
    PicturePreset("Warm", ColorAdjust(warmth = 30)),
    PicturePreset("Black & white", ColorAdjust(saturation = 0, contrast = 110)),
    PicturePreset("Sepia", ColorAdjust(sepia = 100)),
    PicturePreset("Negative", ColorAdjust(invert = true))
)

/**
 * Picture controls: light (brightness, contrast, gamma), color (saturation, hue, warmth, tint) and
 * effects (sepia, negative, sharpen, posterize), plus one-tap looks. This is the set of libVLC's
 * color filters, redrawn on the GPU so it also works with hardware decoding and changes live.
 */
@Composable
fun ColorSheet(
    adjust: ColorAdjust,
    onChange: (ColorAdjust) -> Unit,
    onReset: () -> Unit
) {
    SheetHeader("Picture", if (adjust.isDefault) null else "Adjusted")
    Text(
        text = "Changes show right away. Useful for dark scenes or washed-out HDR files. " +
                "The first change switches the video to another surface, so the picture may blink once.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(12.dp))

    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PicturePresets.forEach { preset ->
            // Looks that need the shader are left out on Android 12 and older
            val needsShader = preset.value.sharpen > 0 || preset.value.posterize > 0
            if (!needsShader || VideoFx.shaderSupported) {
                ExpressiveChip(
                    label = preset.name,
                    selected = adjust == preset.value,
                    onClick = {
                        if (preset.value.isDefault) onReset() else onChange(preset.value)
                    }
                )
            }
        }
    }

    // ----- Light -----
    Spacer(Modifier.height(16.dp))
    GroupLabel("Light")
    AdjustSlider(
        label = "Brightness",
        valueText = signed(adjust.brightness),
        value = adjust.brightness.toFloat(),
        range = -100f..100f
    ) { onChange(adjust.copy(brightness = it.roundToInt())) }

    AdjustSlider(
        label = "Contrast",
        valueText = "${adjust.contrast}%",
        value = adjust.contrast.toFloat(),
        range = 50f..200f
    ) { onChange(adjust.copy(contrast = it.roundToInt())) }

    if (VideoFx.gammaSupported) {
        AdjustSlider(
            label = "Gamma",
            valueText = String.format(Locale.US, "%.2f", adjust.gamma),
            value = adjust.gamma,
            range = 0.5f..2f,
            step = 0.05f
        ) { onChange(adjust.copy(gamma = (it * 20f).roundToInt() / 20f)) }
    }

    // ----- Color -----
    Spacer(Modifier.height(16.dp))
    GroupLabel("Color")
    AdjustSlider(
        label = "Saturation",
        valueText = "${adjust.saturation}%",
        value = adjust.saturation.toFloat(),
        range = 0f..200f
    ) { onChange(adjust.copy(saturation = it.roundToInt())) }

    AdjustSlider(
        label = "Hue",
        valueText = signed(adjust.hue) + "\u00B0",
        value = adjust.hue.toFloat(),
        range = -180f..180f
    ) { onChange(adjust.copy(hue = it.roundToInt())) }

    AdjustSlider(
        label = "Warmth",
        valueText = signed(adjust.warmth),
        value = adjust.warmth.toFloat(),
        range = -100f..100f
    ) { onChange(adjust.copy(warmth = it.roundToInt())) }

    AdjustSlider(
        label = "Tint (green to magenta)",
        valueText = signed(adjust.tint),
        value = adjust.tint.toFloat(),
        range = -100f..100f
    ) { onChange(adjust.copy(tint = it.roundToInt())) }

    // ----- Effects -----
    Spacer(Modifier.height(16.dp))
    GroupLabel("Effects")
    AdjustSlider(
        label = "Sepia",
        valueText = "${adjust.sepia}%",
        value = adjust.sepia.toFloat(),
        range = 0f..100f
    ) { onChange(adjust.copy(sepia = it.roundToInt())) }

    if (VideoFx.shaderSupported) {
        AdjustSlider(
            label = "Sharpen",
            valueText = "${adjust.sharpen}%",
            value = adjust.sharpen.toFloat(),
            range = 0f..100f
        ) { onChange(adjust.copy(sharpen = it.roundToInt())) }

        AdjustSlider(
            label = "Posterize",
            valueText = if (adjust.posterize < 2) "Off" else "${adjust.posterize} levels",
            value = if (adjust.posterize < 2) 1f else adjust.posterize.toFloat(),
            range = 1f..16f
        ) { onChange(adjust.copy(posterize = if (it < 2f) 0 else it.roundToInt())) }
    }

    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Negative",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        ExpressiveToggle(
            checked = adjust.invert,
            onCheckedChange = { onChange(adjust.copy(invert = it)) }
        )
    }

    if (!VideoFx.shaderSupported) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Gamma, sharpen and posterize need Android 13 or newer.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Spacer(Modifier.height(16.dp))
    ExpressiveButton(
        text = "Reset picture",
        onClick = onReset,
        icon = Icons.Rounded.Refresh,
        tonal = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
private fun AdjustSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float = 1f,
    onValue: (Float) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    SheetHeader(label, valueText)
    ExpressiveSlider(
        value = value,
        onValueChange = { raw ->
            val snapped = (raw / step).roundToInt() * step
            if (snapped != value) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onValue(snapped)
            }
        },
        valueRange = range
    )
}

private fun signed(v: Int): String = if (v > 0) "+$v" else v.toString()

// =====================================================================================
// Media info
// =====================================================================================

/** Codec, profile, resolution, frame rate, bitrate, HDR format, audio channels and container. */
@Composable
fun MediaInfoSheet(engine: VlcEngine) {
    val context = LocalContext.current
    val uri = engine.currentUri
    var info by remember(uri) { mutableStateOf<MediaInfo?>(null) }

    // Streams show up a moment after playback starts, so look again when they change
    LaunchedEffect(uri, engine.videoWidth, engine.audioList.size, engine.subtitleList.size) {
        val tracks = engine.trackSnapshot()
        val duration = engine.duration()
        info = withContext(Dispatchers.IO) {
            runCatching { MediaInfoLoader.load(context, uri, tracks, duration) }.getOrNull()
        } ?: info
    }

    SheetHeader("Media info")
    val current = info
    if (current == null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExpressiveLoader(size = 32.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                text = "Reading the file\u2026",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    current.sections.forEach { section ->
        InfoBlock(section)
        Spacer(Modifier.height(12.dp))
    }
    if (current.hdrNote) {
        Text(
            text = "Color and HDR details come from the file's container. A video that only " +
                    "marks HDR inside its own data can show \"Not reported\".",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Start
        )
    }
}

@Composable
private fun InfoBlock(section: InfoSection) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text = section.title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = scheme.primary,
        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(scheme.surfaceContainerHighest)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        section.rows.forEach { row ->
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = row.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.42f)
                )
                Text(
                    text = row.value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.58f)
                )
            }
        }
    }
}
