package com.echinese.shell.ai

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.ai.MockAiService
import com.echinese.core.data.api.DefaultConfig
import com.echinese.core.data.mock.MockSettingsRepository
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.slot.LocalAiSlotHost
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.play.Step
import com.echinese.core.platform.fake.FakeClock
import com.echinese.core.platform.fake.RecordingAnalytics
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.ui.LessonScreen
import com.echinese.engine.lesson.ui.done.DoneNextLesson
import com.echinese.engine.lesson.ui.done.LearnedPoint
import com.echinese.engine.lesson.ui.done.LessonDoneScreen
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepPhase
import com.echinese.shell.Plugins
import com.echinese.shell.SHOT_WAIT_TIMEOUT_MILLIS
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test

/**
 * C-3 截图（sop/19 第 08 节）：
 * - ai_slot_feedback：答错后的标准讲解 + AI 三栏（对的地方 / 错的地方 / 例句）+「AI 生成 · 有误请反馈」；
 * - ai_slot_done：完成页的 session.complete 小结卡。
 *
 * 用真实的 MockAiService（逐字流出）与 ShellAiSlotHost；界面语言印尼语，和产品默认为印尼市场一致。
 */
@OptIn(ExperimentalTestApi::class)
class C3ShotTest {
    private val strings = Strings(Langs.ID, Plugins.strings)

    @Test
    fun aiSlotFeedback() = runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
        val fixture = C3LessonFixture()
        setContent {
            PhoneFrame {
                ETheme(strings = strings, motion = MotionLevel.Off) {
                    CompositionLocalProvider(LocalAiSlotHost provides aiHost()) {
                        LessonScreen(
                            session = fixture.session,
                            catalog = fixture.catalog,
                            host = fixture.host,
                            onClose = {},
                            onFinished = {},
                        )
                    }
                }
            }
        }
        waitForIdle()
        fixture.session.onResponse(C3_WRONG_ANSWER)
        fixture.session.check()
        waitForText(strings["ai.card.disclaimer"])
        onRoot().captureRoboImage("build/outputs/roborazzi/ai_slot_feedback.png")
    }

    @Test
    fun aiSlotDone() = runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
        val state = LessonState(
            lessonId = "ls-c3-shot",
            index = 7,
            total = 8,
            resolution = Resolution.Unsupported(Step(id = "done", type = "single_choice"), "shot"),
            phase = StepPhase.Checked,
            xp = 45,
            answered = 12,
            correct = 9,
            wrongStepIds = listOf("3", "7"),
            finished = true,
            startedAtMs = 0,
            finishedAtMs = 252_000,
        )
        setContent {
            PhoneFrame {
                ETheme(strings = strings, motion = MotionLevel.Off) {
                    CompositionLocalProvider(LocalAiSlotHost provides aiHost()) {
                        LessonDoneScreen(
                            state = state,
                            streakDays = 13,
                            isGuest = false,
                            motion = MotionLevel.Off,
                            onContinue = {},
                            onSignUp = {},
                            subtitle = "在饭馆 · 点菜",
                            lessonOrder = 5,
                            lessonTitle = "点菜",
                            learnedPoints = listOf(
                                LearnedPoint(id = "w1", hanzi = "菜单"),
                                LearnedPoint(id = "w2", hanzi = "点菜"),
                                LearnedPoint(id = "w3", hanzi = "辣"),
                                LearnedPoint(id = "g1", grammar = true, pattern = "要 / 来 + 数量 + 菜"),
                            ),
                            nextLesson = DoneNextLesson(
                                lessonId = "ls-c3-next",
                                order = 6,
                                title = "付钱",
                                minutes = 12,
                                subtitle = "在饭馆 · 结账",
                            ),
                        )
                    }
                }
            }
        }
        waitForText(strings["ai.card.disclaimer"])
        onRoot().captureRoboImage("build/outputs/roborazzi/ai_slot_done.png")
    }

    /** 宿主接真实的 MockAiService + 默认配置；AI 卡片默认展开，截图里直接看到结果。 */
    private fun aiHost(): ShellAiSlotHost = ShellAiSlotHost(
        ai = MockAiService(MutableStateFlow(true), FakeClock()),
        config = DefaultConfig,
        settings = MockSettingsRepository(
            UserSettings(
                currentCourseId = "hsk1",
                explainLang = Langs.ID,
                aiExpanded = true,
            ),
        ),
        analytics = RecordingAnalytics(),
    )

    private fun androidx.compose.ui.test.ComposeUiTest.waitForText(text: String) {
        waitUntil(timeoutMillis = SHOT_WAIT_TIMEOUT_MILLIS) {
            onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        waitForIdle()
    }
}
