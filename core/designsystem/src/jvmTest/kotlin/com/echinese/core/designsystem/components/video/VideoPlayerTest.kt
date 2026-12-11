package com.echinese.core.designsystem.components.video

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.slot.LocalVideoEngine
import com.echinese.core.designsystem.slot.LocalVideoPositions
import com.echinese.core.designsystem.slot.VideoCaption
import com.echinese.core.designsystem.slot.VideoCue
import com.echinese.core.designsystem.slot.VideoEvent
import com.echinese.core.designsystem.slot.VideoOptions
import com.echinese.core.designsystem.slot.VideoPositions
import com.echinese.core.designsystem.slot.VideoSource
import com.echinese.core.designsystem.slot.VideoState
import com.echinese.core.designsystem.theme.ETheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * MD-2 ⑥：共享层 VideoPlayer 用假 VideoEngine / VideoSession 做交互单测（不联网）。
 * 覆盖：没引擎只画封面、点封面播放、双击右半屏 +10 秒、暂停、字幕开关、倍速、失败重试、续播起点。
 */
@OptIn(ExperimentalTestApi::class)
class VideoPlayerTest {

    private val source = VideoSource(
        id = "video_unit",
        url = "https://cdn.test/unit.mp4",
        captions = listOf(
            VideoCaption("zh", cues = listOf(VideoCue(0, 60_000, "你好"))),
            VideoCaption("zh-pinyin", cues = listOf(VideoCue(0, 60_000, "nǐ hǎo"))),
            VideoCaption("id", cues = listOf(VideoCue(0, 60_000, "Halo"))),
        ),
    )

    private val playing = VideoState(
        phase = VideoState.Phase.Playing,
        positionMs = 10_000,
        durationMs = 60_000,
        bufferedMs = 30_000,
        firstFrameRendered = true,
    )

    /** 模拟 shell 的根宿主：把全屏内容画在应用根部。 */
    private class TestHost : VideoFullscreenHost {
        var content: (@Composable () -> Unit)? by mutableStateOf(null)
            private set

        @Composable
        override fun Show(content: @Composable () -> Unit) {
            SideEffect { this.content = content }
        }

        override fun hide() {
            content = null
        }

        @Composable
        fun Overlay() {
            val current = content ?: return
            Box(Modifier.fillMaxSize()) { current() }
        }
    }

    private class TestPositions(initial: Map<String, Long> = emptyMap()) : VideoPositions {
        val values = initial.toMutableMap()
        override fun get(id: String): Long? = values[id]
        override fun put(id: String, positionMs: Long) {
            values[id] = positionMs
        }
    }

    private fun runScenario(
        state: VideoState,
        positions: VideoPositions? = null,
        engine: FakeVideoEngine? = FakeVideoEngine { FakeVideoSession(state) },
        options: VideoOptions = VideoOptions(),
        events: MutableList<VideoEvent> = mutableListOf(),
        block: ComposeUiTest.(FakeVideoSession?) -> Unit,
    ) = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(strings = Strings("id", listOf(DesignStrings)), motion = MotionLevel.Off) {
                    CompositionLocalProvider(
                        LocalVideoEngine provides engine,
                        LocalVideoPositions provides positions,
                    ) {
                        VideoPlayer(
                            source = source,
                            modifier = Modifier.fillMaxWidth(),
                            options = options,
                            onEvent = { events += it },
                        )
                    }
                }
            }
        }
        waitForIdle()
        block(engine?.sessions?.firstOrNull())
    }

    @Test
    fun 没有引擎时只画封面占位() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(strings = Strings("id", listOf(DesignStrings))) {
                    CompositionLocalProvider(LocalVideoEngine provides null) {
                        VideoPlayer(source = source, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        onNodeWithTag(VideoPlayerTags.Placeholder).assertExists()
        onNodeWithTag(VideoPlayerTags.Stage).assertDoesNotExist()
    }

    @Test
    fun 未出首帧时点画面开始播放() = runScenario(VideoState(phase = VideoState.Phase.Paused)) { session ->
        onNodeWithTag(VideoPlayerTags.Stage).performClick()
        // 有双击手势时单击要等双击判定超时才回调。
        mainClock.advanceTimeBy(400)
        waitForIdle()
        assertEquals(1, session?.playCount)
    }

    @Test
    fun 播放中双击右半屏前进十秒() = runScenario(playing) { session ->
        onNodeWithTag(VideoPlayerTags.Stage).performTouchInput {
            doubleClick(Offset(width * 0.8f, height / 2f))
        }
        waitForIdle()
        assertEquals(20_000L, session?.lastSeekMs)
    }

    @Test
    fun 双击左半屏后退十秒且不越界() = runScenario(playing.copy(positionMs = 4_000)) { session ->
        onNodeWithTag(VideoPlayerTags.Stage).performTouchInput {
            doubleClick(Offset(width * 0.2f, height / 2f))
        }
        waitForIdle()
        assertEquals(0L, session?.lastSeekMs)
    }

    @Test
    fun 播放中暂停按钮暂停() = runScenario(playing) { session ->
        onNodeWithTag(VideoPlayerTags.PlayPause).performClick()
        waitForIdle()
        assertEquals(1, session?.pauseCount)
    }

    @Test
    fun 画面中央大按钮与播放暂停同步() = runScenario(playing) { session ->
        onNodeWithTag(VideoPlayerTags.PlayPauseCenter).assertExists()
        onNodeWithTag(VideoPlayerTags.PlayPauseCenter).performClick()
        waitForIdle()
        assertEquals(1, session?.pauseCount)
    }

    @Test
    fun 控制条隐藏时中央大按钮一起隐藏() = runScenario(playing) {
        onNodeWithTag(VideoPlayerTags.PlayPauseCenter).assertExists()
        mainClock.advanceTimeBy(3_100)
        waitForIdle()
        onNodeWithTag(VideoPlayerTags.PlayPauseCenter).assertDoesNotExist()
        onNodeWithTag(VideoPlayerTags.PlayPause).assertDoesNotExist()
    }

    @Test
    fun 字幕开关切换中文与拼音() = runScenario(playing) {
        onNodeWithTag(VideoPlayerTags.Captions).performClick()
        waitForIdle()
        onNodeWithText("Pinyin").assertExists()
        onNodeWithText("Pinyin").performClick()
        waitForIdle()
        onNodeWithText("nǐ hǎo").assertExists()
    }

    @Test
    fun 倍速菜单选择一点五倍() = runScenario(playing) { session ->
        onNodeWithTag(VideoPlayerTags.Speed).performClick()
        waitForIdle()
        onNodeWithText("1.5×").performClick()
        waitForIdle()
        assertEquals(1.5f, session?.lastSpeed)
    }

    @Test
    fun 失败显示文案并可重试() = runScenario(
        VideoState(phase = VideoState.Phase.Failed, durationMs = 60_000, error = "unit_failure"),
    ) { session ->
        onNodeWithText("Video gagal dimuat").assertExists()
        onNodeWithTag(VideoPlayerTags.Retry).performClick()
        waitForIdle()
        assertEquals(2, session?.loadCount)
    }

    @Test
    fun 按视频id从上次位置续播() {
        val positions = TestPositions(mapOf(source.id to 30_000L))
        runScenario(playing, positions = positions) { session ->
            assertEquals(30_000L, session?.lastStartMs)
        }
    }

    @Test
    fun 全屏层由根部宿主显示并可用退出按钮关闭() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val session = FakeVideoSession(playing)
        val engine = FakeVideoEngine { session }
        val host = TestHost()
        setContent {
            PhoneFrame {
                ETheme(strings = Strings("id", listOf(DesignStrings)), motion = MotionLevel.Off) {
                    Box(Modifier.fillMaxSize()) {
                        CompositionLocalProvider(
                            LocalVideoEngine provides engine,
                            LocalVideoFullscreenHost provides host,
                        ) {
                            VideoPlayer(source = source, modifier = Modifier.fillMaxWidth())
                        }
                        host.Overlay()
                    }
                }
            }
        }
        onNodeWithTag(VideoPlayerTags.Fullscreen).performClick()
        waitForIdle()
        // 全屏层的退出按钮（内联播放器的是「进入全屏」，文案不同，唯一）。
        onNodeWithContentDescription("Keluar dari layar penuh").assertExists()
        onNodeWithContentDescription("Keluar dari layar penuh").performClick()
        waitForIdle()
        onNodeWithContentDescription("Keluar dari layar penuh").assertDoesNotExist()
    }

    @Test
    fun 全屏按钮发出全屏事件() {
        val events = mutableListOf<VideoEvent>()
        runScenario(playing, events = events) {
            onNodeWithTag(VideoPlayerTags.Fullscreen).performClick()
            waitForIdle()
            assertTrue(events.any { it is VideoEvent.Fullscreen && it.on })
        }
    }
}
