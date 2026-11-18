package com.echinese.core.designsystem.icons

import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

/**
 * 插画固有色板（来自原型 p-* 的 fill/stroke）。插画是内容，不跟随皮肤换色；
 * ImageVector 构建期读不到 LocalTokens，所以画稿颜色在这里固化。
 */
private object Art {
    val RiceBowl = Color(0xFFF4F1EA)
    val RiceOutline = Color(0xFFC9C2B3)
    val White = Color(0xFFFFFFFF)
    val RiceGrain = Color(0xFFE2DDD0)
    val Chopstick = Color(0xFFB9824C)
    val NoodleBowl = Color(0xFFE86A4C)
    val NoodleOutline = Color(0xFFC24E33)
    val NoodleSoup = Color(0xFFF6D79B)
    val NoodleStrand = Color(0xFFE8B860)
    val TeaCup = Color(0xFF7DBF8E)
    val TeaOutline = Color(0xFF4E9A63)
    val TeaSurface = Color(0xFFB6862F)
    val Steam = Color(0xFFB5C8BC)
    val Saucer = Color(0xFFC9D8CE)
    val CoffeeOutline = Color(0xFF9A7B63)
    val Coffee = Color(0xFF8B5E3C)
    val CoffeeLid = Color(0xFF6B4A33)
}

internal val IconRice: ImageVector by lazy {
    icon("Rice", width = 100f, height = 100f, defaultWidth = 100.dp, defaultHeight = 100.dp) {
        vectorPath(fill = Art.RiceBowl, stroke = Art.RiceOutline, strokeWidth = 3f) {
            moveTo(16f, 50f)
            lineTo(84f, 50f)
            arcTo(34f, 30f, 0f, false, true, 16f, 50f)
            close()
        }
        vectorPath(fill = Art.White, stroke = Art.RiceGrain, strokeWidth = 3f) {
            moveTo(22f, 50f)
            curveTo(26f, 34f, 74f, 34f, 78f, 50f)
        }
        vectorPath(fill = Art.RiceGrain) {
            moveTo(42.5f, 42f)
            arcTo(2.5f, 2.5f, 0f, false, true, 40f, 44.5f)
            arcTo(2.5f, 2.5f, 0f, false, true, 37.5f, 42f)
            arcTo(2.5f, 2.5f, 0f, false, true, 40f, 39.5f)
            arcTo(2.5f, 2.5f, 0f, false, true, 42.5f, 42f)
            close()
        }
        vectorPath(fill = Art.RiceGrain) {
            moveTo(57.5f, 40f)
            arcTo(2.5f, 2.5f, 0f, false, true, 55f, 42.5f)
            arcTo(2.5f, 2.5f, 0f, false, true, 52.5f, 40f)
            arcTo(2.5f, 2.5f, 0f, false, true, 55f, 37.5f)
            arcTo(2.5f, 2.5f, 0f, false, true, 57.5f, 40f)
            close()
        }
        vectorPath(fill = Art.RiceGrain) {
            moveTo(50.5f, 45f)
            arcTo(2.5f, 2.5f, 0f, false, true, 48f, 47.5f)
            arcTo(2.5f, 2.5f, 0f, false, true, 45.5f, 45f)
            arcTo(2.5f, 2.5f, 0f, false, true, 48f, 42.5f)
            arcTo(2.5f, 2.5f, 0f, false, true, 50.5f, 45f)
            close()
        }
        vectorPath(stroke = Art.Chopstick, strokeWidth = 3.5f, cap = StrokeCap.Round) {
            moveTo(60f, 22f)
            lineTo(82f, 12f)
            moveTo(64f, 28f)
            lineTo(86f, 20f)
        }
    }
}


internal val IconNoodle: ImageVector by lazy {
    icon("Noodle", width = 100f, height = 100f, defaultWidth = 100.dp, defaultHeight = 100.dp) {
        vectorPath(fill = Art.NoodleBowl, stroke = Art.NoodleOutline, strokeWidth = 3f) {
            moveTo(14f, 50f)
            lineTo(86f, 50f)
            arcTo(36f, 30f, 0f, false, true, 14f, 50f)
            close()
        }
        vectorPath(fill = Art.NoodleSoup) {
            moveTo(24f, 50f)
            curveTo(26f, 40f, 74f, 38f, 76f, 50f)
        }
        vectorPath(stroke = Art.NoodleStrand, strokeWidth = 3f) {
            moveTo(30f, 50f)
            curveTo(30f, 38f, 36f, 38f, 36f, 50f)
            moveTo(40f, 50f)
            curveTo(40f, 36f, 46f, 36f, 46f, 50f)
            moveTo(50f, 50f)
            curveTo(50f, 36f, 56f, 36f, 56f, 50f)
            moveTo(60f, 50f)
            curveTo(60f, 38f, 66f, 38f, 66f, 50f)
        }
        vectorPath(stroke = Art.Chopstick, strokeWidth = 3.5f, cap = StrokeCap.Round) {
            moveTo(48f, 24f)
            lineTo(78f, 10f)
            moveTo(52f, 30f)
            lineTo(82f, 18f)
        }
        vectorPath(stroke = Art.White, strokeWidth = 3f, alpha = 0.5f) {
            moveTo(22f, 72f)
            lineTo(78f, 72f)
        }
    }
}


internal val IconTea: ImageVector by lazy {
    icon("Tea", width = 100f, height = 100f, defaultWidth = 100.dp, defaultHeight = 100.dp) {
        vectorPath(fill = Art.TeaCup, stroke = Art.TeaOutline, strokeWidth = 3f) {
            moveTo(24f, 40f)
            lineTo(70f, 40f)
            lineTo(70f, 60f)
            arcTo(23f, 22f, 0f, false, true, 24f, 60f)
            close()
        }
        vectorPath(stroke = Art.TeaOutline, strokeWidth = 3f) {
            moveTo(70f, 46f)
            lineTo(76f, 46f)
            arcTo(8f, 8f, 0f, false, true, 76f, 62f)
            lineTo(69f, 62f)
        }
        vectorPath(fill = Art.TeaSurface) {
            moveTo(70f, 40f)
            arcTo(23f, 5f, 0f, false, true, 47f, 45f)
            arcTo(23f, 5f, 0f, false, true, 24f, 40f)
            arcTo(23f, 5f, 0f, false, true, 47f, 35f)
            arcTo(23f, 5f, 0f, false, true, 70f, 40f)
            close()
        }
        vectorPath(stroke = Art.Steam, strokeWidth = 3f, cap = StrokeCap.Round) {
            moveTo(38f, 30f)
            curveTo(34f, 24f, 42f, 22f, 38f, 16f)
            moveTo(52f, 30f)
            curveTo(48f, 24f, 56f, 22f, 52f, 16f)
        }
        vectorPath(stroke = Art.Saucer, strokeWidth = 4f, cap = StrokeCap.Round) {
            moveTo(18f, 84f)
            lineTo(78f, 84f)
        }
    }
}


internal val IconCoffee: ImageVector by lazy {
    icon("Coffee", width = 100f, height = 100f, defaultWidth = 100.dp, defaultHeight = 100.dp) {
        vectorPath(fill = Art.White, stroke = Art.CoffeeOutline, strokeWidth = 3f) {
            moveTo(28f, 30f)
            lineTo(68f, 30f)
            lineTo(63f, 84f)
            lineTo(33f, 84f)
            close()
        }
        vectorPath(fill = Art.Coffee) {
            moveTo(30f, 46f)
            lineTo(66f, 46f)
            lineTo(64f, 66f)
            lineTo(32f, 66f)
            close()
        }
        vectorPath(fill = Art.CoffeeLid) {
            moveTo(24f, 24f)
            lineTo(72f, 24f)
            lineTo(72f, 32f)
            lineTo(24f, 32f)
            close()
        }
        vectorPath(stroke = Art.CoffeeLid, strokeWidth = 3f) {
            moveTo(48f, 24f)
            lineTo(48f, 16f)
        }
    }
}
