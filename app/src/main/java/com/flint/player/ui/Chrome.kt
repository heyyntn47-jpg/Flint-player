// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/*
 * The shared chrome of every page: round buttons, sub-tab pills and the count + sort row.
 * Every tab uses these, so the whole app looks the same. Layers (dark mode): the page is the
 * darkest grey, and cards, buttons, pills and bars all share one lighter grey on top of it.
 */

/** A round button in the card color. Used for search, settings, sort and back. */
@Composable
fun ChromeButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    ExpressiveIconButton(
        icon = icon,
        description = description,
        onClick = onClick,
        modifier = modifier,
        container = scheme.surfaceContainer,
        tint = scheme.onSurface
    )
}

/**
 * The top of every tab: a search bar that takes all the room left of the settings button, with the
 * search icon and a plain hint inside it. When [onSearch] is null
 * (Explore) the bar is only the branding.
 */
@Composable
fun TopActions(
    onSearch: (() -> Unit)?,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "Search"
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(stableTopInsets())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(CircleShape)
                .background(scheme.surfaceContainer)
                .then(
                    if (onSearch != null) Modifier.bounceClick(pressedScale = 0.98f, onClick = onSearch)
                    else Modifier
                )
                .padding(start = 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Plain and quiet, like a search box: icon, then a hint
            if (onSearch != null) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Search",
                    tint = scheme.onSurfaceVariant
                )
                Spacer(Modifier.width(12.dp))
            }
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
        }
        ChromeButton(Icons.Filled.Settings, "Settings", onSettings)
    }
}

/** Sub-tabs as a scrollable row of pills. */
@Composable
fun SubTabRow(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        labels.forEachIndexed { index, label ->
            ExpressiveChip(label = label, selected = index == selected, onClick = { onSelect(index) })
        }
    }
}

/** "128 videos" on the left, the sort button on the right. Only the main list of a tab has one. */
@Composable
fun CountSortRow(
    label: String,
    onSort: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ChromeButton(Icons.AutoMirrored.Filled.Sort, "Sort", onSort)
    }
}
