// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.home

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.flint.player.ui.ExpressiveButton
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.roundToInt
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import com.flint.player.music.*
import com.flint.player.ui.CountSortRow
import com.flint.player.ui.SubTabRow
import com.flint.player.ui.TopActions
import com.flint.player.stream.NetworkHub
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flint.player.browse.BrowseTab
import com.flint.player.history.HistoryTab
import com.flint.player.library.LocalFileActions
import com.flint.player.library.SearchResults
import com.flint.player.library.VideosTab
import com.flint.player.library.rememberFileActions
import com.flint.player.library.rememberVideoLibrary
import com.flint.player.playlists.PlaylistsTab
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.flint.player.data.FlintData
import com.flint.player.data.MediaEntry
import com.flint.player.library.LocalPlayVideos
import com.flint.player.library.VideoItem
import com.flint.player.ui.LocalSelection
import com.flint.player.ui.SelectionController
import com.flint.player.ui.ShuffleFab
import com.flint.player.ui.ShuffleFabButton
import com.flint.player.ui.BulgeContainer
import com.flint.player.ui.ExpressiveIconButton
import com.flint.player.data.Prefs
import com.flint.player.ui.navBarColor
import com.flint.player.ui.pageBackground
import com.flint.player.ui.stableBottomInsets
import com.flint.player.ui.stableTopInsets
import com.flint.player.ui.topBarColor

private enum class HomeTab(val label: String, val icon: ImageVector) {
    VIDEO("Videos", Icons.Filled.VideoLibrary),
    MUSIC("Music", Icons.Filled.LibraryMusic),
    EXPLORE("Explore", Icons.Filled.Folder)
}

/** The sub-tabs of the Videos tab. */
private enum class VideoSection(val label: String) {
    VIDEOS("Videos"),
    PLAYLISTS("Playlists"),
    NETWORK("Network"),
    HISTORY("History")
}

/** Reports whether the user is scrolling down (true) or up (false). */
private class ScrollDirectionConnection(
    private val onDirection: (scrollingDown: Boolean) -> Unit
) : NestedScrollConnection {
    private var acc = 0f

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val dy = available.y
        if (dy != 0f) {
            if (dy * acc < 0f) acc = 0f
            acc += dy
            if (acc < -40f) onDirection(true)
            else if (acc > 40f) onDirection(false)
        }
        return Offset.Zero
    }
}

/** What the home screen shows under the top bar: a tab, or the search results over it. */
private data class HomeContent(val tab: HomeTab, val searching: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenVideo: (Uri) -> Unit,
    onPlayPlaylist: (String, Int) -> Unit,
    onOpenSettings: () -> Unit
) {
    val library = rememberVideoLibrary()
    val fileActions = rememberFileActions(onChanged = library.refresh)
    val selection = remember { SelectionController() }
    var showSelectionMenu by remember { mutableStateOf(false) }
    // Plays videos back to back ("Play all", "Shuffle", the floating shuffle button)
    val playVideos: (List<VideoItem>, Boolean) -> Unit = { list, shuffled ->
        if (list.isNotEmpty()) {
            val ordered = if (shuffled) list.shuffled() else list
            val id = FlintData.setQueue(ordered.map { MediaEntry(it.uri.toString(), it.name, it.durationMs) })
            onPlayPlaylist(id, 0)
        }
    }
    val scheme = MaterialTheme.colorScheme
    val topColor = topBarColor()

    var tab by rememberSaveable { mutableStateOf(HomeTab.VIDEO) }
    var sortField by rememberSaveable { mutableStateOf(Prefs.sortField) }
    var ascending by rememberSaveable { mutableStateOf(Prefs.sortAscending) }
    var viewMode by rememberSaveable { mutableStateOf(Prefs.viewMode) }
    var showSortMenu by remember { mutableStateOf(false) }
    var videoSection by rememberSaveable { mutableStateOf(VideoSection.VIDEOS) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var navVisible by remember { mutableStateOf(true) }
    // Docked bar only: its measured height, so the page ends right above it
    var navHeightPx by remember { mutableIntStateOf(0) }
    var miniHeightPx by remember { mutableIntStateOf(0) }
    // The mini player card: 12dp from the sides, 8dp above the bottom bar, 30dp corners
    val miniGapPx = with(LocalDensity.current) { 8.dp.toPx() }
    val miniSidePx = with(LocalDensity.current) { 12.dp.toPx() }
    val miniCornerPx = with(LocalDensity.current) { 30.dp.toPx() }
    val sheet = rememberPlayerSheetState()
    val hasMusic = MusicPlayer.hasQueue
    val sheetOpen by remember { derivedStateOf { sheet.isOpen } }
    // The ghost copy of the mini card only matters during the first part of the growth
    val ghostVisible by remember { derivedStateOf { sheet.isOpen && sheet.progress.value < 0.41f } }
    val docked = true

    // The bottom bar squeezes and drops away while you scroll down
    val navHide = animateFloatAsState(
        targetValue = if (navVisible) 0f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 330f),
        label = "navHide"
    )

    // The bar also sinks out of the way as the player sheet rises (drawn only, the page layout keeps using navHide)
    val dockHide = remember { derivedStateOf { maxOf(navHide.value, sheet.progress.value) } }

    // How far the top of the mini card can travel up: the finger drags exactly that distance
    SideEffect {
        sheet.travel = {
            sheet.heightPx - (navHeightPx * (1f - navHide.value) + miniGapPx) - (miniHeightPx - miniGapPx)
        }
    }

    val scrollDirection = remember {
        ScrollDirectionConnection { scrollingDown ->
            navVisible = !scrollingDown || !Prefs.hideNavOnScroll || selection.active
        }
    }
    LaunchedEffect(tab, searching) { navVisible = true }
    LaunchedEffect(tab, videoSection, searching) { selection.clear() }
    LaunchedEffect(selection.active) {
        if (selection.active) navVisible = true else showSelectionMenu = false
    }
    // The cross and the back button leave selection mode first
    BackHandler(enabled = selection.active) { selection.clear() }

    // The query is kept while search closes, so the results fade out as they were instead of
    // snapping to the empty "Search your videos" page. It is reset when search opens.
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val closeSearch: () -> Unit = {
        keyboard?.hide()
        focusManager.clearFocus(force = true)
        searching = false
    }
    BackHandler(enabled = searching) { closeSearch() }

    // Something outside the Music tab opened an album or artist: show the Music tab
    LaunchedEffect(MusicNav.requestShowMusic) {
        if (MusicNav.requestShowMusic) {
            MusicNav.requestShowMusic = false
            tab = HomeTab.MUSIC
            searching = false
            sheet.collapse()
        }
    }
    BackHandler(enabled = sheet.wantsOpen) { sheet.collapse() }

    CompositionLocalProvider(
        LocalFileActions provides fileActions,
        LocalSelection provides selection,
        LocalPlayVideos provides playVideos
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .pageBackground()
                .onSizeChanged { sheet.heightPx = it.height.toFloat().coerceAtLeast(1f) }
        ) {
            Column(
                Modifier
                    // Once the player sheet covers the screen, the page under it is not drawn at all,
                    // so a dropped frame of the sheet shows plain background, not the tab
                    .graphicsLayer { alpha = if (sheet.progress.value >= 0.999f) 0f else 1f }
                    .layout { measurable, constraints ->
                        // The page stops above the mini player and the docked bar
                        val mini = if (hasMusic) miniHeightPx else 0
                        val dock = if (docked) (navHeightPx * (1f - navHide.value)).roundToInt() else 0
                        val c = constraints.copy(
                            minHeight = 0,
                            maxHeight = (constraints.maxHeight - mini - dock).coerceAtLeast(0)
                        )
                        val placeable = measurable.measure(c)
                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    }
                    .fillMaxSize()
                    .nestedScroll(scrollDirection)
            ) {
                val musicDetailOpen = tab == HomeTab.MUSIC && !searching && MusicNav.detail != null
                if (!musicDetailOpen) {
                    Crossfade(targetState = searching, animationSpec = tween(180), label = "header") { isSearching ->
                        if (isSearching) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .windowInsetsPadding(stableTopInsets())
                                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.weight(1f)) {
                                    SearchField(
                                        query = query,
                                        onQueryChange = { query = it },
                                        placeholder = if (tab == HomeTab.MUSIC) "Search music" else "Search videos"
                                    )
                                }
                                ExpressiveButton(text = "Cancel", onClick = closeSearch, plain = true)
                            }
                        } else {
                            TopActions(
                                onSearch = if (tab == HomeTab.EXPLORE) null else ({ query = ""; searching = true }),
                                onSettings = onOpenSettings,
                                hint = when (tab) {
                                    HomeTab.MUSIC -> "Search music"
                                    HomeTab.EXPLORE -> "Explore"
                                    else -> "Search videos"
                                }
                            )
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    BulgeContainer(Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = HomeContent(tab, searching),
                            transitionSpec = {
                                if (initialState.tab == targetState.tab) {
                                    fadeIn(tween(160))
                                        .togetherWith(ExitTransition.KeepUntilTransitionsFinished)
                                        .apply { targetContentZIndex = if (targetState.searching) 1f else 0f }
                                        .using(null)
                                } else {
                                    (fadeIn(tween(210, delayMillis = 90)) +
                                            scaleIn(initialScale = 0.94f, animationSpec = tween(210, delayMillis = 90)))
                                        .togetherWith(fadeOut(tween(90)))
                                        .using(null)
                                }
                            },
                            label = "tabContent"
                        ) { current ->
                            if (current.searching) {
                                Box(Modifier.fillMaxSize().pageBackground()) {
                                    if (current.tab == HomeTab.MUSIC) {
                                        MusicSearchResults(query)
                                    } else {
                                        SearchResults(library, query, sortField, ascending, viewMode, onOpenVideo)
                                    }
                                }
                            } else {
                                when (current.tab) {
                                    HomeTab.VIDEO -> Column(Modifier.fillMaxSize()) {
                                        SubTabRow(
                                            labels = VideoSection.entries.map { it.label },
                                            selected = videoSection.ordinal,
                                            onSelect = { videoSection = VideoSection.entries[it]; showSortMenu = false }
                                        )
                                        Box(Modifier.weight(1f).fillMaxWidth()) {
                                            when (videoSection) {
                                                VideoSection.VIDEOS -> Column(Modifier.fillMaxSize()) {
                                                    if (library.hasPermission && !library.loading && library.videos.isNotEmpty()) {
                                                        val count = library.videos.size
                                                        CountSortRow(
                                                            label = if (count == 1) "1 video" else "$count videos",
                                                            onSort = { showSortMenu = true }
                                                        )
                                                    }
                                                    Box(Modifier.weight(1f).fillMaxWidth()) {
                                                        VideosTab(library, sortField, ascending, viewMode, onOpenVideo)
                                                    }
                                                }
                                                VideoSection.PLAYLISTS -> PlaylistsTab(onPlay = onPlayPlaylist)
                                                VideoSection.NETWORK -> NetworkHub(
                                                    onPlay = onOpenVideo,
                                                    onPlayPlaylist = onPlayPlaylist
                                                )
                                                VideoSection.HISTORY -> HistoryTab(onOpenVideo = onOpenVideo)
                                            }
                                            // Opens inside the page, above the list, the same way the music tab's sort card does
                                            if (showSortMenu && videoSection == VideoSection.VIDEOS) {
                                                SortMenuOverlay(
                                                    onDismiss = { showSortMenu = false },
                                                    field = sortField,
                                                    ascending = ascending,
                                                    onField = { sortField = it },
                                                    onAscending = { ascending = it },
                                                    viewMode = viewMode,
                                                    onViewMode = {
                                                        viewMode = it
                                                        Prefs.set(Prefs.VIEW_MODE, it.ordinal)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    HomeTab.MUSIC -> MusicTab()
                                    HomeTab.EXPLORE -> BrowseTab(
                                        library, sortField, ascending, viewMode, onOpenVideo
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Mini player on top of the bottom bar. It drops down when the bar hides.
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .graphicsLayer { alpha = if (sheet.progress.value >= 0.999f) 0f else 1f },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (hasMusic) {
                    MiniPlayer(
                        sheet = sheet,
                        modifier = Modifier
                            .onSizeChanged { miniHeightPx = it.height }
                            // A layout offset (not a layer), so the cover's measured position follows it
                            .offset { IntOffset(0, (navHide.value * navHeightPx).roundToInt()) }
                    )
                }
                Box(Modifier.onSizeChanged { navHeightPx = it.height }) {
                    DockedNavBar(
                        selected = tab,
                        hide = dockHide,
                        onSelect = {
                            tab = it
                            searching = false
                            showSortMenu = false
                        }
                    )
                }
            }

            // The floating shuffle button: only where a list registered it (the video list, the
            // track list, and a folder with media). It rides above the mini player and the dock.
            val shuffleAction = ShuffleFab.action
            val showFab = shuffleAction != null && !selection.active && !searching && !sheetOpen
            val reservedBottom = with(LocalDensity.current) {
                ((if (hasMusic) miniHeightPx else 0) + (navHeightPx * (1f - navHide.value)).roundToInt()).toDp()
            }
            ShuffleFabButton(
                visible = showFab,
                onClick = { shuffleAction?.invoke() },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = reservedBottom + 20.dp)
            )

            SelectionLayer(
                selection = selection,
                onMenu = { showSelectionMenu = true }
            )
            if (showSelectionMenu && selection.active) {
                SelectionMenu(selection, onDismiss = { showSelectionMenu = false })
            }

            if (sheetOpen) {
                FullPlayer(
                    sheet = sheet,
                    modifier = Modifier.zIndex(100f).expandFromMini(
                        progress = { sheet.progress.value },
                        // Where the mini player card sits: above the bottom bar, 8dp from it
                        cardBottomFromBottom = {
                            (if (hasMusic) navHeightPx * (1f - navHide.value) else 0f) + miniGapPx
                        },
                        cardHeight = { (miniHeightPx - miniGapPx).coerceAtLeast(1f) },
                        side = miniSidePx,
                        corner = miniCornerPx
                    )
                )
                // The mini card's content dissolves into the player, and the cover flies to its place
                if (hasMusic && ghostVisible) {
                    MiniPlayerGhost(
                        sheet = sheet,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset { IntOffset(0, -(navHeightPx * (1f - navHide.value)).roundToInt()) }
                    )
                }
            }
        }
    }

}

/**
 * While selecting, the header above the list is replaced by a bar with only the cross, the count
 * and the three dots. Nothing is dimmed and the rest of the screen stays usable.
 */
@Composable
private fun SelectionLayer(selection: SelectionController, onMenu: () -> Unit) {
    if (!selection.active) return
    val density = LocalDensity.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
    ) {
        val heightPx = with(density) { maxHeight.toPx() }
        val topPx = selection.bounds?.let { (it.top - origin.y).coerceIn(0f, heightPx) } ?: with(density) { 112.dp.toPx() }
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(with(density) { topPx.toDp() })
                .background(MaterialTheme.colorScheme.background)
                .pointerInput(Unit) { detectTapGestures { } }
        ) {
            SelectionTopBar(selection, onMenu = onMenu, modifier = Modifier.align(Alignment.TopCenter))
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, placeholder: String) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        // Let the search bar finish appearing first, so the keyboard doesn't drop frames
        delay(160)
        runCatching { focusRequester.requestFocus() }
    }

    val container = MaterialTheme.colorScheme.surfaceContainerHigh
    TextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                ExpressiveIconButton(
                    icon = Icons.Filled.Close,
                    description = "Clear",
                    onClick = { onQueryChange("") },
                    size = 40.dp,
                    iconSize = 20.dp,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = container,
            unfocusedContainerColor = container,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(end = 4.dp)
            .focusRequester(focusRequester)
    )
}

/**
 * The second bottom bar: a card attached to the bottom edge with rounded top corners. It holds
 * every destination of the app (the four tabs and Settings), each as an icon over a label, with
 * a pill behind the selected one. It slides down while scrolling, like the floating pill.
 */
@Composable
private fun DockedNavBar(
    selected: HomeTab,
    hide: State<Float>,
    onSelect: (HomeTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = hide.value * size.height }
            // Plain page color behind the card, so the rounded top corners cut into the page
            .background(scheme.background)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = shape,
            color = navBarColor(),
            tonalElevation = 0.dp
        ) {
            Row(
                Modifier
                    .windowInsetsPadding(stableBottomInsets())
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            ) {
                HomeTab.entries.forEach { item ->
                    DockedItem(
                        icon = item.icon,
                        label = item.label,
                        selected = item == selected,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelect(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DockedItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pill by animateColorAsState(
        targetValue = when {
            selected -> scheme.primaryContainer
            pressed -> scheme.onSurface.copy(alpha = 0.10f)
            else -> Color.Transparent
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 700f),
        label = "dockPill"
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 700f),
        label = "dockIcon"
    )
    Column(
        modifier = modifier
            .clickable(interactionSource = interaction, indication = null, role = Role.Tab) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .height(34.dp)
                .width(68.dp)
                .clip(CircleShape)
                .background(pill),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
