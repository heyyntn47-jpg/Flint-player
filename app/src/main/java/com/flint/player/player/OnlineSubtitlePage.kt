// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.player

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flint.player.ui.ExpressiveButton
import com.flint.player.ui.ExpressiveChip
import com.flint.player.ui.PillTextField
import com.flint.player.ui.bounceClick
import com.flint.player.ui.segmentShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat

private sealed interface OnlineState {
    object Idle : OnlineState
    object Loading : OnlineState
    class Found(val results: List<OnlineSubtitles.Result>) : OnlineState
    class Message(val text: String) : OnlineState
}

/**
 * The "Search online" page of the subtitle sheet. The title box starts with the cleaned name of
 * the playing video and searches as soon as the page opens. Tapping a result downloads it and
 * turns it on through [onPick].
 */
@Composable
internal fun OnlineSubtitlePage(
    videoTitle: String,
    onBack: () -> Unit,
    onPick: (OnlineSubtitles.Result) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(OnlineSubtitles.cleanTitle(videoTitle)) }
    var languageId by remember { mutableStateOf(OnlineSubtitles.deviceLanguageId()) }
    var state by remember { mutableStateOf<OnlineState>(OnlineState.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }

    fun runSearch() {
        if (query.isBlank()) return
        job?.cancel()
        state = OnlineState.Loading
        val text = query
        val lang = languageId
        job = scope.launch {
            val outcome = withContext(Dispatchers.IO) { OnlineSubtitles.search(text, lang) }
            state = when (outcome) {
                is OnlineSubtitles.Search.Found -> OnlineState.Found(outcome.results)
                OnlineSubtitles.Search.Empty -> OnlineState.Message("No subtitles found. Try a shorter name")
                is OnlineSubtitles.Search.Failed -> OnlineState.Message(outcome.reason)
            }
        }
    }

    LaunchedEffect(Unit) { runSearch() }

    SheetHeader("Search online", "OpenSubtitles")
    PillTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = "Movie or show name (add S01E02 for episodes)",
        onDone = { runSearch() }
    )
    Spacer(Modifier.height(12.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OnlineSubtitles.Languages.forEach { (label, id) ->
            ExpressiveChip(
                label = label,
                selected = id == languageId,
                onClick = {
                    if (id != languageId) {
                        languageId = id
                        runSearch()
                    }
                }
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    ExpressiveButton(
        text = "Search",
        onClick = { runSearch() },
        icon = Icons.Rounded.Search,
        enabled = query.isNotBlank() && state !is OnlineState.Loading,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(12.dp))

    when (val current = state) {
        OnlineState.Idle -> Unit
        OnlineState.Loading -> Row(
            Modifier.fillMaxWidth().padding(vertical = 20.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(modifier = Modifier.height(28.dp))
        }
        is OnlineState.Message -> Text(
            text = current.text,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 8.dp)
        )
        is OnlineState.Found -> {
            val count = NumberFormat.getIntegerInstance()
            current.results.forEachIndexed { index, item ->
                if (index > 0) Spacer(Modifier.height(2.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bounceClick(pressedScale = 0.98f, onClick = { onPick(item) })
                        .clip(segmentShape(index, current.results.size, outer = 22.dp, inner = 8.dp))
                        .background(scheme.surfaceContainerHighest)
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = item.fileName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val extra = buildString {
                        append(item.language)
                        append("  •  ").append(item.format.uppercase())
                        append("  •  ").append(count.format(item.downloads)).append(" downloads")
                        if (item.hearingImpaired) append("  •  HI")
                    }
                    Text(
                        text = extra,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    Spacer(Modifier.height(16.dp))
    ExpressiveButton(
        text = "Back",
        onClick = onBack,
        icon = Icons.AutoMirrored.Rounded.ArrowBack,
        tonal = true,
        modifier = Modifier.fillMaxWidth()
    )
}
