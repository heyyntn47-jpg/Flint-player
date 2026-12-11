// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.player

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.flint.player.library.formatDuration
import org.videolan.libvlc.interfaces.IMedia
import java.io.File
import java.util.Locale

class InfoRow(val label: String, val value: String)

class InfoSection(val title: String, val rows: List<InfoRow>)

class MediaInfo(val sections: List<InfoSection>, val hdrNote: Boolean)

/**
 * Builds the technical specs shown in the Media info sheet.
 *
 * libVLC knows the codec, size, frame rate, channels and so on for every stream, and works for
 * every source (network too). It does not report HDR, color or the exact profile, so for local
 * files and http(s) streams Android's own MediaExtractor is asked for those as well.
 */
object MediaInfoLoader {

    private class Platform(
        val mime: String,
        val profile: Int,
        val level: Int,
        val transfer: Int,
        val standard: Int,
        val range: Int,
        val hdrStatic: Boolean,
        val frameRate: Float,
        val bitrate: Int,
        val rotation: Int
    )

    private class Source(val name: String?, val sizeBytes: Long, val container: String?, val overallBitrate: Int)

    // The same video is asked about again each time the sheet reopens
    private var cachedKey: String? = null
    private var cachedPlatform: Platform? = null
    private var cachedSource: Source? = null

    /** Call from a background thread. */
    fun load(context: Context, uriString: String?, tracks: List<IMedia.Track>, durationMs: Long): MediaInfo {
        val app = context.applicationContext
        val key = uriString.orEmpty()
        val platform: Platform?
        val source: Source?
        synchronized(this) {
            if (cachedKey != key) {
                cachedKey = key
                cachedPlatform = runCatching { readPlatform(app, uriString) }.getOrNull()
                cachedSource = runCatching { readSource(app, uriString) }.getOrNull()
            }
            platform = cachedPlatform
            source = cachedSource
        }

        val sections = ArrayList<InfoSection>()

        // ---------- General ----------
        val general = ArrayList<InfoRow>()
        source?.name?.let { general += InfoRow("File", it) }
        general += InfoRow("Container", source?.container ?: "Unknown")
        if ((source?.sizeBytes ?: 0L) > 0L) general += InfoRow("Size", formatSize(source!!.sizeBytes))
        if (durationMs > 0L) general += InfoRow("Duration", formatDuration(durationMs))
        val overall = when {
            (source?.overallBitrate ?: 0) > 0 -> source!!.overallBitrate
            (source?.sizeBytes ?: 0L) > 0L && durationMs > 0L ->
                (source!!.sizeBytes * 8_000L / durationMs).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            else -> 0
        }
        if (overall > 0) general += InfoRow("Overall bitrate", formatBitrate(overall))
        sections += InfoSection("General", general)

        // ---------- Video ----------
        val video = tracks.filterIsInstance<IMedia.VideoTrack>().firstOrNull()
        if (video != null) sections += InfoSection("Video", videoRows(video, platform))

        // ---------- Audio ----------
        val audio = tracks.filterIsInstance<IMedia.AudioTrack>()
        audio.forEachIndexed { index, track ->
            val title = if (audio.size > 1) "Audio ${index + 1}" else "Audio"
            sections += InfoSection(title, audioRows(track))
        }

        // ---------- Subtitles ----------
        val subs = tracks.filter { it.type == IMedia.Track.Type.Text }
        if (subs.isNotEmpty()) {
            sections += InfoSection(
                "Subtitles",
                subs.mapIndexed { i, t ->
                    InfoRow(
                        "Track ${i + 1}",
                        listOfNotNull(subtitleCodec(t.codec, t.originalCodec), language(t.language))
                            .joinToString(" \u00B7 ").ifEmpty { "Unknown" }
                    )
                }
            )
        }

        return MediaInfo(sections, hdrNote = video != null)
    }

    // ---------- Video ----------

    private fun videoRows(track: IMedia.VideoTrack, p: Platform?): List<InfoRow> {
        val rows = ArrayList<InfoRow>()
        val codecName = videoCodec(track.codec, track.originalCodec, p?.mime)
        rows += InfoRow("Codec", codecName)

        val profile = profileName(p, track)
        val level = levelName(p, track)
        if (profile != null || level != null) {
            rows += InfoRow(
                "Profile",
                listOfNotNull(profile, level?.let { "Level $it" }).joinToString(" \u00B7 ")
            )
        }
        bitDepth(p)?.let { rows += InfoRow("Bit depth", it) }

        if (track.width > 0 && track.height > 0) {
            rows += InfoRow("Resolution", "${track.width} \u00D7 ${track.height}")
            if (track.sarNum > 0 && track.sarDen > 0 && track.sarNum != track.sarDen) {
                rows += InfoRow("Pixel aspect", "${track.sarNum}:${track.sarDen}")
            }
        }

        val fps = when {
            track.frameRateNum > 0 && track.frameRateDen > 0 -> track.frameRateNum.toFloat() / track.frameRateDen
            (p?.frameRate ?: 0f) > 0f -> p!!.frameRate
            else -> 0f
        }
        if (fps > 0f) rows += InfoRow("Frame rate", formatFps(fps))

        val bitrate = if (track.bitrate > 0) track.bitrate else p?.bitrate ?: 0
        if (bitrate > 0) rows += InfoRow("Bitrate", formatBitrate(bitrate))

        rows += InfoRow("Dynamic range", dynamicRange(p))
        colorStandard(p)?.let { rows += InfoRow("Color space", it) }
        colorRange(p)?.let { rows += InfoRow("Color range", it) }
        if ((p?.rotation ?: 0) != 0) rows += InfoRow("Rotation", "${p!!.rotation}\u00B0")
        return rows
    }

    private fun dynamicRange(p: Platform?): String {
        if (p == null) return "Not reported"
        if (p.mime == "video/dolby-vision") return "Dolby Vision"
        val hdr10Plus = p.profile == 8192 && (p.mime == "video/hevc" || p.mime == "video/av01")
        return when (p.transfer) {
            6 -> if (hdr10Plus) "HDR10+ (PQ)" else "HDR10 (PQ)"
            7 -> "HLG"
            3 -> "SDR"
            1 -> "Linear"
            else -> if (p.hdrStatic) "HDR10 (PQ)" else "Not reported"
        }
    }

    private fun colorStandard(p: Platform?): String? = when (p?.standard) {
        1 -> "BT.709"
        2, 4 -> "BT.601"
        6 -> "BT.2020"
        else -> null
    }

    private fun colorRange(p: Platform?): String? = when (p?.range) {
        1 -> "Full"
        2 -> "Limited"
        else -> null
    }

    private fun videoCodec(codec: String?, original: String?, mime: String?): String {
        val c = (codec ?: "").trim().lowercase(Locale.ROOT)
        val o = (original ?: "").trim().lowercase(Locale.ROOT)
        return when {
            mime == "video/dolby-vision" -> "Dolby Vision (HEVC)"
            c == "h264" || c == "avc1" || o == "avc1" -> "H.264 / AVC"
            c == "hevc" || c == "hev1" || c == "hvc1" || o == "hvc1" || o == "hev1" -> "H.265 / HEVC"
            c == "av01" || c == "av1" -> "AV1"
            c == "vp90" || c == "vp09" || c == "vp9" -> "VP9"
            c == "vp80" || c == "vp8" -> "VP8"
            c == "mp4v" -> "MPEG-4 Visual"
            c == "mpgv" || c == "mp2v" -> "MPEG-1/2 Video"
            c == "wmv3" || c == "wvc1" || c == "wmv2" || c == "wmv1" -> "Windows Media Video"
            c == "div3" || c == "divx" || c == "dx50" || c == "xvid" -> c.uppercase(Locale.ROOT)
            c == "theo" -> "Theora"
            c == "vc1" -> "VC-1"
            c.isNotEmpty() -> c.uppercase(Locale.ROOT)
            o.isNotEmpty() -> o.uppercase(Locale.ROOT)
            else -> "Unknown"
        }
    }

    /** Name from Android's decoder profile when known, else from libVLC's codec-specific number. */
    private fun profileName(p: Platform?, track: IMedia.VideoTrack): String? {
        if (p != null && p.profile > 0) {
            val named = when (p.mime) {
                "video/avc" -> when (p.profile) {
                    1 -> "Baseline"; 2 -> "Main"; 4 -> "Extended"; 8 -> "High"
                    16 -> "High 10"; 32 -> "High 4:2:2"; 64 -> "High 4:4:4"
                    65536 -> "Constrained Baseline"; 524288 -> "Constrained High"
                    else -> null
                }
                "video/hevc" -> when (p.profile) {
                    1 -> "Main"; 2 -> "Main 10"; 4 -> "Main Still Picture"
                    4096 -> "Main 10 HDR10"; 8192 -> "Main 10 HDR10+"
                    else -> null
                }
                "video/x-vnd.on2.vp9" -> when (p.profile) {
                    1 -> "Profile 0"; 2 -> "Profile 1"; 4 -> "Profile 2"; 8 -> "Profile 3"
                    4096, 16384 -> "Profile 2 HDR"; 8192, 32768 -> "Profile 3 HDR"
                    else -> null
                }
                "video/av01" -> when (p.profile) {
                    1 -> "Main 8-bit"; 2 -> "Main 10-bit"
                    4096 -> "Main 10 HDR10"; 8192 -> "Main 10 HDR10+"
                    else -> null
                }
                else -> null
            }
            if (named != null) return named
        }
        val codec = (track.codec ?: "").lowercase(Locale.ROOT)
        return when {
            codec == "h264" -> when (track.profile) {
                66 -> "Baseline"; 77 -> "Main"; 88 -> "Extended"; 100 -> "High"
                110 -> "High 10"; 122 -> "High 4:2:2"; 244 -> "High 4:4:4 Predictive"
                else -> null
            }
            codec == "hevc" -> when (track.profile) {
                1 -> "Main"; 2 -> "Main 10"; 3 -> "Main Still Picture"; 4 -> "Range Extensions"
                else -> null
            }
            else -> null
        }
    }

    private fun levelName(p: Platform?, track: IMedia.VideoTrack): String? {
        val codec = (track.codec ?: "").lowercase(Locale.ROOT)
        val raw = track.level
        if (raw <= 0) return null
        return when (codec) {
            "h264" -> String.format(Locale.US, "%.1f", raw / 10f)
            "hevc" -> String.format(Locale.US, "%.1f", raw / 30f)
            else -> null
        }
    }

    private fun bitDepth(p: Platform?): String? {
        if (p == null || p.profile <= 0) return null
        return when (p.mime) {
            "video/avc" -> when (p.profile) { 16, 32, 64 -> "10-bit or more"; 1, 2, 4, 8, 65536, 524288 -> "8-bit"; else -> null }
            "video/hevc" -> when (p.profile) { 1, 4 -> "8-bit"; 2, 4096, 8192 -> "10-bit"; else -> null }
            "video/x-vnd.on2.vp9" -> when (p.profile) { 1, 2 -> "8-bit"; 4, 8, 4096, 8192, 16384, 32768 -> "10-bit or more"; else -> null }
            "video/av01" -> when (p.profile) { 1 -> "8-bit"; 2, 4096, 8192 -> "10-bit"; else -> null }
            else -> null
        }
    }

    // ---------- Audio ----------

    private fun audioRows(track: IMedia.AudioTrack): List<InfoRow> {
        val rows = ArrayList<InfoRow>()
        rows += InfoRow("Codec", audioCodec(track.codec, track.originalCodec))
        if (track.channels > 0) rows += InfoRow("Channels", channelLabel(track.channels))
        if (track.rate > 0) rows += InfoRow("Sample rate", formatHz(track.rate))
        if (track.bitrate > 0) rows += InfoRow("Bitrate", formatBitrate(track.bitrate))
        language(track.language)?.let { rows += InfoRow("Language", it) }
        return rows
    }

    private fun audioCodec(codec: String?, original: String?): String {
        val c = (codec ?: "").trim().lowercase(Locale.ROOT)
        val o = (original ?: "").trim().lowercase(Locale.ROOT)
        return when {
            c == "mp4a" || c == "aac" -> "AAC"
            c == "a52" || c == "ac3" || c == "ac-3" -> "Dolby Digital (AC-3)"
            c == "eac3" || c == "ec-3" -> "Dolby Digital Plus (E-AC-3)"
            c == "mlp" || c == "thd" || c == "truehd" || o == "mlp" -> "Dolby TrueHD"
            c == "dts" || c == "dtsh" || o == "dts" -> if (o.startsWith("dtsh") || c == "dtsh") "DTS-HD" else "DTS"
            c == "mpga" || c == "mp3" -> "MP3"
            c == "mp2" -> "MP2"
            c == "opus" -> "Opus"
            c == "vorb" || c == "vorbis" -> "Vorbis"
            c == "flac" -> "FLAC"
            c == "alac" -> "ALAC"
            c == "wma2" || c == "wma1" || c == "wmap" -> "Windows Media Audio"
            c.startsWith("pcm") || c == "s16l" || c == "s24l" || c == "s32l" || c == "fl32" || c == "u8" -> "PCM"
            c.isNotEmpty() -> c.uppercase(Locale.ROOT)
            else -> "Unknown"
        }
    }

    private fun subtitleCodec(codec: String?, original: String?): String {
        val c = (codec ?: "").trim().lowercase(Locale.ROOT)
        return when (c) {
            "ssa", "ass" -> "ASS/SSA"
            "subt", "srt" -> "SubRip (SRT)"
            "tx3g" -> "Timed Text (3GPP)"
            "wvtt" -> "WebVTT"
            "dvbs", "dvbsub" -> "DVB subtitles"
            "spu", "dvds" -> "DVD subtitles"
            "pgs", "pgssub", "bdsub" -> "PGS (Blu-ray)"
            "cc" -> "Closed captions"
            "usf" -> "USF"
            "" -> (original ?: "").uppercase(Locale.ROOT).ifEmpty { "Unknown" }
            else -> c.uppercase(Locale.ROOT)
        }
    }

    private fun channelLabel(n: Int): String = when (n) {
        1 -> "Mono"
        2 -> "Stereo"
        3 -> "2.1"
        4 -> "4.0"
        5 -> "5.0"
        6 -> "5.1"
        7 -> "6.1"
        8 -> "7.1"
        else -> "$n channels"
    }

    private fun language(raw: String?): String? {
        val code = raw?.trim().orEmpty()
        if (code.isEmpty() || code.equals("und", true) || code.equals("unknown", true)) return null
        val name = runCatching { Locale(code).displayLanguage }.getOrNull().orEmpty()
        return if (name.isNotEmpty() && !name.equals(code, true)) "$name ($code)" else code
    }

    // ---------- Android's view of the file ----------

    private fun readPlatform(context: Context, uriString: String?): Platform? {
        val uri = Uri.parse(uriString ?: return null)
        val scheme = uri.scheme ?: return null
        if (scheme != "content" && scheme != "file" && scheme != "http" && scheme != "https") return null

        val extractor = MediaExtractor()
        try {
            if (scheme == "http" || scheme == "https") extractor.setDataSource(uriString)
            else extractor.setDataSource(context, uri, null)

            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (!mime.startsWith("video/")) continue
                return Platform(
                    mime = mime,
                    profile = f.intOr(MediaFormat.KEY_PROFILE, 0),
                    level = f.intOr(MediaFormat.KEY_LEVEL, 0),
                    transfer = f.intOr(MediaFormat.KEY_COLOR_TRANSFER, 0),
                    standard = f.intOr(MediaFormat.KEY_COLOR_STANDARD, 0),
                    range = f.intOr(MediaFormat.KEY_COLOR_RANGE, 0),
                    hdrStatic = f.containsKey(MediaFormat.KEY_HDR_STATIC_INFO),
                    frameRate = f.floatOr(MediaFormat.KEY_FRAME_RATE, 0f),
                    bitrate = f.intOr(MediaFormat.KEY_BIT_RATE, 0),
                    rotation = f.intOr(MediaFormat.KEY_ROTATION, 0)
                )
            }
            return null
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun MediaFormat.intOr(key: String, fallback: Int): Int =
        if (containsKey(key)) runCatching { getInteger(key) }.getOrDefault(fallback) else fallback

    private fun MediaFormat.floatOr(key: String, fallback: Float): Float {
        if (!containsKey(key)) return fallback
        return runCatching { getFloat(key) }.getOrNull()
            ?: runCatching { getInteger(key).toFloat() }.getOrDefault(fallback)
    }

    private fun readSource(context: Context, uriString: String?): Source? {
        val uri = Uri.parse(uriString ?: return null)
        val scheme = uri.scheme

        var name: String? = null
        var size = 0L
        when (scheme) {
            "content" -> runCatching {
                context.contentResolver.query(
                    uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null
                )?.use { c ->
                    if (c.moveToFirst()) {
                        name = c.getString(0)
                        if (!c.isNull(1)) size = c.getLong(1)
                    }
                }
            }
            "file" -> uri.path?.let { path ->
                val file = File(path)
                name = file.name
                size = file.length()
            }
            else -> name = uri.lastPathSegment
        }

        var mime: String? = null
        var bitrate = 0
        if (scheme == "content" || scheme == "file") {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)
                bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    ?.toIntOrNull() ?: 0
            } catch (_: Exception) {
            } finally {
                runCatching { retriever.release() }
            }
        }
        return Source(name, size, containerName(mime, name), bitrate)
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
            "video/mpeg" -> "MPEG-PS"
            "video/x-flv" -> "FLV"
            "video/ogg", "application/ogg" -> "Ogg"
            else -> null
        }
        if (byMime != null) return byMime
        val ext = fileName?.substringAfterLast('.', "")?.lowercase(Locale.ROOT).orEmpty()
        return when (ext) {
            "" -> null
            "mkv" -> "Matroska (MKV)"
            "mp4", "m4v" -> "MP4"
            "mov" -> "QuickTime (MOV)"
            "ts", "m2ts", "mts" -> "MPEG-TS"
            "wmv", "asf" -> "ASF"
            else -> ext.uppercase(Locale.ROOT)
        }
    }

    // ---------- Formatting ----------

    private fun formatSize(bytes: Long): String {
        val gb = bytes / 1_073_741_824.0
        val mb = bytes / 1_048_576.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            else -> String.format(Locale.US, "%d KB", bytes / 1024)
        }
    }

    private fun formatBitrate(bitsPerSecond: Int): String =
        if (bitsPerSecond >= 1_000_000) String.format(Locale.US, "%.1f Mb/s", bitsPerSecond / 1_000_000f)
        else String.format(Locale.US, "%d kb/s", bitsPerSecond / 1000)

    private fun formatHz(hz: Int): String =
        if (hz % 1000 == 0) "${hz / 1000} kHz" else String.format(Locale.US, "%.1f kHz", hz / 1000f)

    private fun formatFps(fps: Float): String {
        val rounded = Math.round(fps)
        return if (kotlin.math.abs(fps - rounded) < 0.005f) "$rounded fps"
        else String.format(Locale.US, "%.3f fps", fps)
    }
}
