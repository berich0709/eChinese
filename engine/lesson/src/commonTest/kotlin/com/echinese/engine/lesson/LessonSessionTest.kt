package com.echinese.engine.lesson

import androidx.compose.runtime.Composable
import com.echinese.core.data.api.SpeechRepository
import com.echinese.core.data.mock.MockSpeechRepository
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.ParseIssues
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.play.Step
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.model.score.ScoreUpdate
import com.echinese.core.platform.fake.FakeClock
import com.echinese.engine.scoring.api.PendingScoreService
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepUiState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 假插件：作答是选项 id，编码成 {"answer": id}。 */
private object FakeChoice : StepPlugin<Unit, String> {
    override val type = "single_choice"
    override val answerable = true
    override fun decode(payload: JsonObject) = Unit
    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject) = (json["answer"] as JsonPrimitive).content
    @Composable override fun Content(payload: Unit, state: StepUiState<String>, host: StepHost) {}
}

private object FakeCard : StepPlugin<Unit, Unit> {
    override val type = "word_card"
    override val answerable = false
    override fun decode(payload: JsonObject) = Unit
    override fun encodeResponse(response: Unit) = JsonObject(emptyMap())
    override fun decodeResponse(json: JsonObject) = Unit
    @Composable override fun Content(payload: Unit, state: StepUiState<Unit>, host: StepHost) {}
}

/** 假多选插件：payload 是 selectCount（0 表示不限选），作答是选中的 id 列表；用来验证 pendingCheckCount。 */
private object FakeMulti : StepPlugin<Int, List<String>> {
    override val type = "multi_choice"
    override val answerable = true
    override fun decode(payload: JsonObject) =
        (payload["selectCount"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0
    override fun encodeResponse(response: List<String>) =
        JsonObject(mapOf("answer" to JsonArray(response.map { JsonPrimitive(it) })))
    override fun decodeResponse(json: JsonObject) =
        (json["answer"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content }
    override fun pendingCheckCount(payload: Int, response: List<String>?): Int? =
        payload.takeIf { it > 0 }?.let { (it - response.orEmpty().size).coerceAtLeast(0) }
    @Composable override fun Content(payload: Int, state: StepUiState<List<String>>, host: StepHost) {}
}

/** 记录提交的待出分服务；测试用 [backfill] 手动回填工单。 */
private class FakePendingScores : PendingScoreService {
    // 发一条回填后关闭：会话里的订阅协程随之结束，测试不会留下长期挂起的子协程。
    private val updatesChannel = Channel<ScoreUpdate>(Channel.BUFFERED)
    override val updates: Flow<ScoreUpdate> = updatesChannel.receiveAsFlow()
    val submitted = mutableListOf<ScoreResult.Pending>()

    override fun submit(pending: ScoreResult.Pending, spec: JsonObject, response: JsonObject) {
        submitted += pending
    }

    suspend fun backfill(ticket: String, result: ScoreResult = ScoreResult.Graded(score = 1.0)) {
        updatesChannel.send(ScoreUpdate(ticket, result))
        updatesChannel.close()
    }
}

class LessonSessionTest {
    private fun q(id: String, answer: String = "b", skippable: String? = null) = Step(
        id = id, type = "single_choice", skippable = skippable,
        scoring = ScoringSpec("exact", JsonObject(mapOf("answer" to JsonPrimitive(answer)))),
    )

    private fun multi(id: String, selectCount: Int) = Step(
        id = id,
        type = "multi_choice",
        payload = JsonObject(mapOf("selectCount" to JsonPrimitive(selectCount))),
        scoring = ScoringSpec(
            "set",
            JsonObject(
                mapOf(
                    "answer" to JsonArray(listOf(JsonPrimitive("a"), JsonPrimitive("b"))),
                    "mode" to JsonPrimitive("all_or_nothing"),
                ),
            ),
        ),
    )

    private val catalog = StepCatalog(listOf(FakeChoice, FakeCard, FakeMulti), emptyList(), emptyList())
    private val learning = RecordingEvents()

    private fun TestScope.session(
        vararg steps: Step,
        lessonId: String = "ls-1",
        mode: StepMode = StepMode.Learn,
        progressBefore: Int = 0,
        retry: Boolean = false,
        pending: PendingScoreService? = null,
        speech: SpeechRepository? = null,
        isPlacement: Boolean = false,
    ) = LessonSession(
        Lesson(lessonId, steps = steps.toList()),
        catalog,
        ScoringEngine(builtInRules()),
        learning,
        FakeClock(),
        this,
        mode = mode,
        progressBefore = progressBefore,
        retry = retry,
        pending = pending,
        speech = speech,
        isPlacement = isPlacement,
    )

    @Test fun 没有作答不能检查() = runTest {
        val s = session(q("1"))
        assertFalse(s.state.value.canCheck)
        assertNull(s.state.value.pendingCheckCount)
        s.check()
        assertEquals(StepPhase.Answering, s.state.value.phase)
    }

    @Test fun 未选满多选不能检查_选满后可以检查() = runTest {
        val s = session(multi("m1", selectCount = 2))
        // 还没选：还差 2 项，没有作答，不能检查。
        assertEquals(2, s.state.value.pendingCheckCount)
        assertFalse(s.state.value.canCheck)
        // 只选 1 项：已上报部分作答，但 pendingCheckCount > 0，仍然不能检查。
        s.onResponse(listOf("a"))
        assertEquals(1, s.state.value.pendingCheckCount)
        assertFalse(s.state.value.canCheck)
        s.check()
        assertEquals(StepPhase.Answering, s.state.value.phase)
        // 选满：pendingCheckCount = 0，可以检查并判分。
        s.onResponse(listOf("a", "b"))
        assertEquals(0, s.state.value.pendingCheckCount)
        assertTrue(s.state.value.canCheck)
        s.check()
        assertEquals(StepPhase.Checked, s.state.value.phase)
        assertTrue((s.state.value.result as? ScoreResult.Graded)?.correct == true)
    }

    @Test fun 不限选的多选保持原行为_有作答即可检查() = runTest {
        val s = session(multi("m2", selectCount = 0))
        assertNull(s.state.value.pendingCheckCount)
        s.onResponse(listOf("a"))
        assertNull(s.state.value.pendingCheckCount)
        assertTrue(s.state.value.canCheck)
    }

    @Test fun 答对答错计分连对XP与错题() = runTest {
        val s = session(q("1"), q("2"), q("3"), q("4"))
        repeat(3) { s.onResponse("b"); s.check(); s.next() }
        assertEquals(3, s.state.value.combo)
        assertEquals(30, s.state.value.xp)
        s.onResponse("a"); s.check()
        assertEquals(0, s.state.value.combo)
        assertEquals(listOf("4"), s.state.value.wrongStepIds)
        s.next()
        assertTrue(s.state.value.finished)
        assertEquals(2, s.state.value.stars)
        assertEquals(listOf("4"), s.retryLesson().steps.map { it.id })
    }

    @Test fun 连对与XP按题逐步累计() = runTest {
        val s = session(q("1"), q("2"), q("3"))
        s.onResponse("b"); s.check()
        assertEquals(1, s.state.value.combo)
        assertEquals(10, s.state.value.xp)
        s.next()
        s.onResponse("b"); s.check()
        assertEquals(2, s.state.value.combo)
        assertEquals(20, s.state.value.xp)
        s.next()
        s.onResponse("b"); s.check()
        assertEquals(3, s.state.value.combo)
        assertEquals(30, s.state.value.xp)
    }

    @Test fun 跳过同类题不计分() = runTest {
        val s = session(q("1", skippable = "listening"), q("2"), q("3", skippable = "listening"), q("4"))
        s.skipCategory("listening")
        assertEquals("2", s.state.value.step?.id)
        s.onResponse("b"); s.check(); s.next()
        assertEquals("4", s.state.value.step?.id, "第 3 题也是听力，应被跳过")
        assertEquals(0, s.state.value.wrongStepIds.size)
    }

    @Test fun 跳过会记录skip事件且不计入作答() = runTest {
        val s = session(q("1", skippable = "listening"), q("2"))
        s.skipCategory("listening")
        advanceUntilIdle()
        val event = learning.events.single { it.kind == "skip" }
        assertEquals("1", event.itemId)
        assertEquals(JsonPrimitive("listening"), event.extra?.get("category"))
        assertEquals(0, s.state.value.answered)
        assertEquals(0, s.state.value.correct)
        assertEquals(0, s.state.value.xp)
    }

    @Test fun 复习模式发连对但不发XP() = runTest {
        val s = session(q("1"), mode = StepMode.Review)
        s.onResponse("b"); s.check()
        assertEquals(1, s.state.value.combo)
        assertEquals(0, s.state.value.xp)
        assertEquals(1, s.state.value.correct)
    }

    @Test fun 重做模式连对不增加() = runTest {
        // 宿主用复习模式 + retry=true 播放重做课（mode 本身仍会计连对，重做的连对要靠 retry 关掉）。
        val s = session(q("1"), q("2"), q("3"), mode = StepMode.Review, retry = true)
        repeat(3) { s.onResponse("b"); s.check(); s.next() }
        // 设计（09 第四节）：重做不加 XP、不计连对，连对 3 题后仍不显示「N 连对」。
        assertEquals(0, s.state.value.combo)
        assertEquals(0, s.state.value.xp)
        assertEquals(3, s.state.value.correct)
    }

    @Test fun 重做进度条分母加上首轮步数() = runTest {
        // 首轮整课 10 步 + 重做 3 题：起点 10/13，检查一题后 11/13，而不是 0/3 → 1/3。
        val s = session(q("1"), q("2"), q("3"), progressBefore = 10)
        assertEquals(10, s.state.value.progressBefore)
        assertEquals(10f / 13f, s.state.value.progress, 0.0001f)

        s.onResponse("b"); s.check()
        assertEquals(11f / 13f, s.state.value.progress, 0.0001f)
    }

    @Test fun 待出分不计对错不发XP() = runTest {
        val s = session(Step("p1", "single_choice", scoring = ScoringSpec("remote")))
        s.onResponse("b"); s.check()
        assertIs<ScoreResult.Pending>(s.state.value.result)
        assertEquals(StepPhase.Checked, s.state.value.phase)
        assertEquals(0, s.state.value.answered)
        assertEquals(0, s.state.value.correct)
        assertEquals(0, s.state.value.combo)
        assertEquals(0, s.state.value.xp)
    }

    @Test fun 展示类步骤直接继续() = runTest {
        val s = session(Step("w", "word_card"), q("1"))
        assertFalse(s.state.value.answerable)
        s.next()
        assertEquals("1", s.state.value.step?.id)
    }

    @Test fun 不支持的步骤可以继续() = runTest {
        val s = session(Step("x", "future_type"), q("1"))
        assertIs<Resolution.Unsupported>(s.state.value.resolution)
        s.next()
        assertEquals("1", s.state.value.step?.id)
    }

    @Test fun 作答事件写入学习仓库() = runTest {
        val s = session(q("1"))
        s.onResponse("b"); s.check(); s.next()
        advanceUntilIdle()
        assertEquals(listOf("answer", "complete"), learning.events.map { it.kind })
        assertEquals(JsonObject(mapOf("answer" to JsonPrimitive("b"))), learning.events.first().response)
    }

    @Test fun 展开提示记hint_used事件带序号() = runTest {
        val s = session(q("1"))
        s.hintUsed(1)
        advanceUntilIdle()
        val event = learning.events.single { it.kind == LessonSession.EVENT_HINT_USED }
        assertEquals("1", event.itemId)
        assertEquals(JsonPrimitive("1"), event.extra?.get(LessonSession.EXTRA_INDEX))
    }

    @Test fun Preview模式不记hint_used事件() = runTest {
        val s = session(q("1"), mode = StepMode.Preview)
        s.hintUsed(0)
        advanceUntilIdle()
        assertTrue(learning.events.isEmpty())
    }

    @Test fun 跟读申诉用待出分票据落库并记事件() = runTest {
        val speech = MockSpeechRepository()
        val pending = FakePendingScores()
        val s = session(
            Step("p1", "single_choice", scoring = ScoringSpec("remote")),
            pending = pending,
            speech = speech,
        )
        s.onResponse("b"); s.check()
        val ticket = assertNotNull(assertIs<ScoreResult.Pending>(s.state.value.result).ticket)
        assertEquals(ticket, pending.submitted.single().ticket)

        // Mock 评分回填后仍停在这一题：申诉要能被认到（评测 id 用待出分票据兜底）。
        pending.backfill(ticket)
        advanceUntilIdle()
        assertIs<ScoreResult.Graded>(s.state.value.result)

        s.event("appeal", mapOf("index" to "3"))
        advanceUntilIdle()

        assertEquals(listOf(MockSpeechRepository.Appeal(ticket, listOf(3))), speech.appeals)
        val appeal = learning.events.single { it.kind == "appeal" }
        assertEquals(JsonPrimitive("3"), appeal.extra?.get("index"))
    }

    @Test fun 跟读申诉优先用事件里的评测id() = runTest {
        val speech = MockSpeechRepository()
        val s = session(q("1"), speech = speech)
        s.event("appeal", mapOf("assessmentId" to "mock-speech-1f", "index" to "0"))
        advanceUntilIdle()
        assertEquals(listOf(MockSpeechRepository.Appeal("mock-speech-1f", listOf(0))), speech.appeals)
    }

    @Test fun Preview模式不上报申诉也不记事件() = runTest {
        val speech = MockSpeechRepository()
        val s = session(
            Step("p1", "single_choice", scoring = ScoringSpec("remote")),
            mode = StepMode.Preview,
            speech = speech,
        )
        s.onResponse("b"); s.check()
        s.event("appeal", mapOf("index" to "3"))
        advanceUntilIdle()
        assertTrue(speech.appeals.isEmpty())
        assertTrue(learning.events.isEmpty())
    }

    @Test fun 换题后票据清空申诉不落库() = runTest {
        val speech = MockSpeechRepository()
        val pending = FakePendingScores()
        val s = session(
            Step("p1", "single_choice", scoring = ScoringSpec("remote")),
            q("2"),
            pending = pending,
            speech = speech,
        )
        s.onResponse("b"); s.check()
        val ticket = assertNotNull(assertIs<ScoreResult.Pending>(s.state.value.result).ticket)
        pending.backfill(ticket)
        advanceUntilIdle()
        assertIs<ScoreResult.Graded>(s.state.value.result)

        s.next()
        assertEquals("2", s.state.value.step?.id)
        s.event("appeal", mapOf("index" to "3"))
        advanceUntilIdle()

        assertTrue(speech.appeals.isEmpty())
        assertEquals("appeal", learning.events.single { it.kind == "appeal" }.kind)
    }

    @Test fun 作答后记录逐题答案() = runTest {
        val s = session(q("1"), q("2"))
        s.onResponse("b"); s.check()
        val first = s.state.value.answers.single()
        assertEquals("1", first.stepId)
        assertEquals(JsonObject(mapOf("answer" to JsonPrimitive("b"))), first.response)
        assertTrue(assertIs<ScoreResult.Graded>(first.result).correct)
        assertFalse(first.skipped)

        s.next()
        s.onResponse("a"); s.check()
        assertEquals(listOf("1", "2"), s.state.value.answers.map { it.stepId })
        assertFalse(assertIs<ScoreResult.Graded>(s.state.value.answers.last().result).correct)
    }

    @Test fun 跳过同类题把当前题记为skipped() = runTest {
        val s = session(q("1", skippable = "listening"), q("2"))
        s.skipCategory("listening")
        val skipped = s.state.value.answers.single()
        assertEquals("1", skipped.stepId)
        assertTrue(skipped.skipped)
        assertEquals(null, skipped.response)
        assertEquals(null, skipped.result)
        // 后面同属听力的题会被整类跳过，没有逐题记录；答题纸会把它算未作答。
        assertEquals("2", s.state.value.step?.id)
    }

    @Test fun `P1-16 空步骤进入空态不崩溃并上报一次解析问题`() = runTest {
        ParseIssues.drain()
        val s = session()
        val empty = s.state.value
        assertTrue(empty.empty)
        assertNull(empty.resolution)
        assertNull(empty.step)
        assertEquals(0, empty.total)
        val issues = ParseIssues.drain()
        assertEquals(1, issues.size)
        assertTrue(issues.single().contains("ls-1"))

        // 空态下的入口都不崩溃，也不写学习事件 / 答案。
        s.onResponse("b")
        s.check()
        s.next()
        s.skipCategory("listening")
        s.event("lookup")
        advanceUntilIdle()
        assertTrue(s.state.value.empty)
        assertTrue(learning.events.isEmpty())
    }

    @Test fun 三种语言的文案键完整() {
        assertEquals(emptyList(), LessonStrings.problems())
        assertEquals("Belum tahu", LessonStrings.id["lesson.dont_know"])
        assertEquals("I don't know", LessonStrings.en["lesson.dont_know"])
        assertEquals("还不认识", LessonStrings.zh["lesson.dont_know"])
    }

    @Test fun `REQ-014 定级会话点还不认识直接判错推进且不进错题重做不弹连对`() = runTest {
        val playId = PlayIds.items("placement:quick-hsk3", listOf("1", "2"))
        val s = session(q("1"), q("2"), lessonId = playId)
        assertTrue(s.state.value.isPlacement, "placement: 前缀自动识别为定级会话")

        // 第 1 题点「还不认识」：直接推进到第 2 题，不进 Checked 态、不进 wrongStepIds、combo 为 0。
        s.dontKnow()
        advanceUntilIdle()
        val afterFirst = s.state.value
        assertEquals("2", afterFirst.step?.id)
        assertEquals(StepPhase.Answering, afterFirst.phase)
        assertEquals(1, afterFirst.answered)
        assertEquals(0, afterFirst.correct)
        assertEquals(0, afterFirst.combo)
        assertEquals(0, afterFirst.xpGain)
        assertEquals(listOf("1"), afterFirst.unknownStepIds)
        assertTrue(afterFirst.wrongStepIds.isEmpty(), "还不认识不污染课末错题重做队列")
        assertTrue(s.retryLesson().steps.isEmpty())

        // 第 2 题继续点「还不认识」：会话结束，两题全部记在 unknownStepIds，仍不污染 wrongStepIds。
        s.dontKnow()
        advanceUntilIdle()
        val end = s.state.value
        assertTrue(end.finished)
        assertEquals(2, end.answered)
        assertEquals(0, end.correct)
        assertEquals(0, end.combo)
        assertEquals(listOf("1", "2"), end.unknownStepIds)
        assertTrue(end.wrongStepIds.isEmpty())
        assertEquals(
            listOf(LessonSession.EVENT_DONT_KNOW, LessonSession.EVENT_DONT_KNOW),
            learning.events.filter { it.kind != "complete" }.map { it.kind },
        )
    }

    @Test fun `REQ-014 普通课程与复习模式不开启定级且dontKnow无效`() = runTest {
        val normal = session(q("1"), q("2"))
        assertFalse(normal.state.value.isPlacement)
        normal.dontKnow()
        advanceUntilIdle()
        assertEquals("1", normal.state.value.step?.id)
        assertEquals(0, normal.state.value.answered)
        assertTrue(learning.events.isEmpty())

        val review = session(q("1"), q("2"), mode = StepMode.Review)
        assertFalse(review.state.value.isPlacement)
        review.dontKnow()
        advanceUntilIdle()
        assertEquals("1", review.state.value.step?.id)
    }

    @Test fun `REQ-015 同毫秒连续事件id带递增序号不碰撞`() = runTest {
        val s = session(q("1"), q("2"))
        // FakeClock 不推进：连续多次事件落在同一毫秒。
        s.event("lookup", mapOf("char" to "你"))
        s.event("lookup", mapOf("char" to "好"))
        s.hintUsed(0)
        s.hintUsed(1)
        advanceUntilIdle()

        val ids = learning.events.map { it.id }
        assertEquals(4, ids.size)
        assertEquals(4, ids.distinct().size, "同毫秒内事件 id 必须唯一：$ids")
    }
}
