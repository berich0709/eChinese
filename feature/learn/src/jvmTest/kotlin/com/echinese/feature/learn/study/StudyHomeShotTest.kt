package com.echinese.feature.learn.study

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.FakeClock
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * B-4 截图 study_home：学习 Tab 只有课程表（sop/19 第 04 节第 1 张图）。
 * 考级目的、第 2 单元进行中：顶部「Kursus HSK 3 ▾」+ 连续 6 天；
 * 「今天这一课」是第 5 课（学到第 2 个环节）；单元 2 里第 4 课打勾、第 5 课琥珀金、第 6 课未开始。
 */
@OptIn(ExperimentalTestApi::class)
class StudyHomeShotTest {
    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    @Test
    fun studyHome() {
        System.setProperty("skiko.data.path", "build/skiko")
        val strings = Strings(Langs.ID, listOf(StudyStrings, DesignStrings))
        val continueLabel = strings["learn.study.today.continue"].uppercase()
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            val tab = remember {
                                StudyTab(studyRepositories(goal = testExamGoal), FakeClock())
                            }
                            tab.Root(SilentNavigator)
                        }
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText(continueLabel).fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(
                onAllNodesWithText(strings["learn.study.unit.guide"]).fetchSemanticsNodes().isNotEmpty(),
                "单元头右侧有「要点」入口",
            )
            onRoot().captureRoboImage("build/outputs/roborazzi/study_home.png")
        }
    }
}
