package com.echinese.engine.step.stem.lookup

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 点字打开面板、字高亮、自动滚到面板上方、点空白关闭。 */
@OptIn(ExperimentalTestApi::class)
class LookupInteractionTest {
    @Test
    fun 点茶打开面板并高亮记录事件() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val host = LookupTestHost()
        val controller = LookupController(CoroutineScope(Dispatchers.Unconfined))
        setContent {
            PhoneFrame {
                ETheme(strings = Strings(Langs.ID, listOf(LookupStrings))) {
                    LookupTestPage(host = host, controller = controller, topGap = 260.dp)
                }
            }
        }

        onNodeWithTag(LookupTags.char(10)).performClick()
        waitForIdle()

        onNodeWithTag(LookupTags.Panel).assertExists()
        onNodeWithTag(LookupTags.char(10)).assertIsSelected()
        assertEquals(listOf("lookup" to mapOf("char" to "茶")), host.events)

        val charBottom = onNodeWithTag(LookupTags.char(10)).fetchSemanticsNode().boundsInRoot.bottom
        val panelTop = onNodeWithTag(LookupTags.Panel).fetchSemanticsNode().boundsInRoot.top
        assertTrue(charBottom < panelTop, "被点的字应在面板上方：charBottom=$charBottom panelTop=$panelTop")
    }

    @Test
    fun 点空白关闭面板() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val host = LookupTestHost()
        val controller = LookupController(CoroutineScope(Dispatchers.Unconfined))
        setContent {
            PhoneFrame {
                ETheme(strings = Strings(Langs.ID, listOf(LookupStrings))) {
                    LookupTestPage(host = host, controller = controller, topGap = 260.dp)
                }
            }
        }

        onNodeWithTag(LookupTags.char(10)).performClick()
        waitForIdle()
        onNodeWithTag(LookupTags.Panel).assertExists()

        // 面板上方的遮罩区域。
        onRoot().performTouchInput { click(Offset(PHONE_WIDTH_PX / 2f, 100f)) }
        waitForIdle()
        onNodeWithTag(LookupTags.Panel).assertDoesNotExist()
    }

    @Test
    fun 加入生词本事件带被查字的考点id() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val host = LookupTestHost()
        val controller = LookupController(CoroutineScope(Dispatchers.Unconfined))
        setContent {
            PhoneFrame {
                ETheme(strings = Strings(Langs.ID, listOf(LookupStrings))) {
                    LookupTestPage(host = host, controller = controller, topGap = 260.dp)
                }
            }
        }

        onNodeWithTag(LookupTags.char(10)).performClick()
        waitForIdle()
        onNodeWithTag(LookupTags.AddWord).performClick()
        waitForIdle()

        assertEquals(
            listOf(
                "lookup" to mapOf("char" to "茶"),
                "add_word" to mapOf("char" to "茶", "pointId" to "C-茶"),
            ),
            host.events,
        )
    }

    @Test
    fun 考纲外的字不显示加入生词本按钮() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val host = LookupTestHost(entry = LookupFixtures.tea.copy(pointId = null))
        val controller = LookupController(CoroutineScope(Dispatchers.Unconfined))
        setContent {
            PhoneFrame {
                ETheme(strings = Strings(Langs.ID, listOf(LookupStrings))) {
                    LookupTestPage(host = host, controller = controller, topGap = 260.dp)
                }
            }
        }

        onNodeWithTag(LookupTags.char(10)).performClick()
        waitForIdle()

        onNodeWithTag(LookupTags.Panel).assertExists()
        onNodeWithTag(LookupTags.AddWord).assertDoesNotExist()
    }
}
