// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.ui

/** The screen width (in dp) the layouts are designed for. */
private const val REFERENCE_WIDTH_DP = 400f

/**
 * How much to scale the app's density so it looks the same size on every phone. A small phone
 * (narrow in dp) gets a little smaller so buttons don't feel huge; a big phone gets a little
 * bigger so they don't feel tiny. It is limited so nothing becomes extreme, and tablets stop at
 * the upper limit. [smallestWidthDp] does not change when the phone is rotated.
 */
fun autoFitFactor(smallestWidthDp: Int): Float {
    if (smallestWidthDp <= 0) return 1f
    return (smallestWidthDp / REFERENCE_WIDTH_DP).coerceIn(0.85f, 1.2f)
}
