// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.music

import androidx.compose.runtime.setValue
import androidx.compose.runtime.Stable
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.Job
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.getValue
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Image
import androidx.compose.runtime.FloatState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.flint.player.player.SleepTimerSheet
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.flint.player.player.LibVlcProvider
import androidx.compose.ui.platform.LocalContext
import com.flint.player.data.Prefs
import com.flint.player.player.EqualizerPanel
import com.flint.player.player.VolumeBoostSection
import androidx.compose.ui.graphics.TransformOrigin
import com.flint.player.player.PlaybackClock
import com.flint.player.player.PlayerSeekBar
import com.flint.player.player.SeekBarStyle
import com.flint.player.ui.ExpressiveIconButton
import com.flint.player.ui.bounceClick
import com.flint.player.ui.isAppDark
import com.flint.player.ui.stableBottomInsets
import com.flint.player.ui.stableTopInsets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------------------------
// The sheet: one number (0 = mini player, 1 = full screen) that the mini player, the full player
// and the drag gestures all share.
// ---------------------------------------------------------------------------------------------

/**
 * A number from 0 to 1 that a finger sets instantly (no coroutine in between) and the springs
 * animate. Reading [value] in a draw or layout block never recomposes anything.
 */
@Stable
class SheetProgress {
    private val current = mutableFloatStateOf(0f)
    private val goal = mutableFloatStateOf(0f)
    val value: Float get() = current.floatValue
    val targetValue: Float get() = goal.floatValue
    // A NaN here (from a bad touch velocity) would blank the whole player, so it is never stored
    internal fun set(v: Float) {
        if (v.isNaN()) { android.util.Log.w("FlintSheet", "NaN progress ignored", Throwable()); return }
        val next = v.coerceIn(0f, 1f)
        // DEBUG: a big jump in one step is what would look like a blink
        if (kotlin.math.abs(next - current.floatValue) > 0.15f) {
            android.util.Log.w("FlintSheet", "progress jump ${current.floatValue} -> $next", Throwable())
        }
        current.floatValue = next
    }
    internal fun aim(v: Float) { goal.floatValue = v }
}

/**
 * The player sheet: ONE number, [progress] (0 = mini player, 1 = full screen). The finger sets it
 * directly while dragging; on release (or on a tap on the mini player) a spring finishes the move.
 * Everything else is drawn from it: the sheet rising out of the mini card, the bottom bar dropping
 * away, the mini card dissolving and the player fading in.
 */
class PlayerSheetState(private val scope: CoroutineScope) {
    val progress = SheetProgress()
    var heightPx by mutableFloatStateOf(1f)

    /** How far the top edge can travel: from the top of the mini card to the top of the screen. Set by the home screen. */
    var travel: () -> Float = { 1f }

    /** The full player is composed a couple of frames before the animation starts, so the first frames don't hitch. */
    var warm by mutableStateOf(false)
        private set

    private var job: Job? = null

    val isOpen: Boolean get() = warm || progress.value > 0.001f
    val wantsOpen: Boolean get() = progress.targetValue > 0.001f

    private fun glide(to: Float, velocity: Float = 0f, waitFrames: Int = 0) {
        android.util.Log.w("FlintSheet", "glide to=$to velocity=$velocity from=${progress.value}")
        progress.aim(to)
        job?.cancel()
        job = scope.launch {
            repeat(waitFrames) { withFrameNanos { } }
            animate(progress.value, to, velocity, spring(1f, 230f, visibilityThreshold = 0.0005f)) { v, _ ->
                progress.set(v.coerceIn(0f, 1f))
            }
            progress.set(to)
            if (to == 0f) warm = false
        }
    }

    fun expand() {
        val fresh = !isOpen
        if (fresh) warm = true
        glide(1f, waitFrames = if (fresh) 2 else 0)
    }

    fun collapse() = glide(0f)

    /** [deltaPx] is positive when the finger moves down. The sheet follows the finger exactly. */
    fun dragBy(deltaPx: Float) {
        job?.cancel()
        job = null
        warm = false
        val v = (progress.value - deltaPx / travel().coerceAtLeast(1f)).coerceIn(0f, 1f)
        progress.set(v)
        progress.aim(v)
    }

    /** [velocityPx] is positive when the finger moves down. */
    fun settle(velocityPx: Float) {
        // The finger's speed is capped: a bogus spike (easy to get right at the screen edge) must
        // not throw the sheet around
        val raw = velocityPx / travel().coerceAtLeast(1f)
        val v = if (raw.isFinite()) raw.coerceIn(-5f, 5f) else 0f
        if (progress.value - v * 0.15f > 0.35f) glide(1f, -v) else glide(0f, -v)
    }
}

/**
 * The queue sheet: it just comes out or goes away. A swipe up from the bottom buttons opens it, a
 * swipe down or a tap outside closes it. It does not follow the finger.
 */
class QueueSheetState(private val scope: CoroutineScope) {
    val progress = SheetProgress()
    var heightPx by mutableFloatStateOf(1f)
    private var job: Job? = null

    val isVisible: Boolean get() = progress.value > 0.001f
    val wantsOpen: Boolean get() = progress.targetValue > 0.001f

    private fun animateTo(target: Float, stiffness: Float) {
        if (progress.targetValue == target && job?.isActive == true) return
        job?.cancel()
        progress.aim(target)
        job = scope.launch {
            animate(progress.value, target, 0f, spring(1f, stiffness, visibilityThreshold = 0.0005f)) { v, _ ->
                progress.set(v.coerceIn(0f, 1f))
            }
            progress.set(target)
        }
    }

    fun open() = animateTo(1f, 420f)

    fun close() = animateTo(0f, 480f)
}

/** A swipe up that starts this close to the bottom edge, or anywhere from the controls down, opens the queue. */
private val QueueEdgeZone = 56.dp
private const val QueueFraction = 0.78f

/**
 * Opens the queue when a finger that started on the controls, the bottom buttons or near the bottom
 * edge swipes up. It watches the touches before the buttons see them, and acts only once the finger
 * has really moved up, so taps keep working. The queue then slides out on its own.
 */
private fun Modifier.queueEdgeSwipe(state: QueueSheetState, enabled: Boolean, zoneTop: () -> Float): Modifier =
    pointerInput(enabled) {
        if (!enabled) return@pointerInput
        val zonePx = QueueEdgeZone.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.position.y < minOf(size.height - zonePx, zoneTop())) return@awaitEachGesture
            val slop = viewConfiguration.touchSlop
            var opened = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                val dy = change.position.y - down.position.y
                val dx = change.position.x - down.position.x
                if (!opened) {
                    if (dy < -slop && -dy > kotlin.math.abs(dx)) {
                        opened = true
                        state.open()
                        change.consume()
                    } else if (dy > slop * 2 || kotlin.math.abs(dx) > slop * 2) break
                } else {
                    change.consume()
                }
            }
        }
    }

@Composable
fun rememberPlayerSheetState(): PlayerSheetState {
    val scope = rememberCoroutineScope()
    return remember { PlayerSheetState(scope) }
}

// ---------------------------------------------------------------------------------------------
// Mini player
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MiniPlayer(sheet: PlayerSheetState, modifier: Modifier = Modifier) {
    AccentTheme(MusicPlayer.current) { MiniPlayerBody(sheet, modifier) }
}

@Composable
private fun MiniPlayerBody(sheet: PlayerSheetState, modifier: Modifier) {
    val song = MusicPlayer.current ?: return
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    // How far the card slides down (and fades) when it is swiped away
    val awayDistance = with(density) { 140.dp.toPx() }
    val closeThreshold = with(density) { 56.dp.toPx() }

    // Swipe up opens the player, swipe down slides the card away and stops the music.
    // [pull] is how far the card has been pulled down, by the finger or by the animations below.
    var pull by remember { mutableFloatStateOf(0f) }
    var leaving by remember { mutableStateOf(false) }
    val drag = rememberDraggableState { delta ->
        if (leaving) return@rememberDraggableState
        if (sheet.progress.value > 0f || (delta < 0f && pull <= 0f)) {
            sheet.dragBy(delta)
        } else {
            pull = (pull + delta).coerceAtLeast(0f)
        }
    }

    Surface(
        onClick = { if (!leaving) sheet.expand() },
        modifier = modifier
            .graphicsLayer {
                translationY = pull
                alpha = (1f - pull / awayDistance).coerceIn(0f, 1f)
            }
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
            // Swipe sideways on the mini player for the next or previous song
            .pointerInput(Unit) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        if (total < -90f) MusicPlayer.next() else if (total > 90f) MusicPlayer.previous()
                        total = 0f
                    },
                    onDragCancel = { total = 0f }
                ) { change, dx ->
                    change.consume()
                    total += dx
                }
            }
            .draggable(
                drag,
                Orientation.Vertical,
                onDragStopped = { velocity ->
                    when {
                        leaving -> Unit
                        sheet.progress.value > 0f -> sheet.settle(velocity)
                        pull > closeThreshold || (pull > 0f && velocity > 1500f) -> {
                            leaving = true
                            animate(
                                initialValue = pull,
                                targetValue = awayDistance,
                                animationSpec = tween(220, easing = FastOutLinearInEasing)
                            ) { value, _ -> pull = value }
                            MusicPlayer.clear()
                        }
                        else -> animate(
                            initialValue = pull,
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f)
                        ) { value, _ -> pull = value }
                    }
                }
            ),
        shape = RoundedCornerShape(30.dp),
        color = scheme.surfaceContainerHigh,
        contentColor = scheme.onSurface,
        shadowElevation = 4.dp
    ) {
        MiniCardContent(song, sheet, ghost = false)
    }
}

/** The card's content: cover, title, the play button with its ring, and next. */
@Composable
private fun MiniCardContent(song: Song, sheet: PlayerSheetState, ghost: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column {
        Row(
            Modifier.padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val corner by animateIntAsState(
                targetValue = if (MusicPlayer.isPlaying) 50 else 28,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
                label = "miniArt"
            )
            SongArt(
                song,
                // Tap opens the player as before; tap twice pauses or plays. (The ghost copy takes no touches.)
                modifier = if (ghost) Modifier else Modifier.pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { sheet.expand() },
                        onDoubleTap = { MusicPlayer.togglePlay() }
                    )
                },
                size = 44.dp,
                shape = RoundedCornerShape(corner)
            )
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                // A squiggly ring around the play button; it flattens while paused
                val shown = rememberShownFraction()
                val wave by animateFloatAsState(
                    targetValue = if (MusicPlayer.isPlaying) 1f else 0f,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 300f),
                    label = "miniWave"
                )
                CircularWavyProgressIndicator(
                    progress = { shown.value },
                    modifier = Modifier.fillMaxSize(),
                    color = scheme.primary,
                    trackColor = scheme.onSurface.copy(alpha = 0.12f),
                    amplitude = { wave }
                )
                if (ghost) {
                    // Looks the same but takes no touches
                    Box(Modifier.size(30.dp).clip(CircleShape).background(playContainer()), contentAlignment = Alignment.Center) {
                        Icon(
                            if (MusicPlayer.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = null, tint = playContent(), modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    ExpressiveIconButton(
                        icon = if (MusicPlayer.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        description = if (MusicPlayer.isPlaying) "Pause" else "Play",
                        onClick = { MusicPlayer.togglePlay() },
                        size = 30.dp,
                        iconSize = 18.dp,
                        container = playContainer(),
                        tint = playContent()
                    )
                }
            }
            if (ghost) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.SkipNext, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(24.dp))
                }
            } else {
                ExpressiveIconButton(
                    icon = Icons.Filled.SkipNext,
                    description = "Next",
                    onClick = { MusicPlayer.next() },
                    size = 44.dp,
                    tint = scheme.onSurface
                )
            }
        }
    }
}

/**
 * A copy of the mini player card that sits on top of the growing full player and fades out, so the
 * card's content dissolves into the player instead of vanishing. It takes no touches.
 */
@Composable
fun MiniPlayerGhost(sheet: PlayerSheetState, modifier: Modifier = Modifier) {
    val song = MusicPlayer.current ?: return
    AccentTheme(song) {
        val scheme = MaterialTheme.colorScheme
        Surface(
            modifier = modifier
                .graphicsLayer { alpha = 1f - windowOf(sheet.progress.value, 0f, 0.5f) }
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
            shape = RoundedCornerShape(30.dp),
            color = scheme.surfaceContainerHigh,
            contentColor = scheme.onSurface
        ) { MiniCardContent(song, sheet, ghost = true) }
    }
}

/** 0 until [from], 1 from [to] on, and a straight line between. */
private fun windowOf(p: Float, from: Float, to: Float): Float = ((p - from) / (to - from)).coerceIn(0f, 1f)

// ---------------------------------------------------------------------------------------------
// Full player
// ---------------------------------------------------------------------------------------------

/** The play button follows the soft accent of the other buttons instead of the heavy primary in light mode. */
@Composable
private fun playContainer(): Color =
    if (isAppDark()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer

@Composable
private fun playContent(): Color =
    if (isAppDark()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer

/** A text style shrunk by [s] (1 = normal size). */
private fun TextStyle.scaled(s: Float): TextStyle = copy(
    fontSize = if (fontSize.isSpecified) fontSize * s else fontSize,
    lineHeight = if (lineHeight.isSpecified) lineHeight * s else lineHeight
)

private fun Float.scaledDp(s: Float): Dp = (this * s).dp

/**
 * The sheet's rounded rectangle. Its top edge rises from the top of the mini card to the top of the
 * screen, its bottom edge sinks from the card's bottom to the screen's bottom (the bottom bar sinks
 * with it) and the card's side gaps and corners close up on the way.
 */
private class SheetShape(
    private val p: Float,
    private val side: Float,
    private val cardTop: Float,
    private val cardBottom: Float,
    private val corner: Float
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radius = corner * (1f - p)
        return Outline.Rounded(
            RoundRect(
                left = side * (1f - p),
                top = cardTop * (1f - p),
                right = size.width - side * (1f - p),
                bottom = cardBottom + (size.height - cardBottom) * p,
                cornerRadius = CornerRadius(radius, radius)
            )
        )
    }
}

/**
 * Makes the full player a sheet that comes up out of the mini player card, following [progress].
 * [cardBottomFromBottom] is how far the card's bottom edge is above the bottom of the screen;
 * [cardHeight] is the card's height.
 */
fun Modifier.expandFromMini(
    progress: () -> Float,
    cardBottomFromBottom: () -> Float,
    cardHeight: () -> Float,
    side: Float,
    corner: Float
): Modifier = drawWithContent {
    // The sheet is clipped while it is drawn, not through a graphics layer outline. Changing a
    // layer's clip or outline as the sheet lands is what made the whole player drop out for a
    // frame. Here nothing but the draw changes: at full open the content is simply drawn
    // unclipped, and while closed nothing is drawn.
    val p = progress().coerceIn(0f, 1f)
    when {
        p <= 0.001f -> Unit
        p >= 0.999f -> drawContent()
        else -> {
            val bottom = size.height - cardBottomFromBottom()
            val outline = SheetShape(p, side, bottom - cardHeight(), bottom, corner)
                .createOutline(size, layoutDirection, this)
            if (p >= 0.9f && outline is Outline.Rounded) {
                // Near the top the corners are a few pixels at most. A rounded clip that tiny is
                // what made the sheet blank out for a frame when dragging around the top, so use a
                // plain rectangle clip there.
                val r = outline.roundRect
                clipRect(r.left, r.top, r.right, r.bottom) { this@drawWithContent.drawContent() }
            } else {
                val path = when (outline) {
                    is Outline.Generic -> outline.path
                    is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
                    is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
                }
                clipPath(path) { this@drawWithContent.drawContent() }
            }
        }
    }
}

@Composable
fun FullPlayer(sheet: PlayerSheetState, modifier: Modifier = Modifier) {
    AccentTheme(MusicPlayer.current) { FullPlayerBody(sheet, modifier) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FullPlayerBody(sheet: PlayerSheetState, modifier: Modifier) {
    val song = MusicPlayer.current
    if (song == null) {
        // The queue was cleared while the player was open
        LaunchedEffect(Unit) { sheet.collapse() }
        return
    }
    val scheme = MaterialTheme.colorScheme
    // DEBUG: tells whether the player is removed and rebuilt, or the song object changes
    androidx.compose.runtime.DisposableEffect(Unit) {
        android.util.Log.w("FlintSheet", "FullPlayer entered composition")
        onDispose { android.util.Log.w("FlintSheet", "FullPlayer left composition") }
    }
    LaunchedEffect(song) { android.util.Log.w("FlintSheet", "song changed: ${song.title} (${song.hashCode()})") }
    run {
        val scope = rememberCoroutineScope()
        val queue = remember { QueueSheetState(scope) }
        var showEq by remember { mutableStateOf(false) }
        var showMenu by remember { mutableStateOf(false) }
        var showSleep by remember { mutableStateOf(false) }
        val sheetOpen = showEq || showSleep
        val beat = rememberBeat(song, enabled = Prefs.musicShake || Prefs.musicParticles)
        // Where the bottom buttons start, so a swipe up from them also pulls the queue
        var rootTop by remember { mutableFloatStateOf(0f) }
        var barTop by remember { mutableFloatStateOf(Float.MAX_VALUE) }

        // Swipe down closes the player. The queue only comes up from a swipe near the bottom edge.
        val drag = rememberDraggableState { delta -> sheet.dragBy(delta) }

        BackHandler(enabled = sheetOpen) {
            showEq = false
            showSleep = false
        }
        BackHandler(enabled = queue.wantsOpen) { queue.close() }

        Box(
            modifier
                .fillMaxSize()
                // Card color first, turning into the player's own background while it grows
                .drawBehind {
                    val t = sheet.progress.value
                    // An opaque base that fades in with the sheet, so glass (see-through) card colors
                    // can never leave the page showing through once the sheet is up
                    drawRect(scheme.surfaceContainerHigh.copy(alpha = 1f))
                    drawRect(androidx.compose.ui.graphics.lerp(scheme.surfaceContainerHigh, scheme.background, t))
                }
                .onSizeChanged { queue.heightPx = it.height * QueueFraction }
                .onGloballyPositioned { rootTop = it.positionInRoot().y }
                // Swallow touches so nothing reaches the page underneath
                .pointerInput(Unit) { detectTapGestures { } }
                .queueEdgeSwipe(queue, enabled = !sheetOpen && !queue.isVisible, zoneTop = { barTop - rootTop })
                .draggable(
                    drag,
                    Orientation.Vertical,
                    enabled = !sheetOpen && !queue.isVisible,
                        onDragStopped = { velocity -> sheet.settle(velocity) }
                )
        ) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = sheet.progress.value }) {
                PlayerBackdrop(song, beat)
            }
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // Controls and cover grow out of the mini card: small and see-through at
                        // 0, full size and solid at 1, in step with the sheet's height. Closing
                        // plays the same thing backwards.
                        val p = sheet.progress.value
                        alpha = p
                        val k = 0.25f + 0.75f * p
                        scaleX = k
                        scaleY = k
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .windowInsetsPadding(stableTopInsets())
                    .windowInsetsPadding(stableBottomInsets())
            ) {
                val landscape = maxWidth > maxHeight
                if (landscape) {
                    // Buttons and text shrink with the screen, so nothing gets squeezed out
                    val columnWidth = (maxWidth.value - 48f - 24f) * 1.15f / 2.15f
                    val s = minOf(1f, maxHeight.value / 430f, columnWidth / 350f).coerceAtLeast(0.55f)
                    Row(
                        Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            PlayerArt(song, beat, sheet, Modifier.fillMaxHeight(0.86f).aspectRatio(1f))
                        }
                        Column(
                            Modifier
                                .weight(1.15f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.Center
                        ) {
                            PlayerTopRow(s, onCollapse = { sheet.collapse() }, onMore = { showMenu = true })
                            Spacer(Modifier.height(4f.scaledDp(s)))
                            PlayerTitle(song, s)
                            PlayerSeek(s)
                            Column(
                                Modifier.fillMaxWidth().onGloballyPositioned { barTop = it.positionInRoot().y }
                            ) {
                                PlayerControls(s)
                                Spacer(Modifier.height(8f.scaledDp(s)))
                                PlayerBottomBar(
                                    s,
                                    onTimer = { showSleep = true },
                                    onQueue = { queue.open() },
                                    onEqualizer = { showEq = true }
                                )
                            }
                        }
                    }
                } else {
                    // Everything scales with the screen, and the cover takes whatever height is left
                    val s = minOf(1f, maxHeight.value / 700f, (maxWidth.value - 40f) / 350f).coerceAtLeast(0.6f)
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PlayerTopRow(s, onCollapse = { sheet.collapse() }, onMore = { showMenu = true })
                        BoxWithConstraints(
                            Modifier.weight(1f).fillMaxWidth().padding(vertical = 8f.scaledDp(s)),
                            contentAlignment = Alignment.Center
                        ) {
                            val side = minOf(maxWidth, maxHeight)
                            PlayerArt(song, beat, sheet, Modifier.size(side))
                        }
                        PlayerTitle(song, s)
                        PlayerSeek(s)
                        // A swipe up from the controls or the bottom buttons pulls the queue up
                        Column(
                            Modifier.fillMaxWidth().onGloballyPositioned { barTop = it.positionInRoot().y }
                        ) {
                            PlayerControls(s)
                            Spacer(Modifier.height(10f.scaledDp(s)))
                            PlayerBottomBar(
                                s,
                                onTimer = { showSleep = true },
                                onQueue = { queue.open() },
                                onEqualizer = { showEq = true }
                            )
                        }
                        Spacer(Modifier.height(12f.scaledDp(s)))
                    }
                }
            }

            // Until the controls have faded in, taps do not reach them
            val hidden by remember { androidx.compose.runtime.derivedStateOf { sheet.progress.value < 0.8f } }
            if (hidden) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } })

            // Scrim and the queue / equalizer / sleep timer sheets
            AnimatedVisibility(
                visible = sheetOpen,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(160))
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            showEq = false
                            showSleep = false
                        }
                )
            }
            AnimatedVisibility(
                visible = showEq,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(spring(dampingRatio = 0.9f, stiffness = 380f)) { it } + fadeIn(),
                exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(160))
            ) {
                EqualizerSheet(onClose = { showEq = false })
            }
            AnimatedVisibility(
                visible = showSleep,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(spring(dampingRatio = 0.9f, stiffness = 380f)) { it } + fadeIn(),
                exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(160))
            ) {
                SleepSheet(onClose = { showSleep = false })
            }

            // The queue: follows the finger, and goes back down if it was not pulled far enough
            if (queue.isVisible) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = queue.progress.value }
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { queue.close() }
                )
                QueueSheet(queue, Modifier.align(Alignment.BottomCenter))
            }
        }

        // "Add to playlist" lives in this menu only
        if (showMenu) {
            SongMenu(song = song, onDismiss = { showMenu = false }, fromPlayer = true, onSleep = { showSleep = true })
        }
    }
}

@Composable
private fun PlayerTopRow(s: Float, onCollapse: () -> Unit, onMore: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val album = MusicPlayer.current?.album.orEmpty()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56f.scaledDp(s)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ExpressiveIconButton(
            icon = Icons.Filled.KeyboardArrowDown,
            description = "Close player",
            onClick = onCollapse,
            size = 48f.scaledDp(s),
            iconSize = 24f.scaledDp(s),
            container = scheme.surfaceContainerHighest,
            tint = scheme.onSurface
        )
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Now playing",
                style = MaterialTheme.typography.titleMedium.scaled(s),
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
                maxLines = 1
            )
            if (album.isNotBlank()) {
                Text(
                    text = album,
                    style = MaterialTheme.typography.bodyMedium.scaled(s),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        // The three dots always stay in the top right corner
        ExpressiveIconButton(
            icon = Icons.Filled.MoreVert,
            description = "More",
            onClick = onMore,
            size = 48f.scaledDp(s),
            iconSize = 24f.scaledDp(s),
            container = scheme.surfaceContainerHighest,
            tint = scheme.onSurface
        )
    }
}

@Composable
private fun PlayerArt(song: Song, beat: Beat, sheet: PlayerSheetState, modifier: Modifier) {
    val glow = MaterialTheme.colorScheme.primary
    val scale by animateFloatAsState(
        targetValue = if (MusicPlayer.isPlaying) 1f else 0.88f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 260f),
        label = "artScale"
    )
    val threshold = with(LocalDensity.current) { 72.dp.toPx() }
    var dragTotal by remember { mutableFloatStateOf(0f) }
    var shift by remember { mutableFloatStateOf(0f) }
    val shown by animateFloatAsState(shift, spring(dampingRatio = 0.7f, stiffness = 500f), label = "artShift")

    AnimatedContent(
        targetState = song,
        transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(200)) },
        modifier = modifier
            .graphicsLayer {
                val hit = beat.floatValue
                // Beat shake off: the cover stays still (the beat may still run for the glow particles)
                var pop = 1f
                var shakeX = 0f
                var shakeY = 0f
                var shakeTilt = 0f
                if (Prefs.musicShake) {
                    // Every kick drum throws the cover in a new direction and punches it bigger,
                    // then it rattles back to rest. Louder bass hits harder.
                    // Mostly a size punch; the sideways throw and the tilt are only a hint.
                    val k = Prefs.musicShakeFactor
                    pop = 1f + k * (0.02f * hit + 0.11f * beat.punch.floatValue + 0.03f * beat.bass.floatValue)
                    shakeX = beat.x.floatValue * density * 0.2f * k
                    shakeY = beat.y.floatValue * density * 0.2f * k
                    shakeTilt = beat.rotation.floatValue * 0.15f * k
                }
                scaleX = scale * pop
                scaleY = scale * pop
                translationX = shown + shakeX
                translationY = shakeY
                // Leaning with the finger while dragging
                rotationZ = shown * 0.06f + shakeTilt
            }
            .drawBehind {
                // A soft glow in the color of the cover, a little brighter on every beat
                val pulse = if (Prefs.musicShake) beat.floatValue else 0f
                val strength = (0.30f + 0.16f * pulse).coerceAtMost(0.6f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(glow.copy(alpha = strength), Color.Transparent),
                        center = center,
                        radius = size.minDimension * 0.95f
                    ),
                    radius = size.minDimension * 0.95f,
                    center = center
                )
            }
            // Tap the cover twice to pause, and twice again to play
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { MusicPlayer.togglePlay() })
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragTotal = 0f },
                    onDragEnd = {
                        val total = dragTotal
                        shift = 0f
                        dragTotal = 0f
                        if (total <= -threshold) MusicPlayer.next()
                        else if (total >= threshold) MusicPlayer.previous()
                    },
                    onDragCancel = { shift = 0f; dragTotal = 0f }
                ) { change, amount ->
                    change.consume()
                    dragTotal += amount
                    shift = (dragTotal * 0.35f).coerceIn(-90f, 90f)
                }
            },
        label = "art"
    ) { current ->
        SongArt(
            current,
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(40.dp),
            px = 768
        )
    }
}

/**
 * Behind the player: the cover blurred into a wash of its own colors, a few slow drifting lights,
 * and a glow that breathes, and hits harder on the beat when Beat shake is on.
 */
@Composable
private fun PlayerBackdrop(song: Song, beat: FloatState) {
    val scheme = MaterialTheme.colorScheme
    // A tiny cover stretched over the screen is a blur on every Android version
    val art by rememberSongArt(song, 40)
    val playing = MusicPlayer.isPlaying
    // Fewer drifting lights on weak phones: every one is a full gradient drawn on every frame
    val lowEnd = LibVlcProvider.isLowEnd(LocalContext.current)
    val lightCount = if (lowEnd) 2 else 5
    val transition = rememberInfiniteTransition(label = "backdrop")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing)),
        label = "drift"
    )
    val breathe by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3_600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe"
    )
    val alive by animateFloatAsState(if (playing) 1f else 0.35f, tween(600), label = "alive")

    Box(Modifier.fillMaxSize()) {
        Crossfade(targetState = art, animationSpec = tween(800), label = "backdropArt") { bitmap ->
            if (bitmap != null) {
                val image = remember(bitmap) { bitmap.asImageBitmap() }
                Image(
                    bitmap = image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.55f,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            scheme.primary.copy(alpha = 0.22f),
                            scheme.background.copy(alpha = 0.72f),
                            scheme.background.copy(alpha = 0.96f)
                        )
                    )
                )
        )
        if (Prefs.musicParticles) GlowParticles(beat, alive = { alive })
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val hit = beat.floatValue
                    val strength = ((0.20f + 0.14f * breathe) * alive + 0.16f * hit).coerceAtMost(0.6f)
                    drawRect(
                        Brush.radialGradient(
                            listOf(scheme.primary.copy(alpha = strength), Color.Transparent),
                            center = Offset(size.width / 2f, size.height * 0.34f),
                            radius = size.width * (0.85f + 0.04f * hit)
                        )
                    )
                    // Slow drifting lights
                    val colors = listOf(scheme.primary, scheme.tertiary, scheme.secondary)
                    for (i in 0 until lightCount) {
                        val angle: Float = (drift + i / lightCount.toFloat()) * 2f * Math.PI.toFloat()
                        val x = size.width * (0.5f + 0.42f * sin(angle * (1 + i % 2) + i))
                        val y = size.height * (0.5f + 0.38f * cos(angle * (1 + (i + 1) % 2) + i * 2))
                        val r = size.width * (0.16f + 0.05f * (i % 3))
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(colors[i % 3].copy(alpha = 0.16f * alive + 0.03f * hit), Color.Transparent),
                                center = Offset(x, y),
                                radius = r
                            ),
                            radius = r,
                            center = Offset(x, y)
                        )
                    }
                }
        )
    }
}

/**
 * A few soft glowing lights that drift slowly upward behind the player. There are only a handful,
 * and each one glows brighter (and swells a little) on the beat, so they feel like they pulse with the song.
 */
@Composable
private fun GlowParticles(beat: FloatState, alive: () -> Float) {
    val scheme = MaterialTheme.colorScheme
    val colors = listOf(scheme.primary, scheme.tertiary, scheme.secondary, scheme.primary)
    val count = if (LibVlcProvider.isLowEnd(LocalContext.current)) 5 else 9
    val transition = rememberInfiniteTransition(label = "particles")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(40_000, easing = LinearEasing)),
        label = "particleTime"
    )
    // The beat is eased before it drives the glow: it swells over about a fifth of a second and
    // lingers a bit after, so the lights breathe with the music instead of flashing
    val eased = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1e9f).coerceIn(0.001f, 0.1f)
                last = now
                val target = beat.floatValue
                val rate = if (target > eased.floatValue) 7f else 2.2f
                eased.floatValue += (target - eased.floatValue) * (1f - exp(-rate * dt))
            }
        }
    }
    Box(
        Modifier.fillMaxSize().drawBehind {
            val hit = eased.floatValue
            val calm = alive()
            for (i in 0 until count) {
                // Each particle has its own lane, speed and size, worked out from its number
                val lane = ((i * 0.6180339f) % 1f)
                val speed = 1 + i % 3
                val rise = (t * speed + i / count.toFloat()) % 1f
                val x = size.width * (0.08f + 0.84f * lane) + sin((rise * 2f + lane) * 2f * Math.PI.toFloat()) * size.width * 0.04f
                val y = size.height * (1.05f - 1.1f * rise)
                // Fade in at the bottom and out at the top
                val edge = minOf(rise, 1f - rise).coerceAtMost(0.2f) / 0.2f
                val radius = size.width * (0.012f + 0.006f * (i % 3)) * (1f + 0.5f * hit)
                val glow = radius * (5f + 3f * hit)
                val brightness = (0.2f + 0.5f * hit) * edge * (0.4f + 0.6f * calm)
                val color = colors[i % colors.size]
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(color.copy(alpha = brightness.coerceIn(0f, 0.9f)), Color.Transparent),
                        center = Offset(x, y),
                        radius = glow
                    ),
                    radius = glow,
                    center = Offset(x, y)
                )
                // A small bright core
                drawCircle(
                    color = Color.White.copy(alpha = (brightness * 0.9f).coerceIn(0f, 0.85f)),
                    radius = radius * 0.5f,
                    center = Offset(x, y)
                )
            }
        }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlayerTitle(song: Song, s: Float) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8f.scaledDp(s)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            AnimatedContent(
                targetState = song,
                transitionSpec = {
                    (slideInVertically(tween(260)) { it / 3 } + fadeIn(tween(240))) togetherWith
                        (slideOutVertically(tween(200)) { -it / 3 } + fadeOut(tween(160)))
                },
                label = "title"
            ) { current ->
                Column {
                    Text(
                        text = current.title,
                        style = MaterialTheme.typography.headlineSmall.scaled(s),
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee()
                    )
                    Text(
                        text = current.artist,
                        style = MaterialTheme.typography.titleMedium.scaled(s),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee()
                    )
                }
            }
        }
        val liked = MusicStore.isFavorite(song.id)
        ExpressiveIconButton(
            icon = if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            description = if (liked) "Remove from liked songs" else "Add to liked songs",
            onClick = { MusicStore.toggleFavorite(song.id) },
            size = 52f.scaledDp(s),
            iconSize = 24f.scaledDp(s),
            container = if (liked) scheme.primaryContainer else scheme.surfaceContainerHighest,
            tint = if (liked) scheme.onPrimaryContainer else scheme.onSurfaceVariant
        )
    }
}

/** The position as a fraction, advanced every frame between libVLC's time updates. */
@Composable
private fun rememberShownFraction(): State<Float> {
    val shown = remember { mutableFloatStateOf(0f) }
    val position = MusicPlayer.positionMs
    val duration = MusicPlayer.durationMs
    val playing = MusicPlayer.isPlaying
    LaunchedEffect(position, duration, playing) {
        val total = duration.coerceAtLeast(1L)
        shown.floatValue = (position.toFloat() / total).coerceIn(0f, 1f)
        if (!playing) return@LaunchedEffect
        val startNanos = androidx.compose.runtime.withFrameNanos { it }
        while (true) {
            val now = androidx.compose.runtime.withFrameNanos { it }
            val pos = position + (now - startNanos) / 1_000_000L
            shown.floatValue = (pos.toFloat() / total).coerceIn(0f, 1f)
        }
    }
    return shown
}

/** Feeds the music position into the same clock the video seekbars read, so they all work here. */
@Composable
private fun rememberMusicClock(): PlaybackClock {
    val clock = remember { PlaybackClock() }
    LaunchedEffect(clock) {
        snapshotFlow { MusicPlayer.positionMs to MusicPlayer.durationMs }
            .collect { (position, duration) ->
                clock.duration = duration
                // While a finger is on the bar the bar itself owns the position
                if (clock.scrub < 0f) clock.position = position
            }
    }
    return clock
}

@Composable
private fun PlayerSeek(s: Float) {
    val scheme = MaterialTheme.colorScheme
    val clock = rememberMusicClock()
    // The same seekbar designs as the video player, but with its own choice in Settings
    val style = SeekBarStyle.fromId(Prefs.musicSeekBarStyle)

    Column(Modifier.fillMaxWidth()) {
        PlayerSeekBar(
            style = style,
            clock = clock,
            onScrub = {},
            onScrubEnd = { MusicPlayer.seekTo(it) },
            inactiveColor = scheme.onSurface.copy(alpha = 0.18f),
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            val shownMs = if (clock.scrub >= 0f) (clock.scrub * MusicPlayer.durationMs).toLong() else MusicPlayer.positionMs
            Text(formatTime(shownMs), style = MaterialTheme.typography.labelMedium.scaled(s), color = scheme.onSurfaceVariant)
            Text(formatTime(MusicPlayer.durationMs), style = MaterialTheme.typography.labelMedium.scaled(s), color = scheme.onSurfaceVariant)
        }
    }
}

/** One button of a connected group: it keeps its shape, and the shape decides which sides are flat. */
@Composable
private fun SegmentButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    shape: Shape,
    width: Dp,
    height: Dp,
    container: Color,
    tint: Color,
    iconSize: Dp,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(width, height)
            .bounceClick(onClick = onClick)
            .clip(shape)
            .background(container),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun PlayerControls(s: Float) {
    val scheme = MaterialTheme.colorScheme
    val playing = MusicPlayer.isPlaying
    val playCorner by animateIntAsState(
        targetValue = if (playing) 14 else 20,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 380f),
        label = "playCorner"
    )
    val height = 84f.scaledDp(s)
    val outer = 42f.scaledDp(s)
    val inner = 8f.scaledDp(s)

    Row(
        Modifier.fillMaxWidth().padding(vertical = 8f.scaledDp(s)),
        horizontalArrangement = Arrangement.spacedBy(8f.scaledDp(s), Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Shuffle: smaller than the group, on its left
        val shuffleOn = MusicPlayer.shuffle
        ExpressiveIconButton(
            icon = Icons.Filled.Shuffle,
            description = "Shuffle",
            onClick = { MusicPlayer.toggleShuffle() },
            size = 46f.scaledDp(s),
            iconSize = 22f.scaledDp(s),
            container = if (shuffleOn) scheme.primaryContainer else scheme.surfaceContainerHighest,
            tint = if (shuffleOn) scheme.onPrimaryContainer else scheme.onSurfaceVariant
        )
        // Previous, play and next as one group: the side buttons are flat where they meet the middle
        Row(
            horizontalArrangement = Arrangement.spacedBy(3f.scaledDp(s)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SegmentButton(
                icon = Icons.Filled.SkipPrevious,
                description = "Previous",
                shape = RoundedCornerShape(topStart = outer, bottomStart = outer, topEnd = inner, bottomEnd = inner),
                width = 64f.scaledDp(s),
                height = height,
                container = scheme.surfaceContainerHighest,
                tint = scheme.onSurface,
                iconSize = 32f.scaledDp(s),
                onClick = { MusicPlayer.previous() }
            )
            SegmentButton(
                icon = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                description = if (playing) "Pause" else "Play",
                shape = RoundedCornerShape(playCorner.toFloat().scaledDp(s)),
                width = 108f.scaledDp(s),
                height = height,
                container = playContainer(),
                tint = playContent(),
                iconSize = 44f.scaledDp(s),
                onClick = { MusicPlayer.togglePlay() }
            )
            SegmentButton(
                icon = Icons.Filled.SkipNext,
                description = "Next",
                shape = RoundedCornerShape(topStart = inner, bottomStart = inner, topEnd = outer, bottomEnd = outer),
                width = 64f.scaledDp(s),
                height = height,
                container = scheme.surfaceContainerHighest,
                tint = scheme.onSurface,
                iconSize = 32f.scaledDp(s),
                onClick = { MusicPlayer.next() }
            )
        }
        // Repeat: same small size, on the right
        val repeatOn = MusicPlayer.repeat != 0
        ExpressiveIconButton(
            icon = if (MusicPlayer.repeat == 2) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
            description = "Repeat",
            onClick = { MusicPlayer.cycleRepeat() },
            size = 46f.scaledDp(s),
            iconSize = 22f.scaledDp(s),
            container = if (repeatOn) scheme.primaryContainer else scheme.surfaceContainerHighest,
            tint = if (repeatOn) scheme.onPrimaryContainer else scheme.onSurfaceVariant
        )
    }
}

/** One button of the bottom bar. The shape is flat on the sides that touch another button. */
@Composable
private fun RowScope.BarButton(
    s: Float,
    first: Boolean,
    last: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val outer = 26f.scaledDp(s)
    val inner = 8f.scaledDp(s)
    val start = if (first) outer else inner
    val end = if (last) outer else inner
    val tint = if (active) scheme.onPrimaryContainer else scheme.onSurfaceVariant
    Box(
        Modifier
            .weight(1f)
            .height(52f.scaledDp(s))
            .bounceClick(onClick = onClick)
            .clip(RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end))
            .background(if (active) scheme.primaryContainer else scheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22f.scaledDp(s)))
            Spacer(Modifier.width(6f.scaledDp(s)))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.scaled(s),
                color = tint,
                maxLines = 1
            )
        }
    }
}

/** The bottom bar: timer, queue and equalizer, each its own button, flat where they touch. */
@Composable
private fun PlayerBottomBar(
    s: Float,
    onTimer: () -> Unit,
    onQueue: () -> Unit,
    onEqualizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32f.scaledDp(s)),
        color = scheme.surfaceContainer
    ) {
        Row(
            Modifier.padding(6f.scaledDp(s)),
            horizontalArrangement = Arrangement.spacedBy(3f.scaledDp(s))
        ) {
            BarButton(s, true, false, Icons.Filled.Timer, "Timer", MusicPlayer.sleep.active, onTimer)
            BarButton(s, false, false, Icons.AutoMirrored.Filled.QueueMusic, "Queue", false, onQueue)
            BarButton(s, false, true, Icons.Filled.Equalizer, "Equalizer", MusicPlayer.eqEnabled, onEqualizer)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Queue (a sheet that comes up from the bottom)
// ---------------------------------------------------------------------------------------------

@Composable
private fun SheetHandle(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(28.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(width = 36.dp, height = 4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
        )
    }
}

@Composable
private fun QueueSheet(state: QueueSheetState, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val queue = MusicPlayer.queue
    val index = MusicPlayer.index
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (index - 1).coerceAtLeast(0))
    val height = with(LocalDensity.current) { state.heightPx.toDp() }
    // Pulling the list down while it is at the top closes the sheet (it just goes away)
    val closeThreshold = with(LocalDensity.current) { 40.dp.toPx() }
    val pullToClose = remember(state) {
        object : NestedScrollConnection {
            var pulled = 0f

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f) pulled = 0f
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    pulled += available.y
                    if (pulled > closeThreshold) { pulled = 0f; state.close() }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                pulled = 0f
                return Velocity.Zero
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer { translationY = (1f - state.progress.value) * state.heightPx }
            .pointerInput(Unit) { detectTapGestures { } },
        shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
        color = scheme.surfaceContainer
    ) {
        Column(Modifier.windowInsetsPadding(stableBottomInsets())) {
            // Dragging the handle or the title pulls the sheet back down with the finger
            Column(Modifier.pullDownToClose { state.close() }) {
                SheetHandle()
                Row(
                    Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Up next",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${queue.size} songs \u00b7 ${formatTotal(queue.sumOf { it.durationMs })}",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).padding(horizontal = 16.dp).nestedScroll(pullToClose),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(queue, key = { i, s -> "$i-${s.id}" }) { i, song ->
                    val current = i == index
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(com.flint.player.ui.segmentShape(i, queue.size, outer = 22.dp, inner = 6.dp))
                            .background(if (current) scheme.primaryContainer else scheme.surfaceContainerHighest)
                            .clickable { MusicPlayer.jumpTo(i) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SongArt(song, size = 44.dp, shape = RoundedCornerShape(14.dp), px = 128)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(
                                song.title,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = if (current) scheme.onPrimaryContainer else scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                song.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (current) scheme.onPrimaryContainer.copy(alpha = 0.75f) else scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!current) {
                            ExpressiveIconButton(
                                icon = Icons.Filled.Close,
                                description = "Remove from queue",
                                onClick = { MusicPlayer.removeFromQueue(i) },
                                size = 40.dp,
                                iconSize = 20.dp,
                                tint = scheme.onSurfaceVariant
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Equalizer (the same one the video player has)
// ---------------------------------------------------------------------------------------------

/** Swiping this area down closes the sheet it belongs to. */
@Composable
private fun Modifier.pullDownToClose(onClose: () -> Unit): Modifier {
    var pulled by remember { mutableFloatStateOf(0f) }
    val threshold = with(LocalDensity.current) { 48.dp.toPx() }
    val state = rememberDraggableState { pulled += it }
    return this.draggable(
        state,
        Orientation.Vertical,
        onDragStarted = { pulled = 0f },
        onDragStopped = { velocity -> if (pulled > threshold || velocity > 900f) onClose() }
    )
}

@Composable
private fun EqualizerSheet(onClose: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.82f)
            .pointerInput(Unit) { detectTapGestures { } },
        shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
        color = scheme.surfaceContainer
    ) {
        Column(Modifier.windowInsetsPadding(stableBottomInsets())) {
            SheetHandle(Modifier.pullDownToClose(onClose))
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                EqualizerPanel(
                    enabled = MusicPlayer.eqEnabled,
                    preamp = MusicPlayer.eqPreamp,
                    bands = MusicPlayer.eqBands,
                    preset = MusicPlayer.eqPreset,
                    presetNames = MusicPlayer.eqPresetNames,
                    bandLabels = MusicPlayer.eqBandLabels,
                    onEnabled = { MusicPlayer.enableEqualizer(it) },
                    onBand = { index, db -> MusicPlayer.changeEqBand(index, db) },
                    onPreamp = { MusicPlayer.changeEqPreamp(it) },
                    onPreset = { MusicPlayer.chooseEqPreset(it) },
                    onReset = { MusicPlayer.resetEqualizer() }
                )
                Spacer(Modifier.height(20.dp))
                com.flint.player.player.SheetHeader("Playback speed", "${MusicPlayer.speed}x".replace(".0x", "x"))
                val speeds = listOf(0.75f, 1f, 1.25f, 1.5f)
                com.flint.player.ui.ExpressiveSegmented(
                    options = listOf("0.75x", "1x", "1.25x", "1.5x"),
                    selectedIndex = speeds.indexOf(MusicPlayer.speed).let { if (it < 0) 1 else it },
                    onSelect = { MusicPlayer.setSpeed(speeds[it]) }
                )
                Spacer(Modifier.height(20.dp))
                VolumeBoostSection(
                    percent = MusicPlayer.boostPercent,
                    onChange = { MusicPlayer.setBoost(it) }
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Sleep timer (the same sheet the video player has)
// ---------------------------------------------------------------------------------------------

@Composable
private fun SleepSheet(onClose: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures { } },
        shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            Modifier
                .windowInsetsPadding(stableBottomInsets())
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp)
        ) {
            SheetHandle(Modifier.pullDownToClose(onClose))
            SleepTimerSheet(
                sleep = MusicPlayer.sleep,
                onMinutes = { MusicPlayer.setSleepTimer(it) },
                onEndOfVideo = { MusicPlayer.sleepAfterSong() },
                onCancel = { MusicPlayer.cancelSleep(); onClose() },
                endLabel = "After this song"
            )
        }
    }
}
