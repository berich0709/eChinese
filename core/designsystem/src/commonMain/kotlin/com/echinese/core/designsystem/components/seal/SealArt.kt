package com.echinese.core.designsystem.components.seal

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.tokens.Palette
import com.echinese.core.designsystem.tokens.SealStyle
import com.echinese.core.designsystem.tokens.Tokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 立体底边占外框高度的比例：JadeGold 才有，CarvedInk 是平面拓印。 */
internal fun sealLipFraction(style: SealStyle): Float = when (style) {
    SealStyle.JadeGold -> 0.07f
    SealStyle.CarvedInk -> 0f
}

/** 画一枚矢量印章：样式随皮肤 [Tokens.sealStyle]，颜色随语义 [tone]，可选落章后的斜向金辉扫光 [sheenProgress]。 */
internal fun DrawScope.drawSeal(
    tokens: Tokens,
    tone: SealTone,
    shape: SealShape,
    sheenProgress: Float? = null,
) {
    val lipHeight = size.height * sealLipFraction(tokens.sealStyle)
    val faceHeight = size.height - lipHeight
    when (tokens.sealStyle) {
        SealStyle.JadeGold -> drawJadeGold(tokens, tone, shape, faceHeight, lipHeight)
        SealStyle.CarvedInk -> drawCarvedInk(tokens, tone, shape, faceHeight)
    }
    if (sheenProgress != null && sheenProgress in -0.35f..1.35f) {
        val faceWidth = faceWidth(shape, faceHeight)
        val left = (size.width - faceWidth) / 2f
        val clip = sealShapePath(shape, left, 0f, faceWidth, faceHeight, tokens.radii.xs.toPx())
        val cx = left + faceWidth * sheenProgress
        val band = faceWidth * 0.34f
        clipPath(clip) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.34f),
                        tokens.colors.gold.copy(alpha = 0.22f),
                        Color.Transparent,
                    ),
                    start = Offset(cx - band, 0f),
                    end = Offset(cx + band, faceHeight),
                ),
            )
        }
    }
}

/**
 * 鎏金翠玉：立体底边（lip）+ 金色描边 + 四角回纹 / 圆章金环。
 * 面部由浅到深做一层轻微渐变，金色只用于描边与回纹，核心面积仍是语义色（绿 / 朱砂）。
 */
private fun DrawScope.drawJadeGold(
    tokens: Tokens,
    tone: SealTone,
    shape: SealShape,
    faceHeight: Float,
    lipHeight: Float,
) {
    val c = tokens.colors
    val seal = sealColor(tone, c)
    val faceWidth = faceWidth(shape, faceHeight)
    val borderWidth = (faceWidth * 0.045f).coerceAtLeast(2.dp.toPx())
    val inset = borderWidth / 2f
    val left = (size.width - faceWidth) / 2f + inset
    val top = inset
    val width = faceWidth - inset * 2f
    val height = faceHeight - inset * 2f
    val corner = tokens.radii.xs.toPx()
    val facePath = sealShapePath(shape, left, top, width, height, corner)

    if (lipHeight > 0f) {
        drawPath(
            path = sealShapePath(shape, left, top + lipHeight, width, height, corner),
            color = c.lip,
        )
    }
    drawPath(
        path = facePath,
        brush = Brush.verticalGradient(
            colors = listOf(lerp(seal, c.onBrand, 0.16f), seal, lerp(seal, c.ink, 0.18f)),
            startY = top,
            endY = top + height,
        ),
    )
    drawPath(
        path = facePath,
        color = c.gold,
        style = Stroke(width = borderWidth, join = StrokeJoin.Round),
    )
    if (shape == SealShape.Square) {
        drawCornerFret(left, top, width, height, c.gold)
    } else {
        drawRoundFret(Offset(left + width / 2f, top + height / 2f), minOf(width, height) / 2f, c.gold)
    }
}

/**
 * 金石拓印：微残边（手刻刀意）+ 宣纸底纹与洒金 + 一道暗刻细线。
 * 边缘路径按固定抖动采样，每次绘制结果一致（不依赖随机数，截图稳定）。
 */
private fun DrawScope.drawCarvedInk(
    tokens: Tokens,
    tone: SealTone,
    shape: SealShape,
    faceHeight: Float,
) {
    val c = tokens.colors
    val seal = sealColor(tone, c)
    val faceWidth = faceWidth(shape, faceHeight)
    val inset = faceWidth * 0.02f
    val left = (size.width - faceWidth) / 2f + inset
    val top = inset
    val width = faceWidth - inset * 2f
    val height = faceHeight - inset * 2f
    val corner = tokens.radii.xs.toPx()
    val edge = (minOf(width, height) * 0.03f).coerceAtLeast(1.2.dp.toPx())
    val dark = lerp(seal, c.ink, 0.34f)
    val path = roughSealPath(shape, left, top, width, height, corner)

    drawPath(path, seal)
    clipPath(path) { drawCarvedGrain(c, left, top, width, height) }
    drawPath(path, dark.copy(alpha = 0.72f), style = Stroke(width = edge, join = StrokeJoin.Round))
    val inner = roughSealPath(
        shape,
        left + width * 0.09f,
        top + height * 0.09f,
        width * 0.82f,
        height * 0.82f,
        corner * 0.82f,
    )
    drawPath(inner, dark.copy(alpha = 0.34f), style = Stroke(width = edge * 0.55f))
}

/** 宣纸纤维、金粉与浅色晕点；被裁在印章面内，位置用固定序列保证截图可复现。 */
private fun DrawScope.drawCarvedGrain(colors: Palette, left: Float, top: Float, width: Float, height: Float) {
    val unit = minOf(width, height)
    val fiberColor = colors.card.copy(alpha = 0.2f)
    val fiberWidth = (unit * 0.006f).coerceAtLeast(0.6.dp.toPx())
    for (i in 0 until 12) {
        val fx = left + width * fraction(i * 37 + 13, 100)
        val fy = top + height * fraction(i * 61 + 7, 100)
        val length = width * (0.04f + 0.035f * ((i * 17) % 4) / 3f)
        val end = if (i % 2 == 0) {
            Offset(fx + length, fy + length * 0.06f)
        } else {
            Offset(fx + length * 0.06f, fy + length)
        }
        drawLine(fiberColor, Offset(fx, fy), end, strokeWidth = fiberWidth, cap = StrokeCap.Round)
    }
    for (i in 0 until 14) {
        val gx = left + width * fraction(i * 53 + 29, 97)
        val gy = top + height * fraction(i * 41 + 11, 89)
        val radius = unit * (0.006f + 0.008f * ((i * 7) % 3) / 2f)
        drawCircle(colors.gold.copy(alpha = 0.55f), radius, Offset(gx, gy))
    }
    for (i in 0 until 5) {
        val sx = left + width * fraction(i * 71 + 17, 89)
        val sy = top + height * fraction(i * 23 + 31, 83)
        drawCircle(colors.onBrand.copy(alpha = 0.14f), unit * (0.01f + 0.006f * (i % 3)), Offset(sx, sy))
    }
}

/** 方章四角的回纹：两层 L 形折线，镜像到四个角。 */
private fun DrawScope.drawCornerFret(left: Float, top: Float, width: Float, height: Float, color: Color) {
    val unit = minOf(width, height)
    val inset = unit * 0.075f
    val arm = unit * 0.115f
    val gap = unit * 0.035f
    val stroke = Stroke(width = unit * 0.018f, cap = StrokeCap.Square, join = StrokeJoin.Miter)
    fun corner(x: Float, y: Float, dx: Float, dy: Float) {
        val outer = Path().apply {
            moveTo(x + dx * arm, y)
            lineTo(x, y)
            lineTo(x, y + dy * arm)
        }
        val innerX = x + dx * gap
        val innerY = y + dy * gap
        val inner = Path().apply {
            moveTo(x + dx * arm, innerY)
            lineTo(innerX, innerY)
            lineTo(innerX, y + dy * arm)
        }
        drawPath(outer, color, style = stroke)
        drawPath(inner, color, style = stroke)
    }
    val x0 = left + inset
    val y0 = top + inset
    val x1 = left + width - inset
    val y1 = top + height - inset
    corner(x0, y0, 1f, 1f)
    corner(x1, y0, -1f, 1f)
    corner(x0, y1, 1f, -1f)
    corner(x1, y1, -1f, -1f)
}

/** 圆章的金色内环 + 四个斜向金点（圆章没有四角，用环与点替代回纹）。 */
private fun DrawScope.drawRoundFret(center: Offset, radius: Float, color: Color) {
    val ringRadius = radius * 0.86f
    val stroke = Stroke(width = (radius * 0.028f).coerceAtLeast(1.dp.toPx()))
    drawCircle(color.copy(alpha = 0.85f), ringRadius, center, style = stroke)
    val dotRadius = (radius * 0.035f).coerceAtLeast(0.8.dp.toPx())
    for (i in 0 until 4) {
        val angle = PI / 4 + i * PI / 2
        val dot = Offset(
            center.x + cos(angle).toFloat() * ringRadius,
            center.y + sin(angle).toFloat() * ringRadius,
        )
        drawCircle(color, dotRadius, dot)
    }
}

/** 圆章的有效面宽：受面高限制保持正圆；方章用整个宽度。 */
private fun DrawScope.faceWidth(shape: SealShape, faceHeight: Float): Float =
    if (shape == SealShape.Round) minOf(size.width, faceHeight) else size.width

private fun sealShapePath(
    shape: SealShape,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    corner: Float,
): Path = when (shape) {
    SealShape.Square -> Path().apply {
        addRoundRect(
            RoundRect(
                rect = Rect(left, top, left + width, top + height),
                cornerRadius = CornerRadius(corner.coerceAtMost(minOf(width, height) / 2f)),
            ),
        )
    }
    SealShape.Round -> Path().apply { addOval(Rect(left, top, left + width, top + height)) }
}

private fun roughSealPath(
    shape: SealShape,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    corner: Float,
): Path = when (shape) {
    SealShape.Square -> roughRoundRect(left, top, width, height, corner)
    SealShape.Round -> roughCircle(left + width / 2f, top + height / 2f, minOf(width, height) / 2f)
}

/** 固定抖动序列（-1..1），让边缘有手刻的参差感但每次渲染一致。 */
private val Wobble = floatArrayOf(
    0f, 0.65f, -0.35f, 0.85f, -0.15f, 0.45f, -0.7f, 0.25f,
    -0.5f, 0.75f, -0.2f, 0.55f, -0.9f, 0.3f, -0.6f, 0.4f,
)

private fun roughRoundRect(left: Float, top: Float, width: Float, height: Float, corner: Float): Path {
    val radius = corner.coerceAtMost(minOf(width, height) / 2f)
    val wobble = minOf(width, height) * 0.015f
    val right = left + width
    val bottom = top + height
    val path = Path()
    var index = 0
    fun addPoint(x: Float, y: Float, nx: Float, ny: Float) {
        val delta = wobble * Wobble[index % Wobble.size]
        val px = x + nx * delta
        val py = y + ny * delta
        if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
        index++
    }
    val edgeSteps = 3
    val cornerSteps = 5
    for (i in 0..edgeSteps) {
        val t = i / edgeSteps.toFloat()
        addPoint(left + radius + (width - radius * 2f) * t, top, 0f, -1f)
    }
    for (i in 1..cornerSteps) {
        val angle = (-90.0 + 90.0 * i / cornerSteps) * PI / 180.0
        val nx = cos(angle).toFloat()
        val ny = sin(angle).toFloat()
        addPoint(right - radius + nx * radius, top + radius + ny * radius, nx, ny)
    }
    for (i in 1..edgeSteps) {
        val t = i / edgeSteps.toFloat()
        addPoint(right, top + radius + (height - radius * 2f) * t, 1f, 0f)
    }
    for (i in 1..cornerSteps) {
        val angle = (90.0 * i / cornerSteps) * PI / 180.0
        val nx = cos(angle).toFloat()
        val ny = sin(angle).toFloat()
        addPoint(right - radius + nx * radius, bottom - radius + ny * radius, nx, ny)
    }
    for (i in 1..edgeSteps) {
        val t = i / edgeSteps.toFloat()
        addPoint(right - radius - (width - radius * 2f) * t, bottom, 0f, 1f)
    }
    for (i in 1..cornerSteps) {
        val angle = (90.0 + 90.0 * i / cornerSteps) * PI / 180.0
        val nx = cos(angle).toFloat()
        val ny = sin(angle).toFloat()
        addPoint(left + radius + nx * radius, bottom - radius + ny * radius, nx, ny)
    }
    for (i in 1..edgeSteps) {
        val t = i / edgeSteps.toFloat()
        addPoint(left, bottom - radius - (height - radius * 2f) * t, -1f, 0f)
    }
    for (i in 1..cornerSteps) {
        val angle = (180.0 + 90.0 * i / cornerSteps) * PI / 180.0
        val nx = cos(angle).toFloat()
        val ny = sin(angle).toFloat()
        addPoint(left + radius + nx * radius, top + radius + ny * radius, nx, ny)
    }
    path.close()
    return path
}

private fun roughCircle(centerX: Float, centerY: Float, radius: Float): Path {
    val wobble = radius * 2f * 0.015f
    val steps = 48
    val path = Path()
    for (i in 0 until steps) {
        val angle = 2.0 * PI * i / steps
        val nx = cos(angle).toFloat()
        val ny = sin(angle).toFloat()
        val r = radius + wobble * Wobble[i % Wobble.size]
        val x = centerX + nx * r
        val y = centerY + ny * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun fraction(value: Int, modulo: Int): Float =
    (((value % modulo) + modulo) % modulo).toFloat() / modulo.toFloat()
