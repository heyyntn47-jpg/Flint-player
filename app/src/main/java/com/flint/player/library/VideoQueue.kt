// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.library

import androidx.compose.runtime.compositionLocalOf

/**
 * Plays a list of videos one after another. The Boolean is "shuffled". Provided by the home
 * screen, used by the selection menu and the floating shuffle button.
 */
val LocalPlayVideos = compositionLocalOf<(List<VideoItem>, Boolean) -> Unit> { { _, _ -> } }
