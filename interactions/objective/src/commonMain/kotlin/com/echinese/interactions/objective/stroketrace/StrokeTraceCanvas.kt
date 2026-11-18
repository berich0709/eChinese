package com.echinese.interactions.objective.stroketrace

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.algo.StrokeMatch
import com.echinese.core.model.algo.StrokeMatch.Point

/** 截图 / 点按测试定位书写区用。 */
internal const val TraceCanvasTag = "stroketrace.canvas"

/** 指针采样回调。绘制只负责转发，状态由插件持有。 */
internal data class TraceInput(
    val start: (Point) -> Unit,
    val sample: (Point) -> Unit,
    val end: () -> Unit,
    val cancel: () -> Unit,
)

/**
 * 田字格书写区（原型 .tzg / .trace-svg）。
 *
 * 网格、模板、墨迹、演示笔顺和笔尖都用 0–100 坐标绘制，再整体缩放到 260dp 的方块，
 * 因此几何数值可以直接复用题目数据里的 path / median；描红判定本身仍走 StrokeMatch。
 */
@Composable
internal fun TraceCanvas(
    payload: StrokeTracePayload,
    completed: List<StrokeTraceTrack>,
    pen: List<Point>,
    penWrong: Boolean,
    showTemplate: Boolean,
    hintActive: Boolean,
    demoCount: Int,
    enabled: Boolean,
    input: TraceInput,
) {
    val t = LocalTokens.current
    val description = str("stroketrace.canvas")
    val latestInput = rememberUpdatedState(input)
    val paths = remember(payload) { payload.strokes.map { it.toRenderPath() } }
    val penPath = remember(pen) { pen.toPath() }
    val shape = RoundedCornerShape(t.radii.xs)

    Box(
        Modifier
            .size(260.dp)
            .clip(shape)
            .background(t.colors.gridPaper, shape)
            .border(3.dp, t.colors.gridBorder, shape)
            .testTag(TraceCanvasTag)
            .semantics { contentDescription = description }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    latestInput.value.start(down.position.toTracePoint(size))
                    down.consume()
                    var finished = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        latestInput.value.sample(change.position.toTracePoint(size))
                        change.consume()
                        if (!change.pressed) {
                            finished = true
                            break
                        }
                    }
                    if (finished) latestInput.value.end() else latestInput.value.cancel()
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            withTransform({ scale(size.width / 100f, size.height / 100f, pivot = Offset.Zero) }) {
                drawGrid(t.colors.gridLine)
                if (showTemplate) {
                    paths.forEach { path -> drawPath(path, t.colors.line, style = strokeStyle()) }
                }
                paths.take(demoCount).forEach { path ->
                    drawPath(path, t.colors.brand, style = strokeStyle())
                }
                completed.forEachIndexed { index, _ ->
                    paths.getOrNull(index)?.let { path ->
                        drawPath(path, t.colors.ink, style = strokeStyle())
                    }
                }
                if (pen.isNotEmpty()) {
                    val penColor = if (penWrong) t.colors.bad else t.colors.brand
                    if (pen.size == 1) {
                        drawCircle(penColor, radius = 1.5f, center = pen[0].offset())
                    } else {
                        drawPath(
                            penPath,
                            penColor,
                            style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }
                }
                // 下一笔的起笔点：常显红点；提示 / 描错时加一圈浅红提示。
                val next = payload.strokes.getOrNull(completed.size)
                if (next != null && completed.size < payload.strokes.size) {
                    val center = next.median.first().offset()
                    if (hintActive) drawCircle(t.colors.bad.copy(alpha = 0.25f), radius = 8f, center = center)
                    drawCircle(t.colors.bad, radius = 4f, center = center)
                }
            }
        }
    }
}

/** 田字格参考线（原型 .tz-grid）：横 / 竖中线和两条对角线，0.6 单位虚线。 */
private fun DrawScope.drawGrid(color: Color) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(3f, 3f))
    drawLine(color, Offset(50f, 0f), Offset(50f, 100f), 0.6f, pathEffect = dash)
    drawLine(color, Offset(0f, 50f), Offset(100f, 50f), 0.6f, pathEffect = dash)
    drawLine(color, Offset(0f, 0f), Offset(100f, 100f), 0.6f, pathEffect = dash)
    drawLine(color, Offset(100f, 0f), Offset(0f, 100f), 0.6f, pathEffect = dash)
}

/** 模板 / 墨迹的笔画宽度，与原型 .tpl path / .ink path 的 stroke-width:9 一致。 */
private fun strokeStyle() = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round)

/**
 * 优先用题目下发的 SVG path 绘制（曲线更贴合原型）；path 缺失或解析失败时退回 median 折线。
 * 解析在 remember 里做一次，不在每帧 draw 里重复解析。
 */
private fun TraceStroke.toRenderPath(): Path {
    val svg = path?.takeIf { it.isNotBlank() }
    if (svg != null) {
        runCatching { PathParser().parsePathString(svg).toPath() }.getOrNull()?.let { return it }
    }
    return median.toPath()
}

private fun List<Point>.toPath(): Path {
    val path = Path()
    if (isEmpty()) return path
    path.moveTo(first().x, first().y)
    drop(1).forEach { path.lineTo(it.x, it.y) }
    return path
}

private fun Point.offset() = Offset(x, y)

/** 指针坐标（px）→ 题目坐标（0–100）；超出田字格的部分夹到边界，保证判分输入合法。 */
private fun Offset.toTracePoint(size: IntSize): Point {
    val width = size.width.coerceAtLeast(1)
    val height = size.height.coerceAtLeast(1)
    return Point(
        (x / width * 100f).coerceIn(0f, 100f),
        (y / height * 100f).coerceIn(0f, 100f),
    )
}
