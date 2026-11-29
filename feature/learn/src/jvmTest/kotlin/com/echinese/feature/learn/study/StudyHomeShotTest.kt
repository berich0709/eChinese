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
import com.echinese.core.data.api.Repositories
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

/**
 * RV-04 截图：学习首页两种学习目的。
 * - study_home：考级目的、考期 25 天（8 周内），今天三段（复习 6 / 第 4 课语法 / 听力 3），
 *   第 4 课进行中（环节图标前两个实心），顶部级别 · 单元头 + 分数小入口；
 *   单元课列表末尾有到期题汇总的「复习 6 题」节点（点进 ReviewRoute("due")）。
 * - study_home_work：职场目的，今天的题型练习段被过滤，只剩复习与新课。
 * - study_home_no_goal：没有目标，整页引导卡。
 * - study_home_done_today：今天计划为空，显示「今天的任务完成了」。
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
        shot(
            name = "study_home",
            repos = studyRepositories(goal = testExamGoal),
            expected = "Ulasan 6 soal",
        )
    }

    @Test
    fun studyHomeWork() {
        shot(
            name = "study_home_work",
            repos = studyRepositories(goal = testWorkGoal),
            expected = "Hari ini · 12 menit",
        )
    }

    @Test
    fun studyHomeNoGoal() {
        shot(
            name = "study_home_no_goal",
            repos = studyRepositories(goal = null),
            expected = "Tetapkan target, mulai naikkan skor",
        )
    }

    @Test
    fun studyHomeDoneToday() {
        shot(
            name = "study_home_done_today",
            repos = studyRepositories(plan = testTodayPlan(parts = false)),
            expected = "Tugas hari ini selesai",
        )
    }

    /** 直接渲染 StudyTab 的 Root（本卡先不注册到 Plugins.tabs）。 */
    private fun shot(name: String, repos: Repositories, expected: String) {
        System.setProperty("skiko.data.path", "build/skiko")
        val strings = Strings(Langs.ID, listOf(StudyStrings, DesignStrings))
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            val tab = remember(repos) { StudyTab(repos, FakeClock(), testReviewItems) }
                            tab.Root(SilentNavigator)
                        }
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText(expected).fetchSemanticsNodes().isNotEmpty()
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }
}
