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
 * 截图 study_home：学习 Tab 路线图（XLG-CS-6）：课程名 + 连续天数、目的标签、课程横向路线、
 * 第 1 单元 / 第 2 单元横幅 + 当前课气泡（第 4 课学到练一练，继续上课）。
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
        val strings = Strings(Langs.ID, listOf(LearnerHomeStrings, StudyStrings, DesignStrings))
        val continueLabel = strings["learner.home.continue_lesson"]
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
                onAllNodesWithText(strings["learner.home.open_course"]).fetchSemanticsNodes().isNotEmpty(),
                "Web Learner 首页首屏渲染课程主舞台",
            )
            onRoot().captureRoboImage("build/outputs/roborazzi/study_home.png")
        }
    }
}
