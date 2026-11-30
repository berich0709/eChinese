package com.echinese.feature.practice.studyroom

import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.studyroom.StudyRoomConfig
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * B-1 错题本：只收最近答错、还没到「掌握」的考点（按最近更新时间倒序），
 * 行里用考点内容和大纲里的所属课，封面说明与书签来自待重做的题数。
 */
class MistakesBookTest {
    @Test
    fun 只收最近答错且还没掌握的考点_按最近更新时间倒序() {
        val states = mistakeStates(studyRoomStates())
        assertEquals(listOf("W-3", "G-1", "W-2"), states.map { it.pointId })
    }

    @Test
    fun 已经掌握的不进错题本() {
        val states = mapOf(
            "W-1" to KnowledgeState(pointId = "W-1", mastery = 0.9, lastWrongItemId = "Q-1", reps = 3),
            "W-3" to KnowledgeState(pointId = "W-3", mastery = 0.79, lastWrongItemId = "Q-3", reps = 3),
        )
        assertEquals(listOf("W-3"), mistakeStates(states).map { it.pointId })
    }

    @Test
    fun 没有答错记录的考点不进错题本() {
        val states = mapOf("W-2" to KnowledgeState(pointId = "W-2", mastery = 0.2, reps = 2))
        assertTrue(mistakeStates(states).isEmpty())
    }

    @Test
    fun 错题本的行用考点内容和大纲里的课() {
        val lessons = bookLessons(studyRoomOutline(), studyRoomProgress())
        val rows = mistakeRows(studyRoomStates(), studyRoomPoints().associateBy { it.id }, lessons)
        assertEquals(listOf("W-3", "G-1", "W-2"), rows.map { it.id })

        val word = rows.first { it.id == "W-3" }
        assertEquals("辣", word.hanzi)
        assertEquals("là", word.pinyin)
        assertEquals(3, word.lessonOrder)
        assertTrue(word.lessonLearned)

        val grammar = rows.first { it.id == "G-1" }
        assertEquals("因为……所以……", grammar.hanzi)
        assertEquals(5, grammar.lessonOrder)
        assertFalse(grammar.lessonLearned)
    }

    @Test
    fun 考点内容取不到时跳过这一行() {
        val lessons = bookLessons(studyRoomOutline(), studyRoomProgress())
        val rows = mistakeRows(studyRoomStates(), emptyMap(), lessons)
        assertTrue(rows.isEmpty())
    }

    @Test
    fun 封面说明是待重做的题数_有待办时挂书签() = runBlocking {
        val repos = studyRoomRepositories()
        val status = MistakesBook(repos).status(mistakesSpec())
        assertEquals("3 soal perlu diulang", status.caption)
        assertTrue(status.bookmark)
        assertEquals(null, status.progress)
    }

    @Test
    fun 没有错题时封面说明为0且不挂书签() = runBlocking {
        val repos = studyRoomRepositories(states = emptyMap())
        val status = MistakesBook(repos).status(mistakesSpec())
        assertEquals("0 soal perlu diulang", status.caption)
        assertFalse(status.bookmark)
    }

    @Test
    fun 状态读取失败时按零道处理不崩溃() = runBlocking {
        val repos = studyRoomRepositories(statesError = IllegalStateException("boom"))
        val status = MistakesBook(repos).status(mistakesSpec())
        assertEquals("0 soal perlu diulang", status.caption)
    }

    @Test
    fun 状态读取失败时页面按空数据渲染() = runBlocking {
        val repos = studyRoomRepositories(statesError = IllegalStateException("boom"))
        val state = MistakesBookModel(repos).state.first()
        assertTrue(state.loaded)
        assertTrue(state.rows.isEmpty())
        assertEquals(0, state.total)
    }

    private fun mistakesSpec() = StudyRoomConfig.DEFAULT.books.first { it.id == MISTAKES_BOOK_ID }
}
