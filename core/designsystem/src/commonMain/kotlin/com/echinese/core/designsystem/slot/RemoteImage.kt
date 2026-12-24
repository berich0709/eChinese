package com.echinese.core.designsystem.slot

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * 远程图片渲染槽位（REQ-016）：
 * designsystem 不直接引入网络图片库，由平台壳（androidApp 使用 Coil）通过 [LocalRemoteImage] 注入；
 * 桌面预览、截图测试、或加载中 / 加载失败时展示 [fallback]。
 */
interface RemoteImageRenderer {
    @Composable
    fun Image(
        url: String,
        contentDescription: String?,
        modifier: Modifier,
        fallback: @Composable () -> Unit,
    )
}

val LocalRemoteImage = staticCompositionLocalOf<RemoteImageRenderer?> { null }
