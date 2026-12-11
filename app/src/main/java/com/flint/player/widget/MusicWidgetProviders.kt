// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.flint.player.music.MusicLibrary
import com.flint.player.music.MusicPlayer
import com.flint.player.music.MusicStore
import com.flint.player.util.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** The widgets themselves are drawn by [MusicWidgets]; these only tell it when to redraw. */
abstract class BaseMusicWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        MusicWidgets.refresh(context)
    }

    override fun onEnabled(context: Context) {
        MusicWidgets.refresh(context)
    }

    // A resized board shows more or fewer rows
    override fun onAppWidgetOptionsChanged(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle
    ) {
        MusicWidgets.refresh(context)
    }
}

/** Album art with previous / play / next and a favorite heart. */
class NowPlayingWidget : BaseMusicWidget()

/** One slim row: small cover, title and play / next. */
class CompactWidget : BaseMusicWidget()

/** The most played songs, with how often each was played. */
class TopPlayedWidget : BaseMusicWidget()

/** Handles every tap on a widget button. Works when the app itself is not open. */
class WidgetActionReceiver : BroadcastReceiver() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val action = intent.action ?: return
        val songId = intent.getLongExtra(MusicWidgets.EXTRA_SONG_ID, -1L)
        val pending = goAsync()
        scope.launch {
            try {
                handle(app, action, songId)
            } catch (e: Exception) {
                Logger.warn("MusicWidgets", "Widget action $action failed", e)
            } finally {
                MusicWidgets.refresh(app)
                pending.finish()
            }
        }
    }

    private suspend fun handle(app: Context, action: String, songId: Long) {
        when (action) {
            MusicWidgets.ACTION_TOGGLE -> {
                if (MusicPlayer.hasQueue) MusicPlayer.togglePlay() else resumeLast(app)
            }
            MusicWidgets.ACTION_NEXT -> MusicPlayer.next()
            MusicWidgets.ACTION_PREVIOUS -> MusicPlayer.previous()
            MusicWidgets.ACTION_FAVORITE -> {
                MusicLibrary.loadCachedIfEmpty(app)
                (MusicPlayer.current ?: MusicWidgets.lastPlayed())?.let { MusicStore.toggleFavorite(it.id) }
            }
            MusicWidgets.ACTION_PLAY_SONG -> {
                MusicLibrary.loadCachedIfEmpty(app)
                val top = MusicWidgets.topSongs(QUEUE).map { it.first }
                val at = top.indexOfFirst { it.id == songId }
                if (at >= 0) MusicPlayer.playQueue(top, at)
                else MusicLibrary.song(songId)?.let { MusicPlayer.playQueue(listOf(it)) }
            }
            MusicWidgets.ACTION_PLAY_TOP -> {
                MusicLibrary.loadCachedIfEmpty(app)
                val top = MusicWidgets.topSongs(QUEUE).map { it.first }
                if (top.isNotEmpty()) MusicPlayer.playQueue(top, 0)
            }
        }
    }

    /** Nothing is queued after the app was closed: play starts again from the songs played last. */
    private suspend fun resumeLast(app: Context) {
        MusicLibrary.loadCachedIfEmpty(app)
        val songs = MusicLibrary.songsOf(MusicStore.recent)
        if (songs.isNotEmpty()) MusicPlayer.playQueue(songs, 0)
    }

    private companion object {
        const val QUEUE = 25
    }
}
