// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

private const val TAU = (2.0 * PI).toFloat()

/** Radius (0..1) of each outline at an angle. Neighbours in this list morph into each other. */
private val outlines: List<(Float) -> Float> = listOf(
    { 1f },                                   // circle
    { a -> 0.88f + 0.12f * cos(8f * a) },     // cookie
    { a -> 0.74f + 0.26f * cos(3f * a) },     // soft triangle
    { a -> 0.62f + 0.38f * cos(5f * a) },     // flower
    { a -> 0.90f + 0.10f * cos(4f * a) }      // squircle
)

/** How many outlines there are. A shape value goes from 0 up to this, then wraps to the first. */
const val SHAPE_COUNT = 5

private const val STEPS = 64

// Worked out once. The old code called boxed lambdas and cos/sin 73 times per shape per frame.
private val cosTable = FloatArray(STEPS + 1) { cos(it.toFloat() / STEPS * TAU) }
private val sinTable = FloatArray(STEPS + 1) { sin(it.toFloat() / STEPS * TAU) }
private val radiusTable = Array(outlines.size) { i ->
    FloatArray(STEPS + 1) { k -> outlines[i](k.toFloat() / STEPS * TAU) }
}

private fun fillMorphPath(path: Path, shape: Float, size: Size) {
    val n = radiusTable.size
    val wrapped = ((shape % n) + n) % n
    val i = floor(wrapped).toInt()
    val t = wrapped - i
    val from = radiusTable[i % n]
    val to = radiusTable[(i + 1) % n]
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = minOf(cx, cy)
    path.rewind()
    for (k in 0..STEPS) {
        val rad = r * (from[k] + (to[k] - from[k]) * t)
        val x = cx + cosTable[k] * rad
        val y = cy + sinTable[k] * rad
        if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
}


// Drawing happens on the main thread only, so one scratch path is enough
private val scratchPath = Path()

/** Draws an outline of [diameter] around [center], turned by [rotationDeg]. */
fun DrawScope.drawMorph(
    center: Offset, diameter: Float, shape: Float, color: Color, rotationDeg: Float = 0f
) {
    val box = Size(diameter, diameter)
    fillMorphPath(scratchPath, shape, box)
    translate(center.x - diameter / 2f, center.y - diameter / 2f) {
        rotate(rotationDeg, pivot = Offset(diameter / 2f, diameter / 2f)) {
            drawPath(scratchPath, color)
        }
    }
}

/** A slow, endless 0..1 clock. Read it inside a draw block so nothing recomposes. */
@Composable
fun rememberLoopClock(millis: Int): State<Float> =
    rememberInfiniteTransition(label = "clock").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(millis, easing = LinearEasing)),
        label = "clock"
    )

private class Floater(
    val x: Float, val y: Float, val sizeDp: Float, val shape: Float, val shapeLaps: Int,
    val laps: Int, val sway: Float, val phase: Float, val spin: Int, val depth: Float, val color: Int
)

/**
 * Soft shapes that drift upward behind everything, sway, spin and keep morphing between outlines.
 * [pageOffset] is the pager position, so the shapes slide a little slower than the pages.
 */
@Composable
fun FlyingShapes(colors: List<Color>, pageOffset: () -> Float, modifier: Modifier = Modifier) {
    val floaters = remember {
        val rnd = Random(11)
        List(12) {
            Floater(
                x = rnd.nextFloat(), y = rnd.nextFloat(),
                sizeDp = 16f + rnd.nextFloat() * 56f,
                shape = rnd.nextInt(SHAPE_COUNT).toFloat(), shapeLaps = 1 + rnd.nextInt(2),
                laps = 1 + rnd.nextInt(3), sway = 10f + rnd.nextFloat() * 30f,
                phase = rnd.nextFloat(), spin = (if (rnd.nextBoolean()) 1 else -1) * (1 + rnd.nextInt(2)),
                depth = 0.25f + rnd.nextFloat() * 0.9f, color = rnd.nextInt(colors.size)
            )
        }
    }
    val clock = rememberLoopClock(36_000)
    Canvas(modifier.fillMaxSize().graphicsLayer()) {
        val t = clock.value
        val page = pageOffset()
        for (f in floaters) {
            val s = f.sizeDp.dp.toPx()
            // Rises and wraps; whole laps per loop make the restart invisible
            val rise = ((f.y - t * f.laps) % 1f + 1f) % 1f
            val y = rise * (size.height + 2 * s) - s
            val sway = sin((t * f.laps + f.phase) * TAU) * f.sway.dp.toPx()
            val xRaw = f.x * size.width + sway - page * f.depth * size.width * 0.6f
            val x = ((xRaw % size.width) + size.width) % size.width
            val edgeFade = minOf(rise, 1f - rise).times(6f).coerceIn(0f, 1f)
            drawMorph(
                center = Offset(x, y),
                diameter = s,
                shape = f.shape + t * SHAPE_COUNT * f.shapeLaps,
                color = colors[f.color].let { it.copy(alpha = it.alpha * edgeFade) },
                rotationDeg = t * 360f * f.spin
            )
        }
    }
}

/** Equalizer bars that keep dancing. */
@Composable
fun EqBars(color: Color, modifier: Modifier = Modifier, bars: Int = 5, active: Boolean = true) {
    val clock = rememberLoopClock(2_400)
    Canvas(modifier.graphicsLayer()) {
        val gap = size.width * 0.08f
        val w = (size.width - gap * (bars - 1)) / bars
        for (i in 0 until bars) {
            val wave = if (active) abs(sin((clock.value * (1 + i % 3) + i * 0.21f) * PI.toFloat())) else 0f
            val h = size.height * (0.22f + 0.78f * wave)
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (w + gap), size.height - h),
                size = Size(w, h),
                cornerRadius = CornerRadius(w / 2f)
            )
        }
    }
}

/** One burst of shapes flying out of a point. */
class Burst(val origin: Offset, val big: Boolean) {
    val progress = Animatable(0f)
    val seed = Random.nextInt()
}

class BurstController {
    internal val bursts = mutableStateListOf<Burst>()
    internal var scope: kotlinx.coroutines.CoroutineScope? = null

    fun spawn(at: Offset, big: Boolean = false) {
        val b = Burst(at, big)
        bursts.add(b)
        scope?.launch {
            b.progress.animateTo(1f, tween(if (big) 1100 else 750, easing = FastOutSlowInEasing))
            bursts.remove(b)
        }
    }
}

@Composable
fun rememberBurstController(): BurstController {
    val controller = remember { BurstController() }
    controller.scope = rememberCoroutineScope()
    return controller
}

/**
 * Every touch on the screen (buttons too, nothing is consumed) pops a little ring and a handful of
 * shapes. The same controller can be told to spawn bigger bursts, for the finale. The shapes are
 * drawn by [BurstLayer].
 */
fun Modifier.tapBursts(controller: BurstController): Modifier =
    this.pointerInput(controller) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.firstOrNull { it.changedToDown() }
                    ?.let { controller.spawn(it.position) }
            }
        }
    }

/** Draws the bursts on a layer of its own, so a burst never makes the pages redraw. */
@Composable
fun BurstLayer(controller: BurstController, colors: List<Color>, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize().graphicsLayer()) {
        for (b in controller.bursts) {
            val p = b.progress.value
            val rnd = Random(b.seed)
            val count = if (b.big) 26 else 9
            val reach = (if (b.big) 220.dp else 90.dp).toPx()
            drawCircle(
                color = colors[0].copy(alpha = (1f - p) * 0.8f),
                radius = reach * 0.45f * p,
                center = b.origin,
                style = Stroke(width = 3.dp.toPx() * (1f - p))
            )
            for (i in 0 until count) {
                val angle = (i.toFloat() / count + rnd.nextFloat() * 0.08f) * TAU
                val dist = reach * (0.45f + rnd.nextFloat() * 0.55f) * (1f - (1f - p) * (1f - p))
                val s = (6f + rnd.nextFloat() * 10f).dp.toPx() * (1f - p * 0.85f)
                val c = colors[i % colors.size]
                drawMorph(
                    center = Offset(b.origin.x + cos(angle) * dist, b.origin.y + sin(angle) * dist),
                    diameter = s * 2f,
                    shape = (i % SHAPE_COUNT) + p * 2f,
                    color = c.copy(alpha = (1f - p).coerceIn(0f, 1f)),
                    rotationDeg = p * 180f * (if (i % 2 == 0) 1 else -1)
                )
            }
        }
    }
}
