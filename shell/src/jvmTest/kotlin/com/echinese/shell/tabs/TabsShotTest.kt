package com.echinese.shell.tabs

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.model.Langs
import com.echinese.core.model.account.Session
import com.echinese.core.model.config.AppConfig
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.shell.App
import com.echinese.shell.AppGraph
import com.echinese.shell.Plugins
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * TB-01 整机截图与 Tab 断言：
 * - tabbar_new：默认配置（学习 / AI 老师 / 考试 / 班级 / 我的），机构学员可见配置里的全部 Tab；
 * - exam_tab_wrongbook：考试 Tab 的错题本行（数量来自 LearningRepository.wrongBook）；
 * - profile_wordbook：「我的」的生词本 / 拼音表两行（数量来自 wordBook）。
 * 另外断言今日复习卡仍在学习页（练习 Tab 归位后复习入口留在学习页）。
 *
 * AI 老师 Tab 的页面与注册由 AI-02 提供（Plugins.tabs）；本测试按配置 ∩ 注册表断言，
 * 所以 AI-02 合入前后都能通过，合入后 tabbar_new 会多出「AI 老师」。
 */
@OptIn(ExperimentalTestApi::class)
class TabsShotTest {
    private val strings = Strings(Langs.ID, Plugins.strings)

    @Test
    fun tabBarNew() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = AppGraph(fakePlatform())
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()

        val session = graph.repos.account.session.value
        assertTrue(session?.orgIds?.isNotEmpty() == true, "Mock 演示用户是机构学员")
        val registered = Plugins.tabs(graph)
        val planned = planTabs(registered, AppConfig().tabs, session)
        val configured = AppConfig().tabs.filter { type -> registered.any { it.type == type } }

        assertEquals(configured, planned.map { it.type }, "Tab 顺序跟随配置")
        assertEquals(planned.map { strings[it.labelKey] }, tabLabels(), "Tab 栏按配置顺序显示")
        assertTrue(planned.none { it.type == "practice" }, "练习不再作为 Tab")

        onRoot().captureRoboImage("build/outputs/roborazzi/tabbar_new.png")

        // 每个可见 Tab 都能打开；学习是当前页，跳过。Tab 项是唯一的 selectable 节点，按位置点击，
        // 不依赖标签文字（AI 老师等页面里可能出现同样的词）。
        planned.drop(1).forEachIndexed { offset, tab ->
            onAllNodes(isSelectable())[offset + 1].performClick()
            waitForIdle()
            assertEquals(tab.type, graph.nav.currentTab, "点击应切到 ${tab.type}")
        }
    }

    @Test
    fun tabBarHidesClassForPersonalStudent() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = AppGraph(fakePlatform())
        runBlocking { graph.repos.account.signIn(Session("u-personal")) }
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()

        val registered = Plugins.tabs(graph)
        val planned = planTabs(registered, AppConfig().tabs, graph.repos.account.session.value)
        assertTrue(planned.none { it.type == "class" }, "非机构用户没有班级 Tab")
        assertTrue(planned.none { it.type == "practice" }, "练习不再作为 Tab")
        // 学习 / AI 老师 / 考试 / 我的，顺序不变
        assertEquals(
            AppConfig().tabs.filter { it != "class" }.filter { type -> registered.any { it.type == type } },
            planned.map { it.type },
        )
        assertEquals(planned.map { strings[it.labelKey] }, tabLabels())
        assertTrue(onAllNodesWithText(strings["class.tab"]).fetchSemanticsNodes().isEmpty(), "Tab 栏没有班级")
    }

    @Test
    fun examTabWrongBook() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = AppGraph(fakePlatform())
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        onAllNodesWithText(strings["exam.tab"])[0].performClick()
        waitForIdle()

        // 滚到分部练附近，让错题本行和定级测试入口同时在画面里
        onNode(hasScrollAction()).performScrollToIndex(EXAM_SECTION_INDEX)
        waitForIdle()
        val wrongCount = runBlocking { graph.repos.learning.wrongBook().first().size }
        assertTrue(onAllNodesWithText(strings["exam.wrongbook"]).fetchSemanticsNodes().isNotEmpty(), "考试 Tab 有错题本行")
        assertTrue(
            onAllNodesWithText(strings.format("exam.wrongbook_count", wrongCount)).fetchSemanticsNodes().isNotEmpty(),
            "错题本行显示数量 $wrongCount",
        )
        onRoot().captureRoboImage("build/outputs/roborazzi/exam_tab_wrongbook.png")
    }

    @Test
    fun profileWordBook() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = AppGraph(fakePlatform())
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        onAllNodesWithText(strings["profile.tab"])[0].performClick()
        waitForIdle()

        val words = runBlocking { graph.repos.learning.wordBook().first().size }
        assertTrue(onAllNodesWithText(strings["profile.row.words"]).fetchSemanticsNodes().isNotEmpty(), "「我的」有生词本行")
        assertTrue(
            onAllNodesWithText(strings.format("profile.words_count", words)).fetchSemanticsNodes().isNotEmpty(),
            "生词本行显示数量 $words",
        )
        assertTrue(onAllNodesWithText(strings["profile.row.pinyin"]).fetchSemanticsNodes().isNotEmpty(), "「我的」有拼音表行")
        onRoot().captureRoboImage("build/outputs/roborazzi/profile_wordbook.png")
    }

    @Test
    fun learnTabShowsReviewDue() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = AppGraph(fakePlatform())
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()

        val due = runBlocking { graph.repos.learning.reviewQueue().first().dueToday.size }
        assertTrue(
            onAllNodesWithText(strings["learn.home.review.title"]).fetchSemanticsNodes().isNotEmpty(),
            "学习页有今日复习卡",
        )
        assertTrue(
            onAllNodesWithText(strings.format("learn.home.review.due", due)).fetchSemanticsNodes().isNotEmpty(),
            "复习卡显示 $due 个到期",
        )
    }

    /** 底部 Tab 栏的标签，从左到右；Tab 项是唯一的 selectable 节点。 */
    private fun androidx.compose.ui.test.ComposeUiTest.tabLabels(): List<String> =
        onAllNodes(isSelectable()).fetchSemanticsNodes()
            .sortedBy { it.boundsInRoot.left }
            .map { node -> node.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty() }

    private companion object {
        /** exam LazyColumn 里「分部练」标题的 index：header、模考标题、3 张模考、分部练标题。 */
        const val EXAM_SECTION_INDEX = 5
    }
}
