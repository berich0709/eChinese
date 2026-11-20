package com.echinese.engine.lesson.ui.ai

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.ai.MockAiService
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.content.Step
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeClock
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.lesson.LessonAi
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.lesson.LocalLessonAi
import com.echinese.engine.lesson.ui.FeedbackPanel
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 反馈条「问 AI」入口的界面状态（AI-04）：没有 AI 服务（考试 / 未接线）时不显示，
 * 离线时保留入口但置灰并提示需要联网。
 */
@OptIn(ExperimentalTestApi::class)
class AskAiEntryTest {
    private val askLabel = LessonStrings.id["lesson.ask_ai"]!!
    private val offlineHint = LessonStrings.id["lesson.ai.offline_hint"]!!

    @Test
    fun 没有AI服务时入口不显示() {
        show(lessonAi = null) { onAllNodesWithText(askLabel).assertCountEquals(0) }
    }

    @Test
    fun 离线时入口置灰并提示需要联网() {
        val online = MutableStateFlow(false)
        show(lessonAi = LessonAi(MockAiService(online, FakeClock()), online)) {
            onNodeWithText(askLabel).assertIsNotEnabled()
            onAllNodesWithText(offlineHint).assertCountEquals(1)
        }
    }

    @Test
    fun 在线时入口可用并回调() {
        val online = MutableStateFlow(true)
        var opened = 0
        show(
            lessonAi = LessonAi(MockAiService(online, FakeClock()), online),
            onAskAi = { opened++ },
        ) {
            onNodeWithText(askLabel).assertIsEnabled().performClick()
        }
        assertEquals(1, opened)
    }

    private fun show(
        lessonAi: LessonAi?,
        onAskAi: () -> Unit = {},
        check: ComposeUiTest.() -> Unit,
    ) {
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings("id", listOf(LessonStrings, DesignStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        CompositionLocalProvider(LocalLessonAi provides lessonAi) {
                            FeedbackPanel(
                                state = state(),
                                host = FakeHost,
                                xpGain = 0,
                                onAskAi = onAskAi,
                            )
                        }
                    }
                }
            }
            waitForIdle()
            check()
        }
    }
}

private fun state() = LessonState(
    lessonId = "l1",
    index = 0,
    total = 1,
    resolution = Resolution.Playable(
        step = Step(id = "s1", type = NoopAnswer.type),
        plugin = NoopAnswer,
        payload = Unit,
        degraded = false,
    ),
    response = "米饭",
    phase = StepPhase.Checked,
    result = ScoreResult.Graded(
        score = 0.0,
        detail = buildJsonObject { put("expected", "菜单") },
    ),
)

private object NoopAnswer : StepPlugin<Unit, String> {
    override val type = "ai_entry_test_answer"
    override val answerable = true

    override fun decode(payload: JsonObject) = Unit
    override fun encodeResponse(response: String) = buildJsonObject { put("answer", response) }
    override fun decodeResponse(json: JsonObject) = json["answer"]!!.jsonPrimitive.content
    @Composable override fun Content(payload: Unit, state: StepUiState<String>, host: StepHost) {}
}

private object FakeHost : StepHost {
    override val mode = StepMode.Learn
    override val explainLang = "id"
    override val motion = MotionLevel.Off
    override fun onResponse(response: Any?) = Unit
    override fun requestSubmit() = Unit
    override val audio = FakeAudioPlayer()
    override val recorder = FakeRecorder()
}
