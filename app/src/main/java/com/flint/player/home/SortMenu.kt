// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.home

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flint.player.library.SortField
import com.flint.player.library.ViewMode
import com.flint.player.ui.ExpressiveSegmented
import com.flint.player.ui.bounceClick
import com.flint.player.ui.segmentShape

/** The video sort card: the same card the music tab uses, with a List / Grid switch on top. */
@Composable
fun SortMenuOverlay(
    onDismiss: () -> Unit,
    field: SortField,
    ascending: Boolean,
    onField: (SortField) -> Unit,
    onAscending: (Boolean) -> Unit,
    viewMode: ViewMode,
    onViewMode: (ViewMode) -> Unit
) {
    val fields = SortField.entries
    val modes = ViewMode.entries
    ListSortOverlay(
        options = fields.map { it.label },
        selected = fields.indexOf(field),
        ascending = ascending,
        onSelect = { onField(fields[it]) },
        onAscending = onAscending,
        onDismiss = onDismiss,
        viewLabels = modes.map { it.label },
        viewSelected = modes.indexOf(viewMode),
        onView = { onViewMode(modes[it]) }
    )
}

@Composable
private fun SortOptionRow(label: String, selected: Boolean, shape: Shape, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        targetValue = if (selected) scheme.secondaryContainer else scheme.surfaceContainerHighest,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 800f),
        label = "sortRow"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .bounceClick(pressedScale = 0.97f, onClick = onClick)
            .clip(shape)
            .background(container)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        AnimatedVisibility(
            visible = selected,
            enter = scaleIn(animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f)) + fadeIn(),
            exit = fadeOut()
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = scheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * The sort card for any list: [options] are the sort fields. When [viewLabels] is given, a View
 * switch is added at the top (the videos use it for List / Grid).
 */
@Composable
fun ListSortOverlay(
    options: List<String>,
    selected: Int,
    ascending: Boolean,
    onSelect: (Int) -> Unit,
    onAscending: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    viewLabels: List<String>? = null,
    viewSelected: Int = 0,
    onView: (Int) -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 500f)) }
    BackHandler(onBack = onDismiss)

    // The card opens inside the page (below the top bar), which already keeps clear of the system
    // bars. It must never be taller than that page, so it measures the space and scrolls inside.
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 8.dp, end = 12.dp, bottom = 12.dp)
                .widthIn(max = maxWidth - 24.dp)
                .width(272.dp)
                .heightIn(max = (maxHeight - 20.dp).coerceAtLeast(120.dp))
                .graphicsLayer {
                    // Never bigger than its final size, so the springy open can't push the
                    // buttons past the card's edge
                    val sc = (0.7f + 0.3f * progress.value).coerceAtMost(1f)
                    scaleX = sc
                    scaleY = sc
                    transformOrigin = TransformOrigin(1f, 0f)
                }
                .pointerInput(Unit) { detectTapGestures { } },
            shape = RoundedCornerShape(32.dp),
            color = scheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
                    .graphicsLayer { alpha = (progress.value * 1.6f).coerceIn(0f, 1f) }
            ) {
                if (viewLabels != null) {
                    Text(
                        text = "View",
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary,
                        modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 8.dp)
                    )
                    ExpressiveSegmented(
                        options = viewLabels,
                        selectedIndex = viewSelected,
                        onSelect = onView
                    )
                    Spacer(Modifier.height(12.dp))
                }
                Text(
                    text = "Sort by",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.primary,
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 8.dp)
                )
                options.forEachIndexed { index, label ->
                    if (index > 0) Spacer(Modifier.height(2.dp))
                    SortOptionRow(
                        label = label,
                        selected = index == selected,
                        shape = segmentShape(index, options.size, outer = 22.dp, inner = 8.dp),
                        onClick = { onSelect(index); onDismiss() }
                    )
                }
                Spacer(Modifier.height(12.dp))
                ExpressiveSegmented(
                    options = listOf("Ascending", "Descending"),
                    selectedIndex = if (ascending) 0 else 1,
                    onSelect = { onAscending(it == 0) }
                )
            }
        }
    }
}
