// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.library

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** One line of the info panel in the video menu. */
class DetailRow(val label: String, val value: String)

/**
 * The facts shown when you tap the three dots in a video's menu. Reads the file itself without
 * starting libVLC, so it opens at once. Call from a background thread.
 */
object VideoDetails {

    fun load(context: Context, video: VideoItem): List<DetailRow> {
        val rows = ArrayList<DetailRow>()
        rows += DetailRow("Name", video.name)
        if (video.path.isNotBlank()) rows += DetailRow("Location", video.path)
        else if (video.folder.isNotBlank()) rows += DetailRow("Folder", video.folder)
        rows += DetailRow("Size", formatSize(video.sizeBytes))
        if (video.durationMs > 0L) rows += DetailRow("Duration", formatDuration(video.durationMs))
        if (video.dateAddedSec > 0L) {
            rows += DetailRow("Added", formatDate(video.dateAddedSec * 1000L))
        }
        val modified = runCatching { File(video.path).lastModified() }.getOrDefault(0L)
        if (modified > 0L) rows += DetailRow("Modified", formatDate(modified))

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, video.uri)
            fun meta(key: Int) = retriever.extractMetadata(key)
            val w = meta(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = meta(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = meta(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (w > 0 && h > 0) {
                val (shownW, shownH) = if (rotation == 90 || rotation == 270) h to w else w to h
                rows += DetailRow("Resolution", "$shownW × $shownH")
            }
            meta(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()?.takeIf { it > 0 }?.let {
                rows += DetailRow("Bitrate", formatBitrate(it))
            }
            containerName(meta(MediaMetadataRetriever.METADATA_KEY_MIMETYPE), video.name)?.let {
                rows += DetailRow("Format", it)
            }
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, video.uri, null)
            var videoDone = false
            var audioDone = false
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") && !videoDone) {
                    videoDone = true
                    rows += DetailRow("Video codec", codecName(mime))
                    val fps = frameRate(f)
                    if (fps > 0f) rows += DetailRow("Frame rate", formatFps(fps))
                } else if (mime.startsWith("audio/") && !audioDone) {
                    audioDone = true
                    val channels = if (f.containsKey(MediaFormat.KEY_CHANNEL_COUNT))
                        runCatching { f.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }.getOrDefault(0) else 0
                    val rate = if (f.containsKey(MediaFormat.KEY_SAMPLE_RATE))
                        runCatching { f.getInteger(MediaFormat.KEY_SAMPLE_RATE) }.getOrDefault(0) else 0
                    val extra = listOfNotNull(
                        channelLabel(channels),
                        rate.takeIf { it > 0 }?.let { String.format(Locale.US, "%.1f kHz", it / 1000f) }
                    ).joinToString(", ")
                    rows += DetailRow("Audio", codecName(mime) + if (extra.isNotEmpty()) " ($extra)" else "")
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching { extractor.release() }
        }
        return rows
    }

    private fun frameRate(f: MediaFormat): Float {
        if (!f.containsKey(MediaFormat.KEY_FRAME_RATE)) return 0f
        return runCatching { f.getFloat(MediaFormat.KEY_FRAME_RATE) }.getOrNull()
            ?: runCatching { f.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }.getOrDefault(0f)
    }

    private fun formatFps(fps: Float): String {
        val rounded = Math.round(fps)
        return if (kotlin.math.abs(fps - rounded) < 0.005f) "$rounded fps"
        else String.format(Locale.US, "%.3f fps", fps)
    }

    private fun formatBitrate(bitsPerSecond: Int): String =
        if (bitsPerSecond >= 1_000_000) String.format(Locale.US, "%.1f Mb/s", bitsPerSecond / 1_000_000f)
        else String.format(Locale.US, "%d kb/s", bitsPerSecond / 1000)

    private fun formatDate(ms: Long): String =
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))

    private fun channelLabel(n: Int): String? = when (n) {
        0 -> null
        1 -> "mono"
        2 -> "stereo"
        6 -> "5.1"
        8 -> "7.1"
        else -> "$n channels"
    }

    private fun codecName(mime: String): String = when (mime.lowercase(Locale.ROOT)) {
        "video/avc" -> "H.264 (AVC)"
        "video/hevc" -> "H.265 (HEVC)"
        "video/av01" -> "AV1"
        "video/x-vnd.on2.vp9" -> "VP9"
        "video/x-vnd.on2.vp8" -> "VP8"
        "video/mp4v-es" -> "MPEG-4"
        "video/mpeg2" -> "MPEG-2"
        "video/3gpp" -> "H.263"
        "audio/mp4a-latm" -> "AAC"
        "audio/mpeg" -> "MP3"
        "audio/ac3" -> "AC-3"
        "audio/eac3" -> "E-AC-3"
        "audio/opus" -> "Opus"
        "audio/vorbis" -> "Vorbis"
        "audio/flac" -> "FLAC"
        "audio/raw" -> "PCM"
        else -> mime.substringAfter('/').uppercase(Locale.ROOT)
    }

    private fun containerName(mime: String?, fileName: String?): String? {
        val byMime = when (mime?.lowercase(Locale.ROOT)) {
            "video/mp4" -> "MP4"
            "video/x-matroska" -> "Matroska (MKV)"
            "video/webm" -> "WebM"
            "video/quicktime" -> "QuickTime (MOV)"
            "video/3gpp", "video/3gpp2" -> "3GP"
            "video/x-msvideo", "video/avi" -> "AVI"
            "video/mp2ts" -> "MPEG-TS"
            else -> null
        }
        if (byMime != null) return byMime
        val ext = fileName?.substringAfterLast('.', "")?.lowercase(Locale.ROOT).orEmpty()
        return if (ext.isEmpty()) null else ext.uppercase(Locale.ROOT)
    }
}
