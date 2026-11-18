package com.echinese.core.designsystem.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 图标是单色的：ImageVector 里先用 [Ink] 画好形状，使用方再用 ColorFilter.tint 换成皮肤色。
 * ImageVector 的构建期拿不到 LocalTokens，所以这里只能放一个中性色。
 */
internal val Ink = Color.Black

/** 统一的 ImageVector 构建入口。线性图标默认 24×24，插画 100×100。 */
internal fun icon(
    name: String,
    width: Float = 24f,
    height: Float = 24f,
    defaultWidth: Dp = 24.dp,
    defaultHeight: Dp = defaultWidth,
    block: ImageVector.Builder.() -> Unit,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = defaultWidth,
    defaultHeight = defaultHeight,
    viewportWidth = width,
    viewportHeight = height,
).apply(block).build()

/** 线性图标：24×24、描边 2、圆头圆角。fill 只给原型里显式填充的子路径。 */
internal fun ImageVector.Builder.linearPath(
    fill: Color? = null,
    stroke: Color? = Ink,
    strokeWidth: Float = 2f,
    cap: StrokeCap = StrokeCap.Round,
    join: StrokeJoin = StrokeJoin.Round,
    alpha: Float = 1f,
    block: PathBuilder.() -> Unit,
) = vectorPath(fill, stroke, strokeWidth, cap, join, alpha, block)

/** 通用路径：插画用各自的画稿颜色和描边宽度。 */
internal fun ImageVector.Builder.vectorPath(
    fill: Color? = null,
    stroke: Color? = null,
    strokeWidth: Float = 0f,
    cap: StrokeCap = StrokeCap.Butt,
    join: StrokeJoin = StrokeJoin.Miter,
    alpha: Float = 1f,
    block: PathBuilder.() -> Unit,
) {
    path(
        fill = fill?.let { SolidColor(it) },
        fillAlpha = alpha,
        stroke = stroke?.let { SolidColor(it) },
        strokeAlpha = alpha,
        strokeLineWidth = strokeWidth,
        strokeLineCap = cap,
        strokeLineJoin = join,
        pathBuilder = block,
    )
}
