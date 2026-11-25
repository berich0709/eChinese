package com.echinese.core.designsystem.components.overlay

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Z-13：可点 Toast 的交互——点击先回调 onClick 再 onDismiss；
 * 不传 onClick 时提示条没有点击语义，也不拦截下面页面的点击。
 */
@OptIn(ExperimentalTestApi::class)
class ToastInteractionTest {
    @Test
    fun 点可点提示条先回调onClick再收起() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val calls = mutableListOf<String>()
        var visible by mutableStateOf(true)
        setContent {
            PhoneFrame {
                ETheme(strings = Strings("id", listOf(DesignStrings)), motion = MotionLevel.Off) {
                    if (visible) {
                        Toast(
                            message = "Waktunya review",
                            visible = true,
                            onDismiss = {
                                calls += "dismiss"
                                visible = false
                            },
                            onClick = { calls += "click" },
                        )
                    }
                }
            }
        }

        onNodeWithText("Waktunya review").performClick()
        waitForIdle()

        assertEquals(listOf("click", "dismiss"), calls)
    }

    @Test
    fun 不可点提示条不拦截下面的点击() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        var backgroundClicks = 0
        setContent {
            PhoneFrame {
                ETheme(strings = Strings("id", listOf(DesignStrings)), motion = MotionLevel.Off) {
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().clickable { backgroundClicks++ })
                        Toast(message = "Memutar audio…", visible = true, onDismiss = {})
                    }
                }
            }
        }

        onNodeWithText("Memutar audio…").assertHasNoClickAction()
        // 提示条中心：距屏幕底边 110dp（220px）+ 条高的一半（88px / 2）。
        onRoot().performTouchInput { click(Offset(PHONE_WIDTH_PX / 2f, PHONE_HEIGHT_PX - 264f)) }
        waitForIdle()

        assertEquals(1, backgroundClicks)
    }
}
