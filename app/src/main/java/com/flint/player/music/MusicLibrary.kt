// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.music

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.flint.player.data.Prefs
import com.flint.player.widget.MusicWidgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private const val UNKNOWN_ARTIST = "Unknown artist"
private const val UNKNOWN_ALBUM = "Unknown album"

/** Everything the music tab shows comes from here. One copy for the whole app. */
object MusicLibrary {
    var songs by mutableStateOf<List<Song>>(emptyList())
        private set
    var albums by mutableStateOf<List<Album>>(emptyList())
        private set
    var artists by mutableStateOf<List<Artist>>(emptyList())
        private set
    var genres by mutableStateOf<List<Genre>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var loadedOnce by mutableStateOf(false)
        private set

    @Volatile
    private var byId: Map<Long, Song> = emptyMap()

    /** Every song on the phone, before the folder choice from settings is applied. */
    @Volatile
    private var all: List<Song> = emptyList()

    fun song(id: Long): Song? = byId[id]

    fun songsOf(ids: List<Long>): List<Song> = ids.mapNotNull { byId[it] }

    /** Applies the folder choice from settings (same one the video library uses). */
    suspend fun refilter() {
        val raw = all
        if (raw.isEmpty()) return
        withContext(Dispatchers.Default) { publish(raw) }
    }

    private fun publish(everything: List<Song>) {
        all = everything
        val list = everything.filterByFolders(Prefs.folderMode, Prefs.includedFolders, Prefs.excludedFolders)
        val newAlbums = list
            .groupBy { it.albumId to it.album }
            .map { (key, items) ->
                val ordered = items.sortedWith(compareBy({ it.track }, { it.title.lowercase() }))
                val artists = items.map { it.artist }.distinct()
                Album(
                    id = key.first,
                    name = key.second,
                    artist = if (artists.size == 1) artists.first() else "Various artists",
                    songs = ordered
                )
            }
            .sortedBy { it.name.lowercase() }
        val newArtists = list
            .groupBy { it.artist }
            .map { (name, items) -> Artist(name, items.sortedBy { it.title.lowercase() }) }
            .sortedBy { it.name.lowercase() }
        genres = list.filter { it.genre.isNotBlank() }.groupBy { it.genre }
            .map { (name, items) -> Genre(name, items.sortedBy { it.title.lowercase() }) }
            .sortedBy { it.name.lowercase() }
        byId = list.associateBy { it.id }
        songs = list
        albums = newAlbums
        artists = newArtists
        loadedOnce = true
    }

    /** Fills the list from the saved copy only, with no storage permission needed (used by the widgets). */
    suspend fun loadCachedIfEmpty(context: Context) {
        if (all.isNotEmpty()) return
        val app = context.applicationContext
        val cached = withContext(Dispatchers.IO) { MusicCache.read(app) }
        if (cached.isNotEmpty() && all.isEmpty()) withContext(Dispatchers.Default) { publish(cached) }
    }

    suspend fun reload(context: Context) {
        val app = context.applicationContext
        if (all.isEmpty()) {
            // The saved copy shows the list straight away
            val cached = withContext(Dispatchers.IO) { MusicCache.read(app) }
            if (cached.isNotEmpty()) withContext(Dispatchers.Default) { publish(cached) }
            loading = cached.isEmpty()
        }
        val fresh = withContext(Dispatchers.IO) { queryMusic(app) }
        if (fresh != all) {
            withContext(Dispatchers.IO) { MusicCache.write(app, fresh) }
            withContext(Dispatchers.Default) { publish(fresh) }
        }
        loading = false
        loadedOnce = true
        MusicWidgets.refresh(app)
    }
}

/** Same rule as for videos: 1 keeps only the chosen folders, 2 drops them. A folder matches only itself. */
fun List<Song>.filterByFolders(mode: Int, included: Set<String>, excluded: Set<String>): List<Song> = when (mode) {
    1 -> filter { com.flint.player.library.folderOf(it.path) in included }
    2 -> filter { com.flint.player.library.folderOf(it.path) !in excluded }
    else -> this
}

@Suppress("DEPRECATION")
fun queryMusic(context: Context): List<Song> {
    val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val projection = mutableListOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM,
        MediaStore.Audio.Media.ALBUM_ID,
        MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.DATA,
        MediaStore.Audio.Media.DATE_ADDED,
        MediaStore.Audio.Media.TRACK,
        MediaStore.Audio.Media.YEAR
    ).also { if (Build.VERSION.SDK_INT >= 30) it.add(MediaStore.Audio.Media.GENRE) }.toTypedArray()
    // Music only: no ringtones, alarms or voice recordings, and nothing shorter than 10 seconds
    val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 10000"
    val songs = mutableListOf<Song>()
    context.contentResolver.query(collection, projection, selection, null, null)?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
        val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
        val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
        val pathCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
        val dateCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
        val trackCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
        val yearCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
        val genreCol = if (Build.VERSION.SDK_INT >= 30) c.getColumnIndex(MediaStore.Audio.Media.GENRE) else -1
        while (c.moveToNext()) {
            val id = c.getLong(idCol)
            val artist = c.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
            val album = c.getString(albumCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
            songs += Song(
                id = id,
                uri = ContentUris.withAppendedId(collection, id),
                title = c.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Unknown title",
                artist = artist ?: UNKNOWN_ARTIST,
                album = album ?: UNKNOWN_ALBUM,
                albumId = c.getLong(albumIdCol),
                durationMs = c.getLong(durCol),
                path = c.getString(pathCol).orEmpty(),
                dateAddedSec = c.getLong(dateCol),
                // Some tags store the disc number in the thousands
                track = c.getInt(trackCol) % 1000,
                year = c.getInt(yearCol),
                genre = if (genreCol >= 0) c.getString(genreCol).orEmpty() else ""
            )
        }
    }
    return songs
}

private object MusicCache {
    private fun file(context: Context) = File(context.filesDir, "music_list.json")

    fun read(context: Context): List<Song> = runCatching {
        val f = file(context)
        if (!f.exists()) return emptyList()
        val array = JSONArray(f.readText())
        val base = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        List(array.length()) { i ->
            val o = array.getJSONObject(i)
            val id = o.getLong("id")
            Song(
                id = id,
                uri = ContentUris.withAppendedId(base, id),
                title = o.getString("title"),
                artist = o.getString("artist"),
                album = o.getString("album"),
                albumId = o.getLong("albumId"),
                durationMs = o.getLong("dur"),
                path = o.optString("path"),
                dateAddedSec = o.getLong("date"),
                track = o.getInt("track"),
                year = o.getInt("year"),
                genre = o.optString("genre")
            )
        }
    }.getOrDefault(emptyList())

    fun write(context: Context, songs: List<Song>) {
        runCatching {
            val array = JSONArray()
            songs.forEach { s ->
                array.put(
                    JSONObject()
                        .put("id", s.id).put("title", s.title).put("artist", s.artist)
                        .put("album", s.album).put("albumId", s.albumId).put("dur", s.durationMs)
                        .put("path", s.path).put("date", s.dateAddedSec)
                        .put("track", s.track).put("year", s.year).put("genre", s.genre)
                )
            }
            file(context).writeText(array.toString())
        }
    }
}

class MusicPermission(
    val granted: Boolean,
    val request: () -> Unit,
    val refresh: () -> Unit
)

/** Asks for audio access once and loads the library as soon as it is granted. */
@Composable
fun rememberMusicPermission(): MusicPermission {
    val context = LocalContext.current
    val permission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted = it }
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(granted, tick) {
        if (granted) MusicLibrary.reload(context)
    }
    return MusicPermission(
        granted = granted,
        request = { launcher.launch(permission) },
        refresh = { tick++ }
    )
}
