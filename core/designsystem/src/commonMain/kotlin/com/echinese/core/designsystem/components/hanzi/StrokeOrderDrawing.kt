package com.echinese.core.designsystem.components.hanzi

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import com.echinese.core.model.syllabus.StrokeShape

/**
 * 一笔的绘制结果：优先用 [StrokeShape.path]（SVG）画曲线；path 缺失或解析失败时退回
 * median 折线。只有一个中线点时（「点」画）画圆点，否则单点路径画不出任何东西。
 */
internal data class StrokeRender(val path: Path, val dot: Offset?)

/** 解析在 remember 里做一次，不在每一帧 draw 里重复解析。 */
internal fun StrokeShape.toRenderPath(): StrokeRender {
    val svg = path?.takeIf { it.isNotBlank() }
    if (svg != null) {
        val parsed = runCatching { PathParser().parsePathString(svg).toPath() }.getOrNull()
        // 解析成空路径（不完整 / 不认识的 SVG 指令）也按失败处理，退回 median。
        if (parsed != null && !parsed.isEmpty) return StrokeRender(parsed, null)
    }
    val points = median.mapNotNull { point -> point.takeIf { it.size >= 2 }?.let { Offset(it[0], it[1]) } }
    if (points.isEmpty()) return StrokeRender(Path(), null)
    if (points.size == 1) return StrokeRender(Path(), points.first())
    val path = Path().apply {
        moveTo(points.first().x, points.first().y)
        points.drop(1).forEach { lineTo(it.x, it.y) }
    }
    return StrokeRender(path, null)
}

/** 田字格参考线（原型 .tz-grid）：横 / 竖中线和两条对角线，0.6 单位虚线。 */
internal fun DrawScope.drawGrid(color: Color) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(3f, 3f))
    drawLine(color, Offset(50f, 0f), Offset(50f, 100f), 0.6f, pathEffect = dash)
    drawLine(color, Offset(0f, 50f), Offset(100f, 50f), 0.6f, pathEffect = dash)
    drawLine(color, Offset(0f, 0f), Offset(100f, 100f), 0.6f, pathEffect = dash)
    drawLine(color, Offset(100f, 0f), Offset(0f, 100f), 0.6f, pathEffect = dash)
}

/** 模板 / 笔画宽度，与原型 .tpl path / .ink path 的 stroke-width:9 一致。 */
internal fun strokeStyle() = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round)

/** 画一笔：单点退化成与笔画同样粗细的圆点。 */
internal fun DrawScope.drawStroke(render: StrokeRender, color: Color) {
    val dot = render.dot
    if (dot != null) {
        drawCircle(color, radius = 4.5f, center = dot)
    } else {
        drawPath(render.path, color, style = strokeStyle())
    }
}
