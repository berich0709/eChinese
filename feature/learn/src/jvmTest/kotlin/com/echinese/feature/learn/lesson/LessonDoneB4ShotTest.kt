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
import com.echinese.core.model.play.Step
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.lesson.ui.done.LessonDoneStrings
import com.echinese.engine.lesson.ui.done.DoneNextLesson
import com.echinese.engine.lesson.ui.done.LearnedPoint
import com.echinese.engine.lesson.ui.done.LessonDoneScreen
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepPhase
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * B-4 截图 lesson_done：第 5 课完成页（sop/19 第 04 节第 3 张图）。
 * 印章「SELESAI」+ 第 5 课 + 用时 14 分钟 · 正确率 86% +「这节课学会了」（6 个词标签 +3、语法一句）+
 * AI 小结入口 + 下一课第 6 课（teaser）+「继续下一课 / 今天先到这里」。
 */
@OptIn(ExperimentalTestApi::class)
class LessonDoneB4ShotTest {
    private fun localized(zh: String) = LocalizedText.of(Langs.ID to zh, Langs.EN to zh, Langs.ZH to zh)

    private fun doneState() = LessonState(
        lessonId = "v2:lesson:L-3-05:all",
        index = 11,
        total = 12,
        resolution = Resolution.Unsupported(Step(id = "done", type = "word_card"), "shot"),
        phase = StepPhase.Checked,
        xp = 0,
        answered = 7,
        correct = 6,
        wrongStepIds = emptyList(),
        finished = true,
        startedAtMs = 0,
        finishedAtMs = 14 * 60 * 1000L,
    )

    private fun learnedPoints(): List<LearnedPoint> =
        listOf("菜单", "点菜", "要", "来", "辣", "一份", "服务员", "米饭", "面条")
            .mapIndexed { index, hanzi -> LearnedPoint(id = "W-$index", hanzi = hanzi) } +
            LearnedPoint(
                id = "G-3-order-01",
                title = localized("要 / 来 + 数量 + 菜"),
                grammar = true,
                pattern = "要 / 来 + 数量 + 菜",
            )

    @Test
    fun lessonDone() {
        System.setProperty("skiko.data.path", "build/skiko")
        val strings = Strings(Langs.ID, listOf(LessonStrings, LessonDoneStrings, DesignStrings))
        val nextKicker = strings.format("lesson.done.next_kicker", 21)
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings, motion = MotionLevel.Off) {
                        LessonDoneScreen(
                            state = doneState(),
                            streakDays = 6,
                            isGuest = false,
                            motion = MotionLevel.Off,
                            onContinue = {},
                            onSignUp = {},
                            learnedPoints = learnedPoints(),
                            lessonOrder = 5,
                            lessonTitle = "Memesan makanan",
                            nextLesson = DoneNextLesson(
                                lessonId = "L-3-06",
                                order = 6,
                                title = "Membayar",
                                // Mock 课程 JSON（core/data/mock/content/course-hsk3.json）里 L-3-06 的 estMinutes = 21。
                                minutes = 21,
                                subtitle = "Menanyakan harga, membayar, dan memahami kembalian.",
                            ),
                            onNext = {},
                        )
                    }
                }
            }
            waitForIdle()
            assertTrue(onAllNodesWithText(nextKicker).fetchSemanticsNodes().isNotEmpty())
            assertTrue(
                onAllNodesWithText(strings["lesson.done.points"]).fetchSemanticsNodes().isNotEmpty(),
                "完成页有「这节课学会了」",
            )
            assertTrue(
                onAllNodesWithText(strings["lesson.done.next_continue"].uppercase()).fetchSemanticsNodes().isNotEmpty(),
                "主按钮是「继续下一课」",
            )
            onRoot().captureRoboImage("build/outputs/roborazzi/lesson_done.png")
        }
    }
}
