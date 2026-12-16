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
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.DictEntry
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.play.Step
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.FakeClock
import com.echinese.core.platform.fake.FakeRecorder
import com.echinese.engine.lesson.LessonHost
import com.echinese.engine.lesson.LessonSession
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.lesson.RecordingEvents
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 截图用的假单选插件：选项带 feedback，检查后把选中选项的 feedback 画在选项下方（与 choice 插件同语义）。 */
private data class CC6Payload(val options: List<JsonObject>)

private object CC6Choice : StepPlugin<CC6Payload, String> {
    override val type = "xlg_cc6_choice"
    override val answerable = true

    override fun decode(payload: JsonObject): CC6Payload {
        val options = (payload["options"] as? JsonArray)?.map { it.jsonObject }
            ?: throw PayloadException("missing options")
        return CC6Payload(options)
    }

    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject) = (json["answer"] as JsonPrimitive).content

    override fun answerText(payload: CC6Payload, expected: JsonElement): String? {
        val id = (expected as? JsonPrimitive)?.content ?: return null
        return payload.options.firstOrNull { (it["id"] as? JsonPrimitive)?.content == id }
            ?.let { (it["text"] as? JsonPrimitive)?.content }
    }

    @Composable
    override fun Content(payload: CC6Payload, state: StepUiState<String>, host: StepHost) {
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
                            Column(Modifier.fillMaxWidth()) {
                                Box(
                                    Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TextOption.Render(option, visualOf(id), host)
                                }
                                val feedback = (option["feedback"] as? JsonObject)
                                    ?.get(host.explainLang)
                                    ?.let { (it as? JsonPrimitive)?.content }
                                    .orEmpty()
                                if (showResult && id == state.response && feedback.isNotBlank()) {
                                    EText(
                                        text = feedback,
                                        modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 10.dp),
                                        style = TextStyles.Small,
                                        color = LocalTokens.current.colors.ink2,
                                    )
                                }
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** 截图用的假多选插件：selectCount = 2，未选满时用 pendingCheckCount 报还差几项（与 multi_choice 同语义）。 */
private data class CC6MultiPayload(val options: List<JsonObject>, val selectCount: Int)

private object CC6Multi : StepPlugin<CC6MultiPayload, List<String>> {
    override val type = "xlg_cc6_multi"
    override val answerable = true

    override fun decode(payload: JsonObject): CC6MultiPayload {
        val options = (payload["options"] as? JsonArray)?.map { it.jsonObject }
            ?: throw PayloadException("missing options")
        val selectCount = (payload["selectCount"] as? JsonPrimitive)?.content?.toIntOrNull()
            ?.takeIf { it in 1..options.size }
            ?: throw PayloadException("invalid selectCount")
        return CC6MultiPayload(options, selectCount)
    }

    override fun encodeResponse(response: List<String>) =
        JsonObject(mapOf("answer" to JsonArray(response.map { JsonPrimitive(it) })))

    override fun decodeResponse(json: JsonObject) =
        (json["answer"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content }

    override fun pendingCheckCount(payload: CC6MultiPayload, response: List<String>?): Int? =
        (payload.selectCount - response.orEmpty().size).coerceAtLeast(0)

    @Composable
    override fun Content(payload: CC6MultiPayload, state: StepUiState<List<String>>, host: StepHost) {
        val answer = state.response.orEmpty()
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            payload.options.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { option ->
                        val id = option["id"]?.jsonPrimitive?.content.orEmpty()
                        val visual = if (id in answer) OptionVisual.Selected else OptionVisual.Normal
                        OptionCard(
                            visual = visual,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (state.phase == StepPhase.Answering) {
                                    val next = if (id in answer) answer - id else answer + id
                                    host.onResponse(next)
                                }
                            },
                        ) {
                            Box(
                                Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                TextOption.Render(option, visual, host)
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private object CC6Dictionary : DictionaryRepository {
    override suspend fun lookup(char: String): DictEntry? = null
}

/**
 * XLG-CC-6 截图：提示展开（cc6_hint_expanded）、选项 feedback（cc6_option_feedback）；
 * 以及提示的交互（点一次展开下一条并记 hint_used、考试模式不显示提示）。
 */
@OptIn(ExperimentalTestApi::class)
class CC6ShotTest {
    private val hints = listOf(
        LocalizedText.of("id" to "Bersikap sopan kepada guru."),
        LocalizedText.of("id" to "Gunakan 「老师好」 atau 「您好」."),
    )

    private val payload = buildJsonObject {
        put(
            "options",
            JsonArray(
                listOf(
                    buildJsonObject {
                        put("id", "a")
                        put("render", "text")
                        put("text", "老师好！")
                        put("feedback", buildJsonObject { put("id", "「老师好」adalah sapaan sopan yang paling langsung.") })
                    },
                    buildJsonObject {
                        put("id", "b")
                        put("render", "text")
                        put("text", "再见！")
                        put("feedback", buildJsonObject { put("id", "「再见」diucapkan saat berpamitan.") })
                    },
                ),
            ),
        )
    }

    private fun step(id: String, hints: List<LocalizedText>) = Step(
        id = id,
        type = CC6Choice.type,
        payload = payload,
        scoring = ScoringSpec("exact", buildJsonObject { put("answer", "a") }),
        kind = "reading",
        instruction = LocalizedText.of("id" to "Pilih jawaban yang benar."),
        hints = hints,
    )

    private val multiPayload = buildJsonObject {
        put("selectCount", 2)
        put(
            "options",
            JsonArray(
                listOf(
                    option("he2", "河", "hé"),
                    option("hai", "海", "hǎi"),
                    option("tang", "汤", "tāng"),
                    option("jiu", "酒", "jiǔ"),
                ),
            ),
        )
    }

    private fun multiStep(id: String) = Step(
        id = id,
        type = CC6Multi.type,
        payload = multiPayload,
        scoring = ScoringSpec("set", buildJsonObject { put("answer", JsonArray(listOf(JsonPrimitive("he2"), JsonPrimitive("hai")))) }),
        kind = "reading",
        instruction = LocalizedText.of("id" to "Pilih dua jawaban yang benar."),
    )

    private fun option(id: String, text: String, pinyin: String) = buildJsonObject {
        put("id", id)
        put("render", "text")
        put("text", text)
        put("pinyin", pinyin)
    }

    private class Fixture(val session: LessonSession, val catalog: StepCatalog, val events: RecordingEvents)

    private fun fixture(mode: StepMode = StepMode.Learn, stepHints: List<LocalizedText> = hints): Fixture {
        val events = RecordingEvents()
        val catalog = StepCatalog(listOf(CC6Choice), emptyList(), listOf(TextOption))
        val session = LessonSession(
            lesson = Lesson("ls-xlg-cc6-shot", steps = listOf(step("q1", stepHints))),
            catalog = catalog,
            scoring = ScoringEngine(builtInRules()),
            learning = events,
            clock = FakeClock(),
            scope = CoroutineScope(Dispatchers.Unconfined),
            mode = mode,
        )
        return Fixture(session, catalog, events)
    }

    private fun multiFixture(): Fixture {
        val events = RecordingEvents()
        val catalog = StepCatalog(listOf(CC6Multi), emptyList(), listOf(TextOption))
        val session = LessonSession(
            lesson = Lesson("ls-xlg-cc6-multi", steps = listOf(multiStep("m1"))),
            catalog = catalog,
            scoring = ScoringEngine(builtInRules()),
            learning = events,
            clock = FakeClock(),
            scope = CoroutineScope(Dispatchers.Unconfined),
            mode = StepMode.Learn,
        )
        return Fixture(session, catalog, events)
    }

    private fun ComposeUiTest.showLesson(fixture: Fixture) {
        val host = LessonHost(
            session = fixture.session,
            catalog = fixture.catalog,
            dictionary = CC6Dictionary,
            explainLang = "id",
            motion = MotionLevel.Off,
            audio = FakeAudioPlayer(),
            recorder = FakeRecorder(),
            pinyinDisplay = "all",
        )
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

    private fun capture(name: String, fixture: Fixture, act: ComposeUiTest.() -> Unit) {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            showLesson(fixture)
            waitForIdle()
            act()
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    @Test
    fun hintExpanded() {
        val fixture = fixture()
        capture("cc6_hint_expanded", fixture) {
            onNodeWithTag(LessonHintTags.Button).performClick()
        }
        assertEquals(listOf("hint_used"), fixture.events.events.map { it.kind })
        assertEquals("0", (fixture.events.events.single().extra?.get("index") as JsonPrimitive).content)
    }

    @Test
    fun optionFeedback() {
        val fixture = fixture(stepHints = emptyList())
        capture("cc6_option_feedback", fixture) {
            fixture.session.onResponse("b")
            fixture.session.check()
        }
    }

    @Test
    fun multiLimit() {
        val fixture = multiFixture()
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            showLesson(fixture)
            waitForIdle()
            onNodeWithText("河").performClick()
            waitForIdle()
            // 还剩 1 项没选：引擎根据 pendingCheckCount 显示「还要选 1 项」并禁用「检查」。
            assertEquals(1, fixture.session.state.value.pendingCheckCount)
            assertFalse(fixture.session.state.value.canCheck)
            assertTrue(
                onAllNodesWithText("Pilih 1 lagi", ignoreCase = true).fetchSemanticsNodes().isNotEmpty(),
            )
            onRoot().captureRoboImage("build/outputs/roborazzi/cc6_multi_limit.png")
        }
    }

    @Test
    fun 提示点一次展开下一条并记序号() {
        val fixture = fixture()
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            showLesson(fixture)
            waitForIdle()
            onNodeWithTag(LessonHintTags.Button).performClick()
            waitForIdle()
            assertTrue(
                onAllNodesWithText("Bersikap sopan kepada guru.").fetchSemanticsNodes().isNotEmpty(),
            )
            onNodeWithTag(LessonHintTags.Button).performClick()
            waitForIdle()
            assertTrue(
                onAllNodesWithText("Gunakan 「老师好」 atau 「您好」.").fetchSemanticsNodes().isNotEmpty(),
            )
            // 两条都展开后没有更多提示，按钮收起。
            assertTrue(onAllNodesWithTag(LessonHintTags.Button).fetchSemanticsNodes().isEmpty())
            assertEquals(
                listOf("0", "1"),
                fixture.events.events.filter { it.kind == "hint_used" }
                    .map { (it.extra?.get("index") as JsonPrimitive).content },
            )
        }
    }

    @Test
    fun 考试模式不显示提示() {
        val fixture = fixture(mode = StepMode.Exam)
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            showLesson(fixture)
            waitForIdle()
            assertTrue(
                onAllNodesWithText("Petunjuk").fetchSemanticsNodes().isEmpty(),
            )
        }
    }
}
