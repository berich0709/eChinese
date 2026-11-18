package com.echinese.feature.learn.courses

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.mock.MockSettingsRepository
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.FakeClock
import com.echinese.feature.learn.LearnStrings
import com.echinese.feature.learn.LearnTab
import com.echinese.feature.learn.home.DailyQuestModule
import com.echinese.feature.learn.home.HomeStrings
import com.echinese.feature.learn.home.ReviewDueModule
import com.echinese.feature.learn.hud.HudStrings
import com.echinese.feature.learn.layout.path.PathLayout
import com.echinese.feature.learn.layout.path.PathStrings
import com.echinese.feature.learn.nodes.CheckpointNode
import com.echinese.feature.learn.nodes.LessonNode
import com.echinese.feature.learn.nodes.MilestoneNode
import com.echinese.feature.learn.nodes.NodeStrings
import com.echinese.feature.learn.nodes.PaperNode
import com.echinese.feature.learn.nodes.ReviewNode
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * L-05 截图：course_sheet —— 学习 Tab（HSK 2 路径）上盖着课程切换面板。
 * Mock 数据里 HSK 1 已完成 100%、HSK 2 正在学 45%、HSK 5 需要高级权益。
 */
@OptIn(ExperimentalTestApi::class)
class CoursePickerShotTest {
    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    @Test
    fun courseSheet() {
        System.setProperty("skiko.data.path", "build/skiko")
        val clock = FakeClock()
        val settings = MockSettingsRepository().apply {
            this.settings.value = UserSettings(currentCourseId = "hsk2")
        }
        val repos = mockRepositories(clock).copy(settings = settings)
        val strings = Strings(
            Langs.ID,
            listOf(
                LearnStrings,
                CourseStrings,
                HudStrings,
                HomeStrings,
                PathStrings,
                NodeStrings,
                DesignStrings,
            ),
        )
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            val tab = remember(repos) {
                                LearnTab(
                                    repos,
                                    listOf(PathLayout),
                                    listOf(LessonNode, ReviewNode, CheckpointNode, PaperNode, MilestoneNode),
                                    listOf(DailyQuestModule(repos), ReviewDueModule(repos)),
                                )
                            }
                            tab.Root(SilentNavigator)
                            val picker = remember(repos, clock) { CoursePickerEntry(repos, clock) }
                            picker.Content(Route.CoursePickerRoute, SilentNavigator)
                        }
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText("KURSUS UTAMA").fetchSemanticsNodes().isNotEmpty()
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText("HSK 2").fetchSemanticsNodes().size >= 2
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/course_sheet.png")
        }
    }
}
