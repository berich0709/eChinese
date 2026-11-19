package com.echinese.engine.lesson.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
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
import com.echinese.core.model.content.DictEntry
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.ScoringSpec
import com.echinese.core.model.content.StemBlock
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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test

/** 截图用的假单选插件：只负责选项区，判分和反馈由引擎负责。 */
private data class ComboShotPayload(val options: List<JsonObject>)

private object ComboShotChoice : StepPlugin<ComboShotPayload, String> {
    override val type = "m22_combo_choice"
    override val answerable = true

    override fun decode(payload: JsonObject): ComboShotPayload {
        val options = (payload["options"] as? JsonArray)?.map { it.jsonObject }
            ?: throw PayloadException("missing options")
        return ComboShotPayload(options)
    }

    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject) = (json["answer"] as JsonPrimitive).content

    @Composable
    override fun Content(payload: ComboShotPayload, state: StepUiState<String>, host: StepHost) {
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

private object ComboShotDictionary : DictionaryRepository {
    override suspend fun lookup(char: String): DictEntry? = null
}

/** M-22 截图：lesson_combo_label——连续答对 3 题后，进度条上方居中的金色「3 连对」标签。 */
@OptIn(ExperimentalTestApi::class)
class LessonComboShotTest {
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
        type = ComboShotChoice.type,
        payload = payload,
        scoring = ScoringSpec("exact", buildJsonObject { put("answer", expected) }),
        kind = "listening",
        instruction = LocalizedText.of("id" to "Pilih kata yang Anda dengar"),
        stem = listOf(
            StemBlock(
                type = "audio",
                data = buildJsonObject {
                    put("audio", buildJsonObject { put("url", "file:///mock/menu.mp3") })
                    put("slow", true)
                },
            ),
        ),
        skippable = "listening",
    )

    private val catalog = StepCatalog(listOf(ComboShotChoice), listOf(AudioStem), listOf(TextOption))

    private fun session() = LessonSession(
        lesson = Lesson("ls-m22-shot", steps = (1..4).map { step("$it") }),
        catalog = catalog,
        scoring = ScoringEngine(builtInRules()),
        learning = MockLearningRepository(),
        clock = FakeClock(),
        scope = CoroutineScope(Dispatchers.Unconfined),
    )

    private fun host(session: LessonSession) = LessonHost(
        session = session,
        catalog = catalog,
        dictionary = ComboShotDictionary,
        explainLang = "id",
        motion = MotionLevel.Off,
        audio = FakeAudioPlayer(),
        recorder = FakeRecorder(),
        pinyinDisplay = "all",
    )

    private fun capture(name: String, session: LessonSession, act: () -> Unit = {}) {
        System.setProperty("skiko.data.path", "build/skiko")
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
            act()
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun comboLabel() {
        val session = session()
        capture("lesson_combo_label", session) {
            repeat(3) {
                session.onResponse(expected)
                session.check()
                session.next()
            }
        }
    }

    /** 连对标签的界面接线：答对 3 题出现，答错一题（连对清零）消失。 */
    @Test
    fun 连对标签答对三题出现答错消失() {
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
            waitForIdle()
            repeat(3) {
                session.onResponse(expected)
                session.check()
                session.next()
            }
            waitForIdle()
            onNodeWithText("3 BERUNTUN").assertExists()
            session.onResponse("米饭")
            session.check()
            waitForIdle()
            onNodeWithText("3 BERUNTUN").assertDoesNotExist()
        }
    }
}
