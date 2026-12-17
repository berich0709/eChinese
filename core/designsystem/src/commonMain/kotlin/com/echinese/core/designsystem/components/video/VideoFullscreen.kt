package com.echinese.core.designsystem.components.video

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.VideoEngine
import com.echinese.core.designsystem.slot.VideoSession
import com.echinese.core.designsystem.slot.VideoSource
import com.echinese.core.designsystem.slot.VideoState
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 平台的全屏副作用（横屏、隐藏系统栏）。共享层只负责全屏层的画面与返回键；
 * Android 壳在 MainActivity 里注入实现（iOS 壳以后接 AVPlayer 时注入自己的）。
 * 没有注入时（截图 / 桌面预览）全屏层照常显示，只是不转屏、不隐藏系统栏。
 */
fun interface VideoFullscreenController {
    fun onFullscreenChanged(on: Boolean)
}

val LocalVideoFullscreenController = staticCompositionLocalOf<VideoFullscreenController?> { null }

/**
 * 全屏层在应用根部的宿主（shell 注入）：把共享层的全屏画面画在导航 / Tab 栏之上，
 * 与播放器在同一个窗口里，平台隐藏系统栏才对它生效（Dialog 是另一个窗口，状态栏会回来）。
 * 视频页只调用 [Show] 注册内容；shell 的根组合调用宿主自己的 Overlay 画出来。
 */
interface VideoFullscreenHost {
    @Composable fun Show(content: @Composable () -> Unit)
    fun hide()
}

val LocalVideoFullscreenHost = staticCompositionLocalOf<VideoFullscreenHost?> { null }

/**
 * 没有 shell 全屏宿主时的兜底（桌面预览 / 单组件预览）：用 Dialog 承载同一个共享层全屏画面。
 * 正式 App 走 [LocalVideoFullscreenHost] 的根层，系统栏与返回键由主窗口处理。
 */
@Composable
internal fun VideoFullscreenDialog(onExit: () -> Unit, content: @Composable () -> Unit) {
    Dialog(
        onDismissRequest = onExit,
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        content()
    }
}

/** 全屏层本体（截图测试直接渲染它；真机由上面的 Dialog 承载）。 */
@Composable
internal fun VideoFullscreenContent(
    engine: VideoEngine,
    session: VideoSession,
    state: VideoState,
    source: VideoSource,
    speed: Float,
    captionLangs: List<String>,
    selectedCaption: String?,
    spinnerVisible: Boolean,
    controlsVisible: Boolean,
    showSpeed: Boolean,
    onInteraction: () -> Unit,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSpeed: (Float) -> Unit,
    onCaption: (String?) -> Unit,
    onRetry: () -> Unit,
    onExit: () -> Unit,
    overlay: (@Composable BoxScope.(VideoOverlayInfo) -> Unit)? = null,
) {
    val t = LocalTokens.current
    // 返回键先退出全屏（designsystem 的 LocalBackInterceptors），不出栈。
    InterceptBack { onExit() }
    Box(Modifier.fillMaxSize().background(t.colors.scrim)) {
        VideoStage(
            modifier = Modifier.fillMaxSize(),
            rounded = false,
            state = state,
            source = source,
            surface = {
                BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val wide = maxWidth / maxHeight > VIDEO_ASPECT_RATIO
                    val shape = if (wide) {
                        Modifier.fillMaxHeight().aspectRatio(VIDEO_ASPECT_RATIO)
                    } else {
                        Modifier.fillMaxWidth().aspectRatio(VIDEO_ASPECT_RATIO)
                    }
                    engine.Surface(session, shape)
                }
            },
            spinnerVisible = spinnerVisible,
            controlsVisible = controlsVisible,
            speed = speed,
            captionLangs = captionLangs,
            selectedCaption = selectedCaption,
            fullscreen = true,
            showSpeed = showSpeed,
            showFullscreen = true,
            onInteraction = onInteraction,
            onPlayPause = onPlayPause,
            onSeek = onSeek,
            onSeekBy = onSeekBy,
            onSpeed = onSpeed,
            onCaption = onCaption,
            onToggleFullscreen = onExit,
            onRetry = onRetry,
            overlay = overlay,
        )
    }
}
