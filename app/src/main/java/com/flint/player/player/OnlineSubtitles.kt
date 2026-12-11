// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.player

import android.content.Context
import android.net.Uri
import com.flint.player.util.Logger
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/**
 * Finds and downloads subtitles from OpenSubtitles, so a video can get a subtitle without the
 * person leaving the player. It uses the public OpenSubtitles REST search, which needs no
 * account or key. Everything here is blocking: call it from a background thread.
 *
 * The downloaded file is handed to [SubtitleImport], the same path as "Add subtitle file", so
 * the encoding fix and the SRT / ASS handling are shared.
 */
object OnlineSubtitles {

    class Result(
        val fileName: String,
        val language: String,
        val format: String,
        val downloads: Int,
        val hearingImpaired: Boolean,
        val downloadUrl: String
    )

    sealed interface Search {
        class Found(val results: List<Result>) : Search
        object Empty : Search
        class Failed(val reason: String) : Search
    }

    /** Language choices in the search page: label to the OpenSubtitles language id. */
    val Languages: List<Pair<String, String>> = listOf(
        "English" to "eng", "Spanish" to "spa", "French" to "fre", "German" to "ger",
        "Portuguese" to "por", "Portuguese (BR)" to "pob", "Italian" to "ita", "Arabic" to "ara",
        "Hindi" to "hin", "Russian" to "rus", "Turkish" to "tur", "Chinese" to "chi",
        "Japanese" to "jpn", "Korean" to "kor", "Dutch" to "dut", "Polish" to "pol",
        "Indonesian" to "ind", "Vietnamese" to "vie", "Thai" to "tha", "Greek" to "ell",
        "Hebrew" to "heb"
    )

    /** The language id that matches the phone's language, English when there is no match. */
    fun deviceLanguageId(): String = when (Locale.getDefault().language) {
        "es" -> "spa"; "fr" -> "fre"; "de" -> "ger"; "pt" -> "por"; "it" -> "ita"; "ar" -> "ara"
        "hi" -> "hin"; "ru" -> "rus"; "tr" -> "tur"; "zh" -> "chi"; "ja" -> "jpn"; "ko" -> "kor"
        "nl" -> "dut"; "pl" -> "pol"; "id", "in" -> "ind"; "vi" -> "vie"; "th" -> "tha"
        "el" -> "ell"; "he", "iw" -> "heb"
        else -> "eng"
    }

    private const val BASE = "https://rest.opensubtitles.org/search"
    private const val AGENT = "TemporaryUserAgent"
    private const val MAX_DOWNLOAD = 5_000_000
    private const val MAX_RESULTS = 40

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val junk = setOf(
        "480p", "720p", "1080p", "1440p", "2160p", "4k", "uhd", "hdr", "hdr10", "x264", "x265",
        "h264", "h265", "hevc", "avc", "bluray", "bdrip", "brrip", "webrip", "web", "webdl",
        "hdrip", "dvdrip", "hdtv", "remux", "aac", "ac3", "dts", "ddp5", "10bit", "yify", "yts",
        "rarbg", "proper", "repack", "extended", "unrated", "multi", "dual"
    )
    private val episodeRegex = Regex("""[sS](\d{1,2})[ ._-]?[eE](\d{1,3})""")

    /** A search text from a file name: "The.Matrix.1999.1080p.BluRay.x264.mkv" becomes "the matrix". */
    fun cleanTitle(raw: String): String {
        var text = raw.trim().substringAfterLast('/')
        val dot = text.lastIndexOf('.')
        if (dot > 0 && text.length - dot <= 5) text = text.substring(0, dot)
        val words = ArrayList<String>()
        for (word in text.split(Regex("""[^\p{L}\p{N}']+""")).filter { it.isNotEmpty() }) {
            val lower = word.lowercase(Locale.ROOT)
            val isYear = lower.length == 4 && lower.toIntOrNull()?.let { it in 1900..2099 } == true
            if (words.isNotEmpty() && (isYear || lower in junk || episodeRegex.matches(word))) {
                // Keep a season and episode marker, drop everything after the title
                if (episodeRegex.matches(word)) words.add(word)
                break
            }
            words.add(word)
        }
        return words.joinToString(" ").ifBlank { raw.trim() }
    }

    /** Searches by name. A "S01E02" marker in [query] is sent as a season and episode. */
    fun search(query: String, languageId: String): Search {
        val text = query.trim()
        if (text.isEmpty()) return Search.Empty
        val episode = episodeRegex.find(text)
        val name = (if (episode != null) text.removeRange(episode.range) else text)
            .trim().lowercase(Locale.ROOT)
        if (name.isEmpty()) return Search.Empty

        // The API wants its path parts in alphabetical order
        val path = buildString {
            append(BASE)
            if (episode != null) append("/episode-").append(episode.groupValues[2].toInt())
            append("/query-").append(Uri.encode(name))
            if (episode != null) append("/season-").append(episode.groupValues[1].toInt())
            append("/sublanguageid-").append(languageId)
        }
        return try {
            val request = Request.Builder().url(path)
                .header("User-Agent", AGENT)
                .header("X-User-Agent", AGENT)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Logger.warn("OnlineSubtitles", "search answered ${response.code}")
                    return Search.Failed(
                        if (response.code == 429) "Too many searches, try again in a minute"
                        else "OpenSubtitles didn't answer (${response.code})"
                    )
                }
                val body = response.body?.string().orEmpty()
                val list = parse(body)
                if (list.isEmpty()) Search.Empty else Search.Found(list)
            }
        } catch (e: Exception) {
            Logger.warn("OnlineSubtitles", "search failed: ${e.message}")
            Search.Failed("Couldn't reach OpenSubtitles. Check your connection")
        }
    }

    private fun parse(body: String): List<Result> {
        val array = runCatching { JSONArray(body) }.getOrNull() ?: return emptyList()
        val out = ArrayList<Result>()
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val url = o.optString("SubDownloadLink")
            if (url.isBlank()) continue
            val format = o.optString("SubFormat").lowercase(Locale.ROOT).ifBlank { "srt" }
            out.add(
                Result(
                    fileName = o.optString("SubFileName").ifBlank { o.optString("MovieName") },
                    language = o.optString("LanguageName").ifBlank { o.optString("SubLanguageID") },
                    format = format,
                    downloads = o.optString("SubDownloadsCnt").toIntOrNull() ?: 0,
                    hearingImpaired = o.optString("SubHearingImpaired") == "1",
                    downloadUrl = url
                )
            )
        }
        // Text formats the player reads first, then the most downloaded
        return out.sortedWith(
            compareByDescending<Result> { it.format in setOf("srt", "ass", "ssa", "vtt") }
                .thenByDescending { it.downloads }
        ).take(MAX_RESULTS)
    }

    /**
     * Downloads [result] into the cache and returns the file, or null when it failed. The file
     * is raw: [SubtitleImport] converts and cleans it afterwards.
     */
    fun download(context: Context, result: Result): File? {
        return try {
            val request = Request.Builder().url(result.downloadUrl)
                .header("User-Agent", AGENT)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val raw = response.body?.byteStream()?.use { readUpTo(it, MAX_DOWNLOAD) } ?: return null
                // The files are served gzipped
                val bytes = if (raw.size > 2 && raw[0] == 0x1F.toByte() && raw[1] == 0x8B.toByte()) {
                    GZIPInputStream(raw.inputStream()).use { readUpTo(it, MAX_DOWNLOAD) }
                } else raw
                if (bytes.isEmpty()) return null
                val dir = File(context.cacheDir, "subs").apply { mkdirs() }
                val ext = result.format.filter { it.isLetterOrDigit() }.ifBlank { "srt" }
                File(dir, "online-${System.currentTimeMillis()}.$ext").also { it.writeBytes(bytes) }
            }
        } catch (e: Exception) {
            Logger.warn("OnlineSubtitles", "download failed: ${e.message}")
            null
        }
    }

    private fun readUpTo(input: InputStream, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (total < limit) {
            val read = input.read(buffer, 0, minOf(buffer.size, limit - total))
            if (read < 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toByteArray()
    }
}
