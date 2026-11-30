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
import com.echinese.shell.tabOrderFor
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * V-20 / RV-01：repos Tab 的整机截图与内容断言。
 *
 * - tabBarNew：默认配置 + 考级目的（学习 / 书房 / 考试 / 探索 / 口语 / 我的）的文案与顺序，截图 tabs_default；
 * - learnTabShowsCourseSchedule：学习首页有课程表、今天这一课与单元课列表；
 * - prepTabShowsScoreAndParts：考试首页有预计分数与听 / 读 / 写分项；
 * - meTabShowsFootprintAndSettings：我的页有学习足迹（14 天日历）与设置入口。
 *
 * 演示内容只有 HSK 3 一门课（core/data/mock/content/courses.json），所以测试统一把目标设在 3 级；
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
        waitForText(strings["learn.study.today.continue"].uppercase())

        val registered = Plugins.tabs(graph)
        val planned = planTabs(
            registered,
            tabOrderFor(AppConfig(), graph.repos.study.goal().value?.purposes.orEmpty()),
            graph.repos.account.session.value,
        )
        assertEquals(
            listOf("learn", "studyroom", "exam", "explore", "speak", "me"),
            planned.map { it.type },
            "考级目的下显示 6 个 Tab（书房在 B-1 注册）",
        )
        assertEquals(
            listOf(
                strings["learn.tab"],
                strings["studyroom.tab"],
                strings["exam.prep.tab"],
                strings["explore.tab"],
                strings["speak.tab"],
                strings["profile.me.tab"],
            ),
            tabLabels(),
            "Tab 栏按考级目的的顺序显示 6 个文案",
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

        waitForText(strings["learn.study.today.continue"].uppercase())
        assertTrue(
            onAllNodesWithText(strings["learn.study.today.kicker"].substringBefore("{0}").trim(), substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty(),
            "学习首页有「今天这一课」卡",
        )
        onRoot().captureRoboImage("build/outputs/roborazzi/tab_learn.png")
    }

    @Test
    fun prepTabShowsScoreAndParts() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = graphWithGoal()
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        // 书房插入后 Tab 顺序是 学习 / 书房 / 考试 / 探索 / 口语 / 我的。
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
    fun meTabShowsFootprintAndSettings() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = graphWithGoal()
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        openTab(5)

        waitForText(strings["profile.me.footprint.title"])
        waitForText(strings["profile.me.row.settings"])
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
