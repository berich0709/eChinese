package com.echinese.engine.lesson.ui

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.play.Step
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.lesson.lessonSections
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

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
    fun 整课按步骤推断环节且不补出未出现的环节() {
        // 只有课文 / 生词 / 小测的整课：标签行只有 3 个环节，不再按播放 id 固定补出五个。
        val steps = listOf(step("1", "dialogue"), step("2", "words"), step("3", "quiz"))
        val sections = lessonSections(steps)
        assertEquals(listOf("dialogue", "words", "quiz"), sections)

        val chips = sectionChips(sections, "words")
        assertEquals(listOf("dialogue", "words", "quiz"), chips.map { it.kind })
        assertEquals(3, chips.size)
    }

    @Test
    fun 重做课沿用整课环节() {
        // 重做课时只含错题步骤（words），标签行仍按整课的步骤算，当前环节高亮。
        val fullLesson = listOf(
            step("1", "dialogue"),
            step("2", "words"),
            step("3", "grammar"),
            step("4", "practice"),
            step("5", "quiz"),
        )
        val sections = lessonSections(fullLesson)
        assertEquals(listOf("dialogue", "words", "grammar", "practice", "quiz"), sections)

        val chips = sectionChips(sections, "words")
        assertEquals(5, chips.size)
        assertEquals(listOf(true, false, false, false, false), chips.map { it.done })
        assertEquals(listOf(false, true, false, false, false), chips.map { it.current })
    }

    @Test
    fun 已知环节用本地文案_后端环节用课程标题() {
        val strings = Strings("id", listOf(LessonStrings))

        assertEquals("Teks", sectionLabel(strings, SectionKind.DIALOGUE))
        assertEquals("Kuis", sectionLabel(strings, SectionKind.QUIZ))
        // 后端课程的 kind 是 se_ id：用宿主给的大纲标题作标签，不显示 id。
        assertEquals(
            "学一学",
            sectionLabel(strings, "se_h1l1s1000000", mapOf("se_h1l1s1000000" to "学一学")),
        )
        // 没有标题时用通用「环节」，也不显示 se_ id。
        assertEquals("Bagian", sectionLabel(strings, "se_h1l1s2000000"))
    }

    @Test
    fun 本地演示课五个环节标签不变() {
        val strings = Strings("id", listOf(LessonStrings))
        assertEquals(
            listOf("Teks", "Kosakata", "Tata bahasa", "Latihan", "Kuis"),
            lessonSections(
                listOf(
                    step("1", SectionKind.DIALOGUE),
                    step("2", SectionKind.WORDS),
                    step("3", SectionKind.GRAMMAR),
                    step("4", SectionKind.PRACTICE),
                    step("5", SectionKind.QUIZ),
                ),
            ).map { sectionLabel(strings, it) },
        )
    }

    @Test
    fun 后端环节沿用课内顺序且标签用大纲标题() {
        val strings = Strings("id", listOf(LessonStrings))
        val labels = mapOf(
            "se_h1l1s2000000" to "练一练",
            "se_h1l1s1000000" to "学一学",
        )
        val sections = lessonSections(
            listOf(step("1", "se_h1l1s1000000"), step("2", "se_h1l1s2000000"), step("3", "se_h1l1s1000000")),
        )

        assertEquals(listOf("se_h1l1s1000000", "se_h1l1s2000000"), sections)
        assertEquals(listOf("学一学", "练一练"), sections.map { sectionLabel(strings, it, labels) })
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
