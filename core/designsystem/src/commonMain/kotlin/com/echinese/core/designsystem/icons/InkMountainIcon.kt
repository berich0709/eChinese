package com.echinese.core.designsystem.icons

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * 学习页背景的水墨山（XLG-CS-6 ⑥）：单个 ImageVector，不含动画。
 * 画稿是单色墨形，使用方按皮肤主色着色并压低透明度（≤ 0.1），不跟随插画固有色板。
 */
internal val IconInkMountain: ImageVector by lazy {
    icon(
        name = "InkMountain",
        width = 312f,
        height = 520f,
        defaultWidth = 312.dp,
        defaultHeight = 520.dp,
    ) {
        vectorPath(fill = Ink) {
            moveTo(0f, 430f)
            curveTo(40f, 360f, 80f, 360f, 120f, 410f)
            curveTo(160f, 460f, 200f, 370f, 240f, 390f)
            curveTo(270f, 404f, 290f, 380f, 312f, 365f)
            lineTo(312f, 520f)
            lineTo(0f, 520f)
            close()
        }
        vectorPath(fill = Ink) {
            moveTo(0f, 478f)
            curveTo(60f, 430f, 110f, 410f, 170f, 462f)
            curveTo(220f, 506f, 260f, 450f, 312f, 432f)
            lineTo(312f, 520f)
            lineTo(0f, 520f)
            close()
        }
        vectorPath(fill = Ink) {
            moveTo(190f, 210f)
            curveTo(215f, 150f, 240f, 110f, 270f, 125f)
            curveTo(292f, 136f, 302f, 165f, 312f, 175f)
            lineTo(312f, 260f)
            lineTo(180f, 260f)
            close()
        }
    }
}
