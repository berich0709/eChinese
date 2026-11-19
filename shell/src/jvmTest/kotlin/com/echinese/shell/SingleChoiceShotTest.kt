package com.echinese.shell

import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.engine.lesson.LessonHost
import com.echinese.engine.lesson.LessonSession
import com.echinese.engine.lesson.ui.LessonScreen
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class SingleChoiceShotTest {
    private fun run(name: String, stepId: String, act: (androidx.compose.ui.test.ComposeUiTest.() -> Unit)? = null) =
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            val graph = AppGraph(fakePlatform())
            val full = runBlocking { graph.repos.courses.lesson("ls-u3l3") }
            val lesson = full.copy(steps = full.steps.filter { it.id == stepId })
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", Plugins.strings)) {
                        val scope = rememberCoroutineScope()
                        val session = remember { LessonSession(lesson, graph.catalog, graph.scoring, graph.repos.learning, graph.platform.clock, scope) }
                        val host = remember { LessonHost(session, graph.catalog, graph.repos.dictionary, "id", MotionLevel.Off, graph.platform.audio, graph.platform.recorder, "new_words") }
                        LessonScreen(session, graph.catalog, host, onClose = {}, onFinished = {})
                    }
                }
            }
            act?.invoke(this)
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }

    @Test fun idle() = run("choice_idle", "st-choice-1")
    @Test fun selected() = run("choice_selected", "st-choice-1") { onNodeWithText("菜单").performClick() }
    // 单选点选即交（U-18 / U-11）：点了选项约 250ms 后自动判分，不再点「检查」
    @Test fun wrong() = run("choice_wrong", "st-choice-1") { onNodeWithText("米饭").performClick(); mainClock.advanceTimeBy(400); waitForIdle() }
    @Test fun passageList() = run("choice_passage", "st-passage-1")
}
