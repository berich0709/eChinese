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
}
