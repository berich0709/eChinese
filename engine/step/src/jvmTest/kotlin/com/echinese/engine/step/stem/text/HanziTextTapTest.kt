package com.echinese.engine.step.stem.text

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 点击回调按字上报；标点不可点。 */
@OptIn(ExperimentalTestApi::class)
class HanziTextTapTest {
    private fun tap(text: String): String? {
        var tapped: String? = null
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme {
                        HanziTextRow(
                            chars = HanziTextFixtures.data().chars,
                            pinyinMode = PinyinMode.All,
                            onCharTap = { tapped = it.text },
                        )
                    }
                }
            }
            onNodeWithText(text).performTouchInput { click() }
        }
        return tapped
    }

    @Test
    fun 点汉字回调该字() {
        assertEquals("热", tap("热"))
    }

    @Test
    fun 标点不触发回调() {
        assertNull(tap("。"))
    }
}
