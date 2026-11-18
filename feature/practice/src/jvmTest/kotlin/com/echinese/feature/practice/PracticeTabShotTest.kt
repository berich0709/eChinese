package com.echinese.feature.practice

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import com.echinese.core.model.ext.Navigator
import com.echinese.feature.practice.tools.ToolsStrings
import com.echinese.core.model.route.Route
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/** X-01 截图：practice_tab（标题、复习大卡、错题 / 生词数字卡、专项练习 2×2）。 */
@OptIn(ExperimentalTestApi::class)
class PracticeTabShotTest {
    private val state = PracticeUiState(dueToday = 14, wrongCount = 9, wordCount = 126)

    private val nav = object : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    @Test
    fun practiceTab() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(
                    tokens = Skins.byId("jade"),
                    strings = Strings(Langs.ID, listOf(PracticeStrings, ToolsStrings)),
                ) {
                    PracticeScreen(state, nav)
                }
            }
        }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/practice_tab.png")
    }
}
