// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.music

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/** Loads and caches album covers. One cover per album, in the size first asked for. */
object MusicArt {
    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 8 / 1024).toInt()
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }
    private val seeds = HashMap<String, Color>()
    // When a cover was not found, so it is only tried again after a while (a file that was still
    // being copied, or a busy system, no longer leaves the note icon until the app restarts)
    private val missing = HashMap<String, Long>()
    private const val RETRY_MS = 20_000L

    private val dispatcher = Executors.newFixedThreadPool(3) { task ->
        Thread(task, "music-art").apply { priority = Thread.NORM_PRIORITY - 1 }
    }.asCoroutineDispatcher()

    private fun key(song: Song, px: Int) = "${song.artKey}@$px"

    fun cached(song: Song, px: Int): Bitmap? = cache.get(key(song, px))

    fun seed(song: Song): Color? = synchronized(seeds) { seeds[song.artKey] }

    suspend fun load(context: Context, song: Song, px: Int): Bitmap? {
        val k = key(song, px)
        cache.get(k)?.let { return it }
        val failedAt = synchronized(missing) { missing[k] }
        if (failedAt != null && System.currentTimeMillis() - failedAt < RETRY_MS) return null
        return withContext(dispatcher) {
            cache.get(k)?.let { return@withContext it }
            val bitmap = decode(context.applicationContext, song, px)
            if (bitmap == null) {
                synchronized(missing) { missing[k] = System.currentTimeMillis() }
            } else {
                synchronized(missing) { missing.remove(k) }
                cache.put(k, bitmap)
                synchronized(seeds) {
                    if (song.artKey !in seeds) seeds[song.artKey] = dominantColor(bitmap)
                }
            }
            bitmap
        }
    }

    /**
     * Looks for this song's own cover first (the picture inside the file, then Android's
     * thumbnail for the file), and only then for a cover picture next to it in its folder. The
     * album-wide Android cover is the last resort, and only for songs that are really on an album.
     */
    private fun decode(app: Context, song: Song, px: Int): Bitmap? {
        var bitmap: Bitmap? = embedded(app, song, px)
        if (bitmap == null && Build.VERSION.SDK_INT >= 29) {
            bitmap = runCatching { app.contentResolver.loadThumbnail(song.uri, Size(px, px), null) }.getOrNull()
        }
        if (bitmap == null) bitmap = folderCover(song, px)
        if (bitmap == null && song.albumId > 0) {
            val uri = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), song.albumId)
            bitmap = runCatching {
                app.contentResolver.openInputStream(uri)?.use { sampled(it.readBytes(), px) }
            }.getOrNull()
        }
        val found = bitmap ?: return null
        return squareCrop(found, px)
    }

    private fun embedded(app: Context, song: Song, px: Int): Bitmap? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(app, song.uri)
            retriever.embeddedPicture?.let { sampled(it, px) }
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrNull()

    private val coverNames = listOf("cover", "folder", "front", "albumart", "album", "artwork")
    private val coverTypes = listOf("jpg", "jpeg", "png", "webp")

    /** A cover.jpg, folder.jpg and the like in the song's folder. */
    private fun folderCover(song: Song, px: Int): Bitmap? = runCatching {
        val dir = java.io.File(song.path).parentFile ?: return@runCatching null
        val files = dir.listFiles() ?: return@runCatching null
        val match = files.firstOrNull { f ->
            f.isFile && f.nameWithoutExtension.lowercase() in coverNames &&
                f.extension.lowercase() in coverTypes
        } ?: return@runCatching null
        sampled(match.readBytes(), px)
    }.getOrNull()

    /** Decodes a picture at about the size needed, so a huge cover can't run the app out of memory. */
    private fun sampled(bytes: ByteArray, px: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        val side = minOf(bounds.outWidth, bounds.outHeight)
        while (side / (sample * 2) >= px) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    /**
     * Cuts the biggest centered square out of the cover (so wide or tall images are cropped from
     * the middle instead of being squashed), then shrinks it when it is much bigger than needed.
     */
    private fun squareCrop(src: Bitmap, px: Int): Bitmap {
        var out = src
        val side = minOf(src.width, src.height)
        if (src.width != src.height && side > 0) {
            out = runCatching {
                Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
            }.getOrDefault(src)
        }
        if (out.width > px * 2) {
            out = runCatching { Bitmap.createScaledBitmap(out, px, px, true) }.getOrDefault(out)
        }
        return out
    }

    /** The most colorful, not too dark or too light, color of the cover. Seeds the player theme. */
    fun dominantColor(source: Bitmap): Color {
        val side = 32
        val small = runCatching { Bitmap.createScaledBitmap(source, side, side, true) }.getOrNull()
            ?: return Color(0xFF6750A4)
        val pixels = IntArray(side * side)
        small.getPixels(pixels, 0, side, 0, 0, side, side)
        val buckets = 12
        val weight = FloatArray(buckets)
        val r = FloatArray(buckets)
        val g = FloatArray(buckets)
        val b = FloatArray(buckets)
        var avgR = 0f; var avgG = 0f; var avgB = 0f
        val hsv = FloatArray(3)
        for (p in pixels) {
            avgR += AndroidColor.red(p); avgG += AndroidColor.green(p); avgB += AndroidColor.blue(p)
            AndroidColor.colorToHSV(p, hsv)
            if (hsv[1] < 0.18f || hsv[2] < 0.20f || hsv[2] > 0.97f) continue
            val w = hsv[1] * hsv[2]
            val bucket = (hsv[0] / (360f / buckets)).toInt().coerceIn(0, buckets - 1)
            weight[bucket] += w
            r[bucket] += AndroidColor.red(p) * w
            g[bucket] += AndroidColor.green(p) * w
            b[bucket] += AndroidColor.blue(p) * w
        }
        var best = 0
        for (i in 1 until buckets) if (weight[i] > weight[best]) best = i
        return if (weight[best] > 0.5f) {
            Color(r[best] / weight[best] / 255f, g[best] / weight[best] / 255f, b[best] / weight[best] / 255f)
        } else {
            val n = pixels.size
            Color(avgR / n / 255f, avgG / n / 255f, avgB / n / 255f)
        }
    }
}

/** The cover of [song] as state. Shows whatever is cached right away, then loads. */
@Composable
fun rememberSongArt(song: Song?, px: Int): State<Bitmap?> {
    val context = LocalContext.current
    return produceState<Bitmap?>(
        initialValue = song?.let { MusicArt.cached(it, px) },
        key1 = song?.artKey,
        key2 = px
    ) {
        value = if (song == null) null else MusicArt.cached(song, px) ?: MusicArt.load(context, song, px)
    }
}

/** A rounded cover with a tonal note icon while there is none. */
@Composable
fun SongArt(
    song: Song?,
    modifier: Modifier = Modifier,
    size: Dp = Dp.Unspecified,
    shape: Shape = RoundedCornerShape(14.dp),
    px: Int = 256
) {
    val scheme = MaterialTheme.colorScheme
    val art by rememberSongArt(song, px)
    Box(
        modifier = (if (size != Dp.Unspecified) modifier.size(size) else modifier)
            .clip(shape)
            .background(scheme.secondaryContainer),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = art
        if (bitmap != null) {
            val image = remember(bitmap) { bitmap.asImageBitmap() }
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.Filled.MusicNote,
                contentDescription = null,
                tint = scheme.onSecondaryContainer,
                modifier = Modifier.size(if (size != Dp.Unspecified) size * 0.45f else 72.dp)
            )
        }
    }
}
