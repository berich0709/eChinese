package com.echinese.core.designsystem.components.mascot

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate

/*
 * Chime 小绿芽面部五官、芽叶与探头小爪绘制辅助（拆分自 ChimeMascotArt.kt，保持单文件 ≤ 400 行）。
 */

internal val ChimeLimbLight = Color(0xFFA6E842)
internal val ChimeLimbMid = Color(0xFF68C621)
internal val ChimeLimbDeep = Color(0xFF489F14)
internal val ChimeHeadDeep = Color(0xFF439F12)
private val LeafBright = Color(0xFFD7FA5C)
private val LeafMid = Color(0xFF7AD626)
private val LeafDeep = Color(0xFF3E9E12)
private val LeafStem = Color(0xFF368A10)
private val EyeInk = Color(0xFF2A1309)
private val EyeIrisGlow = Color(0xBF753B1D)
private val EyeBorder = Color(0xFF3B5B15)
private val BrowInk = Color(0xFF2D4A10)
private val NoseGold = Color(0xFFE9BC46)
private val NoseHighlight = Color(0xCCFFF3B8)
private val MouthInner = Color(0xFF5B1316)
private val MouthBorder = Color(0xFF3D0C0E)
private val TonguePink = Color(0xFFFF6E6E)

internal fun DrawScope.drawChimeSprout(mood: ChimeMood, sproutAngle: Float) {
    val angle = sproutAngle + when (mood) {
        ChimeMood.Sad -> -16f
        ChimeMood.Celebrate -> 6f
        else -> 0f
    }
    val leafBrush = Brush.linearGradient(listOf(LeafBright, LeafMid, LeafDeep), Offset(100f, 20f), Offset(144f, 44f))
    rotate(angle, pivot = Offset(120f, 50f)) {
        val stem = Path().apply {
            moveTo(120f, 52f)
            cubicTo(120f, 46f, 120f, 42f, 121f, 38f)
        }
        drawPath(stem, LeafStem, style = Stroke(4.2f, cap = StrokeCap.Round))

        val leftLeaf = Path().apply {
            moveTo(119f, 42f)
            cubicTo(110f, 39f, 100f, 33f, 102f, 26f)
            cubicTo(105f, 20f, 117f, 25f, 120f, 38f)
            close()
        }
        drawPath(leftLeaf, leafBrush)
        drawPath(leftLeaf, LeafDeep, style = Stroke(1.1f))

        val rightLeaf = Path().apply {
            moveTo(121f, 41f)
            cubicTo(124f, 27f, 134f, 18f, 141f, 23f)
            cubicTo(147f, 28f, 137f, 40f, 121f, 42f)
            close()
        }
        drawPath(rightLeaf, leafBrush)
        drawPath(rightLeaf, LeafDeep, style = Stroke(1.1f))
    }
}

internal fun DrawScope.drawChimeFace(mood: ChimeMood, mouthOpen: Float) {
    val browL = Path().apply {
        when (mood) {
            ChimeMood.Sad -> { moveTo(75f, 86f); quadraticTo(86f, 80f, 96f, 76f) }
            ChimeMood.Celebrate -> { moveTo(76f, 77f); quadraticTo(86f, 70f, 96f, 76f) }
            else -> { moveTo(76f, 82f); quadraticTo(86f, 76f, 96f, 81f) }
        }
    }
    val browR = Path().apply {
        when (mood) {
            ChimeMood.Sad -> { moveTo(144f, 76f); quadraticTo(154f, 80f, 165f, 86f) }
            ChimeMood.Thinking -> { moveTo(144f, 76f); quadraticTo(154f, 70f, 164f, 76f) }
            ChimeMood.Celebrate -> { moveTo(144f, 76f); quadraticTo(154f, 70f, 164f, 77f) }
            else -> { moveTo(144f, 81f); quadraticTo(154f, 76f, 164f, 82f) }
        }
    }
    val browStroke = Stroke(3.2f, cap = StrokeCap.Round)
    drawPath(browL, BrowInk, style = browStroke)
    drawPath(browR, BrowInk, style = browStroke)

    if (mood == ChimeMood.Celebrate) {
        val eyeStroke = Stroke(5.2f, cap = StrokeCap.Round)
        drawPath(Path().apply { moveTo(71f, 112f); quadraticTo(87f, 94f, 103f, 112f) }, EyeInk, style = eyeStroke)
        drawPath(Path().apply { moveTo(137f, 112f); quadraticTo(153f, 94f, 169f, 112f) }, EyeInk, style = eyeStroke)
    } else {
        val lookDx = if (mood == ChimeMood.Thinking) 3.5f else 0f
        val lookDy = if (mood == ChimeMood.Thinking) -3.5f else if (mood == ChimeMood.Sad) 2.5f else 0f
        drawSingleEye(cx = 87f, cy = 109f, pupilDx = 2f + lookDx, pupilDy = 1f + lookDy)
        drawSingleEye(cx = 153f, cy = 109f, pupilDx = -2f + lookDx, pupilDy = 1f + lookDy)
    }

    drawOval(NoseGold, Offset(113.8f, 111f), Size(12.4f, 8f))
    drawOval(NoseHighlight, Offset(116f, 112.4f), Size(5f, 2.6f))
    drawChimeMouth(mood, mouthOpen)
}

private fun DrawScope.drawChimeMouth(mood: ChimeMood, mouthOpen: Float) {
    when (mood) {
        ChimeMood.Idle, ChimeMood.Happy, ChimeMood.Celebrate -> {
            val openMouth = Path().apply {
                moveTo(102f, 125f)
                quadraticTo(120f, 123f, 138f, 125f)
                cubicTo(140f, 144f, 132f, 153f, 120f, 153f)
                cubicTo(108f, 153f, 100f, 144f, 102f, 125f)
                close()
            }
            drawPath(openMouth, MouthInner)
            clipPath(openMouth) {
                val teeth = Path().apply {
                    moveTo(104f, 125f)
                    quadraticTo(120f, 124f, 136f, 125f)
                    quadraticTo(134f, 131f, 120f, 131f)
                    quadraticTo(106f, 131f, 104f, 125f)
                    close()
                }
                drawPath(teeth, Color.White)
                drawOval(TonguePink, Offset(108.5f, 138f), Size(23f, 14.5f))
            }
            drawPath(openMouth, MouthBorder, style = Stroke(1.3f))
        }
        ChimeMood.Thinking -> {
            val wave = Path().apply {
                moveTo(111f, 136f)
                quadraticTo(118f, 131f, 124f, 136f)
                quadraticTo(129f, 139f, 133f, 134f)
            }
            drawPath(wave, EyeInk, style = Stroke(3.6f, cap = StrokeCap.Round))
        }
        ChimeMood.Sad -> {
            val frown = Path().apply {
                moveTo(108f, 142f)
                quadraticTo(120f, 131f, 132f, 142f)
            }
            drawPath(frown, EyeInk, style = Stroke(3.8f, cap = StrokeCap.Round))
        }
        ChimeMood.Speaking -> {
            val clamped = mouthOpen.coerceIn(0.25f, 1f)
            val rx = 9.5f + clamped * 3.5f
            val ry = 4.5f + clamped * 8.5f
            val mouthRect = Rect(120f - rx, 136f - ry, 120f + rx, 136f + ry)
            val mouthPath = Path().apply { addOval(mouthRect) }
            drawPath(mouthPath, MouthInner)
            clipPath(mouthPath) {
                drawOval(TonguePink, Offset(120f - rx * 0.65f, 136f + ry * 0.12f), Size(rx * 1.3f, ry * 0.85f))
            }
            drawPath(mouthPath, MouthBorder, style = Stroke(1.2f))
        }
    }
}

private fun DrawScope.drawSingleEye(cx: Float, cy: Float, pupilDx: Float, pupilDy: Float) {
    val eyeRect = Rect(cx - 19.5f, cy - 21f, cx + 19.5f, cy + 21f)
    val eyeClip = Path().apply { addOval(eyeRect) }
    drawOval(Color.White, eyeRect.topLeft, eyeRect.size)
    clipPath(eyeClip) {
        val px = cx + pupilDx
        val py = cy + pupilDy
        drawCircle(EyeInk, 14.2f, Offset(px, py))
        drawArc(
            color = EyeIrisGlow,
            startAngle = 25f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(px - 10f, py - 8f),
            size = Size(20f, 19f),
            style = Stroke(2.8f, cap = StrokeCap.Round),
        )
        drawCircle(Color.White, 5f, Offset(px - 5.2f, py - 6.8f))
        drawCircle(Color.White.copy(alpha = 0.9f), 2.2f, Offset(px + 5.8f, py + 5.5f))
    }
    drawOval(EyeBorder, eyeRect.topLeft, eyeRect.size, style = Stroke(1.6f))
}

internal fun DrawScope.drawChimePeekPaws(coverEyes: Boolean) {
    val pawBrush = Brush.linearGradient(listOf(ChimeLimbLight, ChimeLimbMid, ChimeLimbDeep), Offset(40f, 110f), Offset(200f, 175f))
    val leftCenter = if (coverEyes) Offset(87f, 115f) else Offset(64f, 157f)
    val rightCenter = if (coverEyes) Offset(153f, 115f) else Offset(176f, 157f)
    rotate(-12f, leftCenter) {
        drawOval(pawBrush, Offset(leftCenter.x - 18f, leftCenter.y - 12f), Size(36f, 24f))
        drawOval(ChimeHeadDeep, Offset(leftCenter.x - 18f, leftCenter.y - 12f), Size(36f, 24f), style = Stroke(1.4f))
    }
    rotate(12f, rightCenter) {
        drawOval(pawBrush, Offset(rightCenter.x - 18f, rightCenter.y - 12f), Size(36f, 24f))
        drawOval(ChimeHeadDeep, Offset(rightCenter.x - 18f, rightCenter.y - 12f), Size(36f, 24f), style = Stroke(1.4f))
    }
}
