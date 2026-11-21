package com.echinese.core.data.learning

import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.withDatabase
import com.echinese.core.data.mock.MockCourseRepository
import com.echinese.core.data.mock.MockLearningRepository
import com.echinese.core.data.mock.MockSyncApi
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** DbLearningRepository 的本机编排：掌握度随事件刷新、按来源出题、todayPlan 用同一份课程树。 */
class DbLearningRepositoryPracticeTest {
    private val now = 1_800_000_000_000L
    private val courses = MockCourseRepository(demo = true)

    @Test
    fun mastery随事件变化发新值() = runTest {
        withDatabase { db ->
            val repo = repository(db)
            val mastery = repo.mastery()
            assertTrue(mastery.first().isEmpty())

            repo.record(answer("e1", "u1-l1-c1", "ls-u1l1", correct = true, knowledge = listOf("word:你好")))
            advanceTimeBy(100)
            runCurrent()

            assertEquals(0.25f, mastery.first()["word:你好"])
        }
    }

    @Test
    fun practiceLesson本机来源走本机编排其他来源交给delegate() = runTest {
        withDatabase { db ->
            val repo = repository(db)
            repo.progress("hsk1") // LearnModel 订阅当前课程：practiceLesson 用它找课程树
            repo.record(answer("wrong", "u1-l2-o1", "ls-u1l2", correct = false, knowledge = listOf("word:你好")))
            advanceTimeBy(100)
            runCurrent()

            val warmup = repo.practiceLesson("warmup:ls-u1l1")
            assertEquals("practice-warmup:ls-u1l1", warmup.id)
            // 错题优先，最多 2 题；本课（ls-u1l1）自己的题排除在外。
            assertEquals("u1-l2-o1", warmup.steps.first().id)
            assertEquals(2, warmup.steps.size)
            assertTrue(warmup.steps.none { it.id.startsWith("u1-l1-") })
            assertTrue(warmup.steps.all { it.tag == "review" })

            // 其他来源（tone）仍由 delegate 出题。
            val tone = repo.practiceLesson("tone")
            assertEquals("practice-tone", tone.id)
            assertTrue(tone.steps.isNotEmpty())
        }
    }

    @Test
    fun 复习事件没有课程id时也能按课时id找回错题() = runTest {
        withDatabase { db ->
            val repo = repository(db)
            // 复习事件 context = review/<source>，没有 courseId；用事件里的课时 id 兜底。
            repo.record(answer("review-wrong", "u1-l2-o1", "ls-u1l2", correct = false, knowledge = listOf("word:你好")))
            advanceTimeBy(100)
            runCurrent()

            val due = repo.practiceLesson("due")

            assertEquals("practice-due", due.id)
            assertEquals(listOf("u1-l2-o1"), due.steps.map { it.id })
            assertEquals("review", due.steps.single().tag)
        }
    }

    @Test
    fun todayPlan按事件生成三段并计算分钟() = runTest {
        withDatabase { db ->
            val repo = repository(db)
            repo.record(answer("wrong", "u1-l2-o1", "ls-u1l2", correct = false, knowledge = listOf("word:你好")))
            advanceTimeBy(100)
            runCurrent()

            val plan = repo.todayPlan("hsk1")

            assertEquals(listOf("review", "lesson", "practice"), plan.parts.map { it.kind })
            assertEquals("due", plan.parts[0].source)
            assertEquals("u1l1", plan.parts[1].nodeId)
            assertEquals("ls-u1l1", plan.parts[1].lessonId)
            assertEquals("weak", plan.parts[2].source)
            // 复习 3 题 + 练习 3 题：ceil(3.0) = 3 分钟，加课时 5 分钟。
            assertEquals(8, plan.minutes)
        }
    }

    @Test
    fun 没有事件时todayPlan只有下一节课() = runTest {
        withDatabase { db ->
            val repo = repository(db)

            val plan = repo.todayPlan("hsk1")

            assertEquals(listOf("lesson"), plan.parts.map { it.kind })
            assertEquals(5, plan.minutes)
        }
    }

    private fun TestScope.repository(db: EchineseDb): DbLearningRepository = DbLearningRepository(
        db = db,
        api = MockSyncApi(),
        online = MutableStateFlow(false),
        scope = backgroundScope,
        delegate = MockLearningRepository(courses, practiceSource = "ls-u1l5", freshStats = true),
        clock = FakeClock(now),
        zone = TimeZone.UTC,
        courses = courses,
    )

    private fun answer(
        id: String,
        itemId: String,
        lessonId: String,
        correct: Boolean,
        knowledge: List<String>,
        courseId: String? = null,
    ): LearningEvent = LearningEvent(
        id = id,
        atMs = now,
        kind = "answer",
        context = EventContext("lesson", lessonId, courseId),
        itemId = itemId,
        knowledge = knowledge,
        result = ScoreResult.Graded(score = if (correct) 1.0 else 0.0),
    )
}
