package com.echinese.engine.lesson.ui.done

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
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.play.Step
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepPhase
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * M-25 截图：完成页三项统计滚动、星星与火焰。
 *
 * - `lesson_done_m25_final`：MotionLevel.Off，三个统计直接显示终值（Off 档位验收）。
 * - `lesson_done_m25_counting`：Full 档位停在 350ms，能看到 XP 已滚完、正确率还在滚、用时刚起步的错开效果。
 */
@OptIn(ExperimentalTestApi::class)
class LessonDoneCountingShotTest {
    private fun doneState() = LessonState(
        lessonId = "ls-m25-shot",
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

    private val learnedWords = listOf(
        LearnedWord(
            hanzi = "你好",
            pinyin = "nǐhǎo",
            meaning = LocalizedText.of(
                Langs.ID to "halo",
                Langs.EN to "hello",
                Langs.ZH to "你好",
            ),
            audio = MediaRef("tts:你好"),
        ),
    )

    private fun capture(name: String, motion: MotionLevel, advanceMillis: Long) {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            if (advanceMillis > 0) mainClock.autoAdvance = false
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings(Langs.ID, listOf(LessonStrings, LessonDoneStrings, DesignStrings)),
                        motion = motion,
                    ) {
                        LessonDoneScreen(
                            state = doneState(),
                            streakDays = 13,
                            isGuest = false,
                            motion = motion,
                            onRetryWrong = {},
                            onContinue = {},
                            onSignUp = {},
                            subtitle = "在饭馆 · 点菜",
                            learnedWords = learnedWords,
                            onNext = {},
                            onPlayWord = {},
                        )
                    }
                }
            }
            if (advanceMillis > 0) {
                mainClock.advanceTimeBy(advanceMillis)
            } else {
                waitForIdle()
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun finalOff() = capture("lesson_done_m25_final", MotionLevel.Off, advanceMillis = 0)

    @Test
    fun countingFull() = capture("lesson_done_m25_counting", MotionLevel.Full, advanceMillis = 350)
}
