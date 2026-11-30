package com.echinese.engine.lesson

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.play.Step
import com.echinese.engine.lesson.ui.done.LessonDoneScreen
import com.echinese.engine.lesson.ui.done.LessonDoneStrings
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepPhase
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/** E-07 截图：lesson_done / lesson_done_guest（新的印章完成页）。 */
@OptIn(ExperimentalTestApi::class)
class LessonDoneShotTest {
    private fun doneState() = LessonState(
        lessonId = "ls-e07-shot",
        index = 7,
        total = 8,
        resolution = Resolution.Unsupported(Step(id = "done", type = "single_choice"), "shot"),
        phase = StepPhase.Checked,
        xp = 45,
        answered = 12,
        correct = 11,
        wrongStepIds = listOf("3", "7"),
        finished = true,
        startedAtMs = 0,
        finishedAtMs = 252_000,
    )

    private fun capture(name: String, isGuest: Boolean) {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings("id", listOf(LessonStrings, LessonDoneStrings, DesignStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        LessonDoneScreen(
                            state = doneState(),
                            streakDays = 13,
                            isGuest = isGuest,
                            motion = MotionLevel.Off,
                            onRetryWrong = {},
                            onContinue = {},
                            onSignUp = {},
                            subtitle = "在饭馆 · 点菜",
                        )
                    }
                }
            }
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun done() = capture("lesson_done", isGuest = false)

    @Test
    fun doneGuest() = capture("lesson_done_guest", isGuest = true)
}
