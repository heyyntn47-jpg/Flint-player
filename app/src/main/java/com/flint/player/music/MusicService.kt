// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.music

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.flint.player.util.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Keeps music playing in the background and draws the notification with its controls. */
class MusicService : Service() {

    private var session: MediaSession? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var artKey: String? = null
    private var art: Bitmap? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        createChannel()
        val created = MediaSession(this, "FlintMusic")
        created.setCallback(object : MediaSession.Callback() {
            override fun onPlay() = MusicPlayer.play()
            override fun onPause() = MusicPlayer.pause()
            override fun onSkipToNext() = MusicPlayer.next()
            override fun onSkipToPrevious() = MusicPlayer.previous()
            override fun onSeekTo(pos: Long) = MusicPlayer.seekTo(pos)
            override fun onStop() = MusicPlayer.clear()
        })
        created.isActive = true
        session = created
        goForeground()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> MusicPlayer.togglePlay()
            ACTION_NEXT -> MusicPlayer.next()
            ACTION_PREVIOUS -> MusicPlayer.previous()
            ACTION_CLOSE -> { MusicPlayer.clear(); return START_NOT_STICKY }
        }
        goForeground()
        update()
        return START_NOT_STICKY
    }

    private fun goForeground() {
        val notification = buildNotification()
        runCatching {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.onFailure { Logger.warn("MusicService", "Foreground start was refused", it) }
    }

    fun update() {
        val song = MusicPlayer.current
        // The cover is loaded once per album, then reused for every update
        if (song != null && song.artKey != artKey) {
            artKey = song.artKey
            art = MusicArt.cached(song, 256)
            if (art == null) {
                val wanted = song
                scope.launch {
                    val loaded = MusicArt.load(applicationContext, wanted, 256)
                    if (loaded != null && artKey == wanted.artKey) {
                        art = loaded
                        update()
                    }
                }
            }
        }
        val state = if (MusicPlayer.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_SEEK_TO or
                        PlaybackState.ACTION_STOP
                )
                .setState(state, MusicPlayer.positionMs, 1f)
                .build()
        )
        session?.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, song?.title ?: "Flint")
                .putString(MediaMetadata.METADATA_KEY_ARTIST, song?.artist ?: "")
                .putString(MediaMetadata.METADATA_KEY_ALBUM, song?.album ?: "")
                .putLong(MediaMetadata.METADATA_KEY_DURATION, MusicPlayer.durationMs)
                .also { builder -> art?.let { builder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, it) } }
                .build()
        )
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
    }

    private fun action(name: String): PendingIntent {
        val intent = Intent(this, MusicService::class.java).setAction(name)
        return PendingIntent.getService(
            this, name.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    @Suppress("DEPRECATION")
    private fun buildNotification(): Notification {
        val song = MusicPlayer.current
        val playing = MusicPlayer.isPlaying
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID)
        else Notification.Builder(this)

        builder.setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(song?.title ?: "Flint")
            .setContentText(song?.artist.orEmpty())
            .setSubText(song?.album?.takeIf { it.isNotBlank() })
            .setLargeIcon(art)
            .setOnlyAlertOnce(true)
            .setOngoing(playing)
            .setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous, "Previous", action(ACTION_PREVIOUS))
            .addAction(
                if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (playing) "Pause" else "Play",
                action(ACTION_TOGGLE)
            )
            .addAction(android.R.drawable.ic_media_next, "Next", action(ACTION_NEXT))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Close", action(ACTION_CLOSE))

        packageManager.getLaunchIntentForPackage(packageName)?.let { launch ->
            builder.setContentIntent(
                PendingIntent.getActivity(
                    this, 0, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        }
        session?.let { current ->
            builder.setStyle(
                Notification.MediaStyle()
                    .setMediaSession(current.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
        }
        return builder.build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Music", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    // Swiping the app away from recents stops the music
    override fun onTaskRemoved(rootIntent: Intent?) {
        MusicPlayer.pause()
        stopSelf()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        scope.cancel()
        runCatching { session?.release() }
        session = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "music"
        private const val NOTIFICATION_ID = 8
        private const val ACTION_TOGGLE = "com.flint.player.MUSIC_TOGGLE"
        private const val ACTION_NEXT = "com.flint.player.MUSIC_NEXT"
        private const val ACTION_PREVIOUS = "com.flint.player.MUSIC_PREVIOUS"
        private const val ACTION_CLOSE = "com.flint.player.MUSIC_CLOSE"

        @Volatile
        private var instance: MusicService? = null

        fun start(context: Context) {
            val app = context.applicationContext
            runCatching { ContextCompat.startForegroundService(app, Intent(app, MusicService::class.java)) }
                .onFailure { Logger.warn("MusicService", "Foreground service was refused", it) }
        }

        fun stop(context: Context) {
            val app = context.applicationContext
            runCatching { app.stopService(Intent(app, MusicService::class.java)) }
        }

        fun refresh() {
            instance?.update()
        }
    }
}
