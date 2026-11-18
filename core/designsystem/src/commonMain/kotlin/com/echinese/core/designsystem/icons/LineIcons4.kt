package com.echinese.core.designsystem.icons

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser

/*
 * 线性图标（四）：直接用原型 SVG 的 path 字符串（PathParser 解析），和原型的 <symbol> 一一对应。
 */

private fun ImageVector.Builder.svgStroke(d: String) = addPath(
    pathData = PathParser().parsePathString(d).toNodes(),
    stroke = SolidColor(Ink),
    strokeLineWidth = 2f,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
)

private fun ImageVector.Builder.svgFill(d: String) = addPath(
    pathData = PathParser().parsePathString(d).toNodes(),
    fill = SolidColor(Ink),
)

/** 原型 #i-wa（WhatsApp）。 */
internal val IconWhatsApp: ImageVector by lazy {
    icon("WhatsApp") {
        svgStroke("M4 20l1.2-3.8A8.2 8.2 0 1 1 8.2 19z")
        svgFill("M9 9.5c.3 2 2 4.2 4.8 5l1.2-1.3-1.8-1-1 .8a4 4 0 0 1-1.8-1.9l.8-1-1-1.8z")
    }
}

/** 眼睛（密码可见）。 */
internal val IconEye: ImageVector by lazy {
    icon("Eye") {
        svgStroke("M2.5 12s3.5-6.5 9.5-6.5S21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z")
        svgStroke("M12 9.2a2.8 2.8 0 1 1 0 5.6 2.8 2.8 0 0 1 0-5.6z")
    }
}

/** 划掉的眼睛（密码隐藏）。 */
internal val IconEyeOff: ImageVector by lazy {
    icon("EyeOff") {
        svgStroke("M2.5 12s3.5-6.5 9.5-6.5S21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z")
        svgStroke("M4 4l16 16")
    }
}
