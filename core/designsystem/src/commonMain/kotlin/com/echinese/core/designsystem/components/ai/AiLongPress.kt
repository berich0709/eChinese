package com.echinese.core.designsystem.components.ai

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 在父级识别长按，不打扰子级的点按（用 Initial 阶段看指针，超时后吞掉 up，子级的 clickable 不会同时触发）。
 *
 * 用在对话气泡上：气泡里的字格有自己的点按（查词 / 播放），`Modifier.combinedClickable` 在父级会被
 * 子级的 clickable 吃掉；这里在 Initial 阶段先看到按下，长按超时后回调并把后续事件消费掉。
 * 拖出 touchSlop 或提前松手不算长按。
 */
@Composable
fun Modifier.aiLongPress(enabled: Boolean = true, onLongPress: () -> Unit): Modifier {
    val current by rememberUpdatedState(onLongPress)
    if (!enabled) return this
    return pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val releasedBeforeTimeout = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull false
                    if (!change.pressed) return@withTimeoutOrNull false
                    if (change.positionChange().getDistance() > viewConfiguration.touchSlop) return@withTimeoutOrNull false
                }
                @Suppress("UNREACHABLE_CODE")
                false
            }
            if (releasedBeforeTimeout != null) return@awaitEachGesture
            current()
            // 长按已处理：把这一指后续的事件（包括 up）消费掉，子级的点按不会再触发。
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                change.consume()
                if (!change.pressed) break
            }
        }
    }
}
