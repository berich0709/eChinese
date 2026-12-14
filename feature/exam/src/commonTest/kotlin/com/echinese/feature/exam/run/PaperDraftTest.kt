package com.echinese.feature.exam.run

import androidx.compose.runtime.Composable
import com.echinese.core.data.api.NoEvents
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.ext.Position
import com.echinese.core.model.ext.TimerState
import com.echinese.core.model.play.Group
import com.echinese.core.model.play.Paper
import com.echinese.core.model.play.Section
import com.echinese.core.model.play.Step
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.model.study.PaperResult
import com.echinese.core.platform.fake.FakeClock
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.engine.exam.api.ExamResult
import com.echinese.engine.exam.api.ExamState
import com.echinese.engine.exam.runtime.ExamRuntime
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import com.echinese.feature.exam.prep.fullPrepRepositories
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * RB-5：考试草稿（P0-4）、交卷失败待提交（P0-5）、开考预检（P1-15）。
 * 全部用假时钟 + 内存仓库存取，不联网。
 */
class PaperDraftTest {

    private val paper = Paper(
        id = "mock-rb5",
        subjectId = "hsk",
        title = LocalizedText.of(Langs.ID to "Simulasi RB-5"),
        timing = "paper_total",
        navigation = "free",
        durationSec = 1800,
        sections = listOf(
            Section(
                id = "listening",
                title = LocalizedText.of(Langs.ID to "Mendengar"),
                durationSec = 1800,
                groups = listOf(
                    Group(
                        id = "g1",
                        items = listOf(
                            Step(id = "q1", type = "single_choice"),
                            Step(id = "q2", type = "single_choice"),
                        ),
                    ),
                ),
            ),
        ),
    )

    private val catalog = StepCatalog(listOf(DraftChoice), emptyList(), emptyList())

    private class DraftRuntime(val runtime: ExamRuntime, val clock: FakeClock)

    private fun runtime(): DraftRuntime {
        val platform = fakePlatform()
        val runtime = ExamRuntime(catalog, ScoringEngine(builtInRules()), NoEvents, platform)
        return DraftRuntime(runtime, platform.clock as FakeClock)
    }

    @Test
    fun `P0-4 退出后重进恢复作答与剩余时间`() = runTest {
        val h = runtime()
        val first = h.runtime.open(paper, practice = false, scope = this)
        first.onResponse("q1", "B")
        first.go(Position(0, 0, 1))
        val json = assertNotNull(encodePaperDraft(paper, first.state.value, catalog, h.clock.nowMs()))
        val draft = assertNotNull(decodePaperDraft(json))

        // 模拟退出 10 分钟后重新进入。
        h.clock.now += 10 * 60 * 1000L
        val reentered = h.runtime.open(paper, practice = false, scope = this)
        restorePaperSession(reentered, paper, draft, catalog, h.clock.nowMs())
        reentered.tick()

        val state = reentered.state.value
        assertEquals("B", state.responses["q1"])
        assertEquals(Position(0, 0, 1), state.position)
        assertEquals(1200, state.timer.remaining)
    }

    @Test
    fun `P0-4 超时后重进自动交卷`() = runTest {
        val h = runtime()
        val first = h.runtime.open(paper, practice = false, scope = this)
        val draft = assertNotNull(decodePaperDraft(encodePaperDraft(paper, first.state.value, catalog, h.clock.nowMs())))

        h.clock.now += 1801 * 1000L
        val reentered = h.runtime.open(paper, practice = false, scope = this)
        restorePaperSession(reentered, paper, draft, catalog, h.clock.nowMs())
        reentered.tick()

        assertTrue(reentered.state.value.finished)
        assertNotNull(reentered.result.value)
    }

    @Test
    fun `P1-15 含未注册题型的试卷被拦`() {
        val h = runtime()
        val supported = paper
        assertTrue(h.runtime.preflight(supported).isEmpty())

        val unsupported = paper.copy(
            sections = listOf(
                paper.sections.first().copy(
                    groups = listOf(
                        paper.sections.first().groups.first().copy(
                            items = listOf(
                                Step(id = "q1", type = "single_choice"),
                                Step(id = "q2", type = "not_registered"),
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertEquals(listOf("q2"), h.runtime.preflight(unsupported).map { it.step.id })
    }

    @Test
    fun `P0-5 交卷写库失败会存待提交_备考页补写成功后删除`() = runTest {
        val base = fullPrepRepositories()
        val study = FailingStudyRepository(base.study)
        val repos = base.copy(study = study)
        repos.study.putPaperDraft(paper.id, "old-draft")
        study.failSubmit = true

        val saved = submitPaperResultWithPending(repos, paper, result(), examState(), catalog)

        assertFalse(saved)
        assertNull(repos.study.paperDraft(paper.id), "交卷后草稿删除")
        val pending = assertNotNull(decodePendingPaperResult(repos.study.pendingPaperResults().getValue(paper.id)))
        assertEquals(paper.id, pending.paperId)
        assertEquals(1, pending.attempts.size)

        study.failSubmit = false
        assertEquals(1, syncPendingPaperResults(repos))

        assertEquals(2, study.submitCalls)
        assertTrue(repos.study.pendingPaperResults().isEmpty(), "补写成功后删除待提交")
    }

    @Test
    fun `P0-4 练习模式交卷不删考试草稿`() = runTest {
        val base = fullPrepRepositories()
        val study = FailingStudyRepository(base.study)
        val repos = base.copy(study = study)
        repos.study.putPaperDraft(paper.id, "exam-draft")

        val saved = submitPaperResultWithPending(
            repos,
            paper,
            result(),
            examState(practice = true),
            catalog,
        )

        assertTrue(saved)
        assertEquals("exam-draft", repos.study.paperDraft(paper.id))
        assertTrue(repos.study.pendingPaperResults().isEmpty())
    }

    private fun examState(practice: Boolean = false): ExamState = ExamState(
        paperId = paper.id,
        practice = practice,
        position = Position(0, 0, 0),
        responses = mapOf("q1" to "B"),
        timer = TimerState(remainingSec = mapOf("paper" to 1200), activeKey = "paper"),
        finished = true,
        startedAtMs = 1_000,
        finishedAtMs = 61_000,
    )

    private fun result(): ExamResult = ExamResult(
        paperId = paper.id,
        total = 1,
        totalMax = 2,
        passed = null,
        sections = emptyList(),
        items = mapOf("q1" to ScoreResult.Graded(score = 1.0, max = 1.0)),
        pendingItemIds = emptyList(),
        durationSec = 60,
    )
}

/** 只用来验证草稿 / 交卷编码的最小题型插件。 */
private object DraftChoice : StepPlugin<Unit, String> {
    override val type = "single_choice"
    override val answerable = true

    override fun decode(payload: JsonObject) = Unit

    override fun encodeResponse(response: String): JsonObject = buildJsonObject { put("choice", response) }

    override fun decodeResponse(json: JsonObject): String = json["choice"]?.jsonPrimitive?.content.orEmpty()

    @Composable
    override fun Content(payload: Unit, state: StepUiState<String>, host: StepHost) = Unit
}

/** 可控制交卷失败的仓库：其余读写转给完整假仓库，草稿 / 待提交用内存表。 */
private class FailingStudyRepository(private val delegate: StudyRepository) : StudyRepository by delegate {
    var failSubmit = false
    var submitCalls = 0
    private val drafts = mutableMapOf<String, String>()
    private val pending = mutableMapOf<String, String>()

    override suspend fun submitPaper(
        paperId: String,
        attempts: List<com.echinese.core.model.study.Attempt>,
        startedAt: Long,
        finishedAt: Long,
    ): PaperResult {
        submitCalls++
        if (failSubmit) error("offline")
        return delegate.submitPaper(paperId, attempts, startedAt, finishedAt)
    }

    override suspend fun paperDraft(paperId: String): String? = drafts[paperId]

    override suspend fun putPaperDraft(paperId: String, json: String?) {
        if (json == null) drafts.remove(paperId) else drafts[paperId] = json
    }

    override suspend fun pendingPaperResults(): Map<String, String> = pending.toMap()

    override suspend fun putPendingPaperResult(paperId: String, json: String?) {
        if (json == null) pending.remove(paperId) else pending[paperId] = json
    }
}
