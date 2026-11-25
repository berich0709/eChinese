package com.echinese.core.model.study

import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.PointKind
import com.echinese.core.model.syllabus.pointKindOf

import com.echinese.core.model.EJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ContractTest {
    @Test
    fun knowledgePointByKind() {
        val json = """[
          {"kind":"word","id":"W-0001","level":1,"version":1,"hanzi":"碗","pinyin":"wǎn","meaning":{"id":"mangkuk","zh":"碗"}},
          {"kind":"grammar","id":"G-1-01","level":1,"version":2,"pattern":"一 + 量词 + 名词","pitfalls":[{"wrong":"一米饭","right":"一碗米饭"}]},
          {"kind":"future_kind","id":"X-1","level":1,"version":1}
        ]"""
        val points = EJson.decodeFromString<List<KnowledgePoint>>(json)
        val word = assertIs<KnowledgePoint.Word>(points[0])
        assertEquals("mangkuk", word.meaning.values["id"])
        assertEquals("一碗米饭", assertIs<KnowledgePoint.Grammar>(points[1]).pitfalls.single().right)
        assertIs<KnowledgePoint.Unknown>(points[2])
        val back = EJson.decodeFromString<List<KnowledgePoint>>(EJson.encodeToString(points.take(2)))
        assertEquals(points.take(2), back)
    }

    @Test
    fun lessonToleratesBadItemsAndMapsToSteps() {
        val json = """{"id":"L-1-04","version":3,"sections":[{"kind":"practice","items":[
          {"id":"I-1","version":2,"type":"single_choice","primaryPointId":"W-0001","pointIds":["G-1-01","W-0001"],"skill":"reading",
           "fallback":[{"id":"I-1b","type":"true_false","primaryPointId":"W-0001"}]},
          {"id":"broken","type":"single_choice"}
        ]}]}"""
        val lesson = EJson.decodeFromString<CourseLesson>(json)
        val items = lesson.sections.single().items
        assertEquals(1, items.size)
        val step = items[0].toStep(tag = "retry")
        assertEquals(listOf("W-0001", "G-1-01"), step.knowledge)
        assertEquals("I-1", step.itemId)
        assertEquals(2, step.itemVersion)
        assertEquals("retry", step.fallback.single().tag)
        assertEquals(PointKind.GRAMMAR, pointKindOf("G-1-01"))
    }

    @Test
    fun playIdsRoundTrip() {
        assertEquals(PlayIds.Target.Lesson("L-3-04", null), PlayIds.parse(PlayIds.lesson("L-3-04")))
        assertEquals(PlayIds.Target.Lesson("L-3-04", "grammar"), PlayIds.parse(PlayIds.lesson("L-3-04", "grammar")))
        assertEquals(PlayIds.Target.Today("2026-11-21"), PlayIds.parse(PlayIds.today("2026-11-21")))
        assertEquals(PlayIds.Target.Items("weak", listOf("I-1", "I-2")), PlayIds.parse(PlayIds.items("weak", listOf("I-1", "I-2"))))
        assertEquals(
            PlayIds.Target.Items("placement:quick-hsk3", listOf("I-1", "I-2")),
            PlayIds.parse(PlayIds.items("placement:quick-hsk3", listOf("I-1", "I-2"))),
        )
        assertEquals(null, PlayIds.parse("lesson-1"))
        assertEquals("grammar", Item(id = "I", type = "x", primaryPointId = "W-1").toStep(section = "grammar").section)
    }
}
