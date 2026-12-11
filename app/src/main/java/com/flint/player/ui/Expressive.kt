// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.ui

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.min

/** Connected shapes for grouped lists: big corners on the ends, small in between. */
fun segmentShape(index: Int, count: Int, outer: Dp = 28.dp, inner: Dp = 8.dp): Shape {
    val top = if (index == 0) outer else inner
    val bottom = if (index == count - 1) outer else inner
    return RoundedCornerShape(topStart = top, topEnd = top, bottomEnd = bottom, bottomStart = bottom)
}

/**
 * Click with a springy squish and haptic tick.
 * Apply clip / background AFTER this modifier so they squish too.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.bounceClick(
    enabled: Boolean = true,
    pressedScale: Float = 0.95f,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = 600f),
        label = "bounce"
    )
    return this
        .combinedClickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onLongClick = onLongClick?.let { long ->
                {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    long()
                }
            },
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
        )
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
}

/** Icon button that squishes and morphs from a circle into a squircle while pressed. */
@Composable
fun ExpressiveIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    iconSize: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
    container: Color = Color.Transparent,
    pressedContainer: Color = MaterialTheme.colorScheme.secondaryContainer,
    pressedTint: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    restCorner: Int = 50,
    pressedCorner: Int = 28,
    enabled: Boolean = true
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current

    val corner by animateIntAsState(
        targetValue = if (pressed) pressedCorner else restCorner,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
        label = "corner"
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.4f, stiffness = 650f),
        label = "scale"
    )
    val background by animateColorAsState(
        targetValue = if (pressed) pressedContainer else container,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 800f),
        label = "background"
    )
    val foreground by animateColorAsState(
        targetValue = if (pressed) pressedTint else tint,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 800f),
        label = "foreground"
    )

    Box(
        modifier = modifier
            .size(size)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(percent = corner.coerceIn(0, 50)))
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        Crossfade(targetState = icon, label = "icon") { current ->
            Icon(
                imageVector = current,
                contentDescription = description,
                tint = if (enabled) foreground else foreground.copy(alpha = 0.38f),
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/** Pill button that squares off while pressed. */
@Composable
fun ExpressiveButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tonal: Boolean = false,
    outlined: Boolean = false,
    plain: Boolean = false,
    enabled: Boolean = true
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current

    val corner by animateIntAsState(
        targetValue = if (pressed) 22 else 50,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
        label = "buttonCorner"
    )
    // Squash and stretch: wider and flatter while pressed, springing back past rest
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.4f, stiffness = 650f),
        label = "buttonScale"
    )
    val stretch by animateFloatAsState(
        targetValue = if (pressed) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.4f, stiffness = 650f),
        label = "buttonStretch"
    )
    val container = when {
        outlined || plain -> Color.Transparent
        tonal -> scheme.secondaryContainer
        else -> scheme.primary
    }
    val content = when {
        outlined || plain -> scheme.primary
        tonal -> scheme.onSecondaryContainer
        else -> scheme.onPrimary
    }
    val buttonShape = RoundedCornerShape(percent = corner.coerceIn(0, 50))

    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .graphicsLayer {
                scaleX = scale * stretch
                scaleY = scale
                alpha = if (enabled) 1f else 0.38f
            }
            .clip(buttonShape)
            .background(container)
            .then(if (outlined) Modifier.border(1.5.dp, scheme.outline, buttonShape) else Modifier)
            .padding(horizontal = if (plain) 16.dp else 22.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            color = content,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium
        )
    }
}

/** Chip that morphs from a squircle to a full pill when selected. */
@Composable
fun ExpressiveChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val corner by animateIntAsState(
        targetValue = if (selected) 50 else 28,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 450f),
        label = "chipCorner"
    )
    val container by animateColorAsState(
        targetValue = if (selected) scheme.primaryContainer else scheme.surfaceContainerHighest,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 800f),
        label = "chipContainer"
    )
    val content by animateColorAsState(
        targetValue = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 800f),
        label = "chipContent"
    )

    Box(
        modifier = modifier
            .bounceClick(pressedScale = 0.92f, onClick = onClick)
            .clip(RoundedCornerShape(percent = corner.coerceIn(0, 50)))
            .background(container)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedVisibility(
                visible = selected,
                enter = fadeIn() + expandHorizontally(spring(dampingRatio = 0.6f, stiffness = 500f)),
                exit = fadeOut() + shrinkHorizontally()
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.padding(end = 8.dp).size(18.dp)
                )
            }
            Text(
                text = label,
                color = content,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/** Segmented toggle with a highlight that slides and bounces to the chosen option. */
@Composable
fun ExpressiveSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(scheme.surfaceContainerHighest)
            .padding(4.dp)
    ) {
        val itemWidth = maxWidth / options.size
        val x by animateDpAsState(
            targetValue = itemWidth * selectedIndex,
            animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
            label = "segmentX"
        )

        // The highlight stretches while it travels, then settles
        val travel = min(abs((x - itemWidth * selectedIndex).value) / itemWidth.value, 1f)
        Box(
            Modifier
                .offset(x = x)
                .width(itemWidth)
                .height(40.dp)
                .graphicsLayer {
                    scaleX = 1f + 0.10f * travel
                    scaleY = 1f - 0.08f * travel
                }
                .clip(CircleShape)
                .background(scheme.primary)
        )
        Row(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val color by animateColorAsState(
                    targetValue = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 800f),
                    label = "segmentText"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(index)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = color,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Switch whose thumb slides and bounces. The whole row is the touch target. */
@Composable
fun ExpressiveSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme

    val thumbCenter by animateDpAsState(
        targetValue = if (checked) 36.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
        label = "thumbCenter"
    )
    val thumbSize by animateDpAsState(
        targetValue = if (checked) 24.dp else 16.dp,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 600f),
        label = "thumbSize"
    )
    val track by animateColorAsState(
        targetValue = if (checked) scheme.primary else scheme.surfaceContainerHighest,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 800f),
        label = "track"
    )
    val border by animateColorAsState(
        targetValue = if (checked) scheme.primary else scheme.outline,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 800f),
        label = "border"
    )
    val thumb by animateColorAsState(
        targetValue = if (checked) scheme.onPrimary else scheme.outline,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 800f),
        label = "thumb"
    )

    Box(
        modifier = modifier
            .size(width = 52.dp, height = 32.dp)
            .clip(CircleShape)
            .background(track)
            .border(2.dp, border, CircleShape)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = thumbCenter - thumbSize / 2)
                .size(thumbSize)
                .background(thumb, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = track,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}


/** Switch with a tappable wrapper: the thumb slides, grows and shows a check when on. */
@Composable
fun ExpressiveToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .clip(CircleShape)
            .clickable(role = Role.Switch) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            }
    ) {
        ExpressiveSwitch(checked)
    }
}

/** Checkbox that morphs from a rounded square into a circle when ticked. Display only. */
@Composable
fun ExpressiveCheck(checked: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val corner by animateIntAsState(
        targetValue = if (checked) 50 else 28,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 500f),
        label = "checkCorner"
    )
    val container by animateColorAsState(
        targetValue = if (checked) scheme.primary else Color.Transparent,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 800f),
        label = "checkContainer"
    )
    val edge by animateColorAsState(
        targetValue = if (checked) scheme.primary else scheme.outline,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 800f),
        label = "checkEdge"
    )
    val shape = RoundedCornerShape(percent = corner.coerceIn(0, 50))
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(shape)
            .background(container)
            .border(2.dp, edge, shape),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = checked,
            enter = androidx.compose.animation.scaleIn(spring(dampingRatio = 0.5f, stiffness = 500f)) + fadeIn(),
            exit = androidx.compose.animation.scaleOut() + fadeOut()
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = scheme.onPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Slider whose thumb squeezes into a tall bar while you touch it. Drawn and handled here, so it
 * takes the same value / range / finished arguments as the Material slider it replaces.
 */
@Composable
fun ExpressiveSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    var active by remember { mutableStateOf(false) }
    val change by rememberUpdatedState(onValueChange)
    val finished by rememberUpdatedState(onValueChangeFinished)

    val thumbWidth by animateDpAsState(
        targetValue = if (active) 5.dp else 20.dp,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
        label = "sliderThumbWidth"
    )
    val thumbHeight by animateDpAsState(
        targetValue = if (active) 44.dp else 20.dp,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
        label = "sliderThumbHeight"
    )
    val span = valueRange.endInclusive - valueRange.start
    val fraction = if (span > 0f) ((value - valueRange.start) / span).coerceIn(0f, 1f) else 0f
    val pad = 10.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .pointerInput(valueRange) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val padPx = pad.toPx()
                    val room = (size.width - 2 * padPx).coerceAtLeast(1f)
                    fun emit(x: Float) {
                        val f = ((x - padPx) / room).coerceIn(0f, 1f)
                        change(valueRange.start + f * (valueRange.endInclusive - valueRange.start))
                    }
                    active = true
                    emit(down.position.x)
                    down.consume()
                    do {
                        val event = awaitPointerEvent()
                        val c = event.changes.firstOrNull() ?: break
                        if (c.pressed) {
                            emit(c.position.x)
                            c.consume()
                        }
                    } while (c.pressed)
                    active = false
                    finished?.invoke()
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val trackWidth = maxWidth - pad * 2
        // Inactive track
        Box(
            Modifier
                .padding(horizontal = pad)
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(scheme.surfaceContainerHighest)
        )
        // Active track
        Box(
            Modifier
                .padding(start = pad)
                .width(trackWidth * fraction)
                .height(10.dp)
                .clip(CircleShape)
                .background(scheme.primary)
        )
        // Thumb
        Box(
            Modifier
                .offset(x = pad + trackWidth * fraction - thumbWidth / 2)
                .size(width = thumbWidth, height = thumbHeight)
                .clip(CircleShape)
                .background(scheme.primary)
        )
    }
}

/** Material 3's shape-morphing loading indicator, in the app's primary color. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveLoader(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    color: Color = MaterialTheme.colorScheme.primary
) {
    androidx.compose.material3.LoadingIndicator(modifier = modifier.size(size), color = color)
}
