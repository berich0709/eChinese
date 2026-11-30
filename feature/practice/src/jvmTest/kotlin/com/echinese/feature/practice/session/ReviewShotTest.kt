package com.echinese.feature.practice.session

import androidx.compose.runtime.Composable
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
import com.echinese.core.model.Langs
import com.echinese.core.model.play.Step
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.lesson.ui.done.LessonDoneStrings
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepPhase
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * X-04 截图：
 * - review_empty：课时步骤为空时的空态页（标题 + 返回按钮）；
 * - review_done：复习完成页（用 engine:lesson 的 LessonDoneScreen，副标题为「今日复习」）。
 * 动效关闭，星星直接显示终态。
 */
@OptIn(ExperimentalTestApi::class)
class ReviewShotTest {
    private fun capture(name: String, content: @Composable () -> Unit) =
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings(
                            Langs.ID,
                            listOf(ReviewStrings, LessonStrings, LessonDoneStrings, DesignStrings),
                        ),
                        motion = MotionLevel.Off,
                    ) {
                        content()
                    }
                }
            }
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }

    @Test
    fun reviewEmpty() = capture("review_empty") {
        ReviewEmptyScreen(onBack = {})
    }

    @Test
    fun reviewDone() = capture("review_done") {
        ReviewDoneScreen(
            state = doneState(),
            source = "due",
            streakDays = 12,
            isGuest = false,
            motion = MotionLevel.Off,
            onRetryWrong = {},
            onContinue = {},
            onSignUp = {},
        )
    }

    private fun doneState() = LessonState(
        lessonId = "practice-due",
        index = 7,
        total = 8,
        resolution = Resolution.Unsupported(Step(id = "done", type = "single_choice"), "shot"),
        phase = StepPhase.Checked,
        // 复习模式不发 XP
        xp = 0,
        answered = 8,
        correct = 7,
        wrongStepIds = listOf("s2"),
        finished = true,
        startedAtMs = 0,
        finishedAtMs = 252_000,
    )
}
