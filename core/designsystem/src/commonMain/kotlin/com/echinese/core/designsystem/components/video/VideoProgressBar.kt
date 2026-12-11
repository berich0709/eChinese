package com.echinese.core.designsystem.components.video

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 进度条：轨道 / 已缓冲 / 已播三段，按住拖动时上方时间变成目标时间；松手才 seek。
 * 点击也跳到对应位置。
 *
 * 内嵌单行控制条把时间放到行内（[showTimeLabels] = false），拖动目标时间通过 [onScrub]
 * 交给外面显示，仍然保持「拖动时显示目标时间」。
 */
@Composable
internal fun VideoProgressBar(
    positionMs: Long,
    durationMs: Long,
    bufferedMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    showTimeLabels: Boolean = true,
    onScrub: (Long?) -> Unit = {},
) {
    val t = LocalTokens.current
    val c = t.colors
    var dragging by remember { mutableStateOf(false) }
    var dragTarget by remember { mutableFloatStateOf(0f) }
    val currentOnScrub by rememberUpdatedState(onScrub)
    val progress = videoProgress(positionMs, durationMs)
    val buffer = videoBuffered(bufferedMs, durationMs)
    val description = str("ds.video.progress")
    Column(modifier.fillMaxWidth()) {
        if (showTimeLabels) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                EText(
                    videoTimeLabel(if (dragging) videoPositionOf(dragTarget, durationMs) else positionMs),
                    style = TextStyles.Micro,
                    color = c.onBrand,
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                EText(videoTimeLabel(durationMs), style = TextStyles.Micro, color = c.onBrand, maxLines = 1)
            }
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(24.dp)
                .testTag(VideoPlayerTags.Progress)
                .semantics {
                    contentDescription = description
                    progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f, 0)
                }
                .pointerInput(durationMs) {
                    if (durationMs <= 0L) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val barWidth = size.width.toFloat().coerceAtLeast(1f)
                        fun fractionAt(x: Float): Float = (x / barWidth).coerceIn(0f, 1f)
                        var moved = false
                        dragTarget = fractionAt(down.position.x)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                val fraction = if (moved) dragTarget else fractionAt(change.position.x)
                                dragTarget = fraction
                                dragging = false
                                onSeek(videoPositionOf(fraction, durationMs))
                                change.consume()
                                break
                            }
                            if (!moved && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                moved = true
                                dragging = true
                            }
                            if (moved) {
                                dragTarget = fractionAt(change.position.x)
                                currentOnScrub(videoPositionOf(dragTarget, durationMs))
                                change.consume()
                            }
                        }
                        dragging = false
                        currentOnScrub(null)
                    }
                },
        ) {
            val barHeight = 4.dp.toPx()
            val radius = CornerRadius(barHeight / 2f)
            val top = (size.height - barHeight) / 2f
            val width = size.width
            val track = c.onBrand.copy(alpha = 0.28f)
            val buffered = c.onBrand.copy(alpha = 0.5f)
            drawRoundRect(track, topLeft = Offset(0f, top), size = Size(width, barHeight), cornerRadius = radius)
            if (buffer > 0f) {
                drawRoundRect(buffered, Offset(0f, top), Size(width * buffer, barHeight), radius)
            }
            val shown = if (dragging) dragTarget else progress
            if (shown > 0f) {
                drawRoundRect(c.brand, Offset(0f, top), Size(width * shown, barHeight), radius)
            }
            val thumbRadius = 6.dp.toPx()
            val thumbX = (width * shown).coerceIn(thumbRadius, (width - thumbRadius).coerceAtLeast(thumbRadius))
            drawCircle(c.onBrand, radius = thumbRadius, center = Offset(thumbX, size.height / 2f))
        }
    }
}
