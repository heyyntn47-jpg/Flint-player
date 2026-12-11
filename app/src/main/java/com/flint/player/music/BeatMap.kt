// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.music

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import kotlinx.coroutines.delay
import java.nio.ByteOrder
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * How hard each moment of a song hits. The song is decoded in the background in 20 ms steps and
 * every step gets a number from 0 to 1 for how much louder the bass and the sound as a whole just
 * became. Decoding is far faster than playing, so the numbers are always ahead of the song and
 * the beat works from the very first seconds. It starts as soon as a song loads, not when the
 * player opens. Playing never touches this, so it works with any audio output.
 */
object BeatMap {
    const val HOP_MS = 20
    private const val MAX_SONG_MS = 20 * 60_000L

    /** [hits] is filled from the start; only the first [count] steps are known so far. */
    class Track(size: Int) {
        val hits = FloatArray(size)
        /** How sharply the bass alone just hit (a kick drum), 0 to 1. */
        val kicks = FloatArray(size)
        /** How loud the bass is right now compared with the loudest it gets in this song, 0 to 1. */
        val bass = FloatArray(size)
        @Volatile var count = 0
        /** Set when the song is no longer wanted, so its decoding stops and the thread is freed. */
        @Volatile var cancelled = false
    }

    private val cache = LruCache<Long, Track>(6)
    private val failed = HashSet<Long>()
    private val inFlight = HashMap<Long, Track>()
    // Two background workers: the song that plays now and the one after it are read at the same
    // time, and skipping around never waits behind a song that is no longer wanted
    private val scope = CoroutineScope(
        SupervisorJob() + Executors.newFixedThreadPool(2) { task ->
            Thread({
                // Lowest priority: reading a song ahead must never take CPU from the audio you hear
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
                task.run()
            }, "beat-map")
        }.asCoroutineDispatcher()
    )

    /** Stops reading every song except [keep] (the one playing and the one up next). */
    @Synchronized
    fun focus(keep: Set<Long>) {
        for ((id, track) in inFlight) if (id !in keep) track.cancelled = true
    }

    /** The track of [song]; starts decoding it if nobody has yet. Null for songs that can't be done. */
    @Synchronized
    fun request(context: Context, song: Song): Track? {
        cache.get(song.id)?.let { return it }
        if (song.durationMs > MAX_SONG_MS || song.id in failed) return null
        val track = Track((song.durationMs / HOP_MS).toInt() + 400)
        cache.put(song.id, track)
        inFlight[song.id] = track
        val app = context.applicationContext
        scope.launch {
            val ok = try {
                analyze(app, song, track)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
            synchronized(this@BeatMap) {
                if (inFlight[song.id] === track) inFlight.remove(song.id)
                if (track.cancelled) {
                    // Dropped half way: forget it so it starts fresh if it is wanted again
                    if (cache.get(song.id) === track) cache.remove(song.id)
                } else if (!ok && track.count < 50) {
                    cache.remove(song.id); failed.add(song.id)
                }
            }
        }
        return track
    }

    private fun analyze(context: Context, song: Song, track: Track): Boolean {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, song.uri, null)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    trackIndex = i; format = f; break
                }
            }
            if (trackIndex < 0 || format == null) return false
            extractor.selectTrack(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return false
            val decoder = MediaCodec.createDecoderByType(mime)
            codec = decoder
            decoder.configure(format, null, null, 0)
            decoder.start()

            var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            var float = false

            // Loudness of the last few steps, to see what just rose above them
            val bassHistory = FloatArray(8)
            val fullHistory = FloatArray(8)
            var scale = 0.03f
            var onsetScale = 0.01f
            var bassPeak = 0.02f
            var lowPass = 0f
            var bassSum = 0f
            var fullSum = 0f
            var count = 0
            var hop = sampleRate * HOP_MS / 1000

            fun endStep() {
                val bass = sqrt(bassSum / count)
                val full = sqrt(fullSum / count)
                val steps = track.count
                if (steps < track.hits.size) {
                    var bassAvg = 0f
                    var fullAvg = 0f
                    val known = minOf(steps, 8)
                    for (k in 1..known) {
                        bassAvg += bassHistory[(steps - k) % 8]
                        fullAvg += fullHistory[(steps - k) % 8]
                    }
                    if (known > 0) { bassAvg /= known; fullAvg /= known }
                    val raw = max(0f, bass - bassAvg) + max(0f, full - fullAvg) * 0.6f
                    scale = max(max(scale * 0.9997f, raw), 0.02f)
                    bassHistory[steps % 8] = bass
                    fullHistory[steps % 8] = full
                    track.hits[steps] = (raw / (scale * 0.55f)).coerceIn(0f, 1f)
                    // The bass on its own, for the shake: a sharp number for kicks and a level
                    val bassOnset = max(0f, bass - bassAvg)
                    onsetScale = max(max(onsetScale * 0.9997f, bassOnset), 0.01f)
                    bassPeak = max(max(bassPeak * 0.9995f, bass), 0.02f)
                    track.kicks[steps] = (bassOnset / (onsetScale * 0.6f)).coerceIn(0f, 1f)
                    track.bass[steps] = (bass / bassPeak).coerceIn(0f, 1f)
                    track.count = steps + 1
                }
                bassSum = 0f; fullSum = 0f; count = 0
            }

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            while (!outputDone) {
                if (track.cancelled || Thread.currentThread().isInterrupted) return false
                if (!inputDone) {
                    val inIndex = decoder.dequeueInputBuffer(0)
                    if (inIndex >= 0) {
                        val buffer = decoder.getInputBuffer(inIndex)!!
                        val size = extractor.readSampleData(buffer, 0)
                        if (size < 0) {
                            decoder.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIndex = decoder.dequeueOutputBuffer(info, 2_000)
                when {
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val out = decoder.outputFormat
                        sampleRate = out.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = out.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        float = out.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                            out.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                        hop = sampleRate * HOP_MS / 1000
                    }
                    outIndex >= 0 -> {
                        val out = decoder.getOutputBuffer(outIndex)!!.order(ByteOrder.nativeOrder())
                        out.position(info.offset)
                        out.limit(info.offset + info.size)
                        val alpha = (2 * Math.PI * 160.0 / sampleRate).let { (it / (1 + it)).toFloat() }
                        if (float) {
                            val floats = out.asFloatBuffer()
                            while (floats.remaining() >= channels) {
                                var mono = 0f
                                for (c in 0 until channels) mono += floats.get()
                                mono /= channels
                                lowPass += alpha * (mono - lowPass)
                                bassSum += lowPass * lowPass
                                fullSum += mono * mono
                                if (++count >= hop) endStep()
                            }
                        } else {
                            val shorts = out.asShortBuffer()
                            while (shorts.remaining() >= channels) {
                                var mono = 0f
                                for (c in 0 until channels) mono += shorts.get() / 32768f
                                mono /= channels
                                lowPass += alpha * (mono - lowPass)
                                bassSum += lowPass * lowPass
                                fullSum += mono * mono
                                if (++count >= hop) endStep()
                            }
                        }
                        decoder.releaseOutputBuffer(outIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                }
            }
            return true
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}

/** How far behind the decoded position the sound you hear is. */
private const val OUTPUT_LATENCY_MS = 50L

/**
 * What the music is doing right now. As a [FloatState] it is a number from 0 to 1 that jumps on
 * every beat and fades out between them. The rest is for the shake: every kick drum hits a small
 * spring, so the picture is thrown in a new direction and rattles back to rest like a speaker
 * cone, the way a music video visualizer does.
 */
class Beat : FloatState {
    private val hit = mutableFloatStateOf(0f)
    override val floatValue: Float get() = hit.floatValue
    internal fun setHit(v: Float) { hit.floatValue = v }

    /** Sideways and up/down throw, in dp. */
    val x = mutableFloatStateOf(0f)
    val y = mutableFloatStateOf(0f)
    /** Tilt, in degrees. */
    val rotation = mutableFloatStateOf(0f)
    /** A spring that is thrown up by each kick: 0 at rest, about 1 on a strong hit. */
    val punch = mutableFloatStateOf(0f)
    /** How loud the bass is right now, 0 to 1, eased. */
    val bass = mutableFloatStateOf(0f)

    internal fun rest() {
        x.floatValue = 0f; y.floatValue = 0f; rotation.floatValue = 0f
        punch.floatValue = 0f; bass.floatValue = 0f
    }
}

/**
 * Follows the current song's beat. Only runs while [enabled] and the music plays; it is read where
 * it is drawn, so it never recomposes anything.
 */
@Composable
fun rememberBeat(song: Song?, enabled: Boolean): Beat {
    val beat = remember { Beat() }
    val context = LocalContext.current
    // Usually already running: the player starts it when the song loads
    val track = remember(song?.id, enabled) {
        if (enabled && song != null) BeatMap.request(context, song) else null
    }
    val playing = MusicPlayer.isPlaying
    LaunchedEffect(track, playing) {
        val t = track
        if (t == null || !playing) {
            while (beat.floatValue > 0.01f) {
                beat.setHit(beat.floatValue * 0.85f)
                beat.x.floatValue *= 0.8f
                beat.y.floatValue *= 0.8f
                beat.rotation.floatValue *= 0.8f
                beat.punch.floatValue *= 0.8f
                delay(16)
            }
            beat.setHit(0f)
            beat.rest()
            return@LaunchedEffect
        }
        var anchorPos = -1L
        var anchorNanos = 0L
        var lastNanos = 0L
        var value = 0f
        // The shake: a spring for each of sideways, up/down, tilt and punch
        var px = 0f; var vx = 0f
        var py = 0f; var vy = 0f
        var pr = 0f; var vr = 0f
        var pp = 0f; var vp = 0f
        var bassEased = 0f
        var lastKickNanos = 0L
        while (true) {
            withFrameNanos { now ->
                val pos = MusicPlayer.positionMs
                if (pos != anchorPos) {
                    val predicted = anchorPos + (now - anchorNanos) / 1_000_000L
                    if (anchorPos < 0L || kotlin.math.abs(pos - predicted) > 120L) {
                        // A seek or a new song: jump straight to it
                        anchorPos = pos; anchorNanos = now
                    } else {
                        // libVLC's time updates arrive in uneven steps; follow them softly so the
                        // beat does not stutter, and keep the clock running smoothly in between
                        anchorPos = predicted + ((pos - predicted) * 0.25f).toLong()
                        anchorNanos = now
                    }
                }
                val estimate = anchorPos + (now - anchorNanos) / 1_000_000L - OUTPUT_LATENCY_MS
                val index = (estimate / BeatMap.HOP_MS).toInt()
                val known = t.count
                // The numbers are ahead of the song, so a hit one step away is used already:
                // the pulse starts on the beat, not after it
                val hit = if (index in 1 until known - 1) {
                    max(max(t.hits[index], t.hits[index - 1]), t.hits[index + 1])
                } else 0f
                val kick = if (index in 1 until known - 1) {
                    max(max(t.kicks[index], t.kicks[index - 1]), t.kicks[index + 1])
                } else 0f
                val bassNow = if (index in 0 until known) t.bass[index] else 0f
                val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1e9f).coerceIn(0.001f, 0.1f)
                lastNanos = now
                // A softer hit that fades quickly: a pulse, not a shake
                value = max(hit * 0.85f, value * exp(-12f * dt))
                beat.setHit(value)

                // Louder bass makes every kick hit harder
                bassEased += (bassNow - bassEased) * (1f - exp(-9f * dt))
                if (kick >= 0.5f && now - lastKickNanos > 130_000_000L) {
                    lastKickNanos = now
                    val s = kick * (0.55f + 0.75f * bassEased)
                    val angle = Random.nextFloat() * 6.2831855f
                    vx += cos(angle) * 240f * s
                    vy += sin(angle) * 190f * s
                    vr += (if (Random.nextBoolean()) 1f else -1f) * 62f * s
                    vp += 20f * s
                }
                // Springs, stepped in small slices so a slow frame cannot blow them up
                val steps = ceil(dt / 0.008f).toInt().coerceIn(1, 5)
                val h = dt / steps
                repeat(steps) {
                    vx += (-1100f * px - 14f * vx) * h; px += vx * h
                    vy += (-1100f * py - 14f * vy) * h; py += vy * h
                    vr += (-1100f * pr - 12f * vr) * h; pr += vr * h
                    vp += (-900f * pp - 18f * vp) * h; pp += vp * h
                }
                px = px.coerceIn(-14f, 14f)
                py = py.coerceIn(-12f, 12f)
                pr = pr.coerceIn(-4f, 4f)
                pp = pp.coerceIn(-0.5f, 1.4f)
                beat.x.floatValue = px
                beat.y.floatValue = py
                beat.rotation.floatValue = pr
                beat.punch.floatValue = pp
                beat.bass.floatValue = bassEased
            }
        }
    }
    return beat
}
