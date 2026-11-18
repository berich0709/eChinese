package com.echinese.shell

import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.EJson
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.StemBlock
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.engine.lesson.LessonHost
import com.echinese.engine.lesson.LessonSession
import com.echinese.engine.lesson.ui.LessonScreen
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/** 集成验证：课时页提供查词控制器，hanzi_text 题干里的汉字可点并弹出查词面板。 */
@OptIn(ExperimentalTestApi::class)
class LookupInLessonShotTest {
    @Test
    fun tapCharOpensLookup() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val graph = AppGraph(fakePlatform())
        val full = runBlocking { graph.repos.courses.lesson("ls-u3l3") }
        val stem = EJson.decodeFromString(StemBlock.serializer(), javaClass.classLoader.getResource("stems/hanzi_text.json")?.readText()
            ?: """{"type":"hanzi_text","data":{"chars":[{"c":"喝","pinyin":"hē"},{"c":"茶","pinyin":"chá"}]}}""")
        val step = full.steps.first { it.id == "st-choice-1" }.copy(stem = listOf(stem))
        val lesson = Lesson("ls-lookup", steps = listOf(step))
        setContent {
            PhoneFrame {
                ETheme(strings = Strings("id", Plugins.strings)) {
                    val scope = rememberCoroutineScope()
                    val session = remember { LessonSession(lesson, graph.catalog, graph.scoring, graph.repos.learning, graph.platform.clock, scope) }
                    val host = remember { LessonHost(session, graph.catalog, graph.repos.dictionary, "id", MotionLevel.Off, graph.platform.audio, graph.platform.recorder, "all") }
                    LessonScreen(session, graph.catalog, host, onClose = {}, onFinished = {})
                }
            }
        }
        onAllNodesWithText("茶")[0].performClick()
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/lookup_in_lesson.png")
    }
}
