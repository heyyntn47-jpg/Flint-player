// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.onboarding

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.flint.player.R
import com.flint.player.player.LibVlcProvider
import com.flint.player.ui.ExpressiveButton
import com.flint.player.ui.pressItem
import com.flint.player.ui.stableBottomAndSideInsets
import com.flint.player.ui.stableTopInsets
import com.flint.player.util.LocalNetwork
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val PAGES = 5
private const val PAGE_PERMISSIONS = 2
private const val PAGE_LAST = PAGES - 1

/**
 * The first-run flow: welcome, features, permissions, a note about the first video, and a finale.
 * [onDone] fires when the app underneath may start; [onExited] when this screen has faded away.
 */
@Composable
fun WelcomeScreen(onDone: () -> Unit, onExited: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState { PAGES }
    val bursts = rememberBurstController()
    val exit = remember { Animatable(0f) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val permissions = rememberPermissions()

    val shapeColors = listOf(
        scheme.primary.copy(alpha = 0.30f), scheme.tertiary.copy(alpha = 0.30f),
        scheme.secondary.copy(alpha = 0.30f), scheme.primaryContainer.copy(alpha = 0.75f),
        scheme.tertiaryContainer.copy(alpha = 0.75f), scheme.secondaryContainer.copy(alpha = 0.75f)
    )
    val burstColors = listOf(scheme.primary, scheme.tertiary, scheme.secondary)

    fun goTo(page: Int) { scope.launch { pager.animateScrollToPage(page) } }
    fun celebrate(big: Boolean) =
        bursts.spawn(Offset(size.width / 2f, size.height * 0.36f), big)

    fun finish() {
        scope.launch {
            celebrate(true)
            onDone()
            exit.animateTo(1f, tween(520))
            onExited()
        }
    }

    BackHandler(enabled = pager.currentPage > 0 && exit.value == 0f) { goTo(pager.currentPage - 1) }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .graphicsLayer {
                alpha = 1f - exit.value
                scaleX = 1f + 0.08f * exit.value
                scaleY = 1f + 0.08f * exit.value
            }
            .background(scheme.background)
            .tapBursts(bursts)
    ) {
        FlyingShapes(shapeColors, pageOffset = { pager.currentPage + pager.currentPageOffsetFraction })

        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(stableTopInsets())
                .windowInsetsPadding(stableBottomAndSideInsets())
        ) {
            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
                val visible by remember(page) {
                    derivedStateOf {
                        abs(pager.currentPage + pager.currentPageOffsetFraction - page) < 1f
                    }
                }
                when (page) {
                    0 -> IntroPage(visible)
                    1 -> FeaturesPage(visible)
                    PAGE_PERMISSIONS -> PermissionsPage(visible, permissions)
                    3 -> EnginePage(visible)
                    else -> FinalePage(visible) { celebrate(false) }
                }
            }

            Dots(count = PAGES, current = { pager.currentPage + pager.currentPageOffsetFraction })
            Spacer(Modifier.height(20.dp))

            val onPermissions = pager.currentPage == PAGE_PERMISSIONS
            val label = when {
                pager.currentPage == PAGE_LAST -> "Get started"
                onPermissions && !permissions.allGranted -> "Allow access"
                else -> "Next"
            }
            Box(Modifier.fillMaxWidth().padding(bottom = 28.dp), contentAlignment = Alignment.Center) {
                ExpressiveButton(
                    text = label,
                    icon = if (pager.currentPage == PAGE_LAST) Icons.Rounded.Check else Icons.Rounded.ArrowForward,
                    modifier = Modifier.widthIn(min = 220.dp).height(56.dp),
                    enabled = exit.value == 0f,
                    onClick = {
                        when {
                            pager.currentPage == PAGE_LAST -> finish()
                            onPermissions && !permissions.allGranted ->
                                permissions.requestAll { goTo(PAGE_PERMISSIONS + 1) }
                            else -> goTo(pager.currentPage + 1)
                        }
                    }
                )
            }
        }

        BurstLayer(bursts, burstColors)
    }
}

// ---------- Shared pieces ----------

/** Fades and floats an element in once [active], one after another by [index]. */
@Composable
private fun Modifier.reveal(active: Boolean, index: Int): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) {
            delay(100L + index * 90L)
            progress.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow))
        } else {
            progress.snapTo(0f)
        }
    }
    return graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * 36.dp.toPx()
    }
}

@Composable
private fun PageText(title: String, body: String, active: Boolean, firstIndex: Int = 2) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.SemiBold,
        color = scheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier.reveal(active, firstIndex)
    )
    Spacer(Modifier.height(12.dp))
    Text(
        text = body,
        style = MaterialTheme.typography.bodyLarge,
        color = scheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.reveal(active, firstIndex + 1)
    )
}

/** A big outline that keeps morphing, with [content] centred on it. */
@Composable
private fun MorphHero(
    modifier: Modifier = Modifier,
    back: Color = MaterialTheme.colorScheme.primaryContainer,
    front: Color = MaterialTheme.colorScheme.primary,
    content: @Composable () -> Unit
) {
    val clock = rememberLoopClock(14_000)
    Box(modifier.size(208.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxSize().graphicsLayer().drawBehind {
                val t = clock.value
                drawMorph(center, size.minDimension, 2f + t * SHAPE_COUNT * 2f, back, rotationDeg = -t * 360f)
            }
        )
        Box(
            Modifier.size(150.dp).graphicsLayer().drawBehind {
                val t = clock.value
                drawMorph(center, size.minDimension, t * SHAPE_COUNT, front, rotationDeg = t * 360f)
            }
        )
        content()
    }
}

@Composable
private fun PageFrame(content: @Composable () -> Unit) {
    // Centred when it fits, scrolls when the screen is too short, so the last lines never get cut off
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) { content() }
    }
}

@Composable
private fun Dots(count: Int, current: () -> Float) {
    val scheme = MaterialTheme.colorScheme
    val idle = scheme.outlineVariant
    val active = scheme.primary
    // One canvas: the pager position is only read while drawing, so swiping never recomposes this
    Canvas(Modifier.fillMaxWidth().height(8.dp).graphicsLayer()) {
        val pos = current()
        val gap = 8.dp.toPx()
        val h = 8.dp.toPx()
        val widths = FloatArray(count) { i ->
            val near = (1f - abs(pos - i)).coerceIn(0f, 1f)
            (8f + 20f * near).dp.toPx()
        }
        var x = (size.width - (widths.sum() + gap * (count - 1))) / 2f
        for (i in 0 until count) {
            val near = (1f - abs(pos - i)).coerceIn(0f, 1f)
            drawRoundRect(
                color = lerp(idle, active, near),
                topLeft = Offset(x, 0f),
                size = Size(widths[i], h),
                cornerRadius = CornerRadius(h / 2f)
            )
            x += widths[i] + gap
        }
    }
}

// ---------- Pages ----------

@Composable
private fun IntroPage(active: Boolean) {
    val scheme = MaterialTheme.colorScheme
    PageFrame {
        MorphHero(Modifier.reveal(active, 0), front = Color.Black) {
            Image(
                painter = painterResource(R.mipmap.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.size(150.dp).graphicsLayer { scaleX = 1.3f; scaleY = 1.3f }
            )
        }
        Spacer(Modifier.height(36.dp))
        Text(
            text = "Welcome to Flint",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.reveal(active, 1)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "A fast, no-nonsense player for your videos and music.",
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.reveal(active, 2)
        )
    }
}

private class Feature(val icon: ImageVector, val title: String, val body: String)

private val features = listOf(
    Feature(Icons.Rounded.PlayCircle, "Plays almost anything", "MKV, MP4, AVI, HEVC and more, powered by libVLC."),
    Feature(Icons.Rounded.Subtitles, "Subtitles, your way", "Load files, search online, restyle and sync them."),
    Feature(Icons.Rounded.TouchApp, "Gestures and floating window", "Swipe for volume, brightness and seeking. Keep watching in picture in picture."),
    Feature(Icons.Rounded.MusicNote, "Music too", "Queue, playlists and background play."),
    Feature(Icons.Rounded.Cast, "Network and casting", "Open links, browse shares and send video to your TV.")
)

@Composable
private fun FeaturesPage(active: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
        Text(
            text = "Made for watching",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = scheme.onSurface,
            modifier = Modifier.fillMaxWidth().reveal(active, 0),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        features.forEachIndexed { i, f ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .reveal(active, i + 1)
                    .clip(RoundedCornerShape(28.dp))
                    .background(scheme.surfaceContainer)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconTile(f.icon, i)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(f.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                    Text(f.body, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
            }
        }
    }
    }
}

/** Icon on a tonal, softly morphing tile. The tint changes with [tone]. */
@Composable
private fun IconTile(icon: ImageVector, tone: Int, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val (bg, fg) = when (tone % 3) {
        0 -> scheme.primaryContainer to scheme.onPrimaryContainer
        1 -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        else -> scheme.secondaryContainer to scheme.onSecondaryContainer
    }
    val clock = rememberLoopClock(9_000 + tone * 1_300)
    Box(
        modifier.size(52.dp).graphicsLayer().drawBehind {
            drawMorph(center, size.minDimension, tone.toFloat() + clock.value * SHAPE_COUNT, bg, clock.value * 360f)
        },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(24.dp))
    }
}

// ---------- Permissions ----------

internal class PermissionGroup(
    val icon: ImageVector,
    val title: String,
    val body: String,
    val permissions: List<String>
)

/** What the permission page shows and asks for. Only groups this Android version has appear. */
internal class PermissionsState(
    val groups: List<PermissionGroup>,
    private val context: Context,
    private val launch: (List<String>, (() -> Unit)?) -> Unit
) {
    private fun has(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun granted(group: PermissionGroup) = group.permissions.all { has(it) }

    val allGranted: Boolean get() = groups.all { granted(it) }

    fun request(group: PermissionGroup) = launch(group.permissions, null)

    /** Asks for everything still missing, then calls [then] whatever the answers were. */
    fun requestAll(then: () -> Unit) {
        val missing = groups.filterNot { granted(it) }.flatMap { it.permissions }
        if (missing.isEmpty()) then() else launch(missing, then)
    }
}

@Composable
private fun rememberPermissions(): PermissionsState {
    val context = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    var after by remember { mutableStateOf<(() -> Unit)?>(null) }

    val groups = remember {
        buildList {
            val media = if (Build.VERSION.SDK_INT >= 33) {
                listOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO)
            } else {
                listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            add(PermissionGroup(Icons.Rounded.VideoLibrary, "Videos and music", "Find the media on this device.", media))
            if (Build.VERSION.SDK_INT >= 33) {
                add(PermissionGroup(Icons.Rounded.Notifications, "Notifications", "Playback controls while Flint plays in the background.", listOf(Manifest.permission.POST_NOTIFICATIONS)))
            }
            if (LocalNetwork.required()) {
                add(PermissionGroup(Icons.Rounded.Wifi, "Local network", "Reach shares and cast devices on your Wi-Fi.", listOf(LocalNetwork.PERMISSION)))
            }
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        version++
        after?.invoke()
        after = null
    }

    // A new object after every answer, so the page redraws with the new check marks
    return remember(version) {
        PermissionsState(groups, context) { list, then ->
            after = then
            launcher.launch(list.toTypedArray())
        }
    }
}

@Composable
private fun PermissionsPage(active: Boolean, state: PermissionsState) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PageText("A few permissions", "Flint only uses these to play your media. Nothing leaves your phone.", active, 0)
        Spacer(Modifier.height(24.dp))
        state.groups.forEachIndexed { i, g ->
            val granted = state.granted(g)
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .reveal(active, i + 2)
                    .pressItem(
                        shape = RoundedCornerShape(28.dp),
                        container = scheme.surfaceContainer,
                        onClick = { if (!granted) state.request(g) }
                    )
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconTile(g.icon, i)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(g.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = scheme.onSurface)
                    Text(g.body, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(10.dp))
                GrantedMark(granted)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "You can change these any time in system settings.",
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.reveal(active, state.groups.size + 2)
        )
    }
    }
}

/** A hollow ring that pops into a filled check when the permission is allowed. */
@Composable
private fun GrantedMark(granted: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (granted) scheme.primary else Color.Transparent, label = "grant")
    val ring by animateColorAsState(if (granted) scheme.primary else scheme.outline, label = "ring")
    val pop by animateFloatAsState(
        targetValue = if (granted) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMediumLow),
        label = "pop"
    )
    Box(
        Modifier
            .size(30.dp)
            .graphicsLayer { scaleX = 1f + 0.12f * pop; scaleY = 1f + 0.12f * pop }
            .clip(CircleShape)
            .background(fill)
            .drawBehind {
                if (!granted) drawCircle(ring, radius = size.minDimension / 2f - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Rounded.Check, contentDescription = if (granted) "Allowed" else null,
            tint = scheme.onPrimary,
            modifier = Modifier.size(18.dp).graphicsLayer { scaleX = pop.coerceAtLeast(0f); scaleY = pop.coerceAtLeast(0f) }
        )
    }
}

// ---------- First video note ----------

@Composable
private fun EnginePage(active: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val ready by produceState(LibVlcProvider.isReady) {
        while (!value) { delay(300); value = LibVlcProvider.isReady }
    }
    val clock = rememberLoopClock(3_200)
    PageFrame {
        MorphHero(
            Modifier.reveal(active, 0),
            back = scheme.tertiaryContainer,
            front = scheme.tertiary
        ) {
            Icon(Icons.Rounded.HourglassTop, contentDescription = null, tint = scheme.onTertiary, modifier = Modifier.size(56.dp))
        }
        Spacer(Modifier.height(32.dp))
        PageText(
            title = "The first video takes a moment",
            body = "Flint plays with libVLC, a powerful engine that sets itself up the first time you play something. " +
                "The first video can take a few extra seconds to start. After that it opens quickly.",
            active = active,
            firstIndex = 1
        )
        Spacer(Modifier.height(28.dp))
        // A looping progress bar next to dancing bars, and a live status of the engine
        Row(
            Modifier.reveal(active, 3).clip(RoundedCornerShape(50)).background(scheme.surfaceContainer).padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EqBars(color = scheme.primary, modifier = Modifier.size(22.dp), active = !ready)
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier.width(96.dp).height(6.dp).clip(CircleShape).background(scheme.surfaceContainerHighest).drawBehind {
                    val fill = if (ready) 1f else clock.value
                    drawRect(scheme.primary, size = Size(size.width * fill, size.height))
                }
            )
            Spacer(Modifier.width(12.dp))
            AnimatedContent(
                targetState = ready,
                transitionSpec = { (fadeIn(tween(200)) + scaleIn(initialScale = 0.9f)) togetherWith (fadeOut(tween(120)) + scaleOut()) },
                label = "engine"
            ) { done ->
                Text(
                    text = if (done) "Engine ready" else "Getting ready",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = if (done) scheme.primary else scheme.onSurfaceVariant
                )
            }
        }
    }
}

// ---------- Finale ----------

@Composable
private fun FinalePage(active: Boolean, onCelebrate: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    // Confetti when the page arrives, then now and then while it stays
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        delay(250)
        while (true) {
            onCelebrate()
            delay(2_400)
        }
    }
    val pop = remember { Animatable(0f) }
    LaunchedEffect(active) {
        if (active) pop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessLow)) else pop.snapTo(0f)
    }
    PageFrame {
        MorphHero(Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(72.dp))
        }
        Spacer(Modifier.height(20.dp))
        EqBars(
            color = scheme.tertiary,
            modifier = Modifier.height(28.dp).width(64.dp).reveal(active, 1),
            bars = 7
        )
        Spacer(Modifier.height(20.dp))
        PageText("You're all set", "Pick a video and press play. Enjoy Flint.", active, 2)
    }
}
