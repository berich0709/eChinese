package com.echinese.feature.practice.studyroom

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * B-7 错题本分组：
 * - 章节「按课 / 按题型」，状态只有「待复习 / 已复习」（已掌握 = 已复习），不给分数；
 * - 按题型用最近那道错题的 qtypeId，题型名来自考纲 questionTypes，找不到时归「其他」；
 * - 行展开后的 AI 插槽 payload 带 pointId / lastWrongItemId。
 */
class MistakesGroupsTest {
    private val lessons = bookLessons(studyRoomOutline(), studyRoomProgress())
    private val qtypeOfItem: Map<String, String> = studyRoomLessons().values
        .flatMap { it.sections }
        .flatMap { it.items }
        .mapNotNull { item -> item.qtypeId?.let { item.id to it } }
        .toMap()

    private fun entries() = mistakeEntries(studyRoomReviewedStates(), lessons, qtypeOfItem)

    @Test
    fun 错题条目含已复习_按最近更新时间倒序() {
        val entries = entries()
        assertEquals(listOf("W-3", "G-1", "W-2", "W-1"), entries.map { it.pointId })
        assertFalse(entries.first { it.pointId == "W-3" }.reviewed)
        assertTrue(entries.first { it.pointId == "W-1" }.reviewed)
        assertEquals("Q-1", entries.first { it.pointId == "W-1" }.lastWrongItemId)
    }

    @Test
    fun 按课分组_每组一个课序号_没有课的最后() {
        val groups = mistakeGroups(entries(), MistakesChapter.Lesson)
        assertEquals(listOf("lesson:1", "lesson:2", "lesson:3", "lesson:5"), groups.map { it.key })
        assertEquals(listOf(1, 2, 3, 5), groups.map { it.lessonOrder })
        assertTrue(groups.all { it.entries.size == 1 })
    }

    @Test
    fun 按题型分组_用最近错题的题型_组内保持最近顺序() {
        val groups = mistakeGroups(entries(), MistakesChapter.Qtype)
        assertEquals(listOf("qtype:Q-3-L1", "qtype:Q-3-R1", "qtype:Q-3-W1"), groups.map { it.key })
        assertEquals(listOf("W-2", "W-1"), groups.first().entries.map { it.pointId })
        assertEquals(listOf("Q-3-R1" to "W-3"), groups[1].entries.map { it.qtypeId to it.pointId })
    }

    @Test
    fun 找不到题型或所属课时归其他() {
        val loose = mistakeEntries(studyRoomReviewedStates(), emptyMap(), emptyMap())
        assertEquals(listOf("lesson:other"), mistakeGroups(loose, MistakesChapter.Lesson).map { it.key })
        assertEquals(listOf("qtype:other"), mistakeGroups(loose, MistakesChapter.Qtype).map { it.key })
    }

    @Test
    fun 状态只有待复习和已复习() {
        val entries = entries().associateBy { it.pointId }
        assertEquals("studyroom.mistakes.status.reviewed", mistakeStatusKey(entries.getValue("W-1")))
        assertEquals("studyroom.mistakes.status.pending", mistakeStatusKey(entries.getValue("W-2")))
    }

    @Test
    fun 页面按题型分组时给标题行与状态标签() = runBlocking {
        val repos = studyRoomRepositories(states = studyRoomReviewedStates(), qtypes = studyRoomQtypes())
        val model = MistakesBookModel(repos)
        model.selectChapter(MistakesChapter.Qtype)
        val state = model.state.first { it.loaded && it.chapter == MistakesChapter.Qtype }

        assertEquals(4, state.total)
        assertEquals(3, state.pending)
        assertEquals(3, state.rows.count { it.header })
        assertEquals(4, state.rows.count { !it.header })
        assertEquals("group:qtype:Q-3-L1", state.rows.first().id)
        assertEquals("Mendengarkan", state.rows.first().hanzi)
        assertEquals("2 soal", state.rows.first().meta)
        val reviewed = state.rows.first { it.id == "W-1" }
        assertEquals("studyroom.mistakes.status.reviewed", reviewed.tagKey)
        val pending = state.rows.first { it.id == "W-2" }
        assertEquals("studyroom.mistakes.status.pending", pending.tagKey)
        assertTrue(pending.expandable)
    }

    @Test
    fun 展开行记录考点与最近错题() = runBlocking {
        val repos = studyRoomRepositories(states = studyRoomReviewedStates(), qtypes = studyRoomQtypes())
        val model = MistakesBookModel(repos)
        assertEquals(null, model.state.first { it.loaded }.expandedId)

        model.toggleExpanded("W-2")
        val opened = model.state.first { it.loaded && it.expandedId == "W-2" }
        assertTrue(opened.rows.first { it.id == "W-2" }.expanded)
        assertEquals("Q-2", opened.wrongItemIds["W-2"])

        model.toggleExpanded("W-2")
        assertEquals(null, model.state.first { it.loaded }.expandedId)
    }

    @Test
    fun AI插槽payload带考点与最近错题() {
        val payload = notebookPayload("W-2", "Q-2")
        assertEquals(JsonPrimitive("W-2"), payload["pointId"])
        assertEquals(JsonPrimitive("Q-2"), payload["lastWrongItemId"])

        val noItem = notebookPayload("W-9", null)
        assertEquals(JsonPrimitive("W-9"), noItem["pointId"])
        assertTrue("lastWrongItemId" !in noItem)
    }

    @Test
    fun 切章节重置展开行() = runBlocking {
        val repos = studyRoomRepositories(states = studyRoomReviewedStates(), qtypes = studyRoomQtypes())
        val model = MistakesBookModel(repos)
        model.toggleExpanded("W-2")
        model.selectChapter(MistakesChapter.Qtype)
        assertEquals(null, model.state.first { it.loaded && it.chapter == MistakesChapter.Qtype }.expandedId)
    }
}
