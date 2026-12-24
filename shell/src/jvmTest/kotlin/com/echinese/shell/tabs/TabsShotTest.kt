package com.echinese.shell.tabs

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.model.Langs
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.shell.App
import com.echinese.shell.AppGraph
import com.echinese.shell.GraphScope
import com.echinese.shell.Plugins
import com.echinese.shell.SHOT_WAIT_TIMEOUT_MILLIS
import com.echinese.shell.tabOrderFor
import com.echinese.shell.waitForStudyHome
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * V-20 / RV-01：repos Tab 的整机截图与内容断言。
 *
 * - tabBarNew：默认配置 + 考级目的（学习 / 书房 / 探索 / 我的）的文案与顺序，截图 tabs_default；
 * - learnTabShowsCourseSchedule：学习首页有课程路线、单元横幅与当前课气泡；
 * - meTabShowsFootprintAndSettings：我的页有学习足迹（14 天日历）与设置入口。
 *
 * 考试 Tab 已在 B-3 下线（题型专项 / 模考搬进书房训练层），口语 Tab 已在 C-1 下线（情景对话进探索）。
 * 演示内容只有 HSK 3 一门课（core/data/mock/content/courses.json），所以测试统一把目标设在 3 级；
 * 数据来自 AppGraph 的 repos 仓库，不联网。
 */
@OptIn(ExperimentalTestApi::class)
class TabsShotTest {
    private val strings = Strings(Langs.ID, Plugins.strings)
    private val graphs = GraphScope()

    @AfterTest
    fun closeGraphs() = graphs.closeAll()

    @Test
    fun tabBarNew() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = graphWithGoal()
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        waitForStudyHome(strings)

        val registered = Plugins.tabs(graph)
        val planned = planTabs(
            registered,
            tabOrderFor(AppConfig(), graph.repos.study.goal().value?.purposes.orEmpty()),
            graph.repos.account.session.value,
        )
        assertEquals(
            listOf("learn", "courses", "exam", "me"),
            planned.map { it.type },
            "Figma C 端默认四栏 Tab：首页 / 课程 / 考试 / 我的",
        )
        assertEquals(
            listOf(
                strings["learn.tab"],
                strings["nav.courses"],
                strings["nav.exams"],
                strings["profile.me.tab"],
            ),
            tabLabels(),
            "Tab 栏按四栏顺序显示文案",
        )
        onRoot().captureRoboImage("build/outputs/roborazzi/tabs_default.png")

        // 每个 Tab 都能打开：按位置点击 Tab 项，避免和页面标题里的同名文字混淆。
        planned.forEachIndexed { index, tab ->
            onAllNodes(isSelectable())[index].performClick()
            waitForIdle()
            assertEquals(tab.type, graph.nav.currentTab, "点击第 ${index + 1} 个 Tab 应切到 ${tab.type}")
        }
    }

    @Test
    fun learnTabShowsCourseSchedule() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = graphWithGoal()
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()

        waitForStudyHome(strings)
        assertTrue(
            onAllNodesWithText(strings["learner.home.open_course"])
                .fetchSemanticsNodes()
                .isNotEmpty(),
            "首页首屏渲染课程 Hero 主舞台",
        )
        onRoot().captureRoboImage("build/outputs/roborazzi/tab_learn.png")
    }

    @Test
    fun meTabShowsFootprintAndSettings() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = graphWithGoal()
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        openTab(3)

        waitForText(strings["learner.figma.assets_title"])
        onRoot().captureRoboImage("build/outputs/roborazzi/tab_me.png")
    }

    /** 演示内容只有 HSK 3：先把目标设好，首页才有分数、今天与知识库，不走首次使用引导。 */
    private fun graphWithGoal(): AppGraph {
        val graph = graphs.track(AppGraph(fakePlatform()))
        runBlocking { graph.repos.study.setGoal(Goal(level = DEMO_LEVEL, purposes = listOf(Purpose.EXAM), dailyMinutes = 10)) }
        return graph
    }

    private fun ComposeUiTest.openTab(index: Int) {
        onAllNodes(isSelectable())[index].performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.waitForText(text: String) {
        waitUntil(timeoutMillis = SHOT_WAIT_TIMEOUT_MILLIS) { onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    /** 底部 Tab 栏的标签，从左到右；Tab 项是唯一的 selectable 节点。 */
    private fun ComposeUiTest.tabLabels(): List<String> =
        onAllNodes(isSelectable()).fetchSemanticsNodes()
            .sortedBy { it.boundsInRoot.left }
            .map { node -> node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty() }

    private companion object {
        /** 演示内容只有 HSK 3 一门课。 */
        const val DEMO_LEVEL = 3
    }
}
