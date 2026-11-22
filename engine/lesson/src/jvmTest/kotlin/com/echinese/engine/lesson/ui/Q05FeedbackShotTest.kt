package com.echinese.engine.lesson.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.data.mock.MockLearningRepository
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.DictEntry
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.ScoringSpec
import com.echinese.core.model.content.Step
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeClock
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.lesson.LessonHost
import com.echinese.engine.lesson.LessonSession
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.kit.OptionCard
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test

/**
 * 截图用的假判断题插件：作答是布尔、不实现 answerText，标准答案文字由引擎按 JSON 布尔兜底。
 * 真实 true_false 插件在 interactions:objective，engine:lesson 不能依赖具体插件（规则 R2）。
 */
private object ShotTrueFalse : StepPlugin<Unit, Boolean> {
    override val type = "q05_true_false"
    override val answerable = true
    override val submitOnSelect = true

    override fun decode(payload: JsonObject) = Unit

    override fun encodeResponse(response: Boolean) = JsonObject(mapOf("answer" to JsonPrimitive(response)))

    override fun decodeResponse(json: JsonObject): Boolean =
        (json["answer"] as? JsonPrimitive)?.booleanOrNull ?: false

    @Composable
    override fun Content(payload: Unit, state: StepUiState<Boolean>, host: StepHost) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnswerButton(true, state, host, Modifier.weight(1f))
            AnswerButton(false, state, host, Modifier.weight(1f))
        }
    }

    @Composable
    private fun AnswerButton(
        answer: Boolean,
        state: StepUiState<Boolean>,
        host: StepHost,
        modifier: Modifier,
    ) {
        val expected = ((state.result as? ScoreResult.Graded)?.detail?.get("expected") as? JsonPrimitive)?.booleanOrNull
        val visual = when {
            state.phase == StepPhase.Answering ->
                if (state.response == answer) OptionVisual.Selected else OptionVisual.Normal
            expected == answer -> OptionVisual.Right
            state.response == answer -> OptionVisual.Wrong
            else -> OptionVisual.Disabled
        }
        OptionCard(
            visual = visual,
            modifier = modifier,
            onClick = { if (state.phase == StepPhase.Answering) host.onResponse(answer) },
        ) {
            Box(
                Modifier.fillMaxWidth().padding(vertical = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                EText(if (answer) "Benar" else "Salah", style = TextStyles.H2)
            }
        }
    }
}

private object Q05EmptyDictionary : DictionaryRepository {
    override suspend fun lookup(char: String): DictEntry? = null
}

/** Q-05 截图：feedback_true_false_wrong（答错显示「Salah」而不是 false）、feedback_correct_no_answer（答对不列答案）。 */
@OptIn(ExperimentalTestApi::class)
class Q05FeedbackShotTest {
    private val catalog = StepCatalog(listOf(ShotTrueFalse), emptyList(), emptyList())

    private val explanation = LocalizedText.of(
        "id" to "Kalimat ini memakai 了 untuk menyatakan hal yang sudah terjadi.",
    )

    private fun step(id: String) = Step(
        id = id,
        type = ShotTrueFalse.type,
        scoring = ScoringSpec("exact", buildJsonObject { put("answer", false) }),
        kind = "listening",
        instruction = LocalizedText.of("id" to "Benar atau salah?"),
        explanation = explanation,
    )

    private fun session() = LessonSession(
        lesson = Lesson("ls-q05-shot", steps = (1..4).map { step("$it") }),
        catalog = catalog,
        scoring = ScoringEngine(builtInRules()),
        learning = MockLearningRepository(),
        clock = FakeClock(),
        scope = CoroutineScope(Dispatchers.Unconfined),
    )

    private fun host(session: LessonSession) = LessonHost(
        session = session,
        catalog = catalog,
        dictionary = Q05EmptyDictionary,
        explainLang = "id",
        motion = MotionLevel.Off,
        audio = FakeAudioPlayer(),
        recorder = FakeRecorder(),
        pinyinDisplay = "all",
    )

    private fun capture(name: String, act: (LessonSession) -> Unit) {
        System.setProperty("skiko.data.path", "build/skiko")
        val session = session()
        val host = host(session)
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings("id", listOf(LessonStrings, DesignStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        LessonScreen(session, catalog, host, onClose = {}, onFinished = {})
                    }
                }
            }
            act(session)
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun feedbackTrueFalseWrong() = capture("feedback_true_false_wrong") { session ->
        session.onResponse(true)
        session.check()
    }

    @Test
    fun feedbackCorrectNoAnswer() = capture("feedback_correct_no_answer") { session ->
        session.onResponse(false)
        session.check()
    }
}
