// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.library

import android.net.Uri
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.flint.player.ui.CollageGrid
import com.flint.player.ui.collagePicks

/** The cover of a group of videos: up to four of their thumbnails in a square. */
@Composable
fun VideoCollage(
    uris: List<String>,
    fallback: ImageVector,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp)
) {
    val picks = remember(uris) { collagePicks(uris.distinct().take(4)) }
    val scheme = MaterialTheme.colorScheme
    when (picks.size) {
        0 -> Box(
            modifier.clip(shape).background(scheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(fallback, contentDescription = null, tint = scheme.onPrimaryContainer)
        }
        1 -> Thumbnail(Uri.parse(picks[0]), modifier.clip(shape))
        else -> CollageGrid(modifier, shape) { Thumbnail(Uri.parse(picks[it]), Modifier.fillMaxSize()) }
    }
}
