package com.echinese.engine.lesson.ui.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.AiService
import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.data.mock.MockLearningRepository
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.ai.AiAdvice
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiQuota
import com.echinese.core.model.ai.AiScenario
import com.echinese.core.model.content.DictEntry
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.ScoringSpec
import com.echinese.core.model.content.StemBlock
import com.echinese.core.model.content.Step
import com.echinese.core.model.learning.ProgressSnapshot
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeClock
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.lesson.LessonAi
import com.echinese.engine.lesson.LessonHost
import com.echinese.engine.lesson.LessonSession
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.lesson.LocalLessonAi
import com.echinese.engine.lesson.ui.LessonScreen
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.engine.step.kit.OptionCard
import com.echinese.engine.step.stem.AudioStem
import com.echinese.engine.step.stem.TextOption
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test

/** 截图用假单选插件：和课时里一样只画选项区，判分与反馈由引擎负责。 */
private data class ShotPayload(val options: List<JsonObject>)

private object ShotChoice : StepPlugin<ShotPayload, String> {
    override val type = "ai_shot_choice"
    override val answerable = true

    override fun decode(payload: JsonObject): ShotPayload {
        val options = (payload["options"] as? JsonArray)?.map { it.jsonObject }
            ?: throw PayloadException("missing options")
        return ShotPayload(options)
    }

    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject) = (json["answer"] as JsonPrimitive).content

    @Composable
    override fun Content(payload: ShotPayload, state: StepUiState<String>, host: StepHost) {
        val expected = ((state.result as? ScoreResult.Graded)?.detail?.get("expected") as? JsonPrimitive)?.content
        val showResult = state.phase != StepPhase.Answering && host.mode != StepMode.Exam
        fun visualOf(id: String): OptionVisual = when {
            !showResult -> if (id == state.response) OptionVisual.Selected else OptionVisual.Normal
            id == expected -> OptionVisual.Right
            id == state.response -> OptionVisual.Wrong
            else -> OptionVisual.Disabled
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            payload.options.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { option ->
                        val id = option["id"]?.jsonPrimitive?.content.orEmpty()
                        OptionCard(
                            visual = visualOf(id),
                            modifier = Modifier.weight(1f),
                            onClick = { if (state.phase == StepPhase.Answering) host.onResponse(id) },
                        ) {
                            Box(
                                Modifier.fillMaxWidth().padding(vertical = 18.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                TextOption.Render(option, visualOf(id), host)
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private object EmptyDictionary : DictionaryRepository {
    override suspend fun lookup(char: String): DictEntry? = null
}

/**
 * 截图用 AI 服务：一次发出固定讲解（两段纯文本）后结束，
 * 不依赖真实 Mock 的逐字延时，截图稳定。
 */
private class ShotAiService : AiService {
    override val quota: MutableStateFlow<AiQuota> = MutableStateFlow(AiQuota())

    override fun explain(
        step: Step,
        response: JsonObject?,
        answerText: String?,
        context: AiContext,
    ): Flow<AiChunk> = flow {
        emit(AiChunk.Delta("«菜单» berarti menu, yaitu daftar makanan di restoran."))
        emit(AiChunk.Delta("\n\nContoh: 请给我菜单。Qǐng gěi wǒ càidān."))
        emit(AiChunk.Done)
    }

    override fun reply(history: List<AiMessage>, context: AiContext): Flow<AiChunk> = flow {
        emit(AiChunk.Delta("Baik, ini contoh lain: 我要菜单。Wǒ yào càidān."))
        emit(AiChunk.Done)
    }

    override suspend fun scenarios(courseId: String): List<AiScenario> = emptyList()

    override suspend fun advice(courseId: String, snapshot: ProgressSnapshot, context: AiContext): AiAdvice =
        AiAdvice(text = "")

    override fun thread(threadId: String): Flow<List<AiMessage>> = flowOf(emptyList())

    override suspend fun append(threadId: String, message: AiMessage) = Unit

    override suspend fun clearThread(threadId: String) = Unit
}

/** AI-04 截图：答错后打开「问 AI 为什么」面板，林老师正在 / 已经讲解。 */
@OptIn(ExperimentalTestApi::class)
class LessonAiShotTest {
    private val expected = "菜单"

    private fun option(id: String, text: String, pinyin: String) = buildJsonObject {
        put("id", id)
        put("render", "text")
        put("text", text)
        put("pinyin", pinyin)
    }

    private val payload = buildJsonObject {
        put(
            "options",
            JsonArray(
                listOf(
                    option("米饭", "米饭", "mǐfàn"),
                    option("菜单", "菜单", "càidān"),
                    option("服务员", "服务员", "fúwùyuán"),
                    option("茶", "茶", "chá"),
                ),
            ),
        )
    }

    private fun step(id: String) = Step(
        id = id,
        type = ShotChoice.type,
        payload = payload,
        scoring = ScoringSpec("exact", buildJsonObject { put("answer", expected) }),
        kind = "listening",
        instruction = LocalizedText.of("id" to "Pilih kata yang Anda dengar"),
        stem = listOf(
            StemBlock(
                type = AudioStem.type,
                data = buildJsonObject {
                    put("audio", buildJsonObject { put("url", "file:///mock/menu.mp3") })
                    put("slow", true)
                },
            ),
        ),
        skippable = "listening",
    )

    private val catalog = StepCatalog(listOf(ShotChoice), listOf(AudioStem), listOf(TextOption))

    private fun session() = LessonSession(
        lesson = Lesson("ai-04-shot", steps = listOf(step("1"), step("2"), step("3"), step("4"))),
        catalog = catalog,
        scoring = ScoringEngine(builtInRules()),
        learning = MockLearningRepository(),
        clock = FakeClock(),
        scope = CoroutineScope(Dispatchers.Unconfined),
    )

    private fun host(session: LessonSession) = LessonHost(
        session = session,
        catalog = catalog,
        dictionary = EmptyDictionary,
        explainLang = "id",
        motion = MotionLevel.Off,
        audio = FakeAudioPlayer(),
        recorder = FakeRecorder(),
        pinyinDisplay = "all",
    )

    @Test
    fun lessonAiExplain() {
        System.setProperty("skiko.data.path", "build/skiko")
        val session = session()
        val host = host(session)
        val ai = LessonAi(ShotAiService(), MutableStateFlow(true))
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        strings = Strings("id", listOf(LessonStrings, DesignStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        CompositionLocalProvider(LocalLessonAi provides ai) {
                            LessonScreen(session, catalog, host, onClose = {}, onFinished = {})
                        }
                    }
                }
            }
            session.onResponse("米饭")
            session.check()
            waitForIdle()
            onNodeWithText(LessonStrings.id["lesson.ask_ai"]!!).performClick()
            waitUntil(timeoutMillis = 5_000L) {
                onAllNodesWithText("daftar makanan", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/lesson_ai_explain.png")
        }
    }
}
