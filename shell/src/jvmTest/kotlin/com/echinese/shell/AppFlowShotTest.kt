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
        assertTrue(graph.nav.snapshot.top is com.echinese.core.model.route.Route.LessonRoute)

        graph.nav.back()
        waitForIdle()
        assertTrue(graph.nav.snapshot.top == null)
    }
}
