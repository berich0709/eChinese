package com.echinese.feature.learn.lesson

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
import com.echinese.core.model.content.MediaRef
import com.echinese.core.model.content.Step
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.lesson.ui.done.LearnedWord
import com.echinese.engine.lesson.ui.done.LessonDoneScreen
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepPhase
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * U-30 截图：lesson_done_words_next —— 完成页有「本课学到的词」，主按钮是「下一课」。
 * 直接渲染 engine:lesson 的完成页，词与下一课回调用测试数据，不依赖仓库。
 */
@OptIn(ExperimentalTestApi::class)
class LessonDoneWordsShotTest {
    private fun word(hanzi: String, pinyin: String, id: String, en: String, zh: String) = LearnedWord(
        hanzi = hanzi,
        pinyin = pinyin,
        meaning = LocalizedText.of(Langs.ID to id, Langs.EN to en, Langs.ZH to zh),
        audio = MediaRef("tts:$hanzi"),
    )

    private fun doneState() = LessonState(
        lessonId = "ls-u30-shot",
        index = 3,
        total = 4,
        resolution = Resolution.Unsupported(Step(id = "done", type = "word_card"), "shot"),
        phase = StepPhase.Checked,
        xp = 45,
        answered = 8,
        correct = 7,
        wrongStepIds = emptyList(),
        finished = true,
        startedAtMs = 0,
        finishedAtMs = 252_000,
    )

    @Test
    fun lessonDoneWordsNext() {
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
                            streakDays = 13,
                            isGuest = false,
                            motion = MotionLevel.Off,
                            onRetryWrong = null,
                            onContinue = {},
                            onSignUp = {},
                            subtitle = "在饭馆 · 点菜",
                            learnedWords = listOf(
                                word("你好", "nǐhǎo", "halo", "hello", "你好"),
                                word("谢谢", "xièxie", "terima kasih", "thank you", "谢谢"),
                                word("再见", "zàijiàn", "sampai jumpa", "goodbye", "再见"),
                                word("老师", "lǎoshī", "guru", "teacher", "老师"),
                            ),
                            onNext = {},
                            onPlayWord = {},
                        )
                    }
                }
            }
            waitForIdle()
            assertTrue(onAllNodesWithText("Kosakata yang dipelajari").fetchSemanticsNodes().isNotEmpty())
            assertTrue(onAllNodesWithText("PELAJARAN BERIKUTNYA").fetchSemanticsNodes().isNotEmpty())
            onRoot().captureRoboImage("build/outputs/roborazzi/lesson_done_words_next.png")
        }
    }
}
