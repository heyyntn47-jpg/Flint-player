// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.music

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import com.flint.player.widget.MusicWidgets
import org.json.JSONObject
import java.util.UUID

data class MusicPlaylist(val id: String, val name: String, val songIds: List<Long>)

/** Favorites, recently played and the music playlists. Small, so it lives in SharedPreferences. */
object MusicStore {
    private const val MAX_RECENT = 40
    private var prefs: SharedPreferences? = null
    private var appContext: Context? = null

    var favorites by mutableStateOf<Set<Long>>(emptySet())
        private set
    var recent by mutableStateOf<List<Long>>(emptyList())
        private set
    var playlists by mutableStateOf<List<MusicPlaylist>>(emptyList())
        private set

    /** How many times each song was played, for the "Most played" widget. */
    var playCounts by mutableStateOf<Map<Long, Int>>(emptyMap())
        private set

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences("flint_music", Context.MODE_PRIVATE)
        prefs = p
        appContext = context.applicationContext
        favorites = runCatching { parseIds(p.getString("favorites", null)).toSet() }.getOrDefault(emptySet())
        recent = runCatching { parseIds(p.getString("recent", null)) }.getOrDefault(emptyList())
        playlists = runCatching { parsePlaylists(p.getString("playlists", null)) }.getOrDefault(emptyList())
        playCounts = runCatching { parseCounts(p.getString("counts", null)) }.getOrDefault(emptyMap())
        // Songs played before counting existed start at one play, so the board is not empty after updating
        if (playCounts.isEmpty() && recent.isNotEmpty()) {
            playCounts = recent.filter { it >= 0 }.associateWith { 1 }
            saveCounts()
        }
    }

    // ---------- Favorites ----------

    fun isFavorite(id: Long) = id in favorites

    fun toggleFavorite(id: Long) {
        favorites = if (id in favorites) favorites - id else favorites + id
        prefs?.edit()?.putString("favorites", JSONArray(favorites.toList()).toString())?.apply()
        appContext?.let { MusicWidgets.refresh(it) }
    }

    // ---------- Recently played ----------

    /** [counted] is false when a song is only picked up again in the middle (not a new play). */
    fun recordPlayed(id: Long, counted: Boolean = true) {
        recent = (listOf(id) + recent.filter { it != id }).take(MAX_RECENT)
        prefs?.edit()?.putString("recent", JSONArray(recent).toString())?.apply()
        // Files opened from other apps have negative ids and are not part of the library
        if (counted && id >= 0) {
            playCounts = playCounts + (id to ((playCounts[id] ?: 0) + 1))
            saveCounts()
        }
    }

    /** Song ids with their play count, most played first. Ties go to the more recent song. */
    fun topPlayed(): List<Pair<Long, Int>> {
        val order = recent
        return playCounts.entries
            .sortedWith(
                compareByDescending<Map.Entry<Long, Int>> { it.value }
                    .thenBy { entry -> order.indexOf(entry.key).let { if (it < 0) Int.MAX_VALUE else it } }
            )
            .map { it.key to it.value }
    }

    private fun saveCounts() {
        val o = JSONObject()
        playCounts.forEach { (id, n) -> o.put(id.toString(), n) }
        prefs?.edit()?.putString("counts", o.toString())?.apply()
    }

    private fun parseCounts(raw: String?): Map<Long, Int> {
        if (raw == null) return emptyMap()
        val o = JSONObject(raw)
        val out = HashMap<Long, Int>()
        o.keys().forEach { key -> key.toLongOrNull()?.let { out[it] = o.getInt(key) } }
        return out
    }

    fun removeRecent(id: Long) {
        recent = recent.filter { it != id }
        prefs?.edit()?.putString("recent", JSONArray(recent).toString())?.apply()
    }

    fun clearRecent() {
        recent = emptyList()
        prefs?.edit()?.putString("recent", JSONArray(recent).toString())?.apply()
    }

    // ---------- Playlists ----------

    fun playlist(id: String): MusicPlaylist? = playlists.firstOrNull { it.id == id }

    fun createPlaylist(name: String, songIds: List<Long> = emptyList()): MusicPlaylist {
        val playlist = MusicPlaylist(UUID.randomUUID().toString(), name.trim().ifEmpty { "Untitled" }, songIds)
        playlists = playlists + playlist
        savePlaylists()
        return playlist
    }

    fun renamePlaylist(id: String, name: String) {
        playlists = playlists.map { if (it.id == id) it.copy(name = name.trim().ifEmpty { it.name }) else it }
        savePlaylists()
    }

    fun deletePlaylist(id: String) {
        playlists = playlists.filter { it.id != id }
        savePlaylists()
    }

    fun addToPlaylist(id: String, songIds: List<Long>) {
        playlists = playlists.map { p ->
            if (p.id != id) p else p.copy(songIds = p.songIds + songIds.filter { it !in p.songIds })
        }
        savePlaylists()
    }

    fun removeFromPlaylist(id: String, songId: Long) {
        playlists = playlists.map { p ->
            if (p.id != id) p else p.copy(songIds = p.songIds.filter { it != songId })
        }
        savePlaylists()
    }

    private fun savePlaylists() {
        val array = JSONArray()
        playlists.forEach { p ->
            array.put(
                JSONObject().put("id", p.id).put("name", p.name).put("songs", JSONArray(p.songIds))
            )
        }
        prefs?.edit()?.putString("playlists", array.toString())?.apply()
    }

    private fun parseIds(raw: String?): List<Long> {
        if (raw == null) return emptyList()
        val array = JSONArray(raw)
        return List(array.length()) { array.getLong(it) }
    }

    private fun parsePlaylists(raw: String?): List<MusicPlaylist> {
        if (raw == null) return emptyList()
        val array = JSONArray(raw)
        return List(array.length()) { i ->
            val o = array.getJSONObject(i)
            MusicPlaylist(o.getString("id"), o.getString("name"), parseIds(o.getJSONArray("songs").toString()))
        }
    }
}
