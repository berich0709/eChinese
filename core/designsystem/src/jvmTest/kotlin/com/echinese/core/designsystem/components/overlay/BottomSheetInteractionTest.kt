package com.echinese.core.designsystem.components.overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 验证「点遮罩关闭、点面板内部不关闭」与 M-23 的「先播退场动画再移除」；坐标是 PhoneFrame 的像素坐标（2 倍密度）。 */
@OptIn(ExperimentalTestApi::class)
class BottomSheetInteractionTest {
    @Test
    fun 点遮罩关闭面板() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        var visible by mutableStateOf(true)
        setContent {
            PhoneFrame {
                ETheme(strings = Strings("id", listOf(DesignStrings)), motion = MotionLevel.Off) {
                    Box(Modifier.fillMaxSize()) {
                        if (visible) {
                            BottomSheet(onDismiss = { visible = false }) {
                                EText("Judul panel")
                            }
                        }
                    }
                }
            }
        }
        onRoot().performTouchInput { click(Offset(PHONE_WIDTH_PX / 2f, 200f)) }
        waitForIdle()
        assertFalse(visible)
    }

    @Test
    fun 点面板内部不关闭() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        var visible by mutableStateOf(true)
        setContent {
            PhoneFrame {
                ETheme(strings = Strings("id", listOf(DesignStrings)), motion = MotionLevel.Off) {
                    Box(Modifier.fillMaxSize()) {
                        if (visible) {
                            BottomSheet(onDismiss = { visible = false }) {
                                EText("Judul panel")
                            }
                        }
                    }
                }
            }
        }
        // 面板贴着底部，y 接近屏幕底边落在面板的底部内边距里（没有按钮的空白处）。
        onRoot().performTouchInput { click(Offset(PHONE_WIDTH_PX / 2f, PHONE_HEIGHT_PX - 20f)) }
        waitForIdle()
        assertTrue(visible)
    }

    @Test
    fun 关闭时先播放退场动画再移除() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        var visible by mutableStateOf(true)
        setContent {
            PhoneFrame {
                ETheme(strings = Strings("id", listOf(DesignStrings)), motion = MotionLevel.Full) {
                    Box(Modifier.fillMaxSize()) {
                        BottomSheet(onDismiss = { visible = false }, visible = visible) {
                            EText("Judul panel")
                        }
                    }
                }
            }
        }
        waitForIdle()
        onNodeWithText("Judul panel").assertExists()

        mainClock.autoAdvance = false
        visible = false
        mainClock.advanceTimeByFrame()
        // 退场动画还没播完：面板仍在组合里（关闭是反向播放，不是瞬间移除）。
        onNodeWithText("Judul panel").assertExists()

        mainClock.advanceTimeBy(400)
        mainClock.autoAdvance = true
        waitForIdle()
        onNodeWithText("Judul panel").assertDoesNotExist()
    }
}
