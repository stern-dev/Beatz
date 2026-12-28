package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Builds an ordered list of (sectionLetter, firstItemIndex) pairs for fast A–Z jumping.
 * Items should already be sorted alphabetically by [keySelector].
 */
fun <T> buildAlphabetIndex(
    items: List<T>,
    keySelector: (T) -> String
): List<Pair<String, Int>> {
    if (items.isEmpty()) return emptyList()
    val map = LinkedHashMap<String, Int>(28)
    items.forEachIndexed { index, item ->
        val raw = keySelector(item).trimStart()
        val ch = raw.firstOrNull()?.uppercaseChar()
        val bucket = if (ch != null && ch in 'A'..'Z') ch.toString() else "#"
        map.putIfAbsent(bucket, index)
    }
    return map.entries.map { it.key to it.value }
}

/**
 * Lightweight right-edge A–Z fast scrollbar designed to overlay inside a [Box] alongside a LazyColumn.
 * Supports instant tap-to-jump and smooth vertical drag scrubbing with haptics and a floating bubble.
 */
@Composable
fun BoxScope.AlphabetFastScrollbar(
    listState: LazyListState,
    letterIndexMap: List<Pair<String, Int>>,
    testTag: String,
    modifier: Modifier = Modifier,
    minLetters: Int = 2
) {
    if (letterIndexMap.size < minLetters) return

    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    var scrubbingLetter by remember { mutableStateOf<String?>(null) }
    var thumbYPx by remember { mutableFloatStateOf(0f) }
    var railHeightPx by remember { mutableIntStateOf(1) }

    val activeVisibleLetter by remember(listState, letterIndexMap) {
        derivedStateOf {
            val firstIdx = listState.firstVisibleItemIndex
            var found = letterIndexMap.first().first
            for (i in letterIndexMap.indices) {
                if (letterIndexMap[i].second <= firstIdx) {
                    found = letterIndexMap[i].first
                } else {
                    break
                }
            }
            found
        }
    }

    val bubbleSizePx = with(density) { 56.dp.toPx() }
    val railBgAlpha = if (scrubbingLetter != null) 0.85f else 0.42f
    val isScrubbing = scrubbingLetter != null

    fun selectAtY(y: Float, forceJump: Boolean = false) {
        val clampedY = y.coerceIn(0f, railHeightPx.toFloat())
        thumbYPx = clampedY
        val idx = ((clampedY / railHeightPx.toFloat()) * letterIndexMap.size)
            .toInt()
            .coerceIn(0, letterIndexMap.lastIndex)
        val entry = letterIndexMap[idx]
        if (forceJump || entry.first != scrubbingLetter) {
            scrubbingLetter = entry.first
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            scope.launch { listState.scrollToItem(entry.second) }
        }
    }

    Box(
        modifier = modifier
            .align(Alignment.CenterEnd)
            .fillMaxHeight(0.88f)
            .padding(end = 2.dp, top = 4.dp, bottom = 4.dp)
    ) {
        // Floating letter indicator positioned beside the active thumb position
        AnimatedVisibility(
            visible = isScrubbing,
            enter = fadeIn(tween(90)) + scaleIn(tween(110), initialScale = 0.72f),
            exit = fadeOut(tween(130)) + scaleOut(tween(130), targetScale = 0.72f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 36.dp)
                .offset {
                    val maxTop = (railHeightPx - bubbleSizePx).coerceAtLeast(0f)
                    val offsetY = (thumbYPx - bubbleSizePx / 2f).coerceIn(0f, maxTop)
                    IntOffset(0, offsetY.roundToInt())
                }
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .testTag("${testTag}_bubble"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = scrubbingLetter.orEmpty(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }

        // Right-edge interactive A–Z rail (supports both instant tap and drag)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(26.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = railBgAlpha))
                .padding(vertical = 6.dp)
                .onSizeChanged { railHeightPx = it.height.coerceAtLeast(1) }
                .pointerInput(letterIndexMap) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        selectAtY(down.position.y, forceJump = true)
                        drag(down.id) { change ->
                            change.consume()
                            selectAtY(change.position.y)
                        }
                        scrubbingLetter = null
                    }
                }
                .semantics { contentDescription = "Alphabetical fast scrollbar" }
                .testTag(testTag),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            val highlightedLetter = scrubbingLetter ?: activeVisibleLetter
            val fontSize = if (letterIndexMap.size > 22) 9.sp else 10.sp
            letterIndexMap.forEach { (letter, _) ->
                val isActive = letter == highlightedLetter
                Text(
                    text = letter,
                    fontSize = fontSize,
                    lineHeight = fontSize,
                    textAlign = TextAlign.Center,
                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Medium,
                    color = if (isActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                    },
                    maxLines = 1
                )
            }
        }
    }
}
