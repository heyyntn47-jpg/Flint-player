// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import com.flint.player.data.Prefs
import android.view.View
import android.widget.RemoteViews
import com.flint.player.R
import com.flint.player.music.MusicArt
import com.flint.player.music.MusicLibrary
import com.flint.player.music.MusicPlayer
import com.flint.player.music.MusicStore
import com.flint.player.music.Song
import com.flint.player.util.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Builds and pushes the home screen widgets: the music controls (two sizes) and the
 * "Most played" board. Colors come from the Material You palette on Android 12+, and from the
 * Material 3 baseline colors on older phones (see the widget_colors.xml files in res).
 */
object MusicWidgets {
    const val ACTION_TOGGLE = "com.flint.player.WIDGET_TOGGLE"
    const val ACTION_NEXT = "com.flint.player.WIDGET_NEXT"
    const val ACTION_PREVIOUS = "com.flint.player.WIDGET_PREVIOUS"
    const val ACTION_FAVORITE = "com.flint.player.WIDGET_FAVORITE"
    const val ACTION_PLAY_SONG = "com.flint.player.WIDGET_PLAY_SONG"
    const val ACTION_PLAY_TOP = "com.flint.player.WIDGET_PLAY_TOP"
    const val EXTRA_SONG_ID = "song_id"

    private const val TAG = "MusicWidgets"
    private const val TOP_ROWS = 5

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var job: Job? = null

    // What each widget showed the last time it was drawn
    private val drawn = java.util.concurrent.ConcurrentHashMap<String, String>()

    private val rowIds = intArrayOf(R.id.w_row1, R.id.w_row2, R.id.w_row3, R.id.w_row4, R.id.w_row5)
    private val rankIds = intArrayOf(R.id.w_rank1, R.id.w_rank2, R.id.w_rank3, R.id.w_rank4, R.id.w_rank5)
    private val artIds = intArrayOf(R.id.w_art1, R.id.w_art2, R.id.w_art3, R.id.w_art4, R.id.w_art5)
    private val titleIds = intArrayOf(R.id.w_title1, R.id.w_title2, R.id.w_title3, R.id.w_title4, R.id.w_title5)
    private val artistIds = intArrayOf(R.id.w_artist1, R.id.w_artist2, R.id.w_artist3, R.id.w_artist4, R.id.w_artist5)
    private val countIds = intArrayOf(R.id.w_count1, R.id.w_count2, R.id.w_count3, R.id.w_count4, R.id.w_count5)

    /** Asks for every placed widget to be redrawn. Quick repeated calls are merged into one. */
    fun refresh(context: Context) {
        val app = context.applicationContext
        job?.cancel()
        job = scope.launch {
            delay(150)
            runCatching { updateAll(app) }.onFailure { Logger.warn(TAG, "Could not update the widgets", it) }
        }
    }

    /** The most played songs that are still in the library, with how often each was played. */
    fun topSongs(limit: Int): List<Pair<Song, Int>> =
        MusicStore.topPlayed()
            .mapNotNull { (id, count) -> MusicLibrary.song(id)?.let { it to count } }
            .take(limit)

    /** The song the widget shows when nothing is queued: the last one that was played. */
    fun lastPlayed(): Song? = MusicStore.recent.firstNotNullOfOrNull { MusicLibrary.song(it) }

    private suspend fun updateAll(app: Context) {
        val manager = AppWidgetManager.getInstance(app)
        val nowIds = manager.getAppWidgetIds(ComponentName(app, NowPlayingWidget::class.java))
        val compactIds = manager.getAppWidgetIds(ComponentName(app, CompactWidget::class.java))
        val topIds = manager.getAppWidgetIds(ComponentName(app, TopPlayedWidget::class.java))
        if (nowIds.isEmpty() && compactIds.isEmpty() && topIds.isEmpty()) return

        // The saved song list is enough here: the widgets work without opening the app first
        MusicLibrary.loadCachedIfEmpty(app)

        // Covers are read first: their colors are part of what each widget shows
        val accentFor: (Song?) -> Int? = { song -> if (!Prefs.musicAccent || song == null) null else MusicArt.seed(song)?.toArgb() }
        val night = isNight(app)

        // A widget is only redrawn when what it shows has changed (song, play state, heart, cover
        // color, theme, play counts, widget size). Seeking, for example, asks for a refresh many
        // times but changes nothing on screen, so it saves battery on older phones.
        if (nowIds.isNotEmpty() || compactIds.isNotEmpty()) {
            val song = MusicPlayer.current ?: lastPlayed()
            val playing = MusicPlayer.current != null && MusicPlayer.isPlaying
            val favorite = song != null && MusicStore.isFavorite(song.id)
            val nowArt = if (nowIds.isNotEmpty()) art(app, song, 256) else null
            val compactArt = if (compactIds.isNotEmpty()) art(app, song, 128) else null
            val accent = accentFor(song)
            val palette = accent?.let { paletteFor(app, it, night) }
            val nowSig = "${nowIds.joinToString()}|${song?.id}|$playing|$favorite|$accent|$night"
            val compactSig = "${compactIds.joinToString()}|${song?.id}|$playing|$accent|$night"
            if (nowIds.isNotEmpty() && needsDraw("now", nowSig)) {
                val views = RemoteViews(app.packageName, R.layout.widget_now_playing)
                bindPlayer(app, views, song, playing, nowArt, palette)
                bindFavorite(app, views, favorite, palette)
                bindPrevious(app, views, palette)
                manager.updateAppWidget(nowIds, views)
                drawn["now"] = nowSig
            }
            if (compactIds.isNotEmpty() && needsDraw("compact", compactSig)) {
                val views = RemoteViews(app.packageName, R.layout.widget_compact)
                bindPlayer(app, views, song, playing, compactArt, palette)
                manager.updateAppWidget(compactIds, views)
                drawn["compact"] = compactSig
            }
        }

        if (topIds.isNotEmpty()) {
            val entries = topSongs(TOP_ROWS)
            val arts = entries.map { art(app, it.first, 128) }
            // The board takes its colors from its first (most played) song
            val accent = accentFor(entries.firstOrNull()?.first)
            val palette = accent?.let { paletteFor(app, it, night) }
            val content = entries.joinToString(",") { "${it.first.id}:${it.second}" }
            val rowsById = topIds.associateWith { rowsFor(manager.getAppWidgetOptions(it)) }
            val sigs = topIds.associateWith { "$content|${rowsById.getValue(it)}|$accent|$night" }
            val stale = topIds.filter { needsDraw("top$it", sigs.getValue(it)) }
            for (id in stale) {
                manager.updateAppWidget(id, topViews(app, entries, arts, rowsById.getValue(id), palette))
                drawn["top$id"] = sigs.getValue(id)
            }
        }
    }

    private fun isNight(app: Context): Boolean =
        (app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    /**
     * Tonal colors made from the cover color, like the music player's own theme but without the
     * full Material scheme (the widgets are drawn by the launcher, not by Compose).
     */
    private class WidgetPalette(
        val container: Int,     // widget background
        val tile: Int,          // rows of the most played board
        val primary: Int,       // play button, rank numbers, heart
        val onPrimary: Int,     // icon on the play button
        val onContainer: Int,   // title and icons
        val subText: Int        // artist line
    )

    private fun paletteFor(app: Context, seed: Int, night: Boolean): WidgetPalette {
        val black = 0xFF000000.toInt()
        val white = 0xFFFFFFFF.toInt()
        val container = if (night) ColorUtils.blendARGB(seed, black, 0.70f) else ColorUtils.blendARGB(seed, white, 0.82f)
        val onContainer = if (night) ColorUtils.blendARGB(seed, white, 0.88f) else ColorUtils.blendARGB(seed, black, 0.80f)
        val primary = if (night) ColorUtils.blendARGB(seed, white, 0.20f) else seed
        val onPrimary = if (ColorUtils.calculateLuminance(primary) > 0.5) black else white
        return WidgetPalette(
            container = container,
            tile = ColorUtils.blendARGB(container, onContainer, 0.10f),
            primary = primary,
            onPrimary = onPrimary,
            onContainer = onContainer,
            subText = ColorUtils.blendARGB(onContainer, container, 0.35f)
        )
    }

    /** True when [signature] differs from what was last drawn for [key]. Saved only after the draw. */
    private fun needsDraw(key: String, signature: String): Boolean = drawn[key] != signature

    // ---------- Music controls ----------

    private fun bindPlayer(
        app: Context, v: RemoteViews, song: Song?, playing: Boolean, art: Bitmap?, palette: WidgetPalette?
    ) {
        palette?.let { colorPlayer(v, it) }
        v.setTextViewText(R.id.w_title, song?.title ?: app.getString(R.string.widget_idle_title))
        v.setTextViewText(
            R.id.w_artist,
            song?.artist?.takeIf { it.isNotBlank() } ?: app.getString(R.string.widget_idle_artist)
        )
        if (art != null) v.setImageViewBitmap(R.id.w_art, art)
        else v.setImageViewResource(R.id.w_art, R.drawable.widget_art_placeholder)

        v.setImageViewResource(R.id.w_play, if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play)
        v.setContentDescription(
            R.id.w_play, app.getString(if (playing) R.string.widget_pause else R.string.widget_play)
        )
        v.setOnClickPendingIntent(R.id.w_play, broadcast(app, ACTION_TOGGLE, -1L, 1))
        v.setOnClickPendingIntent(R.id.w_next, broadcast(app, ACTION_NEXT, -1L, 2))
        openApp(app)?.let {
            v.setOnClickPendingIntent(android.R.id.background, it)
            v.setOnClickPendingIntent(R.id.w_art, it)
        }
    }

    private fun bindPrevious(app: Context, v: RemoteViews, palette: WidgetPalette?) {
        v.setOnClickPendingIntent(R.id.w_prev, broadcast(app, ACTION_PREVIOUS, -1L, 3))
        if (palette != null && Build.VERSION.SDK_INT >= 31) {
            v.setColorStateList(R.id.w_prev, "setImageTintList", ColorStateList.valueOf(palette.onContainer))
        }
    }

    /** Colors the title, artist, background and play button of the player widgets. */
    private fun colorPlayer(v: RemoteViews, p: WidgetPalette) {
        v.setTextColor(R.id.w_title, p.onContainer)
        v.setTextColor(R.id.w_artist, p.subText)
        if (Build.VERSION.SDK_INT >= 31) {
            v.setColorStateList(android.R.id.background, "setBackgroundTintList", ColorStateList.valueOf(p.container))
            v.setColorStateList(R.id.w_play, "setBackgroundTintList", ColorStateList.valueOf(p.primary))
            v.setColorStateList(R.id.w_play, "setImageTintList", ColorStateList.valueOf(p.onPrimary))
            v.setColorStateList(R.id.w_next, "setImageTintList", ColorStateList.valueOf(p.onContainer))
        }
    }

    private fun bindFavorite(app: Context, v: RemoteViews, favorite: Boolean, palette: WidgetPalette?) {
        if (palette != null && Build.VERSION.SDK_INT >= 31) {
            v.setColorStateList(R.id.w_fav, "setImageTintList", ColorStateList.valueOf(palette.primary))
        }
        v.setImageViewResource(R.id.w_fav, if (favorite) R.drawable.ic_w_heart else R.drawable.ic_w_heart_outline)
        v.setOnClickPendingIntent(R.id.w_fav, broadcast(app, ACTION_FAVORITE, -1L, 4))
    }

    // ---------- Most played board ----------

    /** How many rows fit: a taller widget shows more of the top songs. */
    private fun rowsFor(options: Bundle?): Int {
        val heightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 270) ?: 270
        // 10dp padding twice, a 40dp header, and 51dp for every row with its gap
        return ((heightDp - 60) / 51).coerceIn(1, TOP_ROWS)
    }

    private fun topViews(
        app: Context, entries: List<Pair<Song, Int>>, arts: List<Bitmap?>, rows: Int, palette: WidgetPalette?
    ): RemoteViews {
        val v = RemoteViews(app.packageName, R.layout.widget_top_played)
        openApp(app)?.let { v.setOnClickPendingIntent(android.R.id.background, it) }
        v.setViewVisibility(R.id.w_empty, if (entries.isEmpty()) View.VISIBLE else View.GONE)
        v.setViewVisibility(R.id.w_play_all, if (entries.isEmpty()) View.INVISIBLE else View.VISIBLE)
        v.setOnClickPendingIntent(R.id.w_play_all, broadcast(app, ACTION_PLAY_TOP, -1L, 5))

        val shown = minOf(rows, entries.size)
        for (i in 0 until TOP_ROWS) {
            if (i >= shown) {
                v.setViewVisibility(rowIds[i], View.GONE)
                continue
            }
            val (song, count) = entries[i]
            v.setViewVisibility(rowIds[i], View.VISIBLE)
            v.setTextViewText(rankIds[i], (i + 1).toString())
            v.setTextViewText(titleIds[i], song.title)
            v.setTextViewText(artistIds[i], song.artist)
            v.setTextViewText(countIds[i], app.resources.getQuantityString(R.plurals.w_plays, count, count))
            val art = arts.getOrNull(i)
            if (art != null) v.setImageViewBitmap(artIds[i], art)
            else v.setImageViewResource(artIds[i], R.drawable.widget_art_placeholder)
            v.setOnClickPendingIntent(rowIds[i], broadcast(app, ACTION_PLAY_SONG, song.id, 100 + i))
            palette?.let { p ->
                v.setTextColor(rankIds[i], p.primary)
                v.setTextColor(titleIds[i], p.onContainer)
                v.setTextColor(artistIds[i], p.subText)
                v.setTextColor(countIds[i], p.onContainer)
                if (Build.VERSION.SDK_INT >= 31) {
                    v.setColorStateList(rowIds[i], "setBackgroundTintList", ColorStateList.valueOf(p.tile))
                    v.setColorStateList(countIds[i], "setBackgroundTintList", ColorStateList.valueOf(p.container))
                }
            }
        }
        palette?.let { p ->
            if (Build.VERSION.SDK_INT >= 31) {
                v.setColorStateList(android.R.id.background, "setBackgroundTintList", ColorStateList.valueOf(p.container))
                v.setColorStateList(R.id.w_play_all, "setBackgroundTintList", ColorStateList.valueOf(p.primary))
                v.setColorStateList(R.id.w_play_all, "setImageTintList", ColorStateList.valueOf(p.onPrimary))
            }
        }
        return v
    }

    // ---------- Helpers ----------

    private fun broadcast(app: Context, action: String, songId: Long, requestCode: Int): PendingIntent {
        val intent = Intent(app, WidgetActionReceiver::class.java)
            .setAction(action)
            .putExtra(EXTRA_SONG_ID, songId)
        return PendingIntent.getBroadcast(
            app, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openApp(app: Context): PendingIntent? {
        val launch = app.packageManager.getLaunchIntentForPackage(app.packageName) ?: return null
        return PendingIntent.getActivity(
            app, 0, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private suspend fun art(app: Context, song: Song?, px: Int): Bitmap? {
        song ?: return null
        val bitmap = MusicArt.cached(song, px) ?: MusicArt.load(app, song, px) ?: return null
        return rounded(bitmap)
    }

    /** Widgets can't clip an image to rounded corners on every Android version, so the corners are cut here. */
    private fun rounded(src: Bitmap): Bitmap {
        val side = minOf(src.width, src.height)
        val out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        val radius = side * 0.16f
        Canvas(out).drawRoundRect(RectF(0f, 0f, side.toFloat(), side.toFloat()), radius, radius, paint)
        return out
    }
}
