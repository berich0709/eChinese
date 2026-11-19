package com.echinese.shell

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.platform.fake.fakePlatform
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import com.echinese.core.model.commerce.ContentRef
import com.echinese.core.model.commerce.covers
import com.echinese.core.model.route.Route
import kotlin.test.assertTrue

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

    /** 演示模式：启动先看到登录页 → 演示账号一键登录 → HSK 1 演示课程。 */
    @Test
    fun demoStartsAtLoginThenDemoAccount() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = AppGraph(fakePlatform(), mode = DataSourceMode.Demo)
        setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/demo_login.png")
        onAllNodesWithText("Masuk dengan akun demo")[0].performClick()
        waitUntil(timeoutMillis = 3_000) { graph.repos.account.session.value != null }
        waitForIdle()
        // 本机没有进度：登录后先进 5 题快速水平测试；跳过则从第一课开始
        onRoot().captureRoboImage("build/outputs/roborazzi/demo_quick_check.png")
        onAllNodesWithText("Lewati, mulai dari pelajaran pertama")[0].performClick()
        waitForIdle()
        assertTrue(graph.localProgress.hasProgress.value, "跳过也算设定了起点，下次登录不再弹")
        onRoot().captureRoboImage("build/outputs/roborazzi/demo_learn.png")
        assertTrue(onAllNodesWithText("HSK 1").fetchSemanticsNodes().isNotEmpty(), "演示课程 HSK 1")
        assertTrue(onAllNodesWithText("Kelas").fetchSemanticsNodes().isNotEmpty(), "演示账号是机构学员")
    }
}
