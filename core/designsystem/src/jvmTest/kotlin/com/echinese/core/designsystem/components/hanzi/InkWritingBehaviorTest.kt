package com.echinese.core.designsystem.components.hanzi

import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * PF-3 ⑥ 单测：写字动画的有限次数与档位终态。
 * 用 Compose 测试的虚拟时钟推进动画，直接断言内部状态（笔数 / 遍数 / 透明度）。
 */
@OptIn(ExperimentalTestApi::class)
class InkWritingBehaviorTest {
    @Test
    fun `Full 档最多写三遍后停在写好的字上`() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = InkWritingState()
        mainClock.autoAdvance = false
        setContent {
            PhoneFrame {
                ETheme(motion = MotionLevel.Full) {
                    InkWritingLoader(
                        modifier = Modifier,
                        caption = null,
                        level = MotionLevel.Full,
                        state = state,
                    )
                }
            }
        }

        // 3 遍 ×（8 笔 × 140ms + 7 个笔间 40ms + 停 400ms）+ 2 次淡出 160ms ≈ 5.7s。
        mainClock.advanceTimeBy(6_200)
        assertEquals(3, state.passesWritten, "写满 3 遍")
        assertEquals(INK_LAST_PASS, state.pass)
        assertEquals(INK_STROKE_COUNT, state.drawn)
        assertEquals(1f, state.alpha.value, "第三遍写完停在完整字上")

        // 再等一分钟也不会开始第 4 遍。
        mainClock.advanceTimeBy(60_000)
        assertEquals(3, state.passesWritten, "最多 3 遍，之后停在写好的字上")
        assertEquals(1f, state.alpha.value)
        assertEquals(INK_STROKE_COUNT, state.drawn)
    }

    @Test
    fun `Off 档直接显示完整字`() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val state = InkWritingState()
        setContent {
            PhoneFrame {
                ETheme(motion = MotionLevel.Off) {
                    InkWritingLoader(
                        modifier = Modifier,
                        caption = null,
                        level = MotionLevel.Off,
                        state = state,
                    )
                }
            }
        }
        waitForIdle()

        assertEquals(INK_STROKE_COUNT, state.drawn)
        assertEquals(1f, state.alpha.value)
        assertEquals(1, state.passesWritten)
    }

    @Test
    fun `显示超过三秒后补一句网络较慢`() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        mainClock.autoAdvance = false
        setContent {
            PhoneFrame {
                ETheme(
                    strings = Strings(Langs.ID, listOf(DesignStrings)),
                    motion = MotionLevel.Off,
                ) {
                    InkWritingLoader(caption = LocalStrings.current["ds.loading.preparing"])
                }
            }
        }
        mainClock.advanceTimeBy(3_100)
        onNodeWithText("Jaringan lambat, mohon tunggu").assertExists()
    }

    private companion object {
        const val INK_STROKE_COUNT = 8
        const val INK_LAST_PASS = 2
    }
}
