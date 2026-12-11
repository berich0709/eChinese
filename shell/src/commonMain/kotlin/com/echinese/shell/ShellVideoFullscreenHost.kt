package com.echinese.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.video.VideoFullscreenHost

/**
 * 共享层全屏层的宿主（MD-2 ③）：视频页把全屏画面注册进来，[App] 在根部把它画在导航 / Tab 栏之上。
 * 这样全屏层与播放器同属一个窗口，MainActivity 隐藏系统栏 / 横屏才对它生效，返回键也走同一个
 * LocalBackInterceptors。不用 Dialog：Dialog 是另一个窗口，转屏与系统栏都不受主窗口控制。
 */
class ShellVideoFullscreenHost : VideoFullscreenHost {
    private var content: (@Composable () -> Unit)? by mutableStateOf(null)

    /** 视频页在 fullscreen 时调用；每次重组更新内容（画面状态随时间变化）。 */
    @Composable
    override fun Show(content: @Composable () -> Unit) {
        SideEffect { this.content = content }
    }

    override fun hide() {
        content = null
    }

    /** App 根部调用：有全屏内容时盖住整个应用（含底部 Tab 栏）。 */
    @Composable
    fun Overlay(modifier: Modifier = Modifier) {
        val current = content ?: return
        Box(modifier) { current() }
    }
}
