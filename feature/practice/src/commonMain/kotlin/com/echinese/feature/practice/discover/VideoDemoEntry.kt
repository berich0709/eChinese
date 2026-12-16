package com.echinese.feature.practice.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.designsystem.components.video.rememberVideoController
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.VideoSource
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.AudioPlayer
import kotlin.reflect.KClass

/**
 * 视频 Demo（[Route.VideoDemoRoute]，探索 → 小工具「Demo」），对齐 HTML 原型 design/video-demo。
 *
 * 播放器用 designsystem 的 VideoPlayer（全屏、横屏、隐藏系统栏、倍速、续播都由它负责），
 * 可点字幕和全屏右侧栏通过它的 overlay 插槽叠在画面上，暂停 / 跳转通过 VideoController。
 * 视频打包在安装包里（androidApp assets/video-demo/video.mp4）；内容是生成的 [VIDEO_DEMO_JSON]。
 * 生词本只在本次打开有效，不写学习记录。
 */
class VideoDemoEntry(
    private val audio: AudioPlayer,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.VideoDemoRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        if (route !is Route.VideoDemoRoute) return
        val content = remember { VideoDemoContent.parse() }
        val controller = rememberVideoController()
        val model = remember(content, controller) { VideoDemoModel(content, controller, audio) }
        val state by model.state.collectAsState()
        // 离开页面停掉朗读；播放器自己负责释放和退出全屏。
        DisposableEffect(Unit) { onDispose { audio.stop() } }
        VideoDemoScreen(
            state = state,
            model = model,
            source = VIDEO_DEMO_SOURCE,
            controller = controller,
            onBack = { nav.back() },
        )
    }
}

/** Android 安装包里的视频（ExoPlayer 用 DefaultDataSource 读 asset:///）。iOS 以后换成 bundle 里的文件地址。 */
internal val VIDEO_DEMO_SOURCE = VideoSource(
    id = "video-demo/chongqing-hotpot",
    url = "asset:///video-demo/video.mp4",
)
