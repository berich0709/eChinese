package com.echinese.core.designsystem.icons

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

internal val IconToneGrid: ImageVector by lazy {
    icon("ToneGrid", width = 64f, height = 40f, defaultWidth = 64.dp, defaultHeight = 40.dp) {
        vectorPath(stroke = Ink, strokeWidth = 1.2f) {
            moveTo(6f, 6f)
            lineTo(58f, 6f)
        }
        vectorPath(stroke = Ink, strokeWidth = 1.2f) {
            moveTo(6f, 13f)
            lineTo(58f, 13f)
        }
        vectorPath(stroke = Ink, strokeWidth = 1.2f) {
            moveTo(6f, 20f)
            lineTo(58f, 20f)
        }
        vectorPath(stroke = Ink, strokeWidth = 1.2f) {
            moveTo(6f, 27f)
            lineTo(58f, 27f)
        }
        vectorPath(stroke = Ink, strokeWidth = 1.2f) {
            moveTo(6f, 34f)
            lineTo(58f, 34f)
        }
    }
}
