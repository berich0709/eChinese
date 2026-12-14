package com.echinese.feature.learn.lesson

import com.echinese.core.data.api.PlayRepository
import com.echinese.core.model.Langs
import com.echinese.core.model.ParseIssues
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.Paper
import com.echinese.core.model.play.Step
import com.echinese.core.model.route.Route
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.course.SectionOutline
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LessonEntryTest {
    private val playId: String = PlayIds.lesson("L-3-01")

    private val lesson: Lesson = Lesson(
        id = playId,
        steps = listOf(
            Step(
                id = "word-1",
                type = "word_card",
                payload = buildJsonObject {
                    put(
                        "word",
                        buildJsonObject {
                            put("hanzi", "菜单")
                            put("pinyin", "càidān")
                            put(
                                "meaning",
                                buildJsonObject {
                                    put("id", "menu")
                                    put("en", "menu")
                                    put("zh", "菜单")
                                },
                            )
                        },
                    )
                },
            ),
        ),
    )

    private fun route(lessonId: String = playId) =
        Route.LessonRoute(courseId = "hsk2", nodeId = PlayIds.NODE, lessonId = lessonId)

    @Test
    fun 副标题取大纲里父单元与本课的中文标题() = runTest {
        val repos = lessonRepositories(lesson, lessonOutline(lessonId = "L-3-01"))

        val data = loadLessonEntry(repos, route())

        assertEquals("在饭馆 · 点菜", data?.subtitle)
    }

    @Test
    fun 课时带出大纲里的环节标题供播放页标签使用() = runTest {
        val sections = listOf(
            SectionOutline(kind = "se_h1l1s1000000", summary = lessonText("学一学", "Learn", "学一学")),
            SectionOutline(kind = "se_h1l1s2000000", summary = lessonText("练一练", "Practice", "练一练")),
        )
        val repos = lessonRepositories(lesson, lessonOutline(lessonId = "L-3-01", sections = sections))

        val data = loadLessonEntry(repos, route())

        assertEquals(sections, data?.sections)
        assertEquals("练一练", data?.sections?.last()?.summary?.get(Langs.ID))
    }

    @Test
    fun 学到的词来自完整课时的词卡() = runTest {
        val repos = lessonRepositories(lesson, lessonOutline(lessonId = "L-3-01"))

        val data = loadLessonEntry(repos, route())

        assertEquals(listOf("菜单"), data?.learnedWords?.map { it.hanzi })
        assertEquals("càidān", data?.learnedWords?.single()?.pinyin)
    }

    @Test
    fun 大纲里找不到本课时不显示副标题() = runTest {
        val repos = lessonRepositories(lesson, lessonOutline(lessonId = "L-3-99"))

        val data = loadLessonEntry(repos, route())

        assertNull(data?.subtitle)
    }

    @Test
    fun 取不到课时时返回空而不是崩溃() = runTest {
        val repos = lessonRepositories(lesson = lesson, outline = null).copy(play = NoPlayLesson)

        assertNull(loadLessonEntry(repos, route()))
    }

    @Test
    fun `P1-16 空步骤课时走空态`() = runTest {
        val empty = Lesson(id = playId)
        ParseIssues.drain()

        val data = loadLessonEntry(lessonRepositories(empty), route())

        assertNotNull(data)
        assertTrue(lessonIsEmpty(data.lesson))
        assertFalse(lessonIsEmpty(lesson))
        val issues = ParseIssues.drain()
        assertEquals(1, issues.size)
        assertTrue(issues.single().contains(playId))
    }

    /** 内容取不到：PlayRepository 约定返回 null，页面保持加载态。 */
    private object NoPlayLesson : PlayRepository {
        override suspend fun lesson(playId: String): Lesson? = null
        override suspend fun paper(paperId: String): Paper? = null
    }
}
