package com.echinese.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.SubcomposeAsyncImage
import com.echinese.core.designsystem.slot.RemoteImageRenderer

/**
 * Android 远程图片渲染器（REQ-016）：复用工程已有的 Coil 3 `SubcomposeAsyncImage` 加载用户头像；
 * 加载中或加载失败时平滑回退到调用方传入的 [fallback]（如首字母圆标）。
 */
internal object AndroidRemoteImage : RemoteImageRenderer {
    @Composable
    override fun Image(
        url: String,
        contentDescription: String?,
        modifier: Modifier,
        fallback: @Composable () -> Unit,
    ) {
        SubcomposeAsyncImage(
            model = url,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Crop,
            loading = { fallback() },
            error = { fallback() },
        )
    }
}
