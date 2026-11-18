package com.echinese.core.model

import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.content.Course
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.LockReason
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import com.echinese.core.model.content.Step
import com.echinese.core.model.content.StemBlock
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.PaperSummary
import com.echinese.core.model.route.Route
import com.echinese.core.model.score.Grader
import com.echinese.core.model.score.ScoreResult
import kotlinx.serialization.builtins.ListSerializer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ProtocolTest {
    @Test
    fun 每个步骤示例都能解析且往返一致() {
        val files = Samples.list("steps")
        assertTrue(files.size >= 16, "步骤示例数量：${files.size}")
        files.forEach { path ->
            val step = EJson.decodeFromString(Step.serializer(), Samples.text(path))
            val again = EJson.decodeFromString(Step.serializer(), EJson.encodeToString(Step.serializer(), step))
            assertEquals(step, again, path)
        }
    }

    @Test
    fun 题干块示例都能解析() {
        Samples.list("stems").forEach { path -> EJson.decodeFromString(StemBlock.serializer(), Samples.text(path)) }
    }

    @Test
    fun 课时包含全部题型() {
        val lesson = EJson.decodeFromString(Lesson.serializer(), Samples.text("course/lesson.json"))
        assertEquals(14, lesson.steps.size)
        val types = lesson.steps.map { it.type }.toSet()
        assertEquals(
            setOf("word_card", "sentence", "single_choice", "fill_blank", "reorder", "match", "multi_choice", "char_compose", "stroke_trace", "record"),
            types,
        )
    }

    @Test
    fun 坏掉的步骤被丢弃其余照常() {
        ParseIssues.drain()
        val lesson = EJson.decodeFromString(Lesson.serializer(), Samples.text("course/lesson_with_broken_step.json"))
        assertEquals(listOf("word_card", "reorder"), lesson.steps.map { it.type })
        assertEquals(1, ParseIssues.drain().size)
    }

    @Test
    fun 课程树的未知节点类型和未知状态都能降级() {
        val tree = EJson.decodeFromString(NodeTree.serializer(), Samples.text("course/tree.json"))
        assertTrue(tree.nodes.any { it.type == "future_node_type" })
        assertEquals(NodeState.Unknown, tree.stateOf("x1"))
        assertEquals(NodeState.Done(3), tree.stateOf("u3l1"))
        assertEquals(NodeState.Available, tree.stateOf("u3l3"))
        assertIs<LockReason.NoEntitlement>((tree.stateOf("u3t") as NodeState.Locked).reason)
        assertIs<LockReason.NotYet>((tree.stateOf("u4l1") as NodeState.Locked).reason)
        assertEquals(listOf("u3l1", "u3l2", "u3l3", "u3l4", "u3c1", "u3l5", "u3t"), tree.children("u3").map { it.id })
        assertEquals(listOf("u3l4"), tree.nodes.first { it.id == "u3l3" }.unlockHints)
    }

    @Test
    fun 课程列表和试卷能解析() {
        val courses = EJson.decodeFromString(ListSerializer(Course.serializer()), Samples.text("course/courses.json"))
        assertEquals(8, courses.size)
        val paper = EJson.decodeFromString(Paper.serializer(), Samples.text("exam/paper_hsk4_mock1.json"))
        assertEquals(listOf("listening", "reading", "writing"), paper.sections.map { it.id })
        assertEquals(1, paper.sections[0].groups[0].audioPlays)
        assertEquals(180, paper.scoring.passLine)
        val papers = EJson.decodeFromString(ListSerializer(PaperSummary.serializer()), Samples.text("exam/papers.json"))
        assertEquals(214, papers[0].lastScore)
    }

    @Test
    fun 判分结果往返与降级() {
        val graded: ScoreResult = ScoreResult.Graded(1.0, 1.0)
        val pending: ScoreResult = ScoreResult.Pending(Grader.Teacher, "t-1")
        listOf(graded, pending, ScoreResult.Ungraded).forEach {
            val json = EJson.encodeToString(ScoreResult.serializer(), it)
            assertEquals(it, EJson.decodeFromString(ScoreResult.serializer(), json), json)
        }
        assertEquals(ScoreResult.Ungraded, EJson.decodeFromString(ScoreResult.serializer(), """{"kind":"something_new"}"""))
        assertTrue((graded as ScoreResult.Graded).correct)
    }

    @Test
    fun 节点状态写出后带kind且能读回() {
        val states = listOf(NodeState.Done(2), NodeState.Available, NodeState.Locked(LockReason.NotYet(5)), NodeState.Locked(LockReason.NoEntitlement(listOf("of"))))
        states.forEach {
            val json = EJson.encodeToString(NodeState.serializer(), it)
            assertTrue("\"kind\"" in json, json)
            assertEquals(it, EJson.decodeFromString(NodeState.serializer(), json), json)
        }
    }

    @Test
    fun 路由可以序列化() {
        val routes = listOf<Route>(Route.LessonRoute("hsk2", "u3l3", "ls-u3l3"), Route.PaperRoute("pp-1"), Route.ScanRoute, Route.TabRoute("exam"))
        routes.forEach { assertEquals(it, EJson.decodeFromString(Route.serializer(), EJson.encodeToString(Route.serializer(), it))) }
    }

    @Test
    fun 多语言文本按讲解语言回退() {
        val t = LocalizedText.of("id" to "teh", "en" to "tea")
        assertEquals("tea", t["en"])
        assertEquals("teh", t["vi"])
        assertEquals("only", LocalizedText.of("zh" to "only")["id"])
        assertEquals("", LocalizedText.Empty["id"])
    }

    @Test
    fun 注册表拒绝重复的类型() {
        data class P(override val type: String) : Keyed
        val r = Registry(listOf(P("a"), P("b")))
        assertTrue("a" in r)
        assertFailsWith<IllegalArgumentException> { Registry(listOf(P("a"), P("a"))) }
    }

    @Test
    fun 默认配置包含五个Tab和三种语言() {
        val c = AppConfig()
        assertEquals(listOf("learn", "practice", "exam", "class", "me"), c.tabs)
        assertEquals(listOf("id", "en", "zh"), c.uiLangs)
    }
}
