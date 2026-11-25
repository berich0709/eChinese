package com.echinese.feature.learn.lessonpage

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.Step
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.lesson.ui.done.LearnedPoint
import com.echinese.engine.lesson.ui.done.LessonDoneScreen
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepPhase
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * V-12 截图 lesson_done_course：完成页的「预计分数 142 → 146 +4（估算）」与「学会的考点」。
 * 直接渲染 engine:lesson 的完成页；数据用测试值，不依赖仓库。
 */
@OptIn(ExperimentalTestApi::class)
class LessonDoneCourseShotTest {
    private fun localized(zh: String) = LocalizedText.of(Langs.ID to zh, Langs.EN to zh, Langs.ZH to zh)

    private fun doneState() = LessonState(
        lessonId = "v2:lesson:L-3-04:all",
        index = 11,
        total = 12,
        resolution = Resolution.Unsupported(Step(id = "done", type = "word_card"), "shot"),
        phase = StepPhase.Checked,
        xp = 90,
        answered = 13,
        correct = 11,
        wrongStepIds = emptyList(),
        finished = true,
        startedAtMs = 0,
        finishedAtMs = 23 * 60 * 1000L,
    )

    private fun points() = listOf("菜单", "米饭", "面条", "杯", "碗", "服务员", "想", "要")
        .mapIndexed { index, hanzi -> LearnedPoint(id = "W-$index", hanzi = hanzi) } +
        LearnedPoint(id = "G-3-量词-01", title = localized("一 + 量词 + 名词"), fallback = "数词 + 量词 + 名词")

    @Test
    fun lessonDoneCourse() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings(Langs.ID, listOf(LessonStrings, DesignStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        LessonDoneScreen(
                            state = doneState(),
                            streakDays = 6,
                            isGuest = false,
                            motion = MotionLevel.Off,
                            onContinue = {},
                            onSignUp = {},
                            subtitle = "在饭馆",
                            learnedWords = emptyList(),
                            onNext = {},
                            scoreFrom = 142,
                            scoreTo = 146,
                            learnedPoints = points(),
                        )
                    }
                }
            }
            waitForIdle()
            assertTrue(onAllNodesWithText("Skor perkiraan (estimasi)").fetchSemanticsNodes().isNotEmpty())
            assertTrue(onAllNodesWithText("Poin yang dikuasai").fetchSemanticsNodes().isNotEmpty())
            assertTrue(onAllNodesWithText("146").fetchSemanticsNodes().isNotEmpty())
            onRoot().captureRoboImage("build/outputs/roborazzi/lesson_done_course.png")
        }
    }
}
