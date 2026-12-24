package com.echinese.core.data.study

import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.score.Grader
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.model.study.AttemptSource
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.study.TodayKind
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 引擎学习事件 → 学习记录：作答写成 Attempt、complete 结算环节、add_word 写收藏。
 * 用 MemoryStudyStore + 假课程大纲，验证写进 attempt 表的字段和 [LocalStudyRepository] 的课进度。
 */
class AttemptRecorderTest {

    private val t = 1_000_000_000_000L
    private val courseId = "course-hsk3"

    private fun study(clock: FakeClock = FakeClock(t), store: StudyStore = MemoryStudyStore()): LocalStudyRepository =
        LocalStudyRepository(
            store,
            FakeCourses(mapOf(courseId to testOutline(courseId, listOf("L-3-04", "L-3-05")))),
            testSyllabus(),
            clock,
            TimeZone.UTC,
        )

    private fun graded(correct: Boolean): ScoreResult.Graded =
        if (correct) ScoreResult.Graded(score = 1.0, max = 1.0) else ScoreResult.Graded(score = 0.0, max = 1.0)

    private fun event(
        id: String,
        kind: String,
        playId: String,
        atMs: Long,
        knowledge: List<String> = listOf("W-1"),
        itemId: String = "item-$id",
        result: ScoreResult? = null,
        response: JsonObject? = null,
        extra: Map<String, String> = emptyMap(),
    ): LearningEvent = LearningEvent(
        id = id,
        atMs = atMs,
        kind = kind,
        context = EventContext(source = "lesson", id = playId, courseId = courseId),
        itemId = itemId,
        itemVersion = 1,
        response = response,
        result = result,
        durationMs = 1_000,
        knowledge = knowledge,
        extra = if (extra.isEmpty()) null else JsonObject(extra.mapValues { JsonPrimitive(it.value) }),
    )

    @Test
    fun answer转成lesson作答_带环节和判分结果() = runTest {
        val store = MemoryStudyStore()
        val recorder = AttemptRecorder(study(store = store), FakeClock(t))

        recorder.record(
            event(
                id = "e1",
                kind = "answer",
                playId = PlayIds.lesson("L-3-04", SectionKind.WORDS),
                atMs = t,
                knowledge = listOf("W-1", "G-1"),
                result = graded(correct = true),
                extra = mapOf("section" to SectionKind.WORDS, "tag" to "retry"),
            ),
        )

        val attempt = store.all().single()
        assertEquals("e1", attempt.id)
        assertEquals(t, attempt.atMs)
        assertEquals("item-e1", attempt.itemId)
        assertEquals(1, attempt.itemVersion)
        assertEquals(listOf("W-1", "G-1"), attempt.pointIds)
        assertEquals(true, attempt.correct)
        assertEquals(1.0, attempt.score)
        assertEquals(1_000L, attempt.durationMs)
        assertEquals(AttemptSource.LESSON, attempt.context.source)
        assertEquals("L-3-04", attempt.context.id)
        assertEquals(courseId, attempt.context.courseId)
        assertEquals(SectionKind.WORDS, attempt.context.sectionKind)
        assertEquals("retry", attempt.context.tag)
    }

    @Test
    fun 部分正确算答错_pending不出分() = runTest {
        val store = MemoryStudyStore()
        val recorder = AttemptRecorder(study(store = store), FakeClock(t))

        recorder.record(
            event("partial", "answer", PlayIds.lesson("L-3-04"), t, result = ScoreResult.Graded(score = 0.5, max = 1.0)),
        )
        recorder.record(
            event("pending", "answer", PlayIds.lesson("L-3-04"), t + 1, result = ScoreResult.Pending(Grader.Remote)),
        )

        val attempts = store.all()
        assertEquals(false, attempts[0].correct)
        assertEquals(0.5, attempts[0].score)
        assertNull(attempts[1].correct)
        assertNull(attempts[1].score)
    }

    @Test
    fun skip转成correct为空并记跳过类别() = runTest {
        val store = MemoryStudyStore()
        val recorder = AttemptRecorder(study(store = store), FakeClock(t))

        recorder.record(
            event(
                id = "skip",
                kind = "skip",
                playId = PlayIds.lesson("L-3-04", SectionKind.WORDS),
                atMs = t,
                extra = mapOf("section" to SectionKind.WORDS, "category" to "listening"),
            ),
        )

        val attempt = store.all().single()
        assertNull(attempt.correct)
        assertEquals(JsonObject(mapOf("skipped" to JsonPrimitive("listening"))), attempt.response)
    }

    @Test
    fun today和items分别记today与drill_placement前缀记placement() = runTest {
        val store = MemoryStudyStore()
        val recorder = AttemptRecorder(study(store = store), FakeClock(t))

        recorder.record(event("today", "answer", PlayIds.today("2026-11-21"), t, result = graded(true)))
        recorder.record(event("drill", "answer", PlayIds.items("weak", listOf("I-1", "I-2")), t + 1, result = graded(true)))
        recorder.record(event("placement", "answer", PlayIds.items("placement:quick-hsk3", listOf("I-9")), t + 2, result = graded(true)))

        val attempts = store.all()
        assertEquals(AttemptSource.TODAY, attempts[0].context.source)
        assertEquals("2026-11-21", attempts[0].context.id)
        assertEquals(AttemptSource.DRILL, attempts[1].context.source)
        assertEquals("weak", attempts[1].context.id)
        assertEquals(AttemptSource.PLACEMENT, attempts[2].context.source)
    }

    @Test
    fun 非播放id不写attempt() = runTest {
        val store = MemoryStudyStore()
        val recorder = AttemptRecorder(study(store = store), FakeClock(t))

        recorder.record(event("old", "answer", "lesson-1", t, result = graded(true)))

        assertTrue(store.all().isEmpty())
    }

    @Test
    fun add_word写成收藏_查词事件只丢弃() = runTest {
        val store = MemoryStudyStore()
        val repo = study(store = store)
        val recorder = AttemptRecorder(repo, FakeClock(t))

        recorder.record(event("w1", "add_word", PlayIds.lesson("L-3-04"), t, knowledge = listOf("W-1")))
        recorder.record(event("lookup", "lookup", PlayIds.lesson("L-3-04"), t + 1, knowledge = emptyList()))

        assertEquals(setOf("W-1"), repo.favorites().first())
        assertTrue(store.all().isEmpty(), "非作答事件不写 Attempt")
    }

    @Test
    fun add_word优先收藏事件里被查字的考点id() = runTest {
        val store = MemoryStudyStore()
        val repo = study(store = store)
        val recorder = AttemptRecorder(repo, FakeClock(t))

        // 步骤本身可能挂着别的考点；查词面板把被查字的 pointId 放在 extra 里。
        recorder.record(
            event(
                id = "w2",
                kind = "add_word",
                playId = PlayIds.lesson("L-3-04"),
                atMs = t,
                knowledge = listOf("W-步骤考点"),
                extra = mapOf("pointId" to "W-茶"),
            ),
        )

        assertEquals(setOf("W-茶"), repo.favorites().first())
        assertTrue(store.all().isEmpty(), "非作答事件不写 Attempt")
    }

    @Test
    fun 今天播放完成时记新内容段的环节完成() = runTest {
        val clock = FakeClock(t)
        val repo = study(clock = clock)
        repo.setGoal(Goal(level = 3))
        val recorder = AttemptRecorder(repo, clock)
        val date = "2001-09-09"
        val part = repo.today(date).parts.single { it.kind == TodayKind.LESSON_SECTION }
        val section = part.sectionKind!!
        val playId = PlayIds.today(date)

        // 复习题不带环节，不影响课进度；新内容段的题带环节。
        recorder.record(event("r1", "answer", playId, t, result = graded(false)))
        recorder.record(event("s1", "answer", playId, t + 1, result = graded(true), extra = mapOf("section" to section)))
        recorder.record(event("done", "complete", playId, t + 2))

        val progress = repo.lessonProgress(courseId).first().single { it.lessonId == part.lessonId }
        assertEquals(listOf(section), progress.sectionsDone)
        // 第二天的计划往后排到下一个环节。
        assertTrue(repo.today(date).parts.none { it.kind == TodayKind.LESSON_SECTION && it.sectionKind == section && it.lessonId == part.lessonId })
    }

    @Test
    fun complete按环节首轮正确率结算_retry不进分母() = runTest {
        val store = MemoryStudyStore()
        val clock = FakeClock(t)
        val repo = study(clock = clock, store = store)
        val recorder = AttemptRecorder(repo, clock)
        val playId = PlayIds.lesson("L-3-04")

        // 课文：展示类步骤（view）→ 环节涉及，但没有正确率。
        recorder.record(
            event("v1", "view", playId, t, knowledge = listOf("T-1"), extra = mapOf("section" to SectionKind.DIALOGUE)),
        )
        // 小测：首轮一对一错（50%）+ 重做答对（retry 不计入）。
        recorder.record(event("q1", "answer", playId, t + 1, result = graded(true), extra = mapOf("section" to SectionKind.QUIZ)))
        recorder.record(event("q2", "answer", playId, t + 2, result = graded(false), extra = mapOf("section" to SectionKind.QUIZ)))
        recorder.record(
            event(
                "q3",
                "answer",
                playId,
                t + 3,
                result = graded(true),
                extra = mapOf("section" to SectionKind.QUIZ, "tag" to "retry"),
            ),
        )
        // 语法：一题答对。
        recorder.record(event("g1", "answer", playId, t + 4, result = graded(true), extra = mapOf("section" to SectionKind.GRAMMAR)))
        // 完成事件本身不写作答。
        recorder.record(event("done", "complete", playId, t + 5, extra = mapOf("section" to SectionKind.GRAMMAR)))

        val progress = repo.lessonProgress(courseId).first().single { it.lessonId == "L-3-04" }
        assertEquals(
            setOf(SectionKind.DIALOGUE, SectionKind.QUIZ, SectionKind.GRAMMAR),
            progress.sectionsDone.toSet(),
        )
        assertEquals(1, progress.stars) // 小测首轮 1/2 = 50% → 一星
        assertEquals(LessonStatus.IN_PROGRESS, progress.state)
        assertEquals(5, store.all().size, "view + 3 道小测 + 1 道语法，complete 不写 Attempt")
    }

    @Test
    fun complete时小测全对给三星() = runTest {
        val store = MemoryStudyStore()
        val repo = study(store = store)
        val recorder = AttemptRecorder(repo, FakeClock(t))
        val playId = PlayIds.lesson("L-3-04")

        recorder.record(event("q1", "answer", playId, t, result = graded(true), extra = mapOf("section" to SectionKind.QUIZ)))
        recorder.record(event("q2", "answer", playId, t + 1, result = graded(true), extra = mapOf("section" to SectionKind.QUIZ)))
        recorder.record(event("done", "complete", playId, t + 2, extra = mapOf("section" to SectionKind.QUIZ)))

        val progress = repo.lessonProgress(courseId).first().single { it.lessonId == "L-3-04" }
        assertEquals(listOf(SectionKind.QUIZ), progress.sectionsDone)
        assertEquals(3, progress.stars)
        assertEquals(LessonStatus.IN_PROGRESS, progress.state)
    }

    @Test
    fun 单环节播放只结算该环节() = runTest {
        val repo = study()
        val recorder = AttemptRecorder(repo, FakeClock(t))
        val playId = PlayIds.lesson("L-3-04", SectionKind.WORDS)

        recorder.record(event("w1", "answer", playId, t, result = graded(true), extra = mapOf("section" to SectionKind.WORDS)))
        recorder.record(event("done", "complete", playId, t + 1))

        val progress = repo.lessonProgress(courseId).first().single { it.lessonId == "L-3-04" }
        assertEquals(listOf(SectionKind.WORDS), progress.sectionsDone)
        assertEquals(LessonStatus.IN_PROGRESS, progress.state)
    }

    @Test
    fun `REQ-014 定级dont_know事件不写入作答表也不污染错题本`() = runTest {
        val store = MemoryStudyStore()
        val repo = study(store = store)
        val recorder = AttemptRecorder(repo, FakeClock(t))
        val playId = PlayIds.items("placement:quick-hsk3", listOf("q1"))

        recorder.record(event("dk-1", "dont_know", playId, t, knowledge = listOf("W-1"), result = graded(false)))

        assertTrue(store.all().isEmpty(), "dont_know 不写入 attempt 表")
        assertTrue(repo.knowledgeStates().first().isEmpty(), "dont_know 不污染错题本 / 掌握状态")
    }
}
