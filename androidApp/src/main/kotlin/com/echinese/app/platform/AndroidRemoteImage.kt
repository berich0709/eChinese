package com.echinese.app.platform

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.echinese.core.designsystem.slot.RemoteImageRenderer

/**
 * Android 远程图片渲染器（REQ-016）：使用轻量 Coil 3 `AsyncImage` 替代重型 `SubcomposeAsyncImage`，
 * 消除课程广场 / 考试列表 `LazyColumn` 滑动时的逐卡子组合卡顿；加载中或失败时展示兜底封面。
 */
internal object AndroidRemoteImage : RemoteImageRenderer {
    @Composable
    override fun Image(
        url: String,
        contentDescription: String?,
        modifier: Modifier,
        fallback: @Composable () -> Unit,
    ) {
        var loaded by remember(url) { mutableStateOf(false) }
        Box(modifier = modifier) {
            if (!loaded) {
                fallback()
            }
            AsyncImage(
                model = url,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                onSuccess = { loaded = true },
                onError = { loaded = false },
            )
        }
    }
}
