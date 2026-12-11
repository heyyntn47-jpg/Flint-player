// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.library

import com.flint.player.ui.MiddleEllipsisText
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flint.player.ui.ModalOverlay
import com.flint.player.ui.bounceClick
import com.flint.player.ui.popFade
import com.flint.player.ui.popScale
import com.flint.player.ui.rememberPopProgress
import com.flint.player.ui.segmentShape

private class MenuAction(
    val icon: ImageVector,
    val label: String,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

@Composable
fun VideoContextMenu(
    video: VideoItem,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShare: (() -> Unit)?,
    onRename: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    onSelect: (() -> Unit)? = null
) {
    val actions = buildList<MenuAction> {
        add(MenuAction(Icons.Outlined.PlayArrow, "Play", onClick = onPlay))
        onSelect?.let { add(MenuAction(Icons.Outlined.CheckCircle, "Select", onClick = it)) }
        add(MenuAction(Icons.AutoMirrored.Outlined.PlaylistAdd, "Add to playlist", onClick = onAddToPlaylist))
        onShare?.let { add(MenuAction(Icons.Outlined.Share, "Share", onClick = it)) }
        onRename?.let { add(MenuAction(Icons.Outlined.Edit, "Rename", onClick = it)) }
        onDelete?.let { add(MenuAction(Icons.Outlined.Delete, "Delete", destructive = true, onClick = it)) }
    }

    // The three dots in the header switch the menu between the actions and the video's details
    var showInfo by remember { mutableStateOf(false) }
    var details by remember(video.id) { mutableStateOf<List<DetailRow>?>(null) }
    val context = LocalContext.current
    LaunchedEffect(showInfo, video.id) {
        if (showInfo && details == null) {
            details = withContext(Dispatchers.IO) {
                runCatching { VideoDetails.load(context.applicationContext, video) }.getOrDefault(emptyList())
            }
        }
    }

    ModalOverlay(onDismiss = onDismiss) {
        val scheme = MaterialTheme.colorScheme
        val pop = rememberPopProgress()
        val config = LocalConfiguration.current
        val landscape = config.screenWidthDp > config.screenHeightDp

        Surface(
            // The overlay gives the card the screen minus this padding as its largest size, so
            // it can never grow past the screen. Long content scrolls inside it instead.
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(if (landscape) 16.dp else 24.dp)
                .widthIn(max = if (landscape) 640.dp else 360.dp)
                .fillMaxWidth()
                .popScale(pop)
                .pointerInput(Unit) { detectTapGestures { } },
            shape = RoundedCornerShape(36.dp),
            color = scheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            if (landscape) {
                // Two columns: the video on the left, the actions or details on the right
                Row(
                    Modifier
                        .padding(12.dp)
                        .popFade(pop)
                ) {
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(26.dp))
                            .verticalScroll(rememberScrollState())
                    ) {
                        VideoHeader(video, vertical = true, showInfo = showInfo, onToggleInfo = { showInfo = !showInfo })
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                    ) {
                        MenuBody(showInfo, details, actions, compact = true)
                    }
                }
            } else {
                // The header stays put. Only the part below it scrolls, and it is clipped to
                // rounded corners inside the card's padding, so nothing touches the card's edge.
                Column(
                    Modifier
                        .padding(12.dp)
                        .popFade(pop)
                ) {
                    VideoHeader(video, vertical = false, showInfo = showInfo, onToggleInfo = { showInfo = !showInfo })
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(22.dp))
                    ) {
                        MenuBody(showInfo, details, actions, compact = false)
                    }
                }
            }
        }
    }
}

/** Switches between the actions and the details with a short fade and scale, resizing smoothly. */
@Composable
private fun MenuBody(showInfo: Boolean, details: List<DetailRow>?, actions: List<MenuAction>, compact: Boolean) {
    AnimatedContent(
        targetState = showInfo,
        transitionSpec = {
            (fadeIn(tween(220, delayMillis = 60)) + scaleIn(tween(260), initialScale = 0.92f))
                .togetherWith(fadeOut(tween(110)))
                .using(SizeTransform(clip = false) { _, _ -> spring(dampingRatio = 0.8f, stiffness = 500f) })
        },
        label = "menuBody"
    ) { info ->
        if (info) {
            InfoPanel(details)
        } else {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ActionList(actions, compact = compact)
            }
        }
    }
}

@Composable
private fun VideoHeader(video: VideoItem, vertical: Boolean, showInfo: Boolean, onToggleInfo: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(26.dp)

    if (vertical) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(scheme.surfaceContainerHighest)
                .padding(12.dp)
        ) {
            Thumbnail(
                uri = video.uri,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { VideoTitle(video, maxLines = 2) }
                Spacer(Modifier.width(10.dp))
                InfoToggle(showInfo, onToggleInfo)
            }
        }
    } else {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(scheme.surfaceContainerHighest)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Thumbnail(
                uri = video.uri,
                modifier = Modifier
                    .width(100.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) { VideoTitle(video, maxLines = 2) }
            Spacer(Modifier.width(10.dp))
            InfoToggle(showInfo, onToggleInfo)
        }
    }
}

/** The three dots. While the details are showing it becomes a back arrow. */
@Composable
private fun InfoToggle(showInfo: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (showInfo) scheme.primaryContainer else scheme.secondaryContainer)
            .bounceClick(pressedScale = 0.9f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (showInfo) Icons.AutoMirrored.Outlined.ArrowBack else Icons.Outlined.MoreVert,
            contentDescription = if (showInfo) "Back to actions" else "Video info",
            tint = if (showInfo) scheme.onPrimaryContainer else scheme.onSecondaryContainer,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** The video's details: file facts first, then what is inside the file. */
@Composable
private fun InfoPanel(rows: List<DetailRow>?) {
    val scheme = MaterialTheme.colorScheme
    // The rounded background and clip sit on the scroll viewport (before verticalScroll), so
    // they stay fixed in the popup. Only the rows move, and they are cut off at its rounded edge.
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(scheme.surfaceContainerHighest)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        if (rows == null) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
            }
        } else {
            rows.forEach { row ->
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(
                        text = row.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = row.value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                        softWrap = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoTitle(video: VideoItem, maxLines: Int) {
    MiddleEllipsisText(
        text = video.name,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = maxLines
    )
    Spacer(Modifier.height(4.dp))
    Text(
        text = "${formatDuration(video.durationMs)} • ${formatSize(video.sizeBytes)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun ActionList(actions: List<MenuAction>, compact: Boolean) {
    actions.forEachIndexed { index, action ->
        if (index > 0) Spacer(Modifier.height(2.dp))
        ActionRow(
            action = action,
            compact = compact,
            shape = segmentShape(index, actions.size, outer = 22.dp, inner = 6.dp)
        )
    }
}

@Composable
private fun ActionRow(action: MenuAction, compact: Boolean, shape: Shape) {
    val scheme = MaterialTheme.colorScheme
    val iconContainer = if (action.destructive) scheme.errorContainer else scheme.secondaryContainer
    val iconTint = if (action.destructive) scheme.onErrorContainer else scheme.onSecondaryContainer

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .bounceClick(pressedScale = 0.97f, onClick = action.onClick)
            .clip(shape)
            .background(scheme.surfaceContainerHighest)
            .padding(horizontal = 14.dp, vertical = if (compact) 7.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 34.dp else 38.dp)
                .clip(CircleShape)
                .background(iconContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(16.dp))
        Text(
            text = action.label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (action.destructive) scheme.error else scheme.onSurface
        )
    }
}

/** One row of [MediaActionMenu]. */
class MediaMenuAction(
    val icon: ImageVector,
    val label: String,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

/**
 * The same long-press menu the videos use, for anything else (songs): a header card with the
 * cover, title and subtitle, and the actions as rounded rows below it.
 */
@Composable
fun MediaActionMenu(
    title: String,
    subtitle: String,
    art: @Composable () -> Unit,
    actions: List<MediaMenuAction>,
    onDismiss: () -> Unit
) {
    val mapped = actions.map { MenuAction(it.icon, it.label, it.destructive, it.onClick) }
    ModalOverlay(onDismiss = onDismiss) {
        val scheme = MaterialTheme.colorScheme
        val pop = rememberPopProgress()
        val config = LocalConfiguration.current
        val landscape = config.screenWidthDp > config.screenHeightDp
        Surface(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(if (landscape) 16.dp else 24.dp)
                .widthIn(max = if (landscape) 480.dp else 360.dp)
                .fillMaxWidth()
                .popScale(pop)
                .pointerInput(Unit) { detectTapGestures { } },
            shape = RoundedCornerShape(36.dp),
            color = scheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            Column(Modifier.padding(12.dp).popFade(pop)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(scheme.surfaceContainerHighest)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    art()
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.weight(1f, fill = false).clip(RoundedCornerShape(22.dp))) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        ActionList(mapped, compact = landscape)
                    }
                }
            }
        }
    }
}
