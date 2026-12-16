package com.echinese.feature.practice.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.video.LocalVideoFullscreenController
import com.echinese.core.designsystem.components.video.LocalVideoFullscreenHost
import com.echinese.core.designsystem.slot.LocalVideoEngine
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.VideoSource
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.AudioPlayer
import kotlin.reflect.KClass

/**
 * 视频 Demo（[Route.VideoDemoRoute]，探索 → 小工具「Demo」）。
 *
 * 视频打包在安装包里（androidApp assets/video-demo/video.mp4，design/video-demo/build/app.py 拷贝）；
 * 内容（句子、词典、总结、印尼语详解与拼音例句）是 [VIDEO_DEMO_JSON]。
 * 全屏复用壳层的 [LocalVideoFullscreenController]（横屏 + 隐藏系统栏）与 [LocalVideoFullscreenHost]（同窗口顶层），
 * 切换全屏时把同一个 [session] 换到全屏画面上，视频不断播。
 */
class VideoDemoEntry(
    private val audio: AudioPlayer,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.VideoDemoRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        if (route !is Route.VideoDemoRoute) return
        val engine = LocalVideoEngine.current
        val fullscreenController = LocalVideoFullscreenController.current
        val fullscreenHost = LocalVideoFullscreenHost.current
        val content = remember { VideoDemoContent.parse() }
        val session = remember(engine) { engine?.create() }
        val model = remember(content, session) { VideoDemoModel(content, session, audio) }
        val state by model.state.collectAsState()
        val currentFullscreen by rememberUpdatedState(state.fullscreen)

        LaunchedEffect(session) {
            val current = session ?: return@LaunchedEffect
            current.load(VideoSource(id = VIDEO_DEMO_ID, url = VIDEO_DEMO_URL), startMs = 0L, autoPlay = false)
            current.state.collect(model::onVideoState)
        }
        LaunchedEffect(state.fullscreen) {
            fullscreenController?.onFullscreenChanged(state.fullscreen)
            if (!state.fullscreen) fullscreenHost?.hide()
        }
        // 离开页面：停掉朗读、退出全屏、释放播放器。
        DisposableEffect(session) {
            onDispose {
                audio.stop()
                if (currentFullscreen) fullscreenController?.onFullscreenChanged(false)
                fullscreenHost?.hide()
                session?.release()
            }
        }

        val videoSurface: (@Composable (Modifier) -> Unit)? = if (engine != null && session != null) {
            { modifier -> engine.Surface(session, modifier) }
        } else {
            null
        }

        VideoDemoScreen(
            state = state,
            model = model,
            onBack = { nav.back() },
            // 全屏时画面交给全屏层，同一个 ExoPlayer 不能同时绑两个 SurfaceView。
            surface = if (state.fullscreen) null else videoSurface,
        )

        if (state.fullscreen) {
            if (fullscreenHost != null) {
                fullscreenHost.Show {
                    val live by model.state.collectAsState()
                    VideoDemoFullscreen(state = live, model = model, surface = videoSurface)
                }
            } else {
                VideoDemoFullscreen(state = state, model = model, surface = videoSurface)
            }
        }
    }
}

internal const val VIDEO_DEMO_ID = "video-demo/chongqing-hotpot"

/** Android 安装包里的视频（ExoPlayer 用 DefaultDataSource 读 asset:///）。iOS 以后换成 bundle 里的文件地址。 */
internal const val VIDEO_DEMO_URL = "asset:///video-demo/video.mp4"
