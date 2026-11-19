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
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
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
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 截图用的假单选插件：answerText 把选项 id 换成选项文字（验证 U-11 的标准答案文字与点选即交接线）。 */
private data class ShotPayload(val options: List<JsonObject>)

private class ShotChoice(
    override val type: String,
    override val submitOnSelect: Boolean,
    private val labels: Map<String, String>,
) : StepPlugin<ShotPayload, String> {
    override val answerable = true

    override fun decode(payload: JsonObject): ShotPayload {
        val options = (payload["options"] as? JsonArray)?.map { it.jsonObject }
            ?: throw PayloadException("missing options")
        return ShotPayload(options)
    }

    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject) = (json["answer"] as JsonPrimitive).content

    /** 与 U-18 的 single_choice 同语义：选项 id → 选项文字（有拼音时「菜单 càidān」）。 */
    override fun answerText(payload: ShotPayload, expected: JsonElement): String? =
        (expected as? JsonPrimitive)?.content?.let { labels[it] }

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

/** U-11 截图：feedback_ok_explain / feedback_bad_answer_text；以及点选即交的界面接线。 */
@OptIn(ExperimentalTestApi::class)
class FeedbackUiTest {
    private val labels = mapOf(
        "米饭" to "米饭 mǐfàn",
        "菜单" to "菜单 càidān",
        "服务员" to "服务员 fúwùyuán",
        "茶" to "茶 chá",
    )
    private val autoChoice = ShotChoice("u11_auto_choice", submitOnSelect = true, labels = labels)
    private val manualChoice = ShotChoice("u11_manual_choice", submitOnSelect = false, labels = labels)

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

    private val explanation = LocalizedText.of(
        "id" to "「妈妈要了一杯茶」 — Ibu memesan secangkir teh.",
        "en" to "「妈妈要了一杯茶」 — Mom ordered a cup of tea.",
    )

    private fun step(id: String, plugin: StepPlugin<*, *>, explanation: LocalizedText?) = Step(
        id = id,
        type = plugin.type,
        payload = payload,
        scoring = ScoringSpec("exact", buildJsonObject { put("answer", "菜单") }),
        kind = "listening",
        instruction = LocalizedText.of("id" to "Pilih kata yang Anda dengar"),
        explanation = explanation,
        skippable = "listening",
    )

    private class Fixture(val session: LessonSession, val catalog: StepCatalog)

    private fun fixture(plugin: StepPlugin<*, *>, explanation: LocalizedText? = this.explanation, stepCount: Int = 4): Fixture {
        val catalog = StepCatalog(listOf(plugin), listOf(AudioStem), listOf(TextOption))
        val session = LessonSession(
            lesson = Lesson("ls-u11-shot", steps = (1..stepCount).map { step("$it", plugin, explanation) }),
            catalog = catalog,
            scoring = ScoringEngine(builtInRules()),
            learning = MockLearningRepository(),
            clock = FakeClock(),
            scope = CoroutineScope(Dispatchers.Unconfined),
        )
        return Fixture(session, catalog)
    }

    private fun lessonHost(fixture: Fixture) = LessonHost(
        session = fixture.session,
        catalog = fixture.catalog,
        dictionary = EmptyDictionary,
        explainLang = "id",
        motion = MotionLevel.Off,
        audio = FakeAudioPlayer(),
        recorder = FakeRecorder(),
        pinyinDisplay = "all",
    )

    private fun ComposeUiTest.showLesson(fixture: Fixture) {
        val host = lessonHost(fixture)
        setContent {
            PhoneFrame {
                ETheme(
                    strings = Strings("id", listOf(LessonStrings, DesignStrings)),
                    motion = MotionLevel.Off,
                ) {
                    LessonScreen(fixture.session, fixture.catalog, host, onClose = {}, onFinished = {})
                }
            }
        }
    }

    private fun capture(name: String, fixture: Fixture, act: () -> Unit = {}) {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            showLesson(fixture)
            act()
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun feedbackOkExplain() {
        val fixture = fixture(autoChoice)
        capture("feedback_ok_explain", fixture) {
            fixture.session.onResponse("菜单")
            fixture.session.check()
        }
    }

    @Test
    fun feedbackBadAnswerText() {
        val fixture = fixture(autoChoice)
        capture("feedback_bad_answer_text", fixture) {
            fixture.session.onResponse("米饭")
            fixture.session.check()
        }
    }

    @Test
    fun 点选即交选中选项后自动判分() {
        val fixture = fixture(autoChoice, stepCount = 1)
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            showLesson(fixture)
            waitForIdle()
            onAllNodesWithText("菜单")[0].performClick()
            waitUntil(timeoutMillis = 5_000) { fixture.session.state.value.phase == StepPhase.Checked }
            val state = fixture.session.state.value
            assertEquals(StepPhase.Checked, state.phase)
            assertTrue((state.result as? ScoreResult.Graded)?.correct == true)
            assertEquals(1, state.answered)
        }
    }

    @Test
    fun 其他题型选中后仍然要手动检查() {
        val fixture = fixture(manualChoice, stepCount = 1)
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            showLesson(fixture)
            waitForIdle()
            onAllNodesWithText("菜单")[0].performClick()
            waitForIdle()
            assertEquals(StepPhase.Answering, fixture.session.state.value.phase)
            assertTrue(fixture.session.state.value.canCheck)
        }
    }
}
