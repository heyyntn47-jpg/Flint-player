// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.flint.player.ui.CollageGrid
import com.flint.player.ui.collagePicks

/**
 * The cover of a group of songs (playlist, album, artist): up to four different covers in a
 * square. When the songs share one cover, that cover is shown on its own.
 */
@Composable
fun MusicCollage(
    songs: List<Song>,
    fallback: ImageVector,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    px: Int = 160
) {
    val picks = remember(songs) { collagePicks(songs.distinctBy { it.artKey }.take(4)) }
    val scheme = MaterialTheme.colorScheme
    when (picks.size) {
        0 -> Box(
            modifier.clip(shape).background(scheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(fallback, contentDescription = null, tint = scheme.onPrimaryContainer, modifier = Modifier.fillMaxSize(0.42f))
        }
        1 -> SongArt(picks[0], modifier, shape = shape, px = px)
        else -> CollageGrid(modifier, shape) {
            SongArt(picks[it], Modifier.fillMaxSize(), shape = RectangleShape, px = (px / 2).coerceAtLeast(96))
        }
    }
}
