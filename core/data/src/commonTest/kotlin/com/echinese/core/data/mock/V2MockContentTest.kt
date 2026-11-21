package com.echinese.core.data.mock

import com.echinese.core.model.EJson
import com.echinese.core.model.ParseIssues
import com.echinese.core.model.v2.CourseLesson
import com.echinese.core.model.v2.CourseOutline
import com.echinese.core.model.v2.CourseSummary
import com.echinese.core.model.v2.Item
import com.echinese.core.model.v2.KnowledgePoint
import com.echinese.core.model.v2.PaperSummary
import com.echinese.core.model.v2.PaperV2
import com.echinese.core.model.v2.SectionKind
import com.echinese.core.model.v2.SyllabusLevel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** V-01：演示内容 v2 能按契约解析，且所有考点引用都能在考点表里找到。 */
class V2MockContentTest {
    private inline fun <reified T> read(path: String): T = EJson.decodeFromString(MockJson[path])

    private val levels: List<SyllabusLevel> = read("v2/levels.json")
    private val points: List<KnowledgePoint> = read("v2/points-hsk3.json")
    private val pointIds = points.map { it.id }.toSet()
    private val outline: CourseOutline = read("v2/course-hsk3.json")
    private val lessons: List<CourseLesson> = outline.units.flatMap { it.lessons }.map { read("v2/lessons/${it.id}.json") }
    private val papers: List<PaperV2> = read<List<PaperSummary>>("v2/papers.json").map { read("v2/papers/${it.id}.json") }

    private val lessonItems: List<Item> = lessons.flatMap { l -> l.sections.flatMap { it.items } }
    private val paperItems: List<Item> = papers.flatMap { p -> p.parts.flatMap { part -> part.groups.flatMap { it.items } } }

    @Test
    fun everythingParsesWithoutDroppedElements() {
        ParseIssues.drain()
        read<List<CourseSummary>>("v2/courses.json")
        assertEquals((1..9).toList(), levels.map { it.level })
        assertTrue(points.none { it is KnowledgePoint.Unknown })
        assertEquals(9, lessons.size)
        assertTrue(papers.isNotEmpty())
        assertEquals(emptyList(), ParseIssues.drain())
    }

    @Test
    fun allPointReferencesResolve() {
        val refs = (lessonItems + paperItems).flatMap { listOfNotNull(it.primaryPointId, it.qtypeId) + it.pointIds } +
            outline.units.flatMap { u -> u.guide?.pointIds.orEmpty() + u.lessons.flatMap { it.newPointIds } } +
            lessons.flatMap { l -> l.sections.mapNotNull { it.grammarPointId } }
        assertEquals(emptyList(), refs.filter { it !in pointIds }.distinct())
    }

    @Test
    fun everyLessonHasFiveSectionsAndDialogueMaterial() {
        lessons.forEach { l ->
            assertEquals(SectionKind.ALL, l.sections.map { it.kind }, l.id)
            assertTrue(l.sections.first().material != null, "${l.id} 课文环节缺 material")
            assertTrue(l.sections.single { it.kind == SectionKind.GRAMMAR }.grammarPointId != null, "${l.id} 缺语法点")
        }
    }

    @Test
    fun itemIdsAreUnique() {
        val ids = (lessonItems + paperItems).map { it.id }
        assertEquals(emptyList(), ids.groupBy { it }.filter { it.value.size > 1 }.keys.toList())
    }
}
