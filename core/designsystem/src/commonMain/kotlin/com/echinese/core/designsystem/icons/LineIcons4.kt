package com.echinese.core.designsystem.icons

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser

/*
 * 线性图标（四）：直接用原型 SVG 的 path 字符串（PathParser 解析），和原型的 <symbol> 一一对应。
 * 末尾的 LINE 是原型之外的渠道品牌图标（需求池 18）：用线性图标同款 2dp 描边手绘气泡，字样实心。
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

/**
 * 渠道品牌图标：LINE（Z-14）。品牌合规版——不画官方绿色方底，只保留单色线稿：
 * 24dp 视框、2dp 圆头描边气泡 + 气泡里实心的 LINE 字样（同 IconWhatsApp 的「描边气泡 + 实心细节」写法）。
 */
internal val IconLine: ImageVector by lazy {
    icon("Line") {
        // 对话气泡（左下角小尾巴）
        linearPath() {
            moveTo(6.5f, 3.5f)
            lineTo(17.5f, 3.5f)
            arcTo(3.5f, 3.5f, 0f, false, true, 21f, 7f)
            lineTo(21f, 13f)
            arcTo(3.5f, 3.5f, 0f, false, true, 17.5f, 16.5f)
            lineTo(11.5f, 16.5f)
            lineTo(8.5f, 20f)
            lineTo(8.5f, 16.5f)
            lineTo(6.5f, 16.5f)
            arcTo(3.5f, 3.5f, 0f, false, true, 3f, 13f)
            lineTo(3f, 7f)
            arcTo(3.5f, 3.5f, 0f, false, true, 6.5f, 3.5f)
            close()
        }
        // L
        linearPath(fill = Ink, stroke = null) {
            moveTo(6f, 7.5f)
            lineTo(7.4f, 7.5f)
            lineTo(7.4f, 11.6f)
            lineTo(8.4f, 11.6f)
            lineTo(8.4f, 13f)
            lineTo(6f, 13f)
            close()
        }
        // I
        linearPath(fill = Ink, stroke = null) {
            moveTo(9.2f, 7.5f)
            lineTo(10.6f, 7.5f)
            lineTo(10.6f, 13f)
            lineTo(9.2f, 13f)
            close()
        }
        // N
        linearPath(fill = Ink, stroke = null) {
            moveTo(11.4f, 7.5f)
            lineTo(12.8f, 7.5f)
            lineTo(13.8f, 11.6f)
            lineTo(13.8f, 7.5f)
            lineTo(15.2f, 7.5f)
            lineTo(15.2f, 13f)
            lineTo(13.8f, 13f)
            lineTo(12.8f, 8.9f)
            lineTo(12.8f, 13f)
            lineTo(11.4f, 13f)
            close()
        }
        // E
        linearPath(fill = Ink, stroke = null) {
            moveTo(15.8f, 7.5f)
            lineTo(18.2f, 7.5f)
            lineTo(18.2f, 8.7f)
            lineTo(17f, 8.7f)
            lineTo(17f, 9.7f)
            lineTo(17.8f, 9.7f)
            lineTo(17.8f, 10.9f)
            lineTo(17f, 10.9f)
            lineTo(17f, 11.8f)
            lineTo(18.2f, 11.8f)
            lineTo(18.2f, 13f)
            lineTo(15.8f, 13f)
            close()
        }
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

/** 搜索（原型 #i-search）：放大镜。 */
internal val IconSearch: ImageVector by lazy {
    icon("Search") {
        svgStroke("M11 4.5a6.5 6.5 0 1 1 0 13 6.5 6.5 0 0 1 0-13z")
        svgStroke("M16 16l4.5 4.5")
    }
}

/** 探索（原型 #i-explore）：指南针外圈 + 指针。 */
internal val IconCompass: ImageVector by lazy {
    icon("Compass") {
        svgStroke("M12 4a8 8 0 1 1 0 16 8 8 0 0 1 0-16z")
        svgStroke("M15.5 8.5l-2 5-5 2 2-5z")
    }
}

/** 设置（Z-1 新增）：齿轮外轮廓 + 中心圆。 */
internal val IconGear: ImageVector by lazy {
    icon("Gear") {
        svgStroke(
            "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0" +
                "l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51" +
                "a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08" +
                "a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18" +
                "a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39" +
                "a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09" +
                "a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25" +
                "a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
        )
        svgStroke("M15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0z")
    }
}
