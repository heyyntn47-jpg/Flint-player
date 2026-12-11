// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.ui

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp

/**
 * Multi-select state shared by the whole home screen. A list that wants selectable rows wraps
 * itself in [SelectableArea]; the home screen draws the selection top bar.
 *
 * A selection only ever holds one kind of item (all videos or all songs), decided by the first
 * item picked, so the actions in the three-dots menu always make sense.
 */
@Stable
class SelectionController {
    var active by mutableStateOf(false)
        private set

    /** Selected items by key, in the order they were picked. */
    var items by mutableStateOf<Map<String, Any>>(emptyMap())
        private set

    /** Where the selectable list sits on screen. The selection bar covers everything above it. */
    var bounds by mutableStateOf<Rect?>(null)

    /** Every item of the list on screen, for "Select all". Set by [SelectableArea]. */
    var everything: () -> List<Pair<String, Any>> = { emptyList() }

    val count: Int get() = items.size

    fun isSelected(key: String): Boolean = key in items

    private fun sameKind(item: Any): Boolean {
        val first = items.values.firstOrNull() ?: return true
        return first::class == item::class
    }

    fun begin(key: String, item: Any) {
        active = true
        items = linkedMapOf(key to item)
    }

    fun toggle(key: String, item: Any) {
        if (!active) return
        if (key in items) {
            items = LinkedHashMap(items).also { it.remove(key) }
        } else if (sameKind(item)) {
            items = LinkedHashMap(items).also { it[key] = item }
        }
    }

    fun selectAll() {
        val first = items.values.firstOrNull()
        val all = everything().filter { first == null || it.second::class == first::class }
        items = LinkedHashMap<String, Any>().also { map -> all.forEach { map[it.first] = it.second } }
    }

    fun clear() {
        active = false
        items = emptyMap()
    }
}

val LocalSelection = compositionLocalOf { SelectionController() }

/** True inside a [SelectableArea], so rows elsewhere (playlists, history) stay as they are. */
val LocalSelectable = compositionLocalOf { false }

/**
 * Wraps a list whose rows can be selected. It tells the home screen where the list is, so the
 * selection bar can sit above it.
 */
@Composable
fun SelectableArea(
    modifier: Modifier = Modifier,
    all: () -> List<Pair<String, Any>>,
    content: @Composable () -> Unit
) {
    val sel = LocalSelection.current
    val latestAll by rememberUpdatedState(all)
    val provider = androidx.compose.runtime.remember { { latestAll() } }
    DisposableEffect(sel) {
        sel.everything = provider
        onDispose {
            if (sel.everything === provider) sel.everything = { emptyList() }
        }
    }
    val stretched = LocalBulgeStretched.current
    // Bounds measured while the list is stretched are skewed, so they are ignored.
    Box(
        modifier = modifier
            .onGloballyPositioned { if (!stretched()) sel.bounds = it.boundsInRoot() }
    ) {
        CompositionLocalProvider(LocalSelectable provides true) { content() }
    }
}

/** The round tick shown on a row while selecting: filled when picked, an empty ring when not. */
@Composable
fun SelectionCheck(selected: Boolean, modifier: Modifier = Modifier) {
    val sel = LocalSelection.current
    if (!(LocalSelectable.current && sel.active)) return
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(if (selected) scheme.primary else Color.Black.copy(alpha = 0.35f))
            .border(BorderStroke(2.dp, if (selected) scheme.primary else Color.White), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = "Selected", tint = scheme.onPrimary, modifier = Modifier.size(16.dp))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// The big shuffle button
// ---------------------------------------------------------------------------------------------

/**
 * The page that is showing can register what the floating shuffle button does. No registration
 * means no button, so it only appears on the video list, the track list and media folders.
 */
object ShuffleFab {
    var action by mutableStateOf<(() -> Unit)?>(null)
        private set

    fun register(token: () -> Unit) { action = token }

    fun unregister(token: () -> Unit) {
        if (action === token) action = null
    }
}

/** Registers [onShuffle] as the floating button's action while this is in the composition. */
@Composable
fun ShuffleTarget(onShuffle: () -> Unit) {
    val latest by rememberUpdatedState(onShuffle)
    val token = androidx.compose.runtime.remember { { latest() } }
    DisposableEffect(token) {
        ShuffleFab.register(token)
        onDispose { ShuffleFab.unregister(token) }
    }
}

@Composable
fun ShuffleFabButton(visible: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = scaleIn(tween(200), initialScale = 0.6f) + fadeIn(tween(160)),
        exit = scaleOut(tween(140), targetScale = 0.6f) + fadeOut(tween(120))
    ) {
        Surface(
            modifier = Modifier
                .size(64.dp)
                .bounceClick(pressedScale = 0.9f, onClick = onClick),
            shape = RoundedCornerShape(22.dp),
            color = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
            shadowElevation = 8.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Filled.Shuffle,
                    contentDescription = "Shuffle all",
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    }
}
