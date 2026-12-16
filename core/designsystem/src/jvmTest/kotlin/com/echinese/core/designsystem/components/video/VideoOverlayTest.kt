package com.echinese.core.designsystem.components.video

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.slot.LocalVideoEngine
import com.echinese.core.designsystem.slot.VideoSource
import com.echinese.core.designsystem.slot.VideoState
import com.echinese.core.designsystem.theme.ETheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** VD-1：叠加层插槽在小窗和全屏都画；叠加层里的点击不切换控制条；控制器能暂停 / 跳转。 */
@OptIn(ExperimentalTestApi::class)
class VideoOverlayTest {
    private val source = VideoSource(id = "v1", url = "https://cdn.test/v1.mp4")
    private val playing = VideoState(
        phase = VideoState.Phase.Playing,
        positionMs = 3_000,
        durationMs = 60_000,
        firstFrameRendered = true,
    )

    private class Host : VideoFullscreenHost {
        private var content: (@Composable () -> Unit)? by mutableStateOf(null)

        @Composable
        override fun Show(content: @Composable () -> Unit) {
            SideEffect { this.content = content }
        }

        override fun hide() {
            content = null
        }

        @Composable
        fun Overlay() {
            content?.invoke()
        }
    }

    @Test
    fun 小窗与全屏都画叠加层且点叠加层不触发画面点击() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val session = FakeVideoSession(playing)
        val host = Host()
        var taps = 0
        var lastFullscreen: Boolean? = null
        setContent {
            PhoneFrame {
                ETheme(strings = Strings("id", listOf(DesignStrings)), motion = MotionLevel.Off) {
                    Box(Modifier.fillMaxSize()) {
                        CompositionLocalProvider(
                            LocalVideoEngine provides FakeVideoEngine { session },
                            LocalVideoFullscreenHost provides host,
                        ) {
                            VideoPlayer(
                                source = source,
                                modifier = Modifier.fillMaxWidth(),
                                overlay = { info ->
                                    SideEffect { lastFullscreen = info.fullscreen }
                                    Box(Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(bottom = info.bottomInset).size(120.dp, 32.dp).testTag("word").clickable { taps++ })
                                },
                            )
                        }
                        host.Overlay()
                    }
                }
            }
        }
        waitForIdle()
        onNodeWithTag("word").performClick()
        waitForIdle()
        assertEquals(1, taps)
        // 点叠加层里的元素不会走「点画面」：不会暂停 / 开播。
        assertEquals(0, session.pauseCount)
        assertEquals(false, lastFullscreen)

        onNodeWithTag(VideoPlayerTags.Fullscreen).performClick()
        waitForIdle()
        onNodeWithContentDescription("Keluar dari layar penuh").assertExists()
        onNodeWithTag("word").assertExists()
        assertEquals(true, lastFullscreen)
    }

    @Test
    fun 没传叠加层时不画叠加层容器() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(strings = Strings("id", listOf(DesignStrings)), motion = MotionLevel.Off) {
                    CompositionLocalProvider(LocalVideoEngine provides FakeVideoEngine { FakeVideoSession(playing) }) {
                        VideoPlayer(source = source, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        waitForIdle()
        onNodeWithTag(VideoPlayerTags.Overlay).assertDoesNotExist()
    }

    @Test
    fun 控制器绑定后可暂停与跳转() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val session = FakeVideoSession(playing)
        val controller = VideoController()
        setContent {
            PhoneFrame {
                ETheme(strings = Strings("id", listOf(DesignStrings)), motion = MotionLevel.Off) {
                    CompositionLocalProvider(LocalVideoEngine provides FakeVideoEngine { session }) {
                        VideoPlayer(source = source, modifier = Modifier.fillMaxWidth(), controller = controller)
                    }
                }
            }
        }
        waitForIdle()
        controller.pause()
        controller.seekTo(12_000)
        assertTrue(session.pauseCount >= 1)
        assertEquals(12_000L, session.lastSeekMs)
    }
}
