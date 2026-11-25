package com.echinese.feature.exam.prep

import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.Langs
import com.echinese.core.model.course.Item
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.course.PaperGroup
import com.echinese.core.model.course.PaperPart
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.study.QtypeRate
import com.echinese.core.model.syllabus.Skill
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * V-16：分项练习（P22）的逻辑。
 *
 * 覆盖：按部分分组、题型 → 分项卷里的题、正确率与「最弱」标记、一个题型练一组的播放 id、
 * 整套练习可用的卷 id，以及模型从假仓库汇总（复用 V-15 的考纲 / 分项卷 / 预计分数数据）。
 */
class DrillsModelTest {
    private val strings = Strings(Langs.ID, listOf(PrepStrings, DesignStrings))

    @Test
    fun 分项卷拆成部分与题型() {
        val sections = drillSections(prepPaper)

        assertEquals(listOf(Skill.LISTENING, Skill.READING, Skill.WRITING), sections.map { it.part })
        assertEquals(listOf("it-mock-01", "it-mock-02", "it-mock-03"), sections[0].items.getValue("Q-3-listening"))
        assertEquals(3, sections[0].itemCount)
        assertEquals(listOf("Q-3-reading"), sections[1].items.keys.toList())
    }

    @Test
    fun 没有题型标记的题不进练习() {
        val tagged = Item(id = "it-tagged", type = "single_choice", primaryPointId = "W-1", qtypeId = "Q-3-reading")
        val untagged = Item(id = "it-untagged", type = "single_choice", primaryPointId = "W-2")
        val paper = PaperContent(
            id = "section-test",
            kind = PAPER_KIND_SECTION,
            level = 3,
            parts = listOf(
                PaperPart(
                    id = "p-reading",
                    part = Skill.READING,
                    groups = listOf(PaperGroup(id = "g-1", items = listOf(tagged, untagged))),
                ),
            ),
        )

        val section = drillSections(paper).single()

        assertEquals(listOf("it-tagged"), section.items.getValue("Q-3-reading"))
        assertEquals(1, section.itemCount)
    }

    @Test
    fun 按听说读写顺序分组并标出最弱题型() {
        val state = drillsState(
            level = 3,
            courseId = "hsk3",
            questionTypes = prepQuestionTypes,
            sections = drillSections(prepPaper),
            rates = listOf(
                QtypeRate("Q-3-listening", 0.68),
                QtypeRate("Q-3-reading", 0.41),
                QtypeRate("Q-3-writing", 0.18),
            ),
        )

        assertEquals(listOf(Skill.LISTENING, Skill.READING, Skill.WRITING), state.parts.map { it.part })
        assertEquals(listOf("Q-3-listening"), state.parts[0].qtypes.map { it.qtypeId })
        assertEquals(3, state.parts[0].questionCount)
        assertEquals(listOf("it-mock-01", "it-mock-02", "it-mock-03"), state.parts[0].itemIds)
        assertTrue(state.parts[0].wholeSetEnabled)
        assertEquals("Q-3-writing", state.parts.flatMap { it.qtypes }.single { it.weakest }.qtypeId)
        assertEquals(listOf("it-mock-06"), state.parts[2].itemIds)
    }

    @Test
    fun 最弱取可练题型里正确率最低的一个() {
        val state = drillsState(
            level = 3,
            courseId = "hsk3",
            questionTypes = prepQuestionTypes,
            sections = drillSections(prepPaper),
            rates = listOf(QtypeRate("Q-3-listening", 0.4), QtypeRate("Q-3-reading", 0.2), QtypeRate("Q-3-writing", 0.3)),
        )

        val weakest = state.parts.flatMap { it.qtypes }.filter { it.weakest }
        assertEquals(listOf("Q-3-reading"), weakest.map { it.qtypeId })
    }

    @Test
    fun 没有分项卷时题型仍在但整套练习不可用() {
        val state = drillsState(
            level = 3,
            courseId = "hsk3",
            questionTypes = prepQuestionTypes,
            sections = emptyList(),
            rates = emptyList(),
        )

        assertEquals(3, state.parts.size)
        assertTrue(state.parts.all { it.itemIds.isEmpty() })
        assertFalse(state.parts[0].wholeSetEnabled)
        assertTrue(state.parts.flatMap { it.qtypes }.none { it.enabled })
    }

    @Test
    fun 点题型练一组的播放id() {
        val qtype = DrillQtypeUi(qtypeId = "Q-3-writing", itemIds = listOf("it-1", "it-2"))

        assertEquals(
            "v2:items:drill:Q-3-writing|it-1,it-2",
            assertNotNull(drillPlayId("hsk3", qtype)),
        )
        assertNull(drillPlayId("", qtype))
        assertNull(drillPlayId("hsk3", qtype.copy(itemIds = emptyList())))
    }

    @Test
    fun 题型说明用该题型分项卷的题数() {
        val trained = DrillQtypeUi(
            qtypeId = "Q-3-listening",
            itemIds = listOf("a", "b", "c", "d", "e", "f"),
            rate = 0.68,
        )
        val untrained = DrillQtypeUi(qtypeId = "Q-3-reading", itemIds = listOf("c"))
        val noItems = DrillQtypeUi(qtypeId = "Q-3-writing")

        assertEquals("6 soal · 68%", drillQtypeMeta(trained, strings))
        assertEquals("1 soal · belum dilatih", drillQtypeMeta(untrained, strings))
        assertEquals("0 soal · belum dilatih", drillQtypeMeta(noItems, strings))
        assertEquals(68, trained.ratePercent)
        assertNull(untrained.ratePercent)
    }

    @Test
    fun 整套练习包含该部分所有分项卷的题() {
        val qtypes = listOf("Q-3-L1", "Q-3-L2", "Q-3-L3").map { id ->
            KnowledgePoint.QuestionType(
                id = id,
                level = 3,
                part = Skill.LISTENING,
                name = testTitle(id, id, id),
                questionCount = 10,
                examWeight = 0.142857,
            )
        }
        val sections = listOf(
            DrillSection("section-Q-3-L1", Skill.LISTENING, mapOf("Q-3-L1" to listOf("l1-a", "l1-b"))),
            DrillSection("section-Q-3-L2", Skill.LISTENING, mapOf("Q-3-L2" to listOf("l2-a", "l2-b"))),
            DrillSection("section-Q-3-L3", Skill.LISTENING, mapOf("Q-3-L3" to listOf("l3-a", "l3-b"))),
        )

        val state = drillsState(
            level = 3,
            courseId = "hsk3",
            questionTypes = qtypes,
            sections = sections,
            rates = emptyList(),
        )
        val part = state.parts.single()

        // 一个部分三张分项卷时，每个题型各自保留自己的题（不再只剩最后一张）。
        assertEquals(listOf("Q-3-L1", "Q-3-L2", "Q-3-L3"), part.qtypes.map { it.qtypeId })
        assertEquals(listOf(2, 2, 2), part.qtypes.map { it.itemCount })
        assertEquals(6, part.questionCount)
        assertEquals(
            listOf("l1-a", "l1-b", "l2-a", "l2-b", "l3-a", "l3-b"),
            part.itemIds,
        )
        assertEquals(
            "v2:items:drill:listening|l1-a,l1-b,l2-a,l2-b,l3-a,l3-b",
            assertNotNull(drillWholePlayId("hsk3", part)),
        )
        assertNull(drillWholePlayId("", part))
        assertNull(drillWholePlayId("hsk3", part.copy(itemIds = emptyList())))
    }

    @Test
    fun 模型从考纲与分项卷汇总三组题型() = runTest {
        val state = DrillsModel(fullPrepRepositories()).load(3)

        assertTrue(state.loaded)
        assertTrue(state.hasContent)
        assertEquals(3, state.parts.size)
        assertEquals("hsk3", state.courseId)
        // 听 2 个题型、读 2 个、写 2 个（V-15 的假考纲）。
        assertEquals(2, state.parts[0].qtypes.size)
        assertEquals(2, state.parts[1].qtypes.size)
        assertEquals(2, state.parts[2].qtypes.size)
        // 书写卷里 10 道「看图写汉字」正好是建议里的 10 题；它正确率最低，是最弱题型。
        val writing = state.parts[2]
        val weakest = writing.qtypes.single { it.weakest }
        assertEquals("Q-3-writing-2", weakest.qtypeId)
        assertEquals(10, weakest.itemCount)
        assertEquals(10, writing.questionCount)
        assertTrue(writing.wholeSetEnabled)
    }

    @Test
    fun 没有题型时为空状态() {
        val state = drillsState(
            level = 9,
            courseId = "",
            questionTypes = emptyList(),
            sections = emptyList(),
            rates = emptyList(),
        )

        assertTrue(state.loaded)
        assertFalse(state.hasContent)
        assertEquals(0, state.parts.size)
    }

    @Test
    fun 考纲题型不在听说写三个部分时不显示() {
        val speaking = KnowledgePoint.QuestionType(id = "Q-3-speaking", level = 3, part = Skill.SPEAKING, questionCount = 5)

        val state = drillsState(
            level = 3,
            courseId = "hsk3",
            questionTypes = listOf(speaking),
            sections = emptyList(),
            rates = emptyList(),
        )

        assertFalse(state.hasContent)
        assertEquals(0, state.parts.size)
    }
}
