// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.home

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.os.Build
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flint.player.data.MediaEntry
import com.flint.player.library.LocalFileActions
import com.flint.player.library.LocalPlayVideos
import com.flint.player.library.MediaActionMenu
import com.flint.player.library.MediaMenuAction
import com.flint.player.library.VideoItem
import com.flint.player.music.MusicPlayer
import com.flint.player.music.MusicStore
import com.flint.player.music.PlaylistPicker
import com.flint.player.music.Song
import com.flint.player.playlists.AddToPlaylistDialog
import com.flint.player.ui.ChromeButton
import com.flint.player.ui.ExpressiveDialog
import com.flint.player.ui.SelectionController
import com.flint.player.ui.stableTopInsets

/** The bar shown while selecting: cross on the left, three dots on the right. */
@Composable
fun SelectionTopBar(sel: SelectionController, onMenu: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(stableTopInsets())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChromeButton(Icons.Filled.Close, "Cancel selection", onClick = { sel.clear() })
        Spacer(Modifier.width(16.dp))
        Text(
            text = if (sel.count == 0) "Select items" else "${sel.count} selected",
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        ChromeButton(Icons.Filled.MoreVert, "More actions", onClick = onMenu)
    }
}

private enum class Step { MENU, PLAYLIST, CONFIRM_DELETE }

/** What the three dots offer for the selected videos or songs. There is no rename here. */
@Composable
fun SelectionMenu(sel: SelectionController, onDismiss: () -> Unit) {
    val chosen = sel.items.values.toList()
    val videos = chosen.filterIsInstance<VideoItem>()
    val songs = chosen.filterIsInstance<Song>()
    val playVideos = LocalPlayVideos.current
    val files = LocalFileActions.current
    var step by remember { mutableStateOf(Step.MENU) }

    fun finish() { sel.clear(); onDismiss() }

    fun deleteNow() {
        val f = files ?: return
        if (videos.isNotEmpty()) f.deleteMany(videos.map { it.uri }, false)
        else f.deleteMany(songs.map { it.uri }, true)
        finish()
    }

    when (step) {
        Step.PLAYLIST -> {
            if (videos.isNotEmpty()) {
                AddToPlaylistDialog(
                    entries = videos.map { MediaEntry(it.uri.toString(), it.name, it.durationMs) },
                    onDismiss = onDismiss,
                    onDone = { sel.clear() }
                )
            } else {
                PlaylistPicker(songs = songs, onDismiss = onDismiss, onDone = { sel.clear() })
            }
            return
        }
        Step.CONFIRM_DELETE -> {
            val total = videos.size + songs.size
            val noun = if (videos.isNotEmpty()) (if (total == 1) "video" else "videos") else (if (total == 1) "song" else "songs")
            ExpressiveDialog(
                title = "Delete $total $noun?",
                onDismiss = onDismiss,
                confirmText = "Delete",
                destructive = true,
                onConfirm = { deleteNow() }
            ) {
                Text(
                    text = "They will be permanently deleted from your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return
        }
        Step.MENU -> Unit
    }

    val actions = buildList {
        add(MediaMenuAction(Icons.Outlined.PlayArrow, "Play all") {
            if (videos.isNotEmpty()) playVideos(videos, false) else MusicPlayer.playQueue(songs, 0)
            finish()
        })
        add(MediaMenuAction(Icons.Outlined.Shuffle, "Shuffle") {
            if (videos.isNotEmpty()) playVideos(videos, true) else MusicPlayer.playQueue(songs, 0, shuffled = true)
            finish()
        })
        if (songs.isNotEmpty()) {
            add(MediaMenuAction(Icons.Outlined.SkipNext, "Play next") {
                if (MusicPlayer.hasQueue) songs.asReversed().forEach { MusicPlayer.playNext(it) }
                else MusicPlayer.playQueue(songs, 0)
                finish()
            })
            add(MediaMenuAction(Icons.AutoMirrored.Outlined.QueueMusic, "Add to queue") {
                if (MusicPlayer.hasQueue) songs.forEach { MusicPlayer.addToQueue(it) }
                else MusicPlayer.playQueue(songs, 0)
                finish()
            })
        }
        add(MediaMenuAction(Icons.AutoMirrored.Outlined.PlaylistAdd, "Add to playlist") { step = Step.PLAYLIST })
        if (songs.isNotEmpty()) {
            add(MediaMenuAction(Icons.Outlined.FavoriteBorder, "Add to liked") {
                songs.filter { !MusicStore.isFavorite(it.id) }.forEach { MusicStore.toggleFavorite(it.id) }
                finish()
            })
        }
        add(MediaMenuAction(Icons.Outlined.SelectAll, "Select all") { sel.selectAll(); onDismiss() })
        if (files != null) {
            add(MediaMenuAction(Icons.Outlined.Share, "Share") {
                if (videos.isNotEmpty()) files.shareMany(videos.map { it.uri }, "video/*")
                else files.shareMany(songs.map { it.uri }, "audio/*")
                finish()
            })
            add(MediaMenuAction(Icons.Outlined.Delete, "Delete", destructive = true) {
                if (Build.VERSION.SDK_INT >= 30) deleteNow() else step = Step.CONFIRM_DELETE
            })
        }
    }

    val scheme = MaterialTheme.colorScheme
    MediaActionMenu(
        title = if (sel.count == 1) "1 selected" else "${sel.count} selected",
        subtitle = if (videos.isNotEmpty()) "Videos" else "Songs",
        art = {
            Box(
                Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(scheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (videos.isNotEmpty()) Icons.Filled.VideoLibrary else Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer
                )
            }
        },
        actions = actions,
        onDismiss = onDismiss
    )
}
