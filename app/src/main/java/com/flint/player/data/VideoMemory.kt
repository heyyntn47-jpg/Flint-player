// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject
import java.io.File

/** What the person chose for one video: audio, subtitle, timing and aspect. null = never chosen. */
data class VideoSettings(
    val audioId: Int? = null,
    val audioName: String? = null,
    /** -1 = subtitles were switched off. */
    val subtitleId: Int? = null,
    val subtitleName: String? = null,
    /** A subtitle file the person added, copied somewhere that is not cleared. */
    val externalSubtitle: String? = null,
    val subtitleDelayMs: Long = 0L,
    val audioDelayMs: Long = 0L,
    val aspect: Int? = null
)

/**
 * Remembers the audio track, subtitle, delays and aspect used for each video, so the same
 * choices come back the next time that video opens. Keeps the 400 most recent videos.
 */
object VideoMemory {
    private const val KEY = "video_settings"
    private const val MAX = 400
    private var prefs: SharedPreferences? = null
    private var dir: File? = null

    // Insertion order = oldest first, so the oldest is dropped when the list is full
    private val map = LinkedHashMap<String, VideoSettings>()

    fun init(context: Context) {
        val app = context.applicationContext
        prefs = app.getSharedPreferences("flint_video_memory", Context.MODE_PRIVATE)
        // In the cache folder on purpose: "Clear cache" (here or in Android) removes these too
        dir = File(app.cacheDir, "remembered_subs").apply { mkdirs() }
        runCatching {
            val root = JSONObject(prefs?.getString(KEY, null) ?: return@runCatching)
            for (uri in root.keys()) {
                val o = root.getJSONObject(uri)
                map[uri] = VideoSettings(
                    audioId = o.takeIf { it.has("aId") }?.getInt("aId"),
                    audioName = o.optString("aName").ifEmpty { null },
                    subtitleId = o.takeIf { it.has("sId") }?.getInt("sId"),
                    subtitleName = o.optString("sName").ifEmpty { null },
                    externalSubtitle = o.optString("ext").ifEmpty { null },
                    subtitleDelayMs = o.optLong("sDelay"),
                    audioDelayMs = o.optLong("aDelay"),
                    aspect = o.takeIf { it.has("aspect") }?.getInt("aspect")
                )
            }
        }
    }

    @Synchronized
    fun get(uri: String): VideoSettings? = map[uri]

    @Synchronized
    fun update(uri: String, change: (VideoSettings) -> VideoSettings) {
        val next = change(map.remove(uri) ?: VideoSettings())
        map[uri] = next
        while (map.size > MAX) {
            val oldest = map.keys.first()
            map.remove(oldest)?.externalSubtitle?.let { runCatching { File(it).delete() } }
        }
        save()
    }

    /** Copies a subtitle file into its own folder, so the 24-hour clean-up of the import folder doesn't remove it. Returns its path. */
    fun keepSubtitle(videoUri: String, source: File): String? = runCatching {
        val target = File(dir ?: return null, "${videoUri.hashCode().toUInt()}.${source.extension.ifEmpty { "srt" }}")
        source.copyTo(target, overwrite = true)
        target.absolutePath
    }.getOrNull()

    fun subtitleCacheSize(): Long = dir?.listFiles()?.sumOf { it.length() } ?: 0L

    /** Deletes the kept subtitle files and forgets them; the other remembered choices stay. */
    @Synchronized
    fun clearSubtitleFiles() {
        dir?.listFiles()?.forEach { it.delete() }
        for (key in map.keys.toList()) {
            val s = map[key] ?: continue
            if (s.externalSubtitle != null) map[key] = s.copy(externalSubtitle = null)
        }
        save()
    }

    fun clear() {
        synchronized(this) {
            map.clear()
            dir?.listFiles()?.forEach { it.delete() }
            save()
        }
    }

    private fun save() {
        val root = JSONObject()
        for ((uri, s) in map) {
            root.put(uri, JSONObject().apply {
                s.audioId?.let { put("aId", it) }
                s.audioName?.let { put("aName", it) }
                s.subtitleId?.let { put("sId", it) }
                s.subtitleName?.let { put("sName", it) }
                s.externalSubtitle?.let { put("ext", it) }
                if (s.subtitleDelayMs != 0L) put("sDelay", s.subtitleDelayMs)
                if (s.audioDelayMs != 0L) put("aDelay", s.audioDelayMs)
                s.aspect?.let { put("aspect", it) }
            })
        }
        prefs?.edit()?.putString(KEY, root.toString())?.apply()
    }
}
