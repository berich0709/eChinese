package com.echinese.core.data.learning

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.mock.MockCourseRepository
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.Course
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.LockReason
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import com.echinese.core.model.content.ScoringSpec
import com.echinese.core.model.content.Step
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.learning.TodayPart
import com.echinese.core.model.score.ScoreResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 本机编排：warmup 排除本课且最多 2 题、unit 只取本单元、weak 选最低类别、
 * due / wrong 取本机错题、todayPlan 三段与分钟数、空数据。
 *
 * 用一份很小的假课程树（l1 / l2 属于 u1，l3 属于 u2），掌握度与步骤可以精确控制。
 */
class LocalPracticeTest {
    private val courses = FakeCourses()

    @Test
    fun 掌握度最低类别按标签前缀与skill后缀归类() {
        assertEquals("word", knowledgeCategory("word:苹果"))
        assertEquals("grammar", knowledgeCategory("grammar:把字句"))
        assertEquals("listening", knowledgeCategory("skill:listening"))
        assertEquals(null, knowledgeCategory("notag"))

        val mastery = mapOf("word:苹果" to 0.1f, "grammar:把字句" to 0.6f, "skill:listening" to 0.9f)
        assertEquals("word", weakestKnowledgeCategory(mastery))
    }

    @Test
    fun warmup排除本课且最多两题错题优先() = runTest {
        val events = listOf(
            answer("current", "s4", "l2", correct = false, knowledge = listOf("word:苹果"), atMs = 10),
            answer("later", "s6", "l3", correct = false, knowledge = listOf("word:香蕉"), atMs = 9),
            answer("earlier", "s1", "l1", correct = false, knowledge = listOf("word:苹果"), atMs = 8),
            answer("third", "s2", "l1", correct = false, knowledge = listOf("grammar:把字句"), atMs = 7),
        )

        val lesson = selectPracticeLesson("warmup:l2", events, courses, TimeZone.UTC, courseIdHints = listOf(COURSE))

        assertEquals("practice-warmup:l2", lesson.id)
        assertEquals(listOf("s6", "s1"), lesson.steps.map { it.id })
        assertTrue(lesson.steps.none { it.id in setOf("s4", "s5") }, "不能出现本课自己的题")
        assertTrue(lesson.steps.all { it.tag == "review" })
    }

    @Test
    fun warmup只取到两题且答错过的题排在前面() = runTest {
        val events = listOf(
            answer("a", "s1", "l1", correct = false, knowledge = listOf("word:苹果"), atMs = 1),
            answer("b", "s2", "l1", correct = false, knowledge = listOf("grammar:把字句"), atMs = 2),
            answer("c", "s3", "l1", correct = true, knowledge = listOf("skill:listening"), atMs = 3),
            answer("d", "s6", "l3", correct = false, knowledge = listOf("word:香蕉"), atMs = 4),
        )

        val lesson = selectPracticeLesson("warmup:l2", events, courses, TimeZone.UTC, courseIdHints = listOf(COURSE))

        // 错题按最近答错排序（s6、s2），最多 2 题；掌握度不足的题只在不满 2 题时补位。
        assertEquals(listOf("s6", "s2"), lesson.steps.map { it.id })
    }

    @Test
    fun unit只取本单元课时里的题() = runTest {
        val events = listOf(
            answer("u1a", "s1", "l1", correct = false, knowledge = listOf("word:苹果"), atMs = 1),
            answer("u1b", "s3", "l1", correct = false, knowledge = listOf("skill:listening"), atMs = 2),
            answer("u2", "s6", "l3", correct = false, knowledge = listOf("word:香蕉"), atMs = 3),
        )

        val unit2 = selectPracticeLesson("unit:u2", events, courses, TimeZone.UTC, courseIdHints = listOf(COURSE))
        assertEquals(listOf("s6"), unit2.steps.map { it.id })

        val unit1 = selectPracticeLesson("unit:u1", events, courses, TimeZone.UTC, courseIdHints = listOf(COURSE))
        assertEquals(listOf("s3", "s1", "s4"), unit1.steps.map { it.id })
        assertTrue(unit1.steps.none { it.id == "s6" }, "不能混入别的单元")
    }

    @Test
    fun weak只取掌握度最低类别对应的题() = runTest {
        val events = listOf(
            answer("word", "s1", "l1", correct = false, knowledge = listOf("word:苹果"), atMs = 1),
            answer("listening", "s3", "l1", correct = true, knowledge = listOf("skill:listening"), atMs = 2),
            answer("grammar", "s5", "l2", correct = true, knowledge = listOf("grammar:把字句"), atMs = 3),
        )

        val lesson = selectPracticeLesson("weak", events, courses, TimeZone.UTC, courseIdHints = listOf(COURSE))

        // word 类平均 0，低于 grammar / listening 的 0.25；只取 word 类的题，最多 5 题。
        assertEquals(listOf("s1", "s4", "s6"), lesson.steps.map { it.id })
        assertTrue(lesson.steps.all { step -> step.knowledge.any { it.startsWith("word:") } })
    }

    @Test
    fun due和wrong最多八题并按最近答错排序() = runTest {
        val demo = MockCourseRepository(demo = true)
        val answered = listOf("ls-u1l1", "ls-u1l5").flatMap { lessonId ->
            demo.lesson(lessonId).steps.filter { it.scoring != null }.map { lessonId to it }
        }
        val events = answered.mapIndexed { index, (lessonId, step) ->
            answer("e$index", step.id, lessonId, correct = false, knowledge = step.knowledge, atMs = index.toLong(), courseId = "hsk1")
        }
        val expected = answered.reversed().take(8).map { it.second.id }

        val due = selectPracticeLesson("due", events, demo, TimeZone.UTC, courseIdHints = listOf("hsk1"))
        val wrong = selectPracticeLesson("wrong", events, demo, TimeZone.UTC, courseIdHints = listOf("hsk1"))

        assertEquals("practice-due", due.id)
        assertEquals(expected, due.steps.map { it.id })
        assertEquals(expected, wrong.steps.map { it.id })
        assertTrue(due.steps.all { it.tag == "review" })
    }

    @Test
    fun 事件没有课程id时用课时id兜底找题() = runTest {
        val events = listOf(
            answer("a", "s1", "l1", correct = false, knowledge = listOf("word:苹果"), atMs = 1, courseId = null),
        )

        val lesson = selectPracticeLesson("due", events, courses, TimeZone.UTC)

        assertEquals(listOf("s1"), lesson.steps.map { it.id })
    }

    @Test
    fun todayPlan三段与分钟数() = runTest {
        val events = listOf(
            answer("wrong", "s1", "l1", correct = false, knowledge = listOf("word:苹果"), atMs = 1),
            answer("right", "s3", "l1", correct = true, knowledge = listOf("skill:listening"), atMs = 2),
        )

        val plan = buildTodayPlan(COURSE, events, courses, TimeZone.UTC)

        assertEquals(listOf("review", "lesson", "practice"), plan.parts.map { it.kind })
        assertEquals(listOf("due", null, "weak"), plan.parts.map { it.source })
        assertEquals(listOf(3, 0, 3), plan.parts.map { it.count })

        val lessonPart = plan.parts[1]
        assertEquals("n1", lessonPart.nodeId)
        assertEquals("l1", lessonPart.lessonId)
        assertEquals("Node n1", lessonPart.title["en"])

        // (3 + 3) * 0.5 向上取整 = 3，加课时 5 分钟。
        assertEquals(8, plan.minutes)
    }

    @Test
    fun todayPlan只有课时段时分钟为五() = runTest {
        val plan = buildTodayPlan(COURSE, emptyList(), courses, TimeZone.UTC)

        assertEquals(listOf("lesson"), plan.parts.map { it.kind })
        assertEquals(5, plan.minutes)
    }

    @Test
    fun todayPlan掌握度够高的题不进复习段() = runTest {
        // 同一天连续答对 4 次：word:苹果 到 1.0，不属于「快忘的题」。
        val events = List(4) { index ->
            answer("c$index", "s1", "l1", correct = true, knowledge = listOf("word:苹果"), atMs = index.toLong())
        }

        val plan = buildTodayPlan(COURSE, events, courses, TimeZone.UTC)

        assertTrue(plan.parts.none { it.kind == "review" })
        assertEquals(listOf("lesson", "practice"), plan.parts.map { it.kind })
        // 练习题 3 道：0 + 3 题 * 0.5 = 1.5 → 2，加 5 分钟。
        assertEquals(7, plan.minutes)
    }

    @Test
    fun 空数据返回空计划() = runTest {
        val empty = FakeCourses(tree = NodeTree(courseId = COURSE), lessons = emptyMap())

        val plan = buildTodayPlan(COURSE, emptyList(), empty, TimeZone.UTC)

        assertEquals(emptyList<TodayPart>(), plan.parts)
        assertEquals(0, plan.minutes)
    }

    @Test
    fun 没有可练的题返回空步骤() = runTest {
        val weak = selectPracticeLesson("weak", emptyList(), courses, TimeZone.UTC, courseIdHints = listOf(COURSE))
        assertEquals("practice-weak", weak.id)
        assertTrue(weak.steps.isEmpty())

        val noCourses = selectPracticeLesson("due", emptyList(), null, TimeZone.UTC)
        assertEquals("practice-due", noCourses.id)
        assertTrue(noCourses.steps.isEmpty())
    }

    private fun answer(
        id: String,
        itemId: String,
        lessonId: String,
        correct: Boolean,
        knowledge: List<String>,
        atMs: Long,
        courseId: String? = COURSE,
    ): LearningEvent = LearningEvent(
        id = id,
        atMs = atMs,
        kind = "answer",
        context = EventContext("lesson", lessonId, courseId),
        itemId = itemId,
        knowledge = knowledge,
        result = ScoreResult.Graded(score = if (correct) 1.0 else 0.0),
    )

    private companion object {
        const val COURSE = "c1"
        const val UNIT1 = "u1"
        const val UNIT2 = "u2"
    }
}

/** 假课程仓库：u1 下 l1 / l2，u2 下 l3；n1 是下一个 Available 的课。 */
private class FakeCourses(
    private val tree: NodeTree = defaultTree(),
    private val lessons: Map<String, Lesson> = defaultLessons(),
) : CourseRepository {
    override fun courses(subjectId: String): Flow<List<Course>> = flowOf(
        listOf(
            Course(
                id = "c1",
                subjectId = "hsk",
                kind = "main",
                layout = "path",
                title = LocalizedText.of("en" to "Course"),
            ),
        ),
    )

    override fun tree(courseId: String): Flow<NodeTree> = flowOf(tree)

    override suspend fun lesson(lessonId: String): Lesson = lessons.getValue(lessonId)

    override suspend fun completeNode(courseId: String, nodeId: String, stars: Int) = Unit

    private companion object {
        fun defaultTree(): NodeTree = NodeTree(
            courseId = "c1",
            nodes = listOf(
                node("u1", "group", null, 1),
                node("n1", "lesson", "u1", 0, lessonId = "l1"),
                node("n2", "lesson", "u1", 1, lessonId = "l2"),
                node("u2", "group", null, 2),
                node("n3", "lesson", "u2", 0, lessonId = "l3"),
            ),
            states = mapOf(
                "n1" to NodeState.Available,
                "n2" to NodeState.Locked(LockReason.Prerequisite),
                "n3" to NodeState.Locked(LockReason.Prerequisite),
            ),
        )

        fun defaultLessons(): Map<String, Lesson> = mapOf(
            "l1" to Lesson(
                id = "l1",
                steps = listOf(
                    step("s1", listOf("word:苹果")),
                    step("s2", listOf("grammar:把字句")),
                    step("s3", listOf("skill:listening"), kind = "listening"),
                ),
            ),
            "l2" to Lesson(
                id = "l2",
                steps = listOf(
                    step("s4", listOf("word:苹果")),
                    step("s5", listOf("grammar:把字句")),
                ),
            ),
            "l3" to Lesson(
                id = "l3",
                steps = listOf(step("s6", listOf("word:香蕉"))),
            ),
        )

        fun node(id: String, type: String, parentId: String?, order: Int, lessonId: String? = null): Node = Node(
            id = id,
            type = type,
            parentId = parentId,
            order = order,
            title = LocalizedText.of("en" to "Node $id"),
            payload = lessonId?.let { buildJsonObject { put("lessonId", it) } } ?: JsonObject(emptyMap()),
        )

        fun step(id: String, knowledge: List<String>, kind: String = "reading"): Step = Step(
            id = id,
            type = "single_choice",
            kind = kind,
            scoring = ScoringSpec(rule = "exact"),
            knowledge = knowledge,
        )
    }
}
