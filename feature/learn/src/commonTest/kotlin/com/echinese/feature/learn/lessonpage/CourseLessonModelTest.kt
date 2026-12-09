package com.echinese.feature.learn.lessonpage

import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.course.SectionOutline
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** V-12：P08 课页的主按钮选择（开始 / 继续下一个环节 / 从头再上）、环节状态与掌握数。 */
class CourseLessonModelTest {
    private fun text(zh: String) = LocalizedText.of(Langs.ID to zh, Langs.EN to zh, Langs.ZH to zh)

    private val lesson = LessonOutline(
        id = "L-3-04",
        order = 4,
        title = text("在饭馆"),
        scene = text("在饭馆点菜。"),
        estMinutes = 20,
        newPointIds = listOf("W-菜单", "W-碗", "G-3-量词-01"),
        sections = SectionKind.ALL.map { kind ->
            SectionOutline(kind = kind, summary = text("summary-$kind"), itemCount = 3, estMinutes = 4)
        },
    )

    private val points = listOf(
        KnowledgePoint.Word(id = "W-菜单", level = 3, hanzi = "菜单", pinyin = "càidān"),
        KnowledgePoint.Word(id = "W-碗", level = 3, hanzi = "碗", pinyin = "wǎn"),
        KnowledgePoint.Grammar(
            id = "G-3-量词-01",
            level = 3,
            title = text("一 + 量词 + 名词"),
            pattern = "数词 + 量词 + 名词",
        ),
    )

    private val states = mapOf(
        "W-菜单" to KnowledgeState(pointId = "W-菜单", mastery = 0.95),
        "W-碗" to KnowledgeState(pointId = "W-碗", mastery = 0.4),
        "G-3-量词-01" to KnowledgeState(pointId = "G-3-量词-01", mastery = 0.2),
    )

    @Test
    fun 没开始过的课五个环节都是灰色且主按钮是开始学习() {
        val state = courseLessonState(lesson, progress = null, states = states, points = points)

        assertEquals(CourseLessonAction(CourseLessonActionKind.Start), state.action)
        assertEquals(5, state.sections.size)
        assertTrue(state.sections.none { it.done || it.current })
        assertEquals(1, state.mastered)
        assertEquals(3, state.pointCount)
    }

    @Test
    fun 课文与生词完成后继续语法() {
        val progress = LessonProgress(
            lessonId = "L-3-04",
            sectionsDone = listOf(SectionKind.DIALOGUE, SectionKind.WORDS),
        )

        val state = courseLessonState(lesson, progress, states, points)

        assertEquals(
            CourseLessonAction(CourseLessonActionKind.Continue, SectionKind.GRAMMAR, lesson.sections.first { it.kind == SectionKind.GRAMMAR }.summary),
            state.action,
        )
        assertEquals(listOf(true, true, false, false, false), state.sections.map { it.done })
        assertEquals(listOf(false, false, true, false, false), state.sections.map { it.current })
    }

    @Test
    fun 五个环节全部完成后主按钮是从头再上一遍() {
        val progress = LessonProgress(lessonId = "L-3-04", sectionsDone = SectionKind.ALL)

        val state = courseLessonState(lesson, progress, states, points)

        assertEquals(CourseLessonAction(CourseLessonActionKind.Replay), state.action)
        assertTrue(state.sections.all { it.done })
        assertTrue(state.sections.none { it.current })
        assertNull(nextSectionKind(SectionKind.ALL, SectionKind.ALL.toSet()))
    }

    @Test
    fun 进度里的未知环节不影响下一个环节的判断() {
        val progress = LessonProgress(lessonId = "L-3-04", sectionsDone = listOf("unknown", SectionKind.DIALOGUE))

        val state = courseLessonState(lesson, progress, states, points)

        assertEquals(
            CourseLessonAction(CourseLessonActionKind.Continue, SectionKind.WORDS, lesson.sections.first { it.kind == SectionKind.WORDS }.summary),
            state.action,
        )
        assertFalse(state.sections.first { it.kind == SectionKind.DIALOGUE }.current)
    }

    @Test
    fun 后端课程的环节按本课实际列表显示且用环节标题作标签() {
        val backend = lesson.copy(
            sections = listOf(
                SectionOutline(kind = "se_h1l1s1000000", summary = text("学一学"), itemCount = 4, estMinutes = 8),
                SectionOutline(kind = "se_h1l1s2000000", summary = text("练一练"), itemCount = 2, estMinutes = 4),
            ),
        )
        val progress = LessonProgress(
            lessonId = "L-3-04",
            sectionsDone = listOf("se_h1l1s1000000"),
            state = LessonStatus.IN_PROGRESS,
        )

        val state = courseLessonState(backend, progress, states, points)
        val strings = Strings(Langs.ID, listOf(LessonPageStrings, DesignStrings))

        // 只有本课真实的两个环节，不是固定五个空行。
        assertEquals(listOf("se_h1l1s1000000", "se_h1l1s2000000"), state.sections.map { it.kind })
        assertEquals(listOf(true, false), state.sections.map { it.done })
        assertEquals(listOf(false, true), state.sections.map { it.current })
        // 标签用大纲里的环节标题，不显示 se_ id；主按钮也带环节标题。
        assertEquals(listOf("学一学", "练一练"), state.sections.map { sectionLabel(it, strings) })
        assertEquals(
            CourseLessonAction(CourseLessonActionKind.Continue, "se_h1l1s2000000", text("练一练")),
            state.action,
        )
        assertEquals("Lanjut: 练一练", primaryLabel(state.action, strings))
    }

    @Test
    fun 本地演示课的五个固定环节显示不变() {
        val state = courseLessonState(lesson, progress = null, states = states, points = points)
        val strings = Strings(Langs.ID, listOf(LessonPageStrings, DesignStrings))

        assertEquals(SectionKind.ALL, state.sections.map { it.kind })
        assertEquals(5, state.sections.size)
        assertEquals(
            listOf("Teks", "Kosakata", "Tata bahasa", "Latihan", "Kuis"),
            state.sections.map { sectionLabel(it, strings) },
        )
        // 固定环节仍显示大纲里的 summary 作副标题（后端环节才把 summary 当标题用）。
        assertTrue(state.sections.all { it.summary[Langs.ID] == "summary-${it.kind}" })
        assertTrue(state.sections.all { hasSectionLabel(it.kind, strings) })
    }

    @Test
    fun 新词与语法分组且新词标签带拼音() {
        val state = courseLessonState(lesson, progress = null, states = states, points = points)

        assertEquals(listOf("菜单", "碗"), state.words.map { it.hanzi })
        assertTrue(state.chars.isEmpty())
        assertEquals(listOf("一 + 量词 + 名词"), state.grammar.map { it.title[Langs.ZH] })
        assertEquals("菜单 càidān", pointLabel(state.words.first(), Langs.ID))
        assertEquals("一 + 量词 + 名词", pointLabel(state.grammar.first(), Langs.ID))
    }

    @Test
    fun 汉字行只列不是本课单字词的字() {
        val lesson = lesson.copy(
            newPointIds = listOf("W-杯", "W-菜单", "C-杯", "C-菜", "C-茶", "C-喝", "G-3-量词-01"),
        )
        val points = points + listOf(
            KnowledgePoint.Word(id = "W-杯", level = 3, hanzi = "杯", pinyin = "bēi"),
            KnowledgePoint.Char(id = "C-杯", level = 3, char = "杯", pinyin = listOf("bēi")),
            KnowledgePoint.Char(id = "C-菜", level = 3, char = "菜", pinyin = listOf("cài")),
            KnowledgePoint.Char(id = "C-茶", level = 3, char = "茶", pinyin = listOf("chá")),
            KnowledgePoint.Char(id = "C-喝", level = 3, char = "喝", pinyin = listOf("hē")),
        )

        val state = courseLessonState(lesson, progress = null, states = states, points = points)

        assertEquals(listOf("杯", "菜单"), state.words.map { it.hanzi })
        assertEquals(listOf("菜", "茶", "喝"), state.chars.map { it.hanzi })
        assertEquals("喝 hē", pointLabel(state.chars.last(), Langs.ID))
        assertEquals(listOf("一 + 量词 + 名词"), state.grammar.map { it.title[Langs.ZH] })
    }

    @Test
    fun 继续按钮带下一个环节的名称() {
        val strings = Strings(Langs.ID, listOf(LessonPageStrings, DesignStrings))

        assertEquals(
            "Lanjut: Tata bahasa",
            primaryLabel(CourseLessonAction(CourseLessonActionKind.Continue, SectionKind.GRAMMAR), strings),
        )
        assertEquals("Mulai belajar", primaryLabel(CourseLessonAction(CourseLessonActionKind.Start), strings))
        assertEquals("Ulangi dari awal", primaryLabel(CourseLessonAction(CourseLessonActionKind.Replay), strings))
    }

    @Test
    fun 环节的题数与分钟按有值拼接() {
        val strings = Strings(Langs.ID, listOf(LessonPageStrings, DesignStrings))
        val section = CourseSectionUi(kind = SectionKind.GRAMMAR, itemCount = 3, estMinutes = 4)

        assertEquals("3 soal · ±4 menit", sectionMeta(section, strings))
        assertEquals("3 soal", sectionMeta(section.copy(estMinutes = 0), strings))
        assertEquals("±4 menit", sectionMeta(section.copy(itemCount = 0), strings))
        assertEquals("", sectionMeta(section.copy(itemCount = 0, estMinutes = 0), strings))
    }

    @Test
    fun 环节没有预计分钟时按题数估() {
        assertEquals(4, sectionEstMinutes(SectionOutline(kind = SectionKind.DIALOGUE, itemCount = 4)))
        assertEquals(4, sectionEstMinutes(SectionOutline(kind = SectionKind.DIALOGUE, itemCount = 9, estMinutes = 4)))
        assertEquals(0, sectionEstMinutes(SectionOutline(kind = SectionKind.DIALOGUE, itemCount = 0)))
    }

    @Test
    fun 课页状态用估出来的环节时长() {
        val lesson = lesson.copy(
            sections = lesson.sections.map { section ->
                if (section.kind == SectionKind.WORDS) section.copy(itemCount = 3, estMinutes = 0) else section
            },
        )

        val state = courseLessonState(lesson, progress = null, states = states, points = points)
        val words = state.sections.single { it.kind == SectionKind.WORDS }
        val strings = Strings(Langs.ID, listOf(LessonPageStrings, DesignStrings))

        assertEquals(3, words.estMinutes)
        assertEquals("3 soal · ±3 menit", sectionMeta(words, strings))
    }

    @Test
    fun 后端环节没有标题时用通用环节名而不是se_id() {
        val strings = Strings(Langs.ID, listOf(LessonPageStrings, DesignStrings))

        assertEquals("Bagian", sectionLabel("se_h1l1s1000000", LocalizedText.Empty, strings))
    }

    @Test
    fun 课页文案表三语完整() {
        assertTrue(LessonPageStrings.problems().isEmpty(), LessonPageStrings.problems().joinToString())
    }
}
