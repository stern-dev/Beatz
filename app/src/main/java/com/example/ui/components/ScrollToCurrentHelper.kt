package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Keeps [listState] anchored to [activeIndex] with [previousContextCount] songs visible above it.
 * - Snaps immediately on first appearance or when [scopeKey] changes (e.g. switching queues/folders).
 * - Smoothly animates when [activeIndex] changes while already viewing the same list.
 * - Pauses automatically when [enabled] is false (e.g. drag-reordering or multi-select mode).
 */
@Composable
fun AutoScrollToActiveEffect(
    listState: LazyListState,
    scopeKey: Any?,
    activeIndex: Int,
    itemCount: Int,
    enabled: Boolean = true,
    previousContextCount: Int = 2
) {
    var lastScopeKey by remember { mutableStateOf<Any?>(null) }
    var lastScrolledIndex by remember { mutableStateOf(-1) }

    LaunchedEffect(scopeKey, activeIndex, itemCount, enabled) {
        if (!enabled || itemCount <= 0 || activeIndex !in 0 until itemCount) return@LaunchedEffect
        val target = (activeIndex - previousContextCount).coerceIn(0, (itemCount - 1).coerceAtLeast(0))
        val isScopeChange = lastScopeKey != scopeKey
        if (isScopeChange || lastScrolledIndex < 0) {
            listState.scrollToItem(target)
        } else if (lastScrolledIndex != activeIndex) {
            listState.animateScrollToItem(target)
        }
        lastScopeKey = scopeKey
        lastScrolledIndex = activeIndex
    }
}

/**
 * Returns -1 if active track is above viewport, +1 if below viewport, or 0 if currently visible.
 */
@Composable
fun rememberActiveTrackDirection(
    listState: LazyListState,
    activeIndex: Int,
    itemCount: Int
): Int {
    val direction by remember(listState, activeIndex, itemCount) {
        derivedStateOf {
            if (itemCount <= 0 || activeIndex !in 0 until itemCount) return@derivedStateOf 0
            val visible = listState.layoutInfo.visibleItemsInfo
            if (visible.isEmpty()) return@derivedStateOf 0
            val first = visible.first().index
            val last = visible.last().index
            when {
                activeIndex < first -> -1
                activeIndex > last -> 1
                else -> 0
            }
        }
    }
    return direction
}

@Composable
fun JumpToPlayingPill(
    visible: Boolean,
    activeIndex: Int,
    direction: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "jump_to_playing_pill"
) {
    AnimatedVisibility(
        visible = visible && direction != 0,
        enter = fadeIn() + scaleIn(initialScale = 0.88f),
        exit = fadeOut() + scaleOut(targetScale = 0.88f),
        modifier = modifier
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Playing #${activeIndex + 1}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = if (direction < 0) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                    contentDescription = if (direction < 0) "Scroll up to playing track" else "Scroll down to playing track",
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
