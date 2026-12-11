// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.browse

import com.flint.player.ui.ExpressiveLoader
import com.flint.player.ui.MiddleEllipsisText
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flint.player.library.LocalPlayVideos
import com.flint.player.library.PermissionPrompt
import com.flint.player.library.SortField
import com.flint.player.library.VideoItem
import com.flint.player.library.VideoLibraryState
import com.flint.player.library.VideoRow
import com.flint.player.library.ViewMode
import com.flint.player.library.videoGridItems
import com.flint.player.library.sortVideos
import com.flint.player.music.MusicLibrary
import com.flint.player.music.MusicPlayer
import com.flint.player.music.Song
import com.flint.player.music.SongRow
import com.flint.player.music.rememberMusicPermission
import com.flint.player.ui.EmptyPlaceholder
import com.flint.player.ui.LocalSelection
import com.flint.player.ui.SelectableArea
import com.flint.player.ui.ShuffleTarget
import com.flint.player.ui.pressItem
import com.flint.player.ui.segmentShape

private data class FolderEntry(
    val name: String,
    val path: String,
    val videoCount: Int,
    val isStorage: Boolean = false,
    val songCount: Int = 0
)

private val VOLUME_REGEX = Regex("^/storage/(emulated/\\d+|[^/]+)")

private fun volumeRoot(path: String): String? = VOLUME_REGEX.find(path)?.value

private fun volumeName(root: String): String =
    if (root.startsWith("/storage/emulated")) "Internal storage"
    else "SD card (${root.substringAfterLast('/')})"

private fun displayPath(dir: String): String {
    val root = volumeRoot(dir) ?: return dir
    return volumeName(root) + dir.removePrefix(root)
}

private fun parentOf(dir: String): String? =
    if (volumeRoot(dir) == dir) null else dir.substringBeforeLast('/')

private fun mediaCountLabel(videos: Int, songs: Int): String {
    val v = if (videos == 1) "1 video" else "$videos videos"
    val s = if (songs == 1) "1 song" else "$songs songs"
    return when {
        videos > 0 && songs > 0 -> "$v, $s"
        songs > 0 -> s
        else -> v
    }
}

private fun FolderEntry.label() = mediaCountLabel(videoCount, songCount)

private fun listStorages(videos: List<VideoItem>, songs: List<Song>): List<FolderEntry> {
    val videoCounts = videos.mapNotNull { volumeRoot(it.path) }.groupingBy { it }.eachCount()
    val songCounts = songs.mapNotNull { volumeRoot(it.path) }.groupingBy { it }.eachCount()
    return (videoCounts.keys + songCounts.keys).map { root ->
        FolderEntry(
            volumeName(root), root, videoCounts[root] ?: 0,
            isStorage = true, songCount = songCounts[root] ?: 0
        )
    }.sortedBy { it.name }
}

private class FolderContent(
    val folders: List<FolderEntry>,
    val videos: List<VideoItem>,
    val songs: List<Song>
)

private fun listFolder(videos: List<VideoItem>, songs: List<Song>, dir: String): FolderContent {
    val prefix = "$dir/"
    val subVideos = linkedMapOf<String, Int>()
    val subSongs = linkedMapOf<String, Int>()
    val direct = mutableListOf<VideoItem>()
    val directSongs = mutableListOf<Song>()

    for (video in videos) {
        if (!video.path.startsWith(prefix)) continue
        val rest = video.path.removePrefix(prefix)
        val slash = rest.indexOf('/')
        if (slash >= 0) {
            val sub = rest.substring(0, slash)
            subVideos[sub] = (subVideos[sub] ?: 0) + 1
        } else {
            direct += video
        }
    }
    for (song in songs) {
        if (!song.path.startsWith(prefix)) continue
        val rest = song.path.removePrefix(prefix)
        val slash = rest.indexOf('/')
        if (slash >= 0) {
            val sub = rest.substring(0, slash)
            subSongs[sub] = (subSongs[sub] ?: 0) + 1
        } else {
            directSongs += song
        }
    }

    val folders = (subVideos.keys + subSongs.keys)
        .map { name -> FolderEntry(name, prefix + name, subVideos[name] ?: 0, songCount = subSongs[name] ?: 0) }
        .sortedBy { it.name.lowercase() }
    return FolderContent(folders, direct, directSongs.sortedBy { it.title.lowercase() })
}

@Composable
fun BrowseTab(
    library: VideoLibraryState,
    sortField: SortField,
    ascending: Boolean,
    viewMode: ViewMode,
    onOpenVideo: (Uri) -> Unit
) {
    var currentDir by rememberSaveable { mutableStateOf<String?>(null) }
    val selection = LocalSelection.current
    val playVideos = LocalPlayVideos.current
    // Music in the folders too, so a folder of songs can be browsed and shuffled like a video one
    rememberMusicPermission()   // loads the song list when audio access is already granted
    val songs = MusicLibrary.songs

    BackHandler(enabled = currentDir != null && !selection.active) {
        currentDir = currentDir?.let { parentOf(it) }
    }
    LaunchedEffect(currentDir) { selection.clear() }

    Column(Modifier.fillMaxSize()) {
    ExplorerBar(
        dir = currentDir,
        onHome = { currentDir = null },
        onUp = { currentDir = currentDir?.let { parentOf(it) } }
    )
    Box(Modifier.weight(1f).fillMaxWidth()) {
        when {
            !library.hasPermission -> PermissionPrompt(onRequest = library.requestPermission)
            library.loading -> ExpressiveLoader(Modifier.align(Alignment.Center))
            library.videos.isEmpty() && songs.isEmpty() -> EmptyPlaceholder(
                icon = Icons.Filled.Folder,
                title = "No media found",
                subtitle = "Folders that contain videos or music will show up here."
            )
            else -> {
                val dir = currentDir
                val content = remember(library.videos, songs, dir, sortField, ascending) {
                    if (dir == null) {
                        FolderContent(listStorages(library.videos, songs), emptyList(), emptyList())
                    } else {
                        val found = listFolder(library.videos, songs, dir)
                        FolderContent(found.folders, found.videos.sortVideos(sortField, ascending), found.songs)
                    }
                }
                val folders = content.folders
                val files = content.videos
                val songFiles = content.songs

                // The floating shuffle button only exists in a folder that has media in it
                if (dir != null && (files.isNotEmpty() || songFiles.isNotEmpty())) {
                    ShuffleTarget {
                        if (files.isNotEmpty()) playVideos(files, true)
                        else MusicPlayer.playQueue(songFiles, 0, shuffled = true)
                    }
                }

                SelectableArea(
                    Modifier.fillMaxSize(),
                    all = {
                        files.map { "v${it.id}" to it as Any } + songFiles.map { "s${it.id}" to it as Any }
                    }
                ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 128.dp)
                ) {
                    if (folders.isNotEmpty()) {
                        item(key = "folders-label") {
                            GroupLabel(if (dir == null) "Storage" else "Folders")
                        }
                        if (viewMode == ViewMode.GRID && dir != null) {
                            // Storage entries stay full width; sub-folders become cards
                            items(folders.chunked(2), key = { row -> "folder-grid-${row.first().path}" }) { row ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    row.forEach { folder ->
                                        FolderCard(
                                            title = folder.name,
                                            subtitle = folder.label(),
                                            onClick = { if (!selection.active) currentDir = folder.path },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        } else {
                            itemsIndexed(folders, key = { _, folder -> folder.path }) { index, folder ->
                                EntryRow(
                                    icon = if (folder.isStorage) Icons.Filled.Storage else Icons.Filled.Folder,
                                    title = folder.name,
                                    subtitle = folder.label(),
                                    shape = segmentShape(index, folders.size),
                                    onClick = { if (!selection.active) currentDir = folder.path }
                                )
                            }
                        }
                    }
                    if (files.isNotEmpty()) {
                        item(key = "files-label") { GroupLabel("Videos") }
                        if (viewMode == ViewMode.GRID) {
                            videoGridItems(files, keyPrefix = "browse", onOpenVideo = onOpenVideo)
                        } else {
                            itemsIndexed(files, key = { _, video -> video.id }) { index, video ->
                                VideoRow(
                                    video = video,
                                    onClick = { onOpenVideo(video.uri) },
                                    shape = segmentShape(index, files.size)
                                )
                            }
                        }
                    }
                    if (songFiles.isNotEmpty()) {
                        item(key = "songs-label") { GroupLabel("Music") }
                        itemsIndexed(songFiles, key = { _, song -> "song-${song.id}" }) { index, song ->
                            SongRow(song, segmentShape(index, songFiles.size)) {
                                MusicPlayer.playQueue(songFiles, index)
                            }
                        }
                    }
                }
                }
            }
        }
    }
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 28.dp, top = 16.dp, bottom = 8.dp)
    )
}

@Composable
private fun ExplorerBar(dir: String?, onHome: () -> Unit, onUp: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val title = when {
        dir == null -> "Storage"
        volumeRoot(dir) == dir -> volumeName(dir)
        else -> dir.substringAfterLast('/')
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        com.flint.player.ui.ChromeButton(Icons.Filled.Home, "Home", onHome)
        Spacer(Modifier.width(8.dp))
        com.flint.player.ui.ChromeButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onUp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            MiddleEllipsisText(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface
            )
            if (dir != null) {
                MiddleEllipsisText(
                    text = displayPath(dir),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    minTail = 14
                )
            }
        }
    }
}

@Composable
private fun EntryRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    shape: Shape,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 1.dp)
            .pressItem(shape = shape, container = scheme.surfaceContainer, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(scheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = scheme.onPrimaryContainer)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            MiddleEllipsisText(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FolderCard(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .pressItem(
                shape = RoundedCornerShape(24.dp),
                container = scheme.surfaceContainer,
                onClick = onClick
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(scheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Folder,
                contentDescription = null,
                tint = scheme.onPrimaryContainer
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            MiddleEllipsisText(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
