package com.echinese.shell

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.runDesktopComposeUiTest
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.settings.createOnboardingStore
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.model.Langs
import com.echinese.core.model.account.Session
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.course.PlayIds
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.shell.tabs.planTabs
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * V-20 / RV-01 整机流程（repos）：
 * - 首次启动：欢迎 → 演示账号登录 → 学习目的问卷 → 目标页 →「下一步：定级测试」说明页 → 开始测试进入课时页（placement 题组）；
 * - 已设目标的再次启动：直接到学习首页；
 * - 学习首页「继续上课」打开当前课的课页；
 * - 4 个 Tab（旧探索、口语 Tab 已下线）都能切换，界面语言切到中文后 Tab 文案跟着变。
 *
 * 演示内容只有 HSK 3（AppGraph 的 repos 仓库），所以目标统一设 3 级；不联网。
 */
@OptIn(ExperimentalTestApi::class)
class AppFlowShotTest {
    private val strings = Strings(Langs.ID, Plugins.strings)

    @Test
    fun demoStartsAtWelcomeThenOnboarding() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val graph = AppGraph(fakePlatform(), mode = DataSourceMode.Demo, driver = driver)
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()

        val start = strings["onboarding.start"].uppercase()
        waitForText(start)
        onRoot().captureRoboImage("build/outputs/roborazzi/demo_welcome.png")
        onAllNodesWithText(start)[0].performClick()

        waitForText(strings["account.provider.demo"])
        onRoot().captureRoboImage("build/outputs/roborazzi/demo_login.png")
        onAllNodesWithText(strings["account.provider.demo"])[0].performClick()
        waitUntil(timeoutMillis = 3_000) { graph.repos.account.session.value != null }

        // 登录后自动进三步引导的第一步：学习目的问卷；选考级 / 留学后进入目标页（问 HSK 等级 / 日期 / 分钟）。
        waitForText(strings["account.onboard.purpose.title"])
        assertTrue(graph.nav.snapshot.top is Route.GoalRoute, "登录后自动打开目标页（第一步问卷）")
        onAllNodesWithText(strings["account.onboard.purpose.exam"])[0].performClick()
        onAllNodesWithText(strings["ds.continue"].uppercase())[0].performClick()
        waitForText(strings["account.onboard.level_title"])
        waitForText(strings.format("account.onboard.level_need", DEMO_LEVEL))
        onRoot().captureRoboImage("build/outputs/roborazzi/demo_goal.png")
        val continueTest = strings["account.onboard.continue_placement"].uppercase()
        onAllNodesWithText(continueTest)[0].performScrollTo().performClick()

        // 先到定级测试说明页：点「开始测试」才进课时页播 placement 题组。
        val startTest = strings["account.onboard.placement.start"].uppercase()
        waitUntil(timeoutMillis = 3_000) { graph.nav.snapshot.top is Route.QuickCheckRoute }
        onAllNodesWithText(startTest)[0].performScrollTo().performClick()

        waitUntil(timeoutMillis = 3_000) { graph.nav.snapshot.top is Route.LessonRoute }
        val lesson = assertNotNull(graph.nav.snapshot.top as? Route.LessonRoute, "快速测试应打开课时页")
        assertEquals("hsk3", lesson.courseId, "演示内容只有 HSK 3 一门课")
        val target = assertNotNull(PlayIds.parse(lesson.lessonId) as? PlayIds.Target.Items, "快速测试是 v2 题组")
        assertTrue(target.key.startsWith("placement:"), "题组来源是 placement：${target.key}")
        assertTrue(target.itemIds.isNotEmpty(), "快速测试题组带题目")

        // 题组走课时播放器：确认播放器已经渲染（有「关闭」按钮）而不是空白页。
        waitUntil(timeoutMillis = 3_000) {
            onAllNodesWithContentDescription(strings["lesson.close"]).fetchSemanticsNodes().isNotEmpty()
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/demo_quick_check.png")
    }

    @Test
    fun secondLaunchGoesStraightToLearn() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val first = AppGraph(fakePlatform(), mode = DataSourceMode.Demo, driver = driver)
        runBlocking {
            createOnboardingStore(first.db).complete()
            first.repos.account.signIn(Session("u-demo", displayName = "Rina (demo)", orgIds = listOf("org-jaya")))
            first.repos.study.setGoal(
                Goal(level = DEMO_LEVEL, purposes = listOf(Purpose.EXAM), dailyMinutes = 10),
            )
        }

        val second = AppGraph(fakePlatform(), mode = DataSourceMode.Demo, driver = driver)
        setContent { PhoneFrame { App(second, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        assertTrue(
            onAllNodesWithText(strings["onboarding.start"].uppercase()).fetchSemanticsNodes().isEmpty(),
            "第二次启动不再显示欢迎",
        )
        assertTrue(
            onAllNodesWithText(strings["account.provider.demo"]).fetchSemanticsNodes().isEmpty(),
            "已登录不再显示登录页",
        )
        waitForText(strings["learn.study.today.continue"].uppercase())
        onRoot().captureRoboImage("build/outputs/roborazzi/second_launch_learn.png")
        assertNull(second.nav.snapshot.top, "直接停在 Tab 根页")
        assertEquals("learn", second.nav.currentTab)
    }

    @Test
    fun learnTabOpensCourseLesson() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = AppGraph(fakePlatform())
        runBlocking {
            graph.repos.study.setGoal(Goal(level = DEMO_LEVEL, purposes = listOf(Purpose.EXAM), dailyMinutes = 10))
        }
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        val continueLabel = strings["learn.study.today.continue"].uppercase()
        waitForText(continueLabel)
        onRoot().captureRoboImage("build/outputs/roborazzi/app_learn_tab.png")

        onNode(hasScrollAction()).performScrollToNode(hasText(continueLabel))
        onAllNodesWithText(continueLabel)[0].performClick()
        waitUntil(timeoutMillis = 3_000) { graph.nav.snapshot.top is Route.CourseLessonRoute }
        val lesson = assertNotNull(graph.nav.snapshot.top as? Route.CourseLessonRoute, "「继续上课」应打开课页")
        assertEquals("hsk3", lesson.courseId, "演示内容只有 HSK 3 一门课")
        assertEquals("L-3-01", lesson.lessonId, "没有进度时当前课是第一课")
        onRoot().captureRoboImage("build/outputs/roborazzi/app_lesson_open.png")

        graph.nav.back()
        waitForIdle()
        assertNull(graph.nav.snapshot.top, "返回学习首页")
    }

    /** 4 个 Tab（含书房）都能切换；在「我的」把界面语言切成中文后 Tab 文案整体变成中文。 */
    @Test
    fun allTabsAndLanguageSwitch() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = AppGraph(fakePlatform())
        runBlocking {
            graph.repos.study.setGoal(Goal(level = DEMO_LEVEL, purposes = listOf(Purpose.EXAM), dailyMinutes = 10))
        }
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        waitForText(strings["learn.study.today.continue"].uppercase())

        val planned = planTabs(
            Plugins.tabs(graph),
            tabOrderFor(AppConfig(), graph.repos.study.goal().value?.purposes.orEmpty()),
            graph.repos.account.session.value,
        )
        assertEquals(listOf("learn", "studyroom", "explore", "me"), planned.map { it.type })
        planned.forEachIndexed { index, tab ->
            onAllNodes(isSelectable())[index].performClick()
            waitForIdle()
            assertEquals(tab.type, graph.nav.currentTab, "点击第 ${index + 1} 个 Tab 应切到 ${tab.type}")
            waitForTabContent(tab.type)
            onRoot().captureRoboImage("build/outputs/roborazzi/app_tab_${tab.type}.png")
        }

        runBlocking { graph.repos.settings.update { it.copy(uiLang = "zh") } }
        waitForIdle()
        val zh = Strings(Langs.ZH, Plugins.strings)
        waitUntil(timeoutMillis = 3_000) {
            onAllNodesWithText(zh["learn.tab"]).fetchSemanticsNodes().isNotEmpty()
        }
        for (label in listOf(zh["learn.tab"], zh["studyroom.tab"], zh["discover.tab"], zh["profile.me.tab"])) {
            assertTrue(onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty(), "中文 Tab 文案：$label")
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/app_me_zh.png")
    }

    /** 切 Tab 后等到该页的内容出现，避免截到空白页。 */
    private fun ComposeUiTest.waitForTabContent(tab: String) {
        when (tab) {
            "learn" -> waitForText(strings["learn.study.today.continue"].uppercase())
            "studyroom" -> waitForText(strings["studyroom.title"])
            // 探索页标题和 Tab 文案同名，用 AI 大卡标题确认页面内容已出现。
            "explore" -> waitForText(strings["discover.ai.title"])
            "me" -> waitForText(strings["profile.me.footprint.title"])
        }
    }

    private fun ComposeUiTest.waitForText(text: String) {
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        /** 演示内容只有 HSK 3 一门课。 */
        const val DEMO_LEVEL = 3
    }
}
