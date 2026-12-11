// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Four tiles in a square, used as the cover of anything that holds several songs or videos.
 * [cell] draws tile 0 to 3 (top left, top right, bottom left, bottom right).
 */
@Composable
fun CollageGrid(
    modifier: Modifier,
    shape: Shape,
    gap: Dp = 1.dp,
    cell: @Composable (index: Int) -> Unit
) {
    Column(
        modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        for (row in 0..1) {
            Row(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                for (col in 0..1) {
                    Box(Modifier.weight(1f).fillMaxHeight()) { cell(row * 2 + col) }
                }
            }
        }
    }
}

/**
 * Up to four different items for a collage. Fewer than four are repeated so every tile is filled;
 * a single one stays single (the caller then shows it as one full cover).
 */
fun <T> collagePicks(distinct: List<T>): List<T> = when (distinct.size) {
    0, 1 -> distinct
    2 -> listOf(distinct[0], distinct[1], distinct[1], distinct[0])
    3 -> listOf(distinct[0], distinct[1], distinct[2], distinct[0])
    else -> distinct.take(4)
}
