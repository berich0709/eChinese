package com.echinese.shell

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.settings.createOnboardingStore
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.model.account.LearningGoal
import com.echinese.core.model.account.Session
import com.echinese.core.model.commerce.ContentRef
import com.echinese.core.model.commerce.covers
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.fakePlatform
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** 整机流程：启动 → 学习 Tab（HUD + 路径 + 节点）→ 点当前节点 → 进入课时 → 返回路径。 */
@OptIn(ExperimentalTestApi::class)
class AppFlowShotTest {
    @Test
    fun learnTabOpensLesson() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = AppGraph(fakePlatform())
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/app_learn_tab.png")

        onAllNodesWithText("MULAI")[0].performClick()
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/app_lesson_open.png")
        assertTrue(graph.nav.snapshot.top is Route.LessonRoute)

        graph.nav.back()
        waitForIdle()
        assertTrue(graph.nav.snapshot.top == null)
    }

    /** 付费闭环：课程胶囊 → 课程面板 → 点 Premium 课 → 解锁面板 → 输入兑换码 → 权益生效。 */
    @Test
    fun premiumCourseUnlocksWithCode() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = AppGraph(fakePlatform())
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        onAllNodesWithText("HSK 2")[0].performClick()
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/app_course_sheet.png")

        onAllNodesWithText("HSK 5")[0].performClick()
        waitForIdle()
        assertTrue(graph.nav.snapshot.top is Route.UnlockRoute)
        onNode(hasSetTextAction()).performTextInput("HSK-ADV-2026")
        onAllNodesWithText("AKTIFKAN", ignoreCase = true)[0].performClick()
        waitUntil(timeoutMillis = 3_000) { graph.repos.entitlements.entitlements.value.isNotEmpty() }
        onRoot().captureRoboImage("build/outputs/roborazzi/app_unlock_done.png")
        assertTrue(graph.repos.entitlements.entitlements.value.covers(ContentRef("course", "hsk5"), graph.platform.clock.nowMs()))
    }

    /** 五个 Tab 都能打开；在「我的」切换界面语言后整个 App 立即换成中文。 */
    @Test
    fun allTabsAndLanguageSwitch() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = AppGraph(fakePlatform())
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        for ((tab, label) in listOf("practice" to "Latihan", "exam" to "Ujian", "class" to "Kelas", "me" to "Saya")) {
            onAllNodesWithText(label)[0].performClick()
            waitForIdle()
            assertTrue(graph.nav.snapshot.currentTab == tab, "当前 Tab 应为 $tab")
            onRoot().captureRoboImage("build/outputs/roborazzi/app_tab_$tab.png")
        }
        runBlocking { graph.repos.settings.update { it.copy(uiLang = "zh") } }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/app_me_zh.png")
        assertTrue(onAllNodesWithText("学习").fetchSemanticsNodes().isNotEmpty(), "Tab 栏应换成中文")
    }

    /** 账号闭环：退出登录 → 登录页 → 机构账号登录 → 会话带机构（班级 Tab 可见）。 */
    @Test
    fun orgAccountLogin() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = AppGraph(fakePlatform())
        runBlocking { graph.repos.account.signOut() }
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        assertTrue(onAllNodesWithText("Kelas").fetchSemanticsNodes().isEmpty(), "未登录时不显示班级 Tab")
        graph.nav.go(Route.LoginRoute())
        waitForIdle()
        onAllNodesWithText("Akun dari lembaga")[0].performClick()
        waitForIdle()
        val fields = onAllNodes(hasSetTextAction())
        fields[0].performTextInput("jaya001")
        fields[1].performTextInput("123456")
        onRoot().captureRoboImage("build/outputs/roborazzi/app_login_org.png")
        onAllNodesWithText("MASUK", ignoreCase = true).fetchSemanticsNodes().size.let { assertTrue(it > 0) }
        onAllNodesWithText("MASUK", ignoreCase = true).let { it[it.fetchSemanticsNodes().size - 1] }.performClick()
        waitUntil(timeoutMillis = 3_000) { graph.repos.account.session.value != null }
        waitForIdle()
        assertEquals(listOf("org-jaya"), graph.repos.account.session.value?.orgIds)
        assertTrue(graph.nav.snapshot.top == null, "登录成功后回到原页面")
        assertTrue(onAllNodesWithText("Kelas").fetchSemanticsNodes().isNotEmpty(), "机构学员显示班级 Tab")
    }

    /** 演示模式首次启动：欢迎 → 演示账号登录 → 目标 → 快速测试 → HSK 1 学习页。 */
    @Test
    fun demoStartsAtWelcomeThenOnboarding() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val graph = AppGraph(fakePlatform(), mode = DataSourceMode.Demo, driver = driver)
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/demo_welcome.png")
        assertTrue(onAllNodesWithText("MULAI BELAJAR").fetchSemanticsNodes().isNotEmpty(), "首次启动显示欢迎页")

        onAllNodesWithText("MULAI BELAJAR")[0].performClick()
        waitUntil(timeoutMillis = 3_000) {
            onAllNodesWithText("Masuk dengan akun demo").fetchSemanticsNodes().isNotEmpty()
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/demo_login.png")

        onAllNodesWithText("Masuk dengan akun demo")[0].performClick()
        waitUntil(timeoutMillis = 3_000) { graph.repos.account.session.value != null }
        waitForIdle()
        waitUntil(timeoutMillis = 3_000) {
            onAllNodesWithText("Apa tujuan belajar Anda?").fetchSemanticsNodes().isNotEmpty()
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/demo_goal.png")

        onAllNodesWithText("LANJUT")[0].performClick()
        waitUntil(timeoutMillis = 3_000) {
            onAllNodesWithText("Lewati, mulai dari pelajaran pertama").fetchSemanticsNodes().isNotEmpty()
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/demo_quick_check.png")

        onAllNodesWithText("Lewati, mulai dari pelajaran pertama")[0].performClick()
        waitUntil(timeoutMillis = 3_000) { graph.localProgress.hasProgress.value }
        waitForIdle()
        assertNotNull(graph.db!!.kvQueries.get("onboarding/done").executeAsOneOrNull(), "引导完成写 onboarding/done")
        onRoot().captureRoboImage("build/outputs/roborazzi/demo_learn.png")
        assertTrue(onAllNodesWithText("HSK 1").fetchSemanticsNodes().isNotEmpty(), "演示课程 HSK 1")
        assertTrue(onAllNodesWithText("Kelas").fetchSemanticsNodes().isNotEmpty(), "演示账号是机构学员")

        // 引导结束后能从学习路径打开第一课（课时页是正常二级页）。
        onAllNodesWithText("MULAI")[0].performClick()
        waitUntil(timeoutMillis = 3_000) { graph.nav.snapshot.top is Route.LessonRoute }
        onRoot().captureRoboImage("build/outputs/roborazzi/demo_lesson.png")
        assertTrue(graph.nav.snapshot.top is Route.LessonRoute, "进入起点课时")
    }

    /** 演示账号退出后再登录：不再欢迎，但没有进度时仍走目标 → 快速测试。 */
    @Test
    fun demoReloginSkipsWelcomeButShowsGoal() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val first = AppGraph(fakePlatform(), mode = DataSourceMode.Demo, driver = driver)
        runBlocking { createOnboardingStore(first.db).complete() }

        val second = AppGraph(fakePlatform(), mode = DataSourceMode.Demo, driver = driver)
        setContent { PhoneFrame { App(second, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        assertTrue(onAllNodesWithText("MULAI BELAJAR").fetchSemanticsNodes().isEmpty(), "看过引导后不再显示欢迎")
        assertTrue(onAllNodesWithText("Masuk dengan akun demo").fetchSemanticsNodes().isNotEmpty(), "未登录显示登录页")

        onAllNodesWithText("Masuk dengan akun demo")[0].performClick()
        waitUntil(timeoutMillis = 3_000) {
            onAllNodesWithText("Apa tujuan belajar Anda?").fetchSemanticsNodes().isNotEmpty()
        }
        onAllNodesWithText("LANJUT")[0].performClick()
        waitUntil(timeoutMillis = 3_000) {
            onAllNodesWithText("Lewati, mulai dari pelajaran pertama").fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** 第二次启动：同一数据库里已有 onboarding/done、会话、目标和进度，直接进学习页。 */
    @Test
    fun secondLaunchGoesStraightToLearn() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val first = AppGraph(fakePlatform(), mode = DataSourceMode.Demo, driver = driver)
        runBlocking {
            createOnboardingStore(first.db).complete()
            first.repos.account.signIn(Session("u-demo", displayName = "Rina (demo)", orgIds = listOf("org-jaya")))
            first.repos.account.saveGoal(LearningGoal(purpose = "exam", targetLevel = "HSK 1", dailyMinutes = 10))
            first.localProgress.startFrom("hsk1", "u1l1")
        }

        val second = AppGraph(fakePlatform(), mode = DataSourceMode.Demo, driver = driver)
        setContent { PhoneFrame { App(second, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        assertTrue(onAllNodesWithText("MULAI BELAJAR").fetchSemanticsNodes().isEmpty(), "第二次启动不再显示欢迎")
        assertTrue(onAllNodesWithText("Masuk dengan akun demo").fetchSemanticsNodes().isEmpty(), "已登录不再显示登录页")
        waitUntil(timeoutMillis = 3_000) { onAllNodesWithText("HSK 1").fetchSemanticsNodes().isNotEmpty() }
        onRoot().captureRoboImage("build/outputs/roborazzi/second_launch_learn.png")
        assertTrue(second.nav.snapshot.top == null, "直接停在根页")
    }
}
