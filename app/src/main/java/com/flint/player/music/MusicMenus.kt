// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.music

import android.widget.Toast
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.rounded.Add
import androidx.compose.ui.platform.LocalContext
import com.flint.player.home.ListSortOverlay
import com.flint.player.library.MediaActionMenu
import com.flint.player.library.MediaMenuAction
import com.flint.player.playlists.NameDialog
import com.flint.player.ui.ExpressiveButton
import com.flint.player.ui.bounceClick
import com.flint.player.ui.segmentShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flint.player.ui.ExpressiveDialog

/**
 * The long-press menu of a song. It is the same card the videos use ([MediaActionMenu]), so both
 * tabs look identical.
 */
@Composable
fun SongMenu(
    song: Song,
    onDismiss: () -> Unit,
    fromPlayer: Boolean = false,
    onSleep: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    onSelect: (() -> Unit)? = null
) {
    var picking by remember { mutableStateOf(false) }
    if (picking) {
        PlaylistPicker(songs = listOf(song), onDismiss = { picking = false; onDismiss() })
        return
    }
    val liked = MusicStore.isFavorite(song.id)
    val actions = buildList {
        if (!fromPlayer) {
            add(MediaMenuAction(Icons.Outlined.PlayArrow, "Play") { MusicPlayer.playQueue(listOf(song)); onDismiss() })
            if (onSelect != null) {
                add(MediaMenuAction(Icons.Outlined.CheckCircle, "Select") { onSelect(); onDismiss() })
            }
            add(MediaMenuAction(Icons.Outlined.SkipNext, "Play next") { MusicPlayer.playNext(song); onDismiss() })
            add(MediaMenuAction(Icons.AutoMirrored.Outlined.QueueMusic, "Add to queue") { MusicPlayer.addToQueue(song); onDismiss() })
        }
        add(
            MediaMenuAction(
                if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                if (liked) "Remove from liked" else "Add to liked"
            ) { MusicStore.toggleFavorite(song.id); onDismiss() }
        )
        add(MediaMenuAction(Icons.AutoMirrored.Outlined.PlaylistAdd, "Add to playlist") { picking = true })
        if (song.album.isNotBlank()) {
            add(MediaMenuAction(Icons.Outlined.Album, "Go to album") {
                MusicNav.open(MusicDetail.AlbumOf(song.albumId, song.album)); onDismiss()
            })
        }
        add(MediaMenuAction(Icons.Outlined.Person, "Go to artist") {
            MusicNav.open(MusicDetail.ArtistOf(song.artist)); onDismiss()
        })
        if (onSleep != null) add(MediaMenuAction(Icons.Outlined.Bedtime, "Sleep timer") { onSleep(); onDismiss() })
        if (onRemove != null) {
            add(MediaMenuAction(Icons.Outlined.Delete, "Remove from playlist", destructive = true) { onRemove(); onDismiss() })
        }
        if (fromPlayer) {
            add(MediaMenuAction(Icons.Outlined.Close, "Stop and close player", destructive = true) { MusicPlayer.clear(); onDismiss() })
        }
    }
    MediaActionMenu(
        title = song.title,
        subtitle = song.artist,
        art = { SongArt(song, size = 64.dp, shape = RoundedCornerShape(16.dp)) },
        actions = actions,
        onDismiss = onDismiss
    )
}

/** Choose a playlist for [songs], or start a new one. Same dialog as for videos. */
@Composable
fun PlaylistPicker(songs: List<Song>, onDismiss: () -> Unit, onDone: () -> Unit = {}) {
    val context = LocalContext.current
    var creating by remember { mutableStateOf(false) }

    fun addTo(playlist: MusicPlaylist) {
        MusicStore.addToPlaylist(playlist.id, songs.map { it.id })
        Toast.makeText(context, "Added to ${playlist.name}", Toast.LENGTH_SHORT).show()
        onDone()
        onDismiss()
    }

    if (creating) {
        NameDialog(
            title = "New playlist",
            initial = "",
            confirmLabel = "Create",
            onDismiss = { creating = false },
            onConfirm = { name -> addTo(MusicStore.createPlaylist(name)) }
        )
        return
    }
    ExpressiveDialog(title = "Add to playlist", onDismiss = onDismiss, dismissText = "Close") {
        val scheme = MaterialTheme.colorScheme
        ExpressiveButton(
            text = "New playlist",
            onClick = { creating = true },
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.Add,
            tonal = true
        )
        val playlists = MusicStore.playlists
        if (playlists.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Column(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                playlists.forEachIndexed { index, playlist ->
                    if (index > 0) Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bounceClick(pressedScale = 0.97f, onClick = { addTo(playlist) })
                            .clip(segmentShape(index, playlists.size, outer = 20.dp, inner = 6.dp))
                            .background(scheme.surfaceContainerHighest)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(scheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.PlaylistPlay,
                                contentDescription = null,
                                tint = scheme.onSecondaryContainer
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                playlist.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (playlist.songIds.size == 1) "1 song" else "${playlist.songIds.size} songs",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NewPlaylistDialog(
    onDismiss: () -> Unit,
    initial: String = "",
    title: String = "New playlist",
    confirm: String = "Create",
    onCreate: (String) -> Unit
) {
    NameDialog(
        title = title,
        initial = initial,
        confirmLabel = confirm,
        onDismiss = onDismiss,
        onConfirm = onCreate
    )
}

/** Sort options for the track list, in the same card the videos use. */
@Composable
fun MusicSortDialog(
    sort: MusicSort,
    ascending: Boolean,
    onChange: (MusicSort, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    ListSortOverlay(
        options = MusicSort.entries.map { it.label },
        selected = sort.ordinal,
        ascending = ascending,
        onSelect = { onChange(MusicSort.entries[it], ascending) },
        onAscending = { onChange(sort, it) },
        onDismiss = onDismiss
    )
}
