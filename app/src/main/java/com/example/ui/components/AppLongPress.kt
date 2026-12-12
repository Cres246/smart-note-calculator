package com.example.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Single unified, device-independent short long-press delay used across the entire app
 * (LCD number note editor, History card calculation-detail peek, and Math Notebook value transfers).
 * Never depends on OEM/Android `ViewConfiguration.longPressTimeoutMillis` (400–500ms).
 */
const val APP_LONG_PRESS_MS: Long = 150L

/**
 * Fast, scroll-safe tap / 150ms long-press gesture modifier shared across the app.
 *
 * - Cancels long-press cleanly if the pointer moves beyond `touchSlop` (preserves scrolling/panning).
 * - Consumes the UP event after long-press fires so ancestor click handlers never misfire on release.
 * - Optional [onLongPressRelease] fires when the held pointer lifts or cancels, enabling hold-to-peek overlays.
 */
fun Modifier.appTapOrLongPress(
    key: Any?,
    scope: CoroutineScope,
    onTap: (Offset) -> Unit,
    onLongPress: () -> Unit,
    onLongPressRelease: (() -> Unit)? = null
): Modifier = this.pointerInput(key) {
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = true)
        val downPos = down.position
        val pointerId = down.id
        var longPressTriggered = false
        var releaseFired = false
        var movedPastSlop = false
        var gestureEnded = false

        val longPressJob = scope.launch {
            delay(APP_LONG_PRESS_MS)
            if (!movedPastSlop && !gestureEnded) {
                longPressTriggered = true
                onLongPress()
            }
        }

        try {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                if (!change.pressed) {
                    gestureEnded = true
                    if (longPressTriggered) {
                        change.consume()
                        if (!releaseFired) {
                            releaseFired = true
                            onLongPressRelease?.invoke()
                        }
                    } else if (!movedPastSlop && !change.isConsumed) {
                        change.consume()
                        onTap(downPos)
                    }
                    break
                }
                if (longPressTriggered) {
                    change.consume()
                } else {
                    val dragDistance = (change.position - downPos).getDistance()
                    if (dragDistance > touchSlop || change.isConsumed) {
                        movedPastSlop = true
                        longPressJob.cancel()
                        break
                    }
                }
            }
        } finally {
            gestureEnded = true
            longPressJob.cancel()
            if (longPressTriggered && !releaseFired) {
                releaseFired = true
                onLongPressRelease?.invoke()
            }
        }
    }
}
