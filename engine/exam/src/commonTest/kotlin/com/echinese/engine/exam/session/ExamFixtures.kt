package com.echinese.engine.exam.session

import androidx.compose.runtime.Composable
import com.echinese.core.data.api.LearningEvents
import com.echinese.core.data.mock.SAMPLE_PAPER_ID
import com.echinese.core.data.mock.samplePaper
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.Registry
import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.play.Step
import com.echinese.core.model.play.Group
import com.echinese.core.model.play.Paper
import com.echinese.core.model.play.PaperScoring
import com.echinese.core.model.play.Section
import com.echinese.core.model.ext.NavigationPolicy
import com.echinese.core.model.ext.TimingPolicy
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.platform.fake.FakeClock
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 假插件：不关心具体题型，payload 直接忽略，作答已经是规则认识的 JSON。
 * 考试引擎不依赖具体题型，单测里只要能把作答原样交给判分规则即可。
 */
internal class FakeExamPlugin(override val type: String) : StepPlugin<Unit, JsonObject> {
    override val answerable = true
    override fun decode(payload: JsonObject) = Unit
    override fun encodeResponse(response: JsonObject) = response
    override fun decodeResponse(json: JsonObject) = json
    @Composable override fun Content(payload: Unit, state: StepUiState<JsonObject>, host: StepHost) {}
}

internal val EXAM_STEP_TYPES = listOf("single_choice", "reorder", "free_writing", "set_choice", "fill_blank")

internal fun examCatalog(): StepCatalog =
    StepCatalog(EXAM_STEP_TYPES.map { FakeExamPlugin(it) }, emptyList(), emptyList())

internal fun testStep(
    id: String,
    type: String = "single_choice",
    scoring: ScoringSpec? = null,
): Step = Step(id = id, type = type, scoring = scoring)

internal fun exactStep(id: String, answer: String): Step =
    testStep(id, scoring = ScoringSpec("exact", JsonObject(mapOf("answer" to JsonPrimitive(answer)))))

/** 多空填空：answers 每个元素是一个空的可接受答案；max 可选，用来覆盖默认的空数满分。 */
internal fun perBlankStep(id: String, blanks: Int, max: Double? = null): Step {
    val answers = JsonArray(List(blanks) { index -> JsonArray(listOf(JsonPrimitive("blank-$index"))) })
    val spec = buildMap {
        put("answers", answers)
        if (max != null) put("max", JsonPrimitive(max))
    }
    return testStep(id, type = "fill_blank", scoring = ScoringSpec("per_blank", JsonObject(spec)))
}

internal fun testGroup(id: String, items: List<Step>, audioPlays: Int? = null): Group =
    Group(id = id, audioPlays = audioPlays, items = items)

internal fun testSection(id: String, durationSec: Int? = null, groups: List<Group>): Section =
    Section(id = id, title = LocalizedText.Empty, durationSec = durationSec, groups = groups)

internal fun testPaper(
    id: String = "p-test",
    timing: String = "untimed",
    navigation: String = "free",
    durationSec: Int? = null,
    sections: List<Section> = emptyList(),
    scoring: PaperScoring = PaperScoring(totalMax = sections.size),
): Paper = Paper(
    id = id,
    subjectId = "hsk",
    title = LocalizedText.Empty,
    timing = timing,
    navigation = navigation,
    durationSec = durationSec,
    sections = sections,
    scoring = scoring,
)

internal fun answer(value: String): JsonObject = JsonObject(mapOf("answer" to JsonPrimitive(value)))

internal suspend fun examplePaper(): Paper = samplePaper(SAMPLE_PAPER_ID)

/** 测试内的事件出口：引擎只在作答 / 交卷时记录事件，断言用。 */
internal class RecordingEvents : LearningEvents {
    val events = mutableListOf<LearningEvent>()

    override suspend fun record(event: LearningEvent) {
        events += event
    }
}

/** 一套测试夹具：会话 + 可断言的假事件出口 / 可拨动的时钟。 */
internal class ExamHarness(
    val session: DefaultExamSession,
    val learning: RecordingEvents,
    val clock: FakeClock,
)

internal fun CoroutineScope.harness(
    paper: Paper,
    practice: Boolean = false,
    timing: List<TimingPolicy> = com.echinese.engine.exam.timing.builtInTiming(),
    navigation: List<NavigationPolicy> = com.echinese.engine.exam.navigation.builtInNavigation(),
): ExamHarness {
    val learning = RecordingEvents()
    val clock = FakeClock()
    val session = DefaultExamSession(
        paper = paper,
        practice = practice,
        catalog = examCatalog(),
        scoring = ScoringEngine(builtInRules()),
        timing = Registry(timing),
        navigation = Registry(navigation),
        learning = learning,
        clock = clock,
        scope = this,
    )
    return ExamHarness(session, learning, clock)
}
