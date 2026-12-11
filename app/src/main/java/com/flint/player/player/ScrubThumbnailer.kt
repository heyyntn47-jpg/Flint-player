// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/**
 * Small preview pictures for the seekbar. Frames are read from the video file with
 * [MediaMetadataRetriever] on one background thread, snapped to keyframes so each one is quick,
 * and kept in a small cache so dragging back over the same spot is instant.
 *
 * Works for files on the phone and for http(s) links. Other network sources (smb, ftp, ...) have
 * no preview; the seekbar then shows only the time.
 */
class ScrubThumbnailer(private val context: Context, private val uri: Uri) {

    private val executor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "flint-scrub-thumb").apply { priority = Thread.MIN_PRIORITY }
    }
    private val dispatcher = executor.asCoroutineDispatcher()

    private val cache = object : LruCache<Long, Bitmap>(48) {}
    private var retriever: MediaMetadataRetriever? = null
    private var opened = false
    private var failed = false
    private var frameWidth = THUMB_WIDTH
    private var frameHeight = THUMB_WIDTH * 9 / 16

    /** True when this source can give previews at all. */
    val supported: Boolean
        get() = when (uri.scheme?.lowercase()) {
            "content", "file", "http", "https" -> !failed
            else -> false
        }

    /** The picture nearest to [positionMs], or null when none could be made. */
    suspend fun frameAt(positionMs: Long): Bitmap? {
        if (!supported) return null
        val bucket = positionMs / BUCKET_MS
        cache.get(bucket)?.let { return it }
        return withContext(dispatcher) {
            cache.get(bucket)?.let { return@withContext it }
            val r = open() ?: return@withContext null
            val bitmap = runCatching { grab(r, bucket * BUCKET_MS) }.getOrNull()
            if (bitmap != null) cache.put(bucket, bitmap)
            bitmap
        }
    }

    private fun open(): MediaMetadataRetriever? {
        if (opened) return retriever
        opened = true
        val r = MediaMetadataRetriever()
        try {
            when (uri.scheme?.lowercase()) {
                "http", "https" -> r.setDataSource(uri.toString(), HashMap())
                else -> r.setDataSource(context.applicationContext, uri)
            }
            val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (w > 0 && h > 0) {
                val (shownW, shownH) = if (rotation == 90 || rotation == 270) h to w else w to h
                frameWidth = THUMB_WIDTH
                frameHeight = (THUMB_WIDTH * shownH / shownW).coerceIn(48, 360)
            }
            retriever = r
        } catch (e: Exception) {
            failed = true
            runCatching { r.release() }
        }
        return retriever
    }

    private fun grab(r: MediaMetadataRetriever, ms: Long): Bitmap? {
        val timeUs = ms * 1000L
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            r.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, frameWidth, frameHeight)
        } else {
            val frame = r.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return null
            val scaled = Bitmap.createScaledBitmap(frame, frameWidth, frameHeight, true)
            if (scaled !== frame) frame.recycle()
            scaled
        }
    }

    /** Aspect ratio of the pictures, known after the first one was made. */
    val aspect: Float get() = frameWidth.toFloat() / frameHeight

    fun release() {
        executor.execute {
            runCatching { retriever?.release() }
            retriever = null
        }
        executor.shutdown()
    }

    private companion object {
        const val THUMB_WIDTH = 240
        /** Positions closer than this share one picture. */
        const val BUCKET_MS = 2_000L
    }
}
