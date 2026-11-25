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
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.shell.App
import com.echinese.shell.AppGraph
import com.echinese.shell.Plugins
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * V-20：repos 四个 Tab 的整机截图与内容断言。
 *
 * - tabBarNew：默认配置（学习 / 练习 / 备考 / 我的）的文案与顺序，截图 tabs_default；
 * - learnTabShowsScoreAndToday：学习首页有预计分数卡（P05）与今天卡；
 * - practiceTabShowsDueAndLibrary：练习首页有「复习到期」入口与知识库；
 * - prepTabShowsScoreAndParts：备考首页有预计分数与听 / 读 / 写分项；
 * - meTabShowsGoalAndReport：我的页有目标卡与本周周报入口。
 *
 * 演示内容只有 HSK 3 一门课（core/data/mock/repos/courses.json），所以测试统一把目标设在 3 级；
 * 数据来自 AppGraph 的 repos 仓库，不联网。
 */
@OptIn(ExperimentalTestApi::class)
class TabsShotTest {
    private val strings = Strings(Langs.ID, Plugins.strings)

    @Test
    fun tabBarNew() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = graphWithGoal()
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        waitForText(strings["learn.study.score.estimate"])

        val registered = Plugins.tabs(graph)
        val planned = planTabs(registered, AppConfig().tabs, graph.repos.account.session.value)
        assertEquals(listOf("learn", "practice", "exam", "me"), planned.map { it.type }, "默认配置的 4 个 Tab")
        assertEquals(
            listOf(
                strings["learn.tab"],
                strings["practice.tab"],
                strings["exam.prep.tab"],
                strings["profile.me.tab"],
            ),
            tabLabels(),
            "Tab 栏按默认配置的顺序显示 4 个文案",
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
    fun learnTabShowsScoreAndToday() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = graphWithGoal()
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()

        waitForText(strings["learn.study.score.estimate"])
        waitForText(strings["learn.study.today.start"].uppercase())
        assertTrue(
            onAllNodesWithText(strings["learn.study.today.title"].substringBefore("{0}").trim(), substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty(),
            "学习首页有今天卡",
        )
        onRoot().captureRoboImage("build/outputs/roborazzi/tab_learn.png")
    }

    @Test
    fun practiceTabShowsDueAndLibrary() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = graphWithGoal()
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        openTab(1)

        waitForText(strings["practice.home.due.title"])
        waitForText(strings["practice.home.kb.title"])
        onRoot().captureRoboImage("build/outputs/roborazzi/tab_practice.png")
    }

    @Test
    fun prepTabShowsScoreAndParts() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = graphWithGoal()
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        openTab(2)

        waitForText(strings["exam.prep.title"])
        waitForText(strings["exam.prep.score_estimate"])
        waitForText(strings["exam.prep.drills_title"])
        assertTrue(
            onAllNodesWithText(strings["exam.prep.part.listening"]).fetchSemanticsNodes().isNotEmpty(),
            "备考首页有听 / 读 / 写分项",
        )
        onRoot().captureRoboImage("build/outputs/roborazzi/tab_exam.png")
    }

    @Test
    fun meTabShowsGoalAndReport() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = graphWithGoal()
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        openTab(3)

        waitForText(strings["profile.me.goal.title"])
        waitForText(strings["profile.me.row.report"])
        onRoot().captureRoboImage("build/outputs/roborazzi/tab_me.png")
    }

    /** 演示内容只有 HSK 3：先把目标设好，首页才有分数、今天与知识库，不走首次使用引导。 */
    private fun graphWithGoal(): AppGraph {
        val graph = AppGraph(fakePlatform())
        runBlocking { graph.repos.study.setGoal(Goal(level = DEMO_LEVEL, dailyMinutes = 10)) }
        return graph
    }

    private fun ComposeUiTest.openTab(index: Int) {
        onAllNodes(isSelectable())[index].performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.waitForText(text: String) {
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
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
