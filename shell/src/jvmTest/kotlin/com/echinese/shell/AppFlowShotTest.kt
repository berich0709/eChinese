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
import kotlin.test.AfterTest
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
 * - 学习首页当前课气泡的主按钮（没进度时是「开始上课」）打开当前课的课页；
 * - 4 个 Tab（旧探索、口语 Tab 已下线）都能切换，界面语言切到中文后 Tab 文案跟着变。
 *
 * 演示内容只有 HSK 3（AppGraph 的 repos 仓库），所以目标统一设 3 级；不联网。
 */
@OptIn(ExperimentalTestApi::class)
class AppFlowShotTest {
    private val strings = Strings(Langs.ID, Plugins.strings)
    private val graphs = GraphScope()

    @AfterTest
    fun closeGraphs() = graphs.closeAll()

    @Test
    fun firstLaunchShowsWelcomeAndLoginCanBeClosed() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val graph = graphs.track(AppGraph(fakePlatform(), mode = DataSourceMode.Demo, driver = driver))
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()

        // 首次启动先选语言；登录不再是强制门（2026-12-02 产品负责人：所有模式从未登录开始，游客可先学）。
        val start = strings["onboarding.start"].uppercase()
        waitForText(start)
        onRoot().captureRoboImage("build/outputs/roborazzi/demo_welcome.png")
        onAllNodesWithText(start)[0].performClick()

        // 欢迎页的「开始」打开登录页；关闭后直接以游客进入学习 Tab。
        waitForText(strings["account.form.signin_title"])
        onRoot().captureRoboImage("build/outputs/roborazzi/demo_login.png")
        onAllNodesWithContentDescription(strings["account.login.close"])[0].performClick()
        waitForIdle()

        assertNull(graph.nav.snapshot.top, "关闭登录后回到 Tab 根页")
        assertEquals("learn", graph.nav.currentTab)
        assertNull(graph.repos.account.session.value, "未登录启动就是游客会话，不再默认登录 Rina")
        onRoot().captureRoboImage("build/outputs/roborazzi/demo_guest_learn.png")
    }

    @Test
    fun secondLaunchGoesStraightToLearn() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val first = graphs.track(AppGraph(fakePlatform(), mode = DataSourceMode.Demo, driver = driver))
        runBlocking {
            first.onboarding.complete()
            first.repos.account.signIn(Session("u-demo", displayName = "Rina (demo)", orgIds = listOf("org-jaya")))
            first.repos.study.setGoal(
                Goal(level = DEMO_LEVEL, purposes = listOf(Purpose.EXAM), dailyMinutes = 10),
            )
        }

        val second = graphs.track(AppGraph(fakePlatform(), mode = DataSourceMode.Demo, driver = driver))
        setContent { PhoneFrame { App(second, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        assertTrue(
            onAllNodesWithText(strings["onboarding.start"].uppercase()).fetchSemanticsNodes().isEmpty(),
            "第二次启动不再显示欢迎",
        )
        assertTrue(
            onAllNodesWithText(strings["account.form.signin_title"]).fetchSemanticsNodes().isEmpty(),
            "已登录不再显示登录页",
        )
        waitForStudyHome(strings)
        onRoot().captureRoboImage("build/outputs/roborazzi/second_launch_learn.png")
        assertNull(second.nav.snapshot.top, "直接停在 Tab 根页")
        assertEquals("learn", second.nav.currentTab)
    }

    @Test
    fun learnTabOpensCourseLesson() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = graphs.track(AppGraph(fakePlatform()))
        runBlocking {
            graph.repos.study.setGoal(Goal(level = DEMO_LEVEL, purposes = listOf(Purpose.EXAM), dailyMinutes = 10))
        }
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        // 没有进度时当前课气泡的主按钮是「开始上课」（XLG-CS-6 换了按钮文案）。
        val startLabel = strings["learn.study.bubble.start"].uppercase()
        waitForStudyHome(strings)
        waitForText(startLabel)
        onRoot().captureRoboImage("build/outputs/roborazzi/app_learn_tab.png")

        // 新学习页里还有一条横向课程路线（LazyRow）；取第一个可滚动节点是竖向的课程列表。
        onAllNodes(hasScrollAction())[0].performScrollToNode(hasText(startLabel))
        onAllNodesWithText(startLabel)[0].performClick()
        waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) { graph.nav.snapshot.top is Route.CourseLessonRoute }
        val lesson = assertNotNull(graph.nav.snapshot.top as? Route.CourseLessonRoute, "「开始上课」应打开课页")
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
        val graph = graphs.track(AppGraph(fakePlatform()))
        runBlocking {
            graph.repos.study.setGoal(Goal(level = DEMO_LEVEL, purposes = listOf(Purpose.EXAM), dailyMinutes = 10))
        }
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        waitForStudyHome(strings)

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
        waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            onAllNodesWithText(zh["learn.tab"]).fetchSemanticsNodes().isNotEmpty()
        }
        for (label in listOf(zh["learn.tab"], zh["studyroom.tab"], zh["discover.tab"], zh["profile.me.tab"])) {
            assertTrue(onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty(), "中文 Tab 文案：$label")
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/app_me_zh.png")
    }

    /**
     * AU-4：登录 / 开户后，这个账号在本机没有目标（study.goal）就走首次流程（学习目的 → 目标 → 定级）。
     * 这里锁住「没有目标 → 目标页」这一分支；有目标直接进学习页由 [secondLaunchGoesStraightToLearn] 覆盖。
     */
    @Test
    fun newAccountWithoutGoalStartsFirstRun() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val graph = graphs.track(AppGraph(fakePlatform(), mode = DataSourceMode.Demo, driver = driver))
        runBlocking {
            graph.onboarding.complete()
            graph.repos.account.signIn(Session("u-new", displayName = "Akun Baru"))
        }
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()

        waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) { graph.nav.snapshot.top is Route.GoalRoute }
        waitForText(strings["account.onboard.purpose.title"])
        onRoot().captureRoboImage("build/outputs/roborazzi/au4_new_account_first_run.png")
    }

    /** AU-4：退出登录清掉 onboarding/done，App 根界面回到欢迎（你好）页。 */
    @Test
    fun signOutReturnsToWelcome() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val graph = graphs.track(AppGraph(fakePlatform(), mode = DataSourceMode.Demo, driver = driver))
        runBlocking {
            graph.onboarding.complete()
            graph.repos.account.signIn(Session("u-demo", displayName = "Rina"))
            graph.repos.study.setGoal(Goal(level = DEMO_LEVEL, purposes = listOf(Purpose.EXAM)))
        }
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        waitForStudyHome(strings)

        // 设置页「退出登录」：先本地登出，再清欢迎标记（SettingsEntry.onSignOut 的两步）。
        runBlocking {
            graph.repos.account.signOut()
            graph.onboarding.reset()
        }
        waitForIdle()
        waitForText(strings["onboarding.start"].uppercase())
        onRoot().captureRoboImage("build/outputs/roborazzi/au4_sign_out_welcome.png")
    }

    /** 切 Tab 后等到该页的内容出现，避免截到空白页。 */
    private fun ComposeUiTest.waitForTabContent(tab: String) {
        when (tab) {
            "learn" -> waitForStudyHome(strings)
            "studyroom" -> waitForText(strings["studyroom.title"])
            // 探索页标题和 Tab 文案同名，用 AI 大卡标题确认页面内容已出现。
            "explore" -> waitForText(strings["discover.ai.title"])
            "me" -> waitForText(strings["profile.me.footprint.title"])
        }
    }

    private fun ComposeUiTest.waitForText(text: String) {
        waitUntil(timeoutMillis = WAIT_TIMEOUT_MILLIS) {
            onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private companion object {
        /**
         * 整机流程等待界面出现的超时（毫秒）：复用截图测试统一超时 [SHOT_WAIT_TIMEOUT_MILLIS]。
         *
         * 仍是有限等待：真出现文案 / 路由回归时会失败，不会永久挂起。
         */
        const val WAIT_TIMEOUT_MILLIS = SHOT_WAIT_TIMEOUT_MILLIS

        /** 演示内容只有 HSK 3 一门课。 */
        const val DEMO_LEVEL = 3
    }
}
