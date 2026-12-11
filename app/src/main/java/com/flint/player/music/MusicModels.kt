// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.music

import android.net.Uri

data class Song(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val path: String,
    val dateAddedSec: Long,
    val track: Int,
    val year: Int,
    val genre: String = ""
) {
    /**
     * Cache key for the cover. One per song: Android gives every song of a folder the same album
     * id when the files have no album tag, so keying by album showed one song's cover on all of
     * them. The covers of one real album are the same picture and just decode a bit more often.
     */
    val artKey: String get() = "song-$id"
}

data class Album(
    val id: Long,
    val name: String,
    val artist: String,
    val songs: List<Song>
) {
    val representative: Song get() = songs.first()
}

data class Artist(
    val name: String,
    val songs: List<Song>
) {
    val albumCount: Int get() = songs.map { it.albumId to it.album }.distinct().size
    val representative: Song get() = songs.first()
}

data class Genre(val name: String, val songs: List<Song>)

enum class MusicSort(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    ALBUM("Album"),
    DATE("Date added"),
    DURATION("Duration")
}

fun List<Song>.sortSongs(sort: MusicSort, ascending: Boolean): List<Song> {
    val comparator: Comparator<Song> = when (sort) {
        MusicSort.TITLE -> Comparator { a, b -> a.title.compareTo(b.title, ignoreCase = true) }
        MusicSort.ARTIST -> Comparator { a, b -> a.artist.compareTo(b.artist, ignoreCase = true) }
        MusicSort.ALBUM -> Comparator { a, b -> a.album.compareTo(b.album, ignoreCase = true) }
        MusicSort.DATE -> compareBy<Song> { it.dateAddedSec }
        MusicSort.DURATION -> compareBy<Song> { it.durationMs }
    }
    return sortedWith(if (ascending) comparator else comparator.reversed())
}

fun formatTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000).toInt()
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun formatTotal(ms: Long): String {
    val minutes = (ms / 60_000L).toInt()
    return if (minutes >= 60) "${minutes / 60} hr ${minutes % 60} min" else "$minutes min"
}
