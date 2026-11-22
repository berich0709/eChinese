package com.echinese.engine.step.stem.text

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.platform.fake.FakeAudioPlayer
import kotlin.test.Test
import kotlin.test.assertEquals

/** Q-04 行为：朗读按钮可点；坏数据不崩。 */
@OptIn(ExperimentalTestApi::class)
class PromptTextUiTest {
    @Test
    fun 点喇叭播放原句() {
        System.setProperty("skiko.data.path", "build/skiko")
        val audio = FakeAudioPlayer()
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(motion = MotionLevel.Off) {
                        PromptShotPage(promptBlock(AUDIO_JSON), PromptTextShotHost(audio = audio))
                    }
                }
            }
            onNode(hasClickAction()).performClick()
        }
        assertEquals(listOf("tts:我坐地铁去学校。" to 1f), audio.played)
    }

    @Test
    fun 缺text时不渲染也不崩溃() = assertRendersNothing(MISSING_TEXT_JSON, hidden = null)

    @Test
    fun 只有zh时不渲染也不崩溃() = assertRendersNothing(ZH_ONLY_JSON, hidden = "我要一碗面条。")

    private fun assertRendersNothing(json: String, hidden: String?) {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(motion = MotionLevel.Off) {
                        PromptShotPage(promptBlock(json), PromptTextShotHost())
                    }
                }
            }
            onRoot().assertExists()
            if (hidden != null) {
                // 只有 zh 的块整块跳过，zh 原句不会被画出来（它就是答案）。
                assertEquals(0, onAllNodesWithText(hidden).fetchSemanticsNodes().size)
            }
        }
    }
}
