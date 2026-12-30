package com.example.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Lightweight horizontal tab-swipe detector that ONLY triggers when:
 * 1. No child control (Slider, LazyRow, A-Z scrollbar, reorder handle, vertical artwork swipe)
 *    consumed the drag along the way (inspected on [PointerEventPass.Final]).
 * 2. The gesture is clearly horizontal (|dx| > |dy| * 1.6) and exceeds [thresholdDp] on finger lift.
 */
@Composable
fun Modifier.horizontalTabSwipe(
    enabled: Boolean = true,
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit
): Modifier {
    if (!enabled) return this
    val currentLeft by rememberUpdatedState(onSwipeLeft)
    val currentRight by rememberUpdatedState(onSwipeRight)
    val thresholdPx = with(LocalDensity.current) { 72.dp.toPx() }

    return this.pointerInput(thresholdPx) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            val pointerId = down.id
            var totalDx = 0f
            var totalDy = 0f
            var abortedByChild = false
            var moved = false

            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Final)
                if (event.changes.count { it.pressed } > 1) {
                    abortedByChild = true
                    break
                }
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                val dx = change.position.x - change.previousPosition.x
                val dy = change.position.y - change.previousPosition.y

                if (abs(dx) > 0.5f || abs(dy) > 0.5f) {
                    moved = true
                    if (change.isConsumed) {
                        abortedByChild = true
                        break
                    }
                    totalDx += dx
                    totalDy += dy
                    if (abs(totalDy) > 12f && abs(totalDy) * 1.15f > abs(totalDx)) {
                        abortedByChild = true
                        break
                    }
                }
                if (!change.pressed) break
            }

            if (!abortedByChild && moved && abs(totalDx) >= thresholdPx && abs(totalDx) > abs(totalDy) * 1.6f) {
                if (totalDx < 0f) {
                    currentLeft()
                } else {
                    currentRight()
                }
            }
        }
    }
}
