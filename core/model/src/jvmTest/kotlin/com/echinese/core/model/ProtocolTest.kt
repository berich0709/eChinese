package com.echinese.core.model

import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.Step
import com.echinese.core.model.play.StemBlock
import com.echinese.core.model.play.Paper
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
    fun 路由可以序列化() {
        val routes = listOf<Route>(
            Route.LessonRoute("hsk2", "u3l3", "ls-u3l3"),
            Route.PaperRoute("pp-1"),
            Route.ScanRoute,
            Route.TabRoute("exam"),
            Route.AccountSecurityRoute,
            Route.OnlineExamRoute("ex-1", "att-1"),
            Route.OnboardingRoute,
            Route.MistakesRoute("exam"),
            Route.DemoLessonRoute,
            Route.ExamDetailRoute("mock-1"),
            Route.ExamNoticeRoute("mock-1"),
            Route.AttemptReviewRoute("mock-1", 3, "att-2"),
            Route.StaticPageRoute("terms"),
            Route.MicroReviewRoute,
            Route.GlobalSearchRoute("你好"),
            Route.VocabBookRoute,
            Route.NotificationsRoute,
            Route.SpeakingHubRoute("coffee"),
            Route.ThemeStoreRoute,
            Route.LearningPathRoute("hsk30-level1-starter"),
        )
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
    fun 默认配置包含四个Tab和三种语言() {
        val c = AppConfig()
        assertEquals(listOf("learn", "courses", "exam", "me"), c.tabs)
        assertEquals(listOf("id", "en", "zh"), c.uiLangs)
        assertEquals(10, c.skins.size)
    }
}
