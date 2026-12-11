package com.echinese.core.designsystem.components.video

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.slot.LocalVideoEngine
import com.echinese.core.designsystem.slot.VideoCaption
import com.echinese.core.designsystem.slot.VideoCue
import com.echinese.core.designsystem.slot.VideoSource
import com.echinese.core.designsystem.slot.VideoState
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * MD-2 ⑥ 截图：封面 / 加载 / 控制条 / 失败 / 全屏层。
 * 用假的 VideoEngine / VideoSession，不联网、不初始化 ExoPlayer。
 */
@OptIn(ExperimentalTestApi::class)
class VideoPlayerShotTest {

    private val source = VideoSource(
        id = "video_md2_demo",
        url = "https://cdn.test/lessons/md2-demo.mp4",
        captions = listOf(
            VideoCaption("zh", cues = listOf(VideoCue(0, 120_000, "你好，欢迎来到中文课。"))),
            VideoCaption("zh-pinyin", cues = listOf(VideoCue(0, 120_000, "nǐ hǎo, huānyíng lái dào zhōngwén kè."))),
            VideoCaption("id", cues = listOf(VideoCue(0, 120_000, "Halo, selamat datang di kelas bahasa Mandarin."))),
        ),
    )

    private val playing = VideoState(
        phase = VideoState.Phase.Playing,
        positionMs = 48_000,
        durationMs = 120_000,
        bufferedMs = 90_000,
        firstFrameRendered = true,
        speed = 1f,
    )

    private fun portraitShot(
        name: String,
        engine: FakeVideoEngine?,
        beforeCapture: ComposeUiTest.() -> Unit = {},
    ) = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(
                    strings = Strings("id", listOf(DesignStrings)),
                    motion = MotionLevel.Off,
                ) {
                    val c = LocalTokens.current.colors
                    Box(
                        Modifier.fillMaxSize().background(c.bg).padding(20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CompositionLocalProvider(LocalVideoEngine provides engine) {
                            VideoPlayer(source = source, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
        beforeCapture()
        onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun 未开始只有封面() = portraitShot("video_cover", engine = null)

    @Test
    fun 加载中封面加加载圈() = portraitShot(
        name = "video_loading",
        engine = FakeVideoEngine { FakeVideoSession(VideoState(phase = VideoState.Phase.Loading)) },
    ) {
        // 300ms 之后才出现加载圈；虚拟时钟推进 400ms。
        mainClock.advanceTimeBy(400)
        waitForIdle()
    }

    @Test
    fun 播放中显示控制条() = portraitShot(
        name = "video_controls",
        // 标题挪到左上角：白色标题正好压在画面正中时，大播放按钮的白图标在截图里看不出来。
        engine = FakeVideoEngine(surface = { VideoTestFrame(it, titleAtTop = true) }) {
            FakeVideoSession(playing)
        },
    )

    @Test
    fun 失败显示重试() = portraitShot(
        name = "video_failed",
        engine = FakeVideoEngine {
            FakeVideoSession(
                VideoState(
                    phase = VideoState.Phase.Failed,
                    durationMs = 120_000,
                    error = "demo_playback_error",
                ),
            )
        },
    )

    @Test
    fun 全屏层() = runDesktopComposeUiTest(1688, 780) {
        val state = playing.copy(positionMs = 72_000)
        val session = FakeVideoSession(state)
        val engine = FakeVideoEngine { session }
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                ETheme(strings = Strings("id", listOf(DesignStrings)), motion = MotionLevel.Off) {
                    VideoFullscreenContent(
                        engine = engine,
                        session = session,
                        state = state,
                        source = source,
                        speed = 1f,
                        captionLangs = listOf("zh", "zh-pinyin", "id"),
                        selectedCaption = "zh",
                        spinnerVisible = false,
                        controlsVisible = true,
                        showSpeed = true,
                        onInteraction = {},
                        onPlayPause = {},
                        onSeek = {},
                        onSeekBy = {},
                        onSpeed = {},
                        onCaption = {},
                        onRetry = {},
                        onExit = {},
                    )
                }
            }
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/video_fullscreen.png")
        // 内嵌控制条改版后的全屏对照：全屏布局与改版前完全一致。
        onRoot().captureRoboImage("build/outputs/roborazzi/video_controls_fullscreen.png")
    }
}
