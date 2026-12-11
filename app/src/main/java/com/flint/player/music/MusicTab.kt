// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.music

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flint.player.ui.EmptyPlaceholder
import com.flint.player.ui.ExpressiveButton
import com.flint.player.ui.ExpressiveChip
import com.flint.player.ui.ExpressiveDialog
import com.flint.player.ui.ExpressiveIconButton
import com.flint.player.ui.ExpressiveLoader
import com.flint.player.ui.LocalSelectable
import com.flint.player.ui.LocalSelection
import com.flint.player.ui.PageHeader
import com.flint.player.ui.SelectableArea
import com.flint.player.ui.SelectionCheck
import com.flint.player.ui.ShuffleTarget
import com.flint.player.ui.pressItem
import com.flint.player.ui.segmentShape

// ---------------------------------------------------------------------------------------------
// Navigation inside the Music tab
// ---------------------------------------------------------------------------------------------

sealed class MusicDetail {
    data class AlbumOf(val id: Long, val name: String) : MusicDetail()
    data class ArtistOf(val name: String) : MusicDetail()
    data class PlaylistOf(val id: String) : MusicDetail()
    data object Liked : MusicDetail()
}

/** What the Music tab shows on top of its lists. Shared, so a song menu elsewhere can open an album. */
object MusicNav {
    var detail by mutableStateOf<MusicDetail?>(null)
        private set

    /** Set when something outside the Music tab opened a detail page: the home screen switches tab. */
    var requestShowMusic by mutableStateOf(false)

    fun open(target: MusicDetail) {
        detail = target
        requestShowMusic = true
    }

    fun close() {
        detail = null
    }
}

private enum class Section(val label: String) {
    SONGS("Tracks"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    PLAYLISTS("Playlists"),
    LIKED("Liked"),
    HISTORY("History")
}

// ---------------------------------------------------------------------------------------------
// The tab
// ---------------------------------------------------------------------------------------------

@Composable
fun MusicTab() {
    val permission = rememberMusicPermission()
    if (!permission.granted) {
        EmptyPlaceholder(
            icon = Icons.Filled.LibraryMusic,
            title = "Find your music",
            subtitle = "Flint needs access to your audio files to list your songs",
            action = { ExpressiveButton(text = "Allow access", onClick = permission.request) }
        )
        return
    }

    val detail = MusicNav.detail
    val selection = LocalSelection.current
    BackHandler(enabled = detail != null && !selection.active) { MusicNav.close() }
    LaunchedEffect(detail) { selection.clear() }

    AnimatedContent(
        targetState = detail,
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
        label = "musicDetail"
    ) { shown ->
        if (shown == null) MusicBrowse() else MusicDetailScreen(shown)
    }
}

@Composable
private fun MusicBrowse() {
    var section by rememberSaveable { mutableStateOf(Section.SONGS) }
    val selection = LocalSelection.current
    LaunchedEffect(section) { selection.clear() }
    Column(Modifier.fillMaxSize()) {
        com.flint.player.ui.SubTabRow(
            labels = Section.entries.map { it.label },
            selected = section.ordinal,
            onSelect = { section = Section.entries[it] }
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                MusicLibrary.loading && MusicLibrary.songs.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ExpressiveLoader() }
                }
                MusicLibrary.loadedOnce && MusicLibrary.songs.isEmpty() && section != Section.PLAYLISTS -> {
                    EmptyPlaceholder(
                        icon = Icons.Filled.MusicNote,
                        title = "No music found",
                        subtitle = "Songs on this phone show up here"
                    )
                }
                else -> AnimatedContent(
                    targetState = section,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(100)) },
                    label = "musicSection"
                ) { current ->
                    when (current) {
                        Section.SONGS -> SongsSection()
                        Section.ARTISTS -> ArtistsSection()
                        Section.ALBUMS -> AlbumsSection()
                        Section.PLAYLISTS -> PlaylistsSection()
                        Section.LIKED -> LikedSection()
                        Section.HISTORY -> MusicHistorySection()
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Home
// ---------------------------------------------------------------------------------------------

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 24.dp, end = 16.dp, top = 20.dp, bottom = 10.dp)
    )
}

@Composable
private fun CoverCard(song: Song, title: String, subtitle: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .width(150.dp)
            .pressItem(shape = RoundedCornerShape(28.dp), container = scheme.surfaceContainer, onClick = onClick)
            .padding(8.dp)
    ) {
        SongArt(song, modifier = Modifier.fillMaxWidth().aspectRatio(1f), shape = RoundedCornerShape(22.dp), px = 384)
        Spacer(Modifier.height(8.dp))
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 2.dp)
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Songs
// ---------------------------------------------------------------------------------------------

@Composable
private fun SongsSection() {
    var sort by rememberSaveable { mutableStateOf(MusicSort.TITLE) }
    var ascending by rememberSaveable { mutableStateOf(true) }
    var showSort by remember { mutableStateOf(false) }
    val sorted = remember(MusicLibrary.songs, sort, ascending) { MusicLibrary.songs.sortSongs(sort, ascending) }

    // The big floating button on the home screen shuffles every track on this page
    ShuffleTarget { MusicPlayer.playQueue(sorted, 0, shuffled = true) }

    SelectableArea(Modifier.fillMaxSize(), all = { sorted.map { "s${it.id}" to it as Any } }) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 128.dp)) {
            item {
                com.flint.player.ui.CountSortRow(
                    label = if (sorted.size == 1) "1 track" else "${sorted.size} tracks",
                    onSort = { showSort = true }
                )
            }
            itemsIndexed(sorted, key = { _, s -> s.id }) { index, song ->
                SongRow(song, segmentShape(index, sorted.size)) { MusicPlayer.playQueue(sorted, index) }
            }
        }
    }
    if (showSort) {
        MusicSortDialog(
            sort = sort,
            ascending = ascending,
            onChange = { newSort, asc -> sort = newSort; ascending = asc },
            onDismiss = { showSort = false }
        )
    }
}

@Composable
fun SongRow(
    song: Song,
    shape: Shape,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    val isCurrent = MusicPlayer.current?.id == song.id
    val sel = LocalSelection.current
    val selectable = LocalSelectable.current
    val key = "s${song.id}"
    val selected = selectable && sel.isSelected(key)
    val highlighted = isCurrent || selected
    // Same card as a video row: tap plays, long press opens the menu. While selecting, tap and
    // long press both pick or drop the song.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 1.dp)
            .pressItem(
                shape = shape,
                container = if (highlighted) scheme.primaryContainer else scheme.surfaceContainer,
                onLongClick = { if (selectable && sel.active) sel.toggle(key, song) else menu = true },
                onClick = { if (selectable && sel.active) sel.toggle(key, song) else onClick() }
            )
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            SongArt(song, size = 64.dp, shape = RoundedCornerShape(16.dp), px = 192)
            SelectionCheck(selected, Modifier.align(Alignment.TopStart).padding(4.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (highlighted) scheme.onPrimaryContainer else scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${song.artist} · ${formatTime(song.durationMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = if (highlighted) scheme.onPrimaryContainer.copy(alpha = 0.75f) else scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailing?.invoke()
    }
    if (menu) {
        SongMenu(
            song = song,
            onDismiss = { menu = false },
            onRemove = onRemove,
            onSelect = if (selectable) ({ sel.begin(key, song) }) else null
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Albums, artists
// ---------------------------------------------------------------------------------------------

@Composable
private fun AlbumsSection() {
    val albums = MusicLibrary.albums
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 128.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(albums, key = { "${it.id}-${it.name}" }) { album ->
            val scheme = MaterialTheme.colorScheme
            Column(
                Modifier
                    .fillMaxWidth()
                    .pressItem(
                        shape = RoundedCornerShape(28.dp),
                        container = scheme.surfaceContainer,
                        onClick = { MusicNav.open(MusicDetail.AlbumOf(album.id, album.name)) }
                    )
                    .padding(8.dp)
            ) {
                MusicCollage(
                    album.songs,
                    fallback = Icons.Filled.MusicNote,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    shape = RoundedCornerShape(22.dp),
                    px = 384
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    album.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Text(
                    "${album.artist} · ${album.songs.size} songs",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun ArtistsSection() {
    val artists = MusicLibrary.artists
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = 128.dp)) {
        itemsIndexed(artists, key = { _, a -> a.name }) { index, artist ->
            ArtistRow(artist, segmentShape(index, artists.size)) { MusicNav.open(MusicDetail.ArtistOf(artist.name)) }
        }
    }
}

@Composable
private fun ArtistRow(artist: Artist, shape: Shape, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 1.dp)
            .pressItem(shape = shape, container = scheme.surfaceContainer, onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MusicCollage(artist.songs, Icons.Filled.MusicNote, Modifier.size(56.dp), CircleShape, px = 160)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(
                artist.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${artist.songs.size} songs · ${artist.albumCount} albums",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MusicHistorySection() {
    val recent = remember(MusicStore.recent, MusicLibrary.songs) { MusicLibrary.songsOf(MusicStore.recent) }
    if (recent.isEmpty()) {
        EmptyPlaceholder(
            icon = Icons.Filled.History,
            title = "No history yet",
            subtitle = "Songs you play show up here"
        )
        return
    }
    var confirmClear by remember { mutableStateOf(false) }
    SelectableArea(Modifier.fillMaxSize(), all = { recent.map { "s${it.id}" to it as Any } }) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 128.dp)) {
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 28.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recently played",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    ExpressiveChip(label = "Clear all", selected = false, onClick = { confirmClear = true })
                }
            }
            itemsIndexed(recent, key = { i, s -> "$i-${s.id}" }) { index, song ->
                SongRow(
                    song,
                    segmentShape(index, recent.size),
                    trailing = {
                        ExpressiveIconButton(
                            icon = Icons.Filled.Close,
                            description = "Remove",
                            onClick = { MusicStore.removeRecent(song.id) },
                            size = 40.dp,
                            iconSize = 20.dp,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                ) { MusicPlayer.playQueue(recent, index) }
            }
        }
    }
    if (confirmClear) {
        ExpressiveDialog(
            title = "Clear history?",
            onDismiss = { confirmClear = false },
            confirmText = "Clear",
            destructive = true,
            onConfirm = {
                confirmClear = false
                MusicStore.clearRecent()
            }
        ) {
            Text(
                text = "This removes every song from your recently played list.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Playlists and liked songs
// ---------------------------------------------------------------------------------------------

@Composable
private fun PlaylistsSection() {
    var creating by remember { mutableStateOf(false) }
    val playlists = MusicStore.playlists
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = 128.dp)) {
        item {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                ExpressiveButton(
                    text = "New playlist",
                    icon = Icons.Filled.Add,
                    onClick = { creating = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        itemsIndexed(playlists, key = { _, p -> p.id }) { index, playlist ->
            PlaylistRow(
                title = playlist.name,
                subtitle = "${playlist.songIds.size} songs",
                songs = MusicLibrary.songsOf(playlist.songIds),
                fallback = Icons.Filled.MusicNote,
                shape = segmentShape(index, playlists.size)
            ) { MusicNav.open(MusicDetail.PlaylistOf(playlist.id)) }
        }
    }
    if (creating) {
        NewPlaylistDialog(onDismiss = { creating = false }, onCreate = { MusicStore.createPlaylist(it); creating = false })
    }
}

@Composable
private fun PlaylistRow(
    title: String,
    subtitle: String,
    songs: List<Song>,
    fallback: ImageVector,
    shape: Shape,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 1.dp)
            .pressItem(shape = shape, container = scheme.surfaceContainer, onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MusicCollage(songs, fallback, Modifier.size(56.dp), RoundedCornerShape(18.dp), px = 160)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LikedSection() {
    val liked = remember(MusicLibrary.songs, MusicStore.favorites) {
        MusicLibrary.songs.filter { it.id in MusicStore.favorites }.sortSongs(MusicSort.TITLE, true)
    }
    if (liked.isEmpty()) {
        EmptyPlaceholder(
            icon = Icons.Filled.Favorite,
            title = "No liked songs yet",
            subtitle = "Tap the heart in the player to keep a song here"
        )
        return
    }
    SelectableArea(Modifier.fillMaxSize(), all = { liked.map { "s${it.id}" to it as Any } }) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 128.dp)) {
            item { PlayButtons(liked) }
            itemsIndexed(liked, key = { _, s -> s.id }) { index, song ->
                SongRow(song, segmentShape(index, liked.size)) { MusicPlayer.playQueue(liked, index) }
            }
        }
    }
}

@Composable
private fun PlayButtons(songs: List<Song>) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ExpressiveButton(
            text = "Play",
            icon = Icons.Filled.PlayArrow,
            onClick = { MusicPlayer.playQueue(songs, 0) },
            modifier = Modifier.weight(1f)
        )
        ExpressiveButton(
            text = "Shuffle",
            icon = Icons.Filled.Shuffle,
            tonal = true,
            onClick = { MusicPlayer.playQueue(songs, 0, shuffled = true) },
            modifier = Modifier.weight(1f)
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Detail pages: album, artist, playlist, liked
// ---------------------------------------------------------------------------------------------

@Composable
private fun MusicDetailScreen(detail: MusicDetail) {
    when (detail) {
        is MusicDetail.AlbumOf -> {
            val album = MusicLibrary.albums.firstOrNull { it.id == detail.id && it.name == detail.name }
            if (album == null) { LaunchedEffect(Unit) { MusicNav.close() }; return }
            CollectionScreen(
                title = album.name,
                subtitle = "${album.artist} · ${album.songs.size} songs · ${formatTotal(album.songs.sumOf { it.durationMs })}",
                songs = album.songs,
            )
        }
        is MusicDetail.ArtistOf -> {
            val artist = MusicLibrary.artists.firstOrNull { it.name == detail.name }
            if (artist == null) { LaunchedEffect(Unit) { MusicNav.close() }; return }
            CollectionScreen(
                title = artist.name,
                subtitle = "${artist.songs.size} songs · ${artist.albumCount} albums",
                songs = artist.songs,
            )
        }
        is MusicDetail.PlaylistOf -> PlaylistScreen(detail.id)
        MusicDetail.Liked -> {
            val liked = remember(MusicLibrary.songs, MusicStore.favorites) {
                MusicLibrary.songs.filter { it.id in MusicStore.favorites }.sortSongs(MusicSort.TITLE, true)
            }
            CollectionScreen(
                title = "Liked songs",
                subtitle = "${liked.size} songs",
                songs = liked,
                fallback = Icons.Filled.Favorite
            )
        }
    }
}

@Composable
private fun PlaylistScreen(id: String) {
    val playlist = MusicStore.playlist(id)
    if (playlist == null) { LaunchedEffect(Unit) { MusicNav.close() }; return }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val songs = remember(playlist.songIds, MusicLibrary.songs) { MusicLibrary.songsOf(playlist.songIds) }

    CollectionScreen(
        title = playlist.name,
        subtitle = "${songs.size} songs · ${formatTotal(songs.sumOf { it.durationMs })}",
        songs = songs,
        onRemove = { MusicStore.removeFromPlaylist(id, it.id) },
        headerActions = {
            ExpressiveIconButton(
                icon = Icons.Filled.Edit,
                description = "Rename",
                onClick = { renaming = true },
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ExpressiveIconButton(
                icon = Icons.Filled.Delete,
                description = "Delete playlist",
                onClick = { deleting = true },
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    )
    if (renaming) {
        NewPlaylistDialog(
            onDismiss = { renaming = false },
            initial = playlist.name,
            title = "Rename playlist",
            confirm = "Save",
            onCreate = { MusicStore.renamePlaylist(id, it); renaming = false }
        )
    }
    if (deleting) {
        ExpressiveDialog(
            title = "Delete playlist?",
            onDismiss = { deleting = false },
            confirmText = "Delete",
            destructive = true,
            onConfirm = { MusicStore.deletePlaylist(id); deleting = false; MusicNav.close() }
        ) {
            Text(
                "\"${playlist.name}\" is removed. The songs stay on your phone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CollectionScreen(
    title: String,
    subtitle: String,
    songs: List<Song>,
    fallback: ImageVector = Icons.Filled.MusicNote,
    onRemove: ((Song) -> Unit)? = null,
    headerActions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        PageHeader(title = title, onBack = { MusicNav.close() }, actions = headerActions)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 128.dp)) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    MusicCollage(songs, fallback, Modifier.size(200.dp), RoundedCornerShape(40.dp), px = 512)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            }
            if (songs.isEmpty()) {
                item {
                    Text(
                        "Nothing here yet",
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(32.dp)
                    )
                }
            } else {
                item { PlayButtons(songs) }
                itemsIndexed(songs, key = { i, s -> "$i-${s.id}" }) { index, song ->
                    SongRow(
                        song = song,
                        shape = segmentShape(index, songs.size),
                        onRemove = onRemove?.let { remove -> { remove(song) } }
                    ) { MusicPlayer.playQueue(songs, index) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Search
// ---------------------------------------------------------------------------------------------

@Composable
fun MusicSearchResults(query: String) {
    val q = query.trim()
    val permission = rememberMusicPermission()
    if (!permission.granted) {
        EmptyPlaceholder(
            icon = Icons.Filled.LibraryMusic,
            title = "Find your music",
            action = { ExpressiveButton(text = "Allow access", onClick = permission.request) }
        )
        return
    }
    if (q.isEmpty()) {
        EmptyPlaceholder(icon = Icons.Filled.Search, title = "Search your music", subtitle = "Songs, albums and artists")
        return
    }
    val songs = remember(q, MusicLibrary.songs) {
        MusicLibrary.songs.filter {
            it.title.contains(q, true) || it.artist.contains(q, true) || it.album.contains(q, true)
        }.take(60)
    }
    val albums = remember(q, MusicLibrary.albums) {
        MusicLibrary.albums.filter { it.name.contains(q, true) || it.artist.contains(q, true) }.take(20)
    }
    val artists = remember(q, MusicLibrary.artists) {
        MusicLibrary.artists.filter { it.name.contains(q, true) }.take(10)
    }
    if (songs.isEmpty() && albums.isEmpty() && artists.isEmpty()) {
        EmptyPlaceholder(icon = Icons.Filled.Search, title = "No results", subtitle = "Nothing matches \"$q\"")
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = 128.dp)) {
        if (albums.isNotEmpty()) {
            item { SectionTitle("Albums") }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(albums, key = { "${it.id}-${it.name}" }) { album ->
                        CoverCard(
                            song = album.representative,
                            title = album.name,
                            subtitle = album.artist,
                            onClick = { MusicNav.open(MusicDetail.AlbumOf(album.id, album.name)) }
                        )
                    }
                }
            }
        }
        if (artists.isNotEmpty()) {
            item { SectionTitle("Artists") }
            itemsIndexed(artists, key = { _, a -> "artist-${a.name}" }) { index, artist ->
                ArtistRow(artist, segmentShape(index, artists.size)) { MusicNav.open(MusicDetail.ArtistOf(artist.name)) }
            }
        }
        if (songs.isNotEmpty()) {
            item { SectionTitle("Songs") }
            itemsIndexed(songs, key = { _, s -> "song-${s.id}" }) { index, song ->
                SongRow(song, segmentShape(index, songs.size)) { MusicPlayer.playQueue(songs, index) }
            }
        }
    }
}
