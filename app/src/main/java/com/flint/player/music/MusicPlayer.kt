// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.music

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.ParcelFileDescriptor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.flint.player.player.EQ_BAND_COUNT
import com.flint.player.player.EQ_MAX_DB
import com.flint.player.data.Prefs
import com.flint.player.player.LibVlcProvider
import com.flint.player.player.SleepTimerState
import com.flint.player.util.Logger
import com.flint.player.widget.MusicWidgets
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import java.util.Locale
import kotlin.concurrent.thread

/**
 * The music engine. libVLC plays the audio (no video output at all), this object owns the queue.
 * Everything the screens show is Compose state, so the mini player, the full player and the
 * notification all read the same values.
 */
object MusicPlayer {
    private val main = Handler(Looper.getMainLooper())
    private var app: Context? = null

    // ---------- State shown by the UI ----------

    /** The order songs will play in. With shuffle on this is the shuffled order. */
    var queue by mutableStateOf<List<Song>>(emptyList())
        private set
    var index by mutableIntStateOf(-1)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(0L)
        private set
    var shuffle by mutableStateOf(false)
        private set

    /** 0 off, 1 repeat the queue, 2 repeat the song */
    var repeat by mutableIntStateOf(0)
        private set

    /** The same sleep timer the video player has: minutes, or "after this song". */
    val sleep = SleepTimerState()

    val current: Song? get() = queue.getOrNull(index)
    val hasQueue: Boolean get() = current != null

    // The queue in its original order, kept so switching shuffle off puts things back
    private var base: List<Song> = emptyList()

    // ---------- libVLC ----------

    private var libVlc: LibVLC? = null
    private var vlcPlayer: MediaPlayer? = null
    private var pfd: ParcelFileDescriptor? = null
    private var loaded = false          // true once the current song was handed to libVLC
    private var sleepTick: Runnable? = null

    private val listener = MediaPlayer.EventListener { event ->
        when (event.type) {
            MediaPlayer.Event.Playing -> {
                isPlaying = true
                vlcPlayer?.length?.takeIf { it > 0 }?.let { durationMs = it }
                // A new song starts: make sure the equalizer is still on it (off the libVLC thread)
                if (eqEnabled) main.post { applyEqualizer() }
                if (speed != 1f) main.post { applySpeed() }
                notifyChanged()
            }
            MediaPlayer.Event.Paused -> {
                isPlaying = false
                notifyChanged()
            }
            MediaPlayer.Event.Stopped -> isPlaying = false
            MediaPlayer.Event.TimeChanged -> positionMs = event.timeChanged
            MediaPlayer.Event.LengthChanged -> if (event.lengthChanged > 0) durationMs = event.lengthChanged
            // Starting the next song from inside libVLC's own callback can lock up, so hop out first
            MediaPlayer.Event.EndReached -> main.post { onEnded() }
            MediaPlayer.Event.EncounteredError -> main.post { onError() }
        }
    }

    fun init(context: Context) {
        if (app != null) return
        val a = context.applicationContext
        app = a
        ContextCompat.registerReceiver(
            a,
            object : BroadcastReceiver() {
                override fun onReceive(c: Context?, intent: Intent?) {
                    if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) pause()
                }
            },
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private fun ensurePlayer(): MediaPlayer? {
        vlcPlayer?.let { return it }
        val context = app ?: return null
        return runCatching {
            val vlc = LibVlcProvider.acquire(context)
            libVlc = vlc
            MediaPlayer(vlc).also {
                it.setEventListener(listener)
                vlcPlayer = it
                applyVolume()
            }
        }.onFailure { Logger.warn("MusicPlayer", "Could not create the libVLC player", it) }.getOrNull()
    }

    /** Hands the current song to libVLC. [startMs] resumes in the middle of it. */
    private fun load(startMs: Long, autoPlay: Boolean) {
        val context = app ?: return
        val song = current ?: return
        val player = ensurePlayer() ?: return
        val vlc = libVlc ?: return
        // Start reading the beats now, so the shake works from the first seconds
        if (Prefs.musicShake || Prefs.musicParticles) {
            BeatMap.request(context, song)
            val upNext = queue.getOrNull(index + 1)
            upNext?.let { BeatMap.request(context, it) }
            // Anything else still being read is for a song that was skipped past
            BeatMap.focus(setOfNotNull(song.id, upNext?.id))
        }

        val previousPfd = pfd
        pfd = null
        val media: Media? = try {
            if (song.uri.scheme == "content") {
                val fd = context.contentResolver.openFileDescriptor(song.uri, "r")
                if (fd == null) null else {
                    pfd = fd
                    Media(vlc, fd.fileDescriptor)
                }
            } else {
                Media(vlc, song.uri)
            }
        } catch (e: Exception) {
            Logger.warn("MusicPlayer", "Could not open ${song.uri}", e)
            null
        }
        if (media == null) {
            closeQuietly(previousPfd)
            main.post { onError() }
            return
        }
        media.addOption(":no-video")
        if (startMs > 2_000L) {
            media.addOption(":start-time=" + String.format(Locale.US, "%.3f", startMs / 1000.0))
        }

        if (eqEnabled) applyEqualizer()
        player.setMedia(media)
        media.release()
        closeQuietly(previousPfd)
        loaded = true
        positionMs = startMs
        durationMs = song.durationMs
        // Picking a song up again in the middle (after the player was released) is not a new play
        MusicStore.recordPlayed(song.id, counted = startMs <= 2_000L)
        if (autoPlay) {
            requestFocus()
            player.play()
        }
        MusicService.start(context)
        notifyChanged()
    }

    private fun closeQuietly(fd: ParcelFileDescriptor?) {
        runCatching { fd?.close() }
    }

    // ---------- Starting playback ----------

    /** Plays [songs] from [start]. With [shuffled] the whole list is shuffled, the first song too. */
    fun playQueue(songs: List<Song>, start: Int = 0, shuffled: Boolean = false) {
        if (songs.isEmpty()) return
        base = songs
        shuffle = shuffled
        if (shuffled) {
            queue = songs.shuffled()
            index = 0
        } else {
            queue = songs
            index = start.coerceIn(0, songs.lastIndex)
        }
        load(0L, true)
    }

    /** A file opened from another app: plays it on its own. */
    fun playUri(context: Context, uri: Uri, title: String) {
        init(context)
        val song = MusicLibrary.songs.firstOrNull { it.uri == uri } ?: Song(
            id = -(kotlin.math.abs(uri.toString().hashCode().toLong()) + 1L),
            uri = uri,
            title = title,
            artist = "Unknown artist",
            album = "",
            albumId = 0L,
            durationMs = 0L,
            path = "",
            dateAddedSec = 0L,
            track = 0,
            year = 0
        )
        playQueue(listOf(song))
    }

    fun jumpTo(position: Int) {
        if (position !in queue.indices) return
        index = position
        load(0L, true)
    }

    // ---------- Controls ----------

    fun play() {
        if (!hasQueue) return
        if (!loaded || vlcPlayer == null) {
            load(positionMs, true)
            return
        }
        requestFocus()
        vlcPlayer?.play()
    }

    fun pause() {
        vlcPlayer?.takeIf { it.isPlaying }?.pause()
        isPlaying = false
        notifyChanged()
    }

    fun togglePlay() {
        if (isPlaying) pause() else play()
    }

    fun next() {
        if (queue.isEmpty()) return
        index = if (index < queue.lastIndex) index + 1 else 0
        load(0L, true)
    }

    fun previous() {
        if (queue.isEmpty()) return
        // Like every music player: a few seconds in, "previous" restarts the song
        if (positionMs > 3_000L || index == 0) {
            seekTo(0L)
            return
        }
        index -= 1
        load(0L, true)
    }

    fun seekTo(ms: Long) {
        val target = ms.coerceIn(0L, durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE)
        positionMs = target
        if (loaded && vlcPlayer != null) vlcPlayer?.setTime(target)
        notifyChanged()
    }

    fun toggleShuffle() {
        val song = current
        shuffle = !shuffle
        if (song == null) return
        if (shuffle) {
            queue = listOf(song) + base.filter { it !== song }.shuffled()
            index = 0
        } else {
            queue = base
            index = base.indexOf(song).coerceAtLeast(0)
        }
    }

    fun cycleRepeat() {
        repeat = (repeat + 1) % 3
    }

    // ---------- Equalizer (the same one the video player has) ----------

    var eqEnabled by mutableStateOf(false)
        private set
    /** Pre-amp in dB. */
    var eqPreamp by mutableFloatStateOf(0f)
        private set
    /** One gain (dB) per equalizer band. */
    var eqBands by mutableStateOf(List(EQ_BAND_COUNT) { 0f })
        private set
    /** Index of the selected preset, or -1 for custom. */
    var eqPreset by mutableIntStateOf(-1)
        private set

    val eqPresetNames: List<String> by lazy {
        runCatching {
            (0 until MediaPlayer.Equalizer.getPresetCount()).map { MediaPlayer.Equalizer.getPresetName(it) }
        }.getOrDefault(emptyList())
    }

    val eqBandLabels: List<String> by lazy {
        (0 until EQ_BAND_COUNT).map { i ->
            val hz = runCatching { MediaPlayer.Equalizer.getBandFrequency(i) }.getOrDefault(0f)
            if (hz >= 1000f) {
                val k = hz / 1000f
                (if (k >= 10f || k == k.toInt().toFloat()) k.toInt().toString()
                else String.format(Locale.US, "%.1f", k)) + "k"
            } else hz.toInt().toString()
        }
    }

    fun enableEqualizer(on: Boolean) {
        eqEnabled = on
        applyEqualizer()
    }

    fun changeEqBand(index: Int, db: Float) {
        if (index !in 0 until EQ_BAND_COUNT) return
        val value = db.coerceIn(-EQ_MAX_DB, EQ_MAX_DB)
        eqBands = eqBands.toMutableList().also { it[index] = value }
        eqPreset = -1
        eqEnabled = true
        applyEqualizer()
    }

    fun changeEqPreamp(db: Float) {
        eqPreamp = db.coerceIn(-EQ_MAX_DB, EQ_MAX_DB)
        eqPreset = -1
        eqEnabled = true
        applyEqualizer()
    }

    fun chooseEqPreset(index: Int) {
        val eq = runCatching { MediaPlayer.Equalizer.createFromPreset(index) }.getOrNull() ?: return
        eqPreamp = runCatching { eq.preAmp }.getOrDefault(0f)
        eqBands = List(EQ_BAND_COUNT) { i -> runCatching { eq.getAmp(i) }.getOrDefault(0f) }
        eqPreset = index
        eqEnabled = true
        applyEqualizer()
    }

    fun resetEqualizer() {
        eqPreamp = 0f
        eqBands = List(EQ_BAND_COUNT) { 0f }
        eqPreset = -1
        applyEqualizer()
    }

    private fun applyEqualizer() {
        val player = vlcPlayer ?: return
        runCatching {
            if (!eqEnabled) {
                player.setEqualizer(null)
            } else {
                // libVLC copies the settings, so a fresh Equalizer object each time is fine
                val eq = MediaPlayer.Equalizer.create()
                // Boosted bands can push the sound past full scale, which is heard as harsh,
                // crackly distortion. Pull the whole signal down by the biggest boost.
                val headroom = (eqBands.maxOrNull() ?: 0f).coerceAtLeast(0f)
                eq.preAmp = (eqPreamp - headroom).coerceIn(-EQ_MAX_DB, EQ_MAX_DB)
                eqBands.forEachIndexed { i, db -> eq.setAmp(i, db) }
                player.setEqualizer(eq)
            }
        }
    }

    // ---------- Volume boost ----------

    /** 100 = normal, up to 200 (same as the video player). */
    var boostPercent by mutableIntStateOf(100)
        private set
    private var fadeLevel = 100      // the sleep timer's fade-out, 5 to 100
    private var ducked = false       // another app asked us to be quiet for a moment

    /** Playback speed: 0.75, 1, 1.25 or 1.5. Kept between songs. */
    @set:JvmName("setSpeedState")
    var speed by mutableFloatStateOf(1f)
        private set

    fun setSpeed(value: Float) {
        speed = value
        applySpeed()
    }

    private fun applySpeed() {
        runCatching { vlcPlayer?.setRate(speed) }
    }

    fun setBoost(percent: Int) {
        boostPercent = percent.coerceIn(100, 200)
        applyVolume()
    }

    private fun applyVolume() {
        val base = if (ducked) 35 else fadeLevel
        runCatching { vlcPlayer?.setVolume((base * boostPercent / 100).coerceIn(0, 200)) }
    }

    // ---------- Editing the queue ----------

    fun playNext(song: Song) {
        if (!hasQueue) { playQueue(listOf(song)); return }
        queue = queue.toMutableList().also { it.add(index + 1, song) }
        val at = base.indexOf(queue[index])
        base = base.toMutableList().also { it.add((at + 1).coerceIn(0, it.size), song) }
    }

    fun addToQueue(song: Song) {
        if (!hasQueue) { playQueue(listOf(song)); return }
        queue = queue + song
        base = base + song
    }

    fun removeFromQueue(position: Int) {
        if (position !in queue.indices || position == index) return
        val removed = queue[position]
        queue = queue.toMutableList().also { it.removeAt(position) }
        if (position < index) index -= 1
        base = base.toMutableList().also { it.remove(removed) }
    }

    /** Stops playback and forgets the queue. The mini player goes away. */
    fun clear() {
        cancelSleep()
        releasePlayer()
        queue = emptyList()
        base = emptyList()
        index = -1
        isPlaying = false
        positionMs = 0L
        durationMs = 0L
        app?.let { MusicService.stop(it) }
        app?.let { MusicWidgets.refresh(it) }
    }

    // ---------- Sleep timer ----------

    fun setSleepTimer(minutes: Int) {
        if (minutes <= 0) { cancelSleep(); return }
        stopSleepTick()
        sleep.startMinutes(minutes)
        runSleepTick()
    }

    /** Stops the music when the current song finishes. */
    fun sleepAfterSong() {
        stopSleepTick()
        sleep.startEndOfVideo()
    }

    fun cancelSleep() {
        stopSleepTick()
        sleep.cancel()
        fadeLevel = 100
        applyVolume()
    }

    private fun stopSleepTick() {
        sleepTick?.let { main.removeCallbacks(it) }
        sleepTick = null
    }

    /** Counts down, fades the volume over the last 15 seconds, then pauses (like the video player). */
    private fun runSleepTick() {
        val tick = object : Runnable {
            override fun run() {
                val left = sleep.endAtMs - SystemClock.elapsedRealtime()
                if (left <= 0L) {
                    sleepTick = null
                    pause()
                    fadeLevel = 100
                    applyVolume()
                    sleep.cancel()
                    return
                }
                sleep.remainingMs = left
                fadeLevel = if (left < 15_000L) ((left / 15_000f) * 100).toInt().coerceIn(5, 100) else 100
                applyVolume()
                main.postDelayed(this, 500L)
            }
        }
        sleepTick = tick
        tick.run()
    }

    // ---------- Song end and errors ----------

    private fun onEnded() {
        if (!hasQueue) return
        when {
            // "After this song": stay on it, paused, ready to play again
            sleep.endOfVideo -> {
                sleep.cancel()
                isPlaying = false
                positionMs = 0L
                loaded = false
                abandonFocus()
                notifyChanged()
            }
            repeat == 2 -> load(0L, true)
            index < queue.lastIndex -> { index += 1; load(0L, true) }
            repeat == 1 -> { index = 0; load(0L, true) }
            else -> {
                // End of the queue: stay on the last song, ready to play it again
                isPlaying = false
                positionMs = 0L
                loaded = false
                abandonFocus()
                notifyChanged()
            }
        }
    }

    private var errorsInRow = 0

    private fun onError() {
        errorsInRow++
        // A whole queue of unreadable files must not loop forever
        if (errorsInRow > 3 || index >= queue.lastIndex) {
            errorsInRow = 0
            isPlaying = false
            notifyChanged()
            return
        }
        index += 1
        load(0L, true)
    }

    // ---------- Giving libVLC back (a video starts, or the queue is cleared) ----------

    /**
     * Pauses and lets go of libVLC, keeping the queue and the position. The next play() opens the
     * song again at the same spot. Used when a video starts, so music and video never overlap
     * and libVLC can rebuild itself when settings change.
     */
    fun pauseAndRelease() {
        if (vlcPlayer == null) return
        val spot = positionMs
        releasePlayer()
        positionMs = spot
        isPlaying = false
        notifyChanged()
    }

    private fun releasePlayer() {
        val player = vlcPlayer ?: return
        vlcPlayer = null
        libVlc = null
        loaded = false
        abandonFocus()
        runCatching { player.setEventListener(null) }
        val fd = pfd
        pfd = null
        // stop() and release() can take a while, so keep them off the main thread
        thread(name = "music-release") {
            runCatching { player.stop() }
            runCatching { player.release() }
            closeQuietly(fd)
            LibVlcProvider.engineReleased()
        }
    }

    // ---------- Audio focus ----------

    private var focusGranted = false
    private var pausedByFocus = false

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                pausedByFocus = false
                focusGranted = false
                pause()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                pausedByFocus = isPlaying
                pause()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                ducked = true
                applyVolume()
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                ducked = false
                applyVolume()
                if (pausedByFocus) {
                    pausedByFocus = false
                    play()
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun requestFocus() {
        if (focusGranted) return
        val manager = app?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        focusGranted = manager.requestAudioFocus(
            focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN
        ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    @Suppress("DEPRECATION")
    private fun abandonFocus() {
        if (!focusGranted) return
        (app?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.abandonAudioFocus(focusListener)
        focusGranted = false
    }

    // ---------- Notification ----------

    fun notifyChanged() {
        MusicService.refresh()
        app?.let { MusicWidgets.refresh(it) }
    }
}
