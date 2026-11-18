package com.echinese.core.designsystem.icons

import androidx.compose.ui.graphics.vector.ImageVector

object Illustrations {
    val Rice: ImageVector get() = IconRice
    val Noodle: ImageVector get() = IconNoodle
    val Tea: ImageVector get() = IconTea
    val Coffee: ImageVector get() = IconCoffee

    val All: List<ImageVector> by lazy { listOf(Rice, Noodle, Tea, Coffee) }
}
