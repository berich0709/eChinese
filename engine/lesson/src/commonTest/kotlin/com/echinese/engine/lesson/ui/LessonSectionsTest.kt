package com.echinese.engine.lesson.ui

import com.echinese.core.model.content.Step
import com.echinese.engine.lesson.lessonSections
import com.echinese.engine.lesson.orderSections
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** V-08：环节标签与来源标签的纯计算（只算出现过的环节）。 */
class LessonSectionsTest {
    private fun step(id: String, section: String?) = Step(id = id, type = "test_step", section = section)

    @Test
    fun 环节只保留出现过的并按课内顺序去重() {
        val steps = listOf(
            step("1", "words"),
            step("2", "dialogue"),
            step("3", "words"),
            step("4", "quiz"),
            step("5", null),
        )
        assertEquals(listOf("dialogue", "words", "quiz"), lessonSections(steps))
    }

    @Test
    fun 环节序号只算出现过的环节() {
        val steps = listOf(step("1", "dialogue"), step("2", "words"), step("3", "grammar"), step("4", "quiz"))
        val sections = lessonSections(steps)
        assertEquals(listOf("dialogue", "words", "grammar", "quiz"), sections)
        assertEquals(SectionPosition(2, 4), sectionPosition(sections, "words"))
        assertEquals(SectionPosition(4, 4), sectionPosition(sections, "quiz"))
        // 本课没有练习环节：不占序号。
        assertNull(sectionPosition(sections, "practice"))
        assertNull(sectionPosition(sections, null))
    }

    @Test
    fun 环节标签当前高亮已过打勾() {
        val chips = sectionChips(listOf("dialogue", "words", "grammar"), "words")
        assertEquals(listOf("dialogue", "words", "grammar"), chips.map { it.kind })
        assertEquals(listOf(true, false, false), chips.map { it.done })
        assertEquals(listOf(false, true, false), chips.map { it.current })
    }

    @Test
    fun 不认识的环节排在已知环节之后() {
        assertEquals(
            listOf("dialogue", "quiz", "reading"),
            lessonSections(listOf(step("1", "reading"), step("2", "quiz"), step("3", "dialogue"))),
        )
    }

    @Test
    fun 整课显示五个环节单环节只显示该环节() {
        val all = listOf("dialogue", "words", "grammar", "practice", "quiz")
        assertEquals(all, sectionsForPlayId("v2:lesson:L-3-04:all"))
        assertEquals(listOf("words"), sectionsForPlayId("v2:lesson:L-3-04:words"))
        assertEquals(all, sectionsForPlayId("v2:lesson:L-3-04:all#retry"))
        assertTrue(sectionsForPlayId("v1:ls-u3l3").isEmpty())
    }

    @Test
    fun 今日计划与题组用当前步骤补出环节() {
        assertEquals(listOf("grammar"), sectionsForLesson("v2:today:2026-11-21", "grammar"))
        assertTrue(sectionsForLesson("v2:items:drill:reading|1,2", null).isEmpty())
        // 整课里出现了一个不认识的环节：排在最后，不改变已知环节的序号。
        assertEquals(
            listOf("dialogue", "words", "grammar", "practice", "quiz", "reading"),
            sectionsForLesson("v2:lesson:L-3-04:all", "reading"),
        )
    }

    @Test
    fun 来源标签复习与之前的错题() {
        assertEquals("review", stepSourceTag("review", "v2:items:review|1"))
        assertEquals("retry", stepSourceTag("retry", "v2:lesson:L-3-04:all"))
        // 重做课由 retryLesson 生成，步骤的 tag 可能为空：看播放 id 的后缀。
        assertEquals("retry", stepSourceTag(null, "v2:lesson:L-3-04:all#retry"))
        assertNull(stepSourceTag(null, "v2:lesson:L-3-04:all"))
    }

    @Test
    fun 跳过提示条按类别取文案() {
        assertEquals("lesson.skip_pause.listening", skipPauseKey(setOf("listening")))
        assertEquals("lesson.skip_pause.speaking", skipPauseKey(setOf("speaking")))
        assertEquals("lesson.skip_pause.speaking", skipPauseKey(setOf("listening", "speaking")))
        assertNull(skipPauseKey(emptySet()))
    }
}
