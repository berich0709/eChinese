package com.echinese.core.designsystem.components.mascot

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform

/*
 * Chime 小绿芽品牌数字人躯干、服装、头部与缩放编排（基准画布 240 × 255 全身 / 240 × 176 探头），
 * 五官、芽叶与探头小爪拆分在 [ChimeMascotFace.kt]。
 */

internal const val CHIME_VIEW_W = 240f
internal const val CHIME_FULL_H = 255f
internal const val CHIME_PEEK_H = 176f

private val HeadBright = Color(0xFFE2FC6B)
private val HeadLight = Color(0xFF9BE336)
private val HeadMid = Color(0xFF61C31E)
private val HeadStroke = Color(0xFF48A815)
private val ShirtTop = Color(0xFF27A548)
private val ShirtMid = Color(0xFF147C30)
private val ShirtDeep = Color(0xFF0D5B22)
private val BeltTop = Color(0xFFFF5A4D)
private val BeltMid = Color(0xFFE12B22)
private val BeltDeep = Color(0xFFAA1711)
private val BeltStroke = Color(0xFF9B1610)
private val StarGold = Color(0xFFFFE33D)
private val StarStroke = Color(0xFFD99B00)
private val StarGlowInner = Color(0xF0FFF275)
private val StarGlowOuter = Color(0x00FFC82C)
private val BlushInner = Color(0xB8FF7F66)
private val BlushOuter = Color(0x00FF7F66)
private val ShadowGreen = Color(0x3D2A581B)
private val ChestArcLime = Color(0xEBC5F558)
private val SpecularWhite = Color(0x75F3FFAE)

internal fun DrawScope.drawChimeMascot(
    mood: ChimeMood,
    pose: ChimePose,
    bobOffset: Float,
    sproutAngle: Float,
    mouthOpen: Float,
    coverEyes: Boolean,
) {
    val vw = CHIME_VIEW_W
    val vh = if (pose == ChimePose.Full) CHIME_FULL_H else CHIME_PEEK_H
    val s = minOf(size.width / vw, size.height / vh)
    val dx = (size.width - vw * s) / 2f
    val dy = (size.height - vh * s) / 2f

    withTransform({
        translate(dx, dy)
        scale(s, s, Offset.Zero)
    }) {
        if (pose == ChimePose.Full) {
            drawOval(ShadowGreen, Offset(74f, 236f), Size(92f, 16f))
        }
        val bodyShiftY = bobOffset + if (mood == ChimeMood.Sad) 4f else 0f
        withTransform({ translate(0f, bodyShiftY) }) {
            if (pose == ChimePose.Full) drawChimeBody(mood)
            drawChimeHead(mood, sproutAngle, mouthOpen)
            if (pose == ChimePose.Peek) drawChimePeekPaws(coverEyes)
        }
    }
}

private fun DrawScope.drawChimeBody(mood: ChimeMood) {
    val limbBrush = Brush.linearGradient(
        listOf(ChimeLimbLight, ChimeLimbMid, ChimeLimbDeep),
        Offset(70f, 160f),
        Offset(170f, 240f),
    )
    val leftArmDeg = when (mood) {
        ChimeMood.Celebrate -> 46f
        ChimeMood.Happy -> 18f
        ChimeMood.Sad -> -10f
        else -> 0f
    }
    val rightArmDeg = when (mood) {
        ChimeMood.Celebrate -> -46f
        ChimeMood.Speaking -> -32f
        ChimeMood.Thinking -> -48f
        ChimeMood.Happy -> -16f
        ChimeMood.Sad -> 10f
        else -> 0f
    }

    rotate(leftArmDeg, pivot = Offset(82f, 170f)) {
        val leftArm = Path().apply {
            moveTo(82f, 162f)
            cubicTo(66f, 168f, 56f, 184f, 59f, 197f)
            cubicTo(61f, 206f, 71f, 209f, 77f, 202f)
            cubicTo(80f, 198f, 79f, 193f, 83f, 186f)
            close()
        }
        drawPath(leftArm, limbBrush)
        drawPath(leftArm, ChimeLimbDeep, style = Stroke(1.3f, join = StrokeJoin.Round))
    }

    rotate(rightArmDeg, pivot = Offset(158f, 170f)) {
        val rightArm = Path().apply {
            moveTo(158f, 162f)
            cubicTo(174f, 168f, 184f, 184f, 181f, 197f)
            cubicTo(179f, 206f, 169f, 209f, 163f, 202f)
            cubicTo(160f, 198f, 161f, 193f, 157f, 186f)
            close()
        }
        drawPath(rightArm, limbBrush)
        drawPath(rightArm, ChimeLimbDeep, style = Stroke(1.3f, join = StrokeJoin.Round))
    }

    val legs = Path().apply {
        moveTo(82f, 204f)
        lineTo(83f, 231f)
        cubicTo(83f, 238f, 91f, 241f, 100f, 241f)
        cubicTo(109f, 241f, 114f, 237f, 114f, 230f)
        lineTo(115f, 222f)
        cubicTo(118f, 223f, 122f, 223f, 125f, 222f)
        lineTo(126f, 230f)
        cubicTo(126f, 237f, 131f, 241f, 140f, 241f)
        cubicTo(149f, 241f, 157f, 238f, 157f, 231f)
        lineTo(158f, 204f)
        close()
    }
    drawPath(legs, limbBrush)
    drawPath(legs, ChimeHeadDeep, style = Stroke(1.2f, join = StrokeJoin.Round))

    val shirt = Path().apply {
        moveTo(85f, 156f)
        cubicTo(85f, 156f, 78f, 176f, 79f, 206f)
        cubicTo(95f, 215f, 145f, 215f, 161f, 206f)
        cubicTo(162f, 176f, 155f, 156f, 155f, 156f)
        close()
    }
    drawPath(shirt, Brush.linearGradient(listOf(ShirtTop, ShirtMid, ShirtDeep), Offset(90f, 156f), Offset(150f, 214f)))
    drawOval(Color(0x730A4519), Offset(86f, 152f), Size(68f, 16f))

    drawArc(
        color = ChestArcLime,
        startAngle = 128f,
        sweepAngle = 212f,
        useCenter = false,
        topLeft = Offset(87f, 170f),
        size = Size(20f, 22f),
        style = Stroke(width = 2.6f, cap = StrokeCap.Round),
    )

    val belt = Path().apply {
        moveTo(78f, 197f)
        quadraticTo(120f, 206f, 162f, 197f)
        lineTo(163f, 209f)
        quadraticTo(120f, 218f, 77f, 209f)
        close()
    }
    drawPath(belt, Brush.verticalGradient(listOf(BeltTop, BeltMid, BeltDeep), 197f, 216f))
    drawPath(belt, BeltStroke, style = Stroke(1.0f))

    drawCircle(
        brush = Brush.radialGradient(listOf(StarGlowInner, StarGlowOuter), Offset(120f, 206f), 22f),
        radius = 22f,
        center = Offset(120f, 206f),
    )
    drawFiveStar(Offset(120f, 206f), outerR = 8.4f, innerR = 3.8f)
}

private fun DrawScope.drawFiveStar(center: Offset, outerR: Float, innerR: Float) {
    val pts = listOf(
        0f to -outerR,
        innerR * 0.62f to -innerR * 0.72f,
        outerR * 0.95f to -outerR * 0.28f,
        innerR * 0.96f to innerR * 0.34f,
        outerR * 0.59f to outerR * 0.84f,
        0f to innerR * 0.95f,
        -outerR * 0.59f to outerR * 0.84f,
        -innerR * 0.96f to innerR * 0.34f,
        -outerR * 0.95f to -outerR * 0.28f,
        -innerR * 0.62f to -innerR * 0.72f,
    )
    val star = Path().apply {
        pts.forEachIndexed { idx, (px, py) ->
            if (idx == 0) moveTo(center.x + px, center.y + py) else lineTo(center.x + px, center.y + py)
        }
        close()
    }
    drawPath(star, StarGold)
    drawPath(star, StarStroke, style = Stroke(1.1f, join = StrokeJoin.Round))
}

private fun DrawScope.drawChimeHead(
    mood: ChimeMood,
    sproutAngle: Float,
    mouthOpen: Float,
) {
    val headTilt = when (mood) {
        ChimeMood.Thinking -> -4f
        ChimeMood.Sad -> 4f
        else -> 0f
    }
    rotate(headTilt, pivot = Offset(120f, 118f)) {
        drawChimeSprout(mood, sproutAngle)
        val head = Path().apply {
            moveTo(120f, 48f)
            cubicTo(168f, 48f, 198f, 76f, 198f, 113f)
            cubicTo(198f, 145f, 173f, 163f, 120f, 163f)
            cubicTo(67f, 163f, 42f, 145f, 42f, 113f)
            cubicTo(42f, 76f, 72f, 48f, 120f, 48f)
            close()
        }
        drawPath(
            head,
            Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to HeadBright,
                    0.34f to HeadLight,
                    0.74f to HeadMid,
                    1.0f to ChimeHeadDeep,
                ),
                center = Offset(102f, 76f),
                radius = 112f,
            ),
        )
        drawPath(head, HeadStroke, style = Stroke(1.5f))

        rotate(-10f, pivot = Offset(105f, 68f)) {
            drawOval(SpecularWhite, Offset(73f, 56f), Size(64f, 24f))
        }

        drawOval(
            Brush.radialGradient(listOf(BlushInner, BlushOuter), Offset(65f, 127f), 16f),
            Offset(51f, 118.5f),
            Size(28f, 17f),
        )
        drawOval(
            Brush.radialGradient(listOf(BlushInner, BlushOuter), Offset(175f, 127f), 16f),
            Offset(161f, 118.5f),
            Size(28f, 17f),
        )

        drawChimeFace(mood, mouthOpen)
    }
}
