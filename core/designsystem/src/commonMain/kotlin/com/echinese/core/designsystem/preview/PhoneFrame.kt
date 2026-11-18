package com.echinese.core.designsystem.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/** 截图测试用的手机画布：390×844dp、2 倍密度，与原型参考图（docs/tasks/assets）一致。 */
const val PHONE_WIDTH_PX = 780
const val PHONE_HEIGHT_PX = 1688

@Composable
fun PhoneFrame(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
        Box(Modifier.size(390.dp, 844.dp).background(Color.White)) { content() }
    }
}
