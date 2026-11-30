package com.echinese.feature.practice.studyroom

import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.MemoryState
import com.echinese.core.model.studyroom.StudyRoomConfig
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * B-1 生词本：只收已有作答（reps > 0）的词类考点，章节按级别，筛选 全部 / 没学 / 薄弱 / 已掌握。
 *
 * 三档的判定：没学 = 掌握度 < 0.5；薄弱 = 0.5–0.8；已掌握 = ≥ 0.8（或已熟悉）。
 * 生词本里每一行都答过题，所以「没学」是「答过但还没学会」，不是「没有任何作答」。
 */
class WordsBookTest {
    private fun view(filters: WordsFilters = WordsFilters()): WordsView = wordsBookView(
        points = studyRoomPoints(),
        states = studyRoomStates(),
        lessons = bookLessons(studyRoomOutline(), studyRoomProgress()),
        filters = filters,
        nowMs = STUDYROOM_NOW,
        preferredLevel = 3,
    )

    @Test
    fun 只收已有作答的词_没有作答的词不进生词本() {
        val words = view()
        assertEquals(8, words.total)
        assertTrue(words.rows.none { it.id == "W-9" })
    }

    @Test
    fun 字和语法不是生词本的行() {
        val ids = view().levels.flatMap { level ->
            wordsBookView(
                points = studyRoomPoints(),
                states = studyRoomStates(),
                lessons = bookLessons(studyRoomOutline(), studyRoomProgress()),
                filters = WordsFilters(level = level),
                nowMs = STUDYROOM_NOW,
                preferredLevel = 3,
            ).rows.map { it.id }
        }
        assertTrue(ids.none { it == "C-1" || it == "G-1" })
    }

    @Test
    fun 章节按级别_默认当前级别() {
        val words = view()
        assertEquals(listOf(1, 2, 3), words.levels)
        assertEquals(3, words.level)
    }

    @Test
    fun 当前章节的行按课的顺序_找不到课的排最后() {
        val words = view()
        assertEquals(listOf("菜", "点菜", "辣", "便宜", "结账"), words.rows.map { it.hanzi })
        assertEquals(5, words.counts[WordFilter.All])
    }

    @Test
    fun 切到低级别只显示那一级的词() {
        val words = view(WordsFilters(level = 2))
        assertEquals(2, words.level)
        assertEquals(2, words.counts[WordFilter.All])
        assertEquals(setOf("菜单", "服务员"), words.rows.map { it.hanzi }.toSet())
    }

    @Test
    fun 三档筛选的计数只算当前章节() {
        val words = view()
        assertEquals(5, words.counts[WordFilter.All])
        assertEquals(2, words.counts[WordFilter.New])
        assertEquals(2, words.counts[WordFilter.Weak])
        assertEquals(1, words.counts[WordFilter.Mastered])
    }

    @Test
    fun 筛没学只显示掌握度低于薄弱线的词() {
        val words = view(WordsFilters(filter = WordFilter.New))
        assertEquals(listOf("辣", "结账"), words.rows.map { it.hanzi })
    }

    @Test
    fun 筛薄弱显示零点五到零点八的词() {
        val words = view(WordsFilters(filter = WordFilter.Weak))
        assertEquals(listOf("点菜", "便宜"), words.rows.map { it.hanzi })
    }

    @Test
    fun 筛已掌握显示掌握线以上的词() {
        val words = view(WordsFilters(filter = WordFilter.Mastered))
        assertEquals(listOf("菜"), words.rows.map { it.hanzi })
    }

    @Test
    fun 页头统计按全部级别算() {
        val words = view()
        assertEquals(8, words.total)
        // 菜 0.85、菜单 0.9、多少钱 0.95 已掌握。
        assertEquals(3, words.mastered)
        assertEquals(5, words.weak)
        // 辣（昨天到期）和结账（两天前到期）。
        assertEquals(2, words.due)
    }

    @Test
    fun 掌握度分档的边界() {
        fun filterOf(mastery: Double, familiar: Boolean = false): WordFilter =
            wordFilterOf(KnowledgeState(pointId = "W", mastery = mastery, familiar = familiar))

        assertEquals(WordFilter.New, wordFilterOf(null))
        assertEquals(WordFilter.New, filterOf(0.0))
        assertEquals(WordFilter.New, filterOf(0.49))
        assertEquals(WordFilter.Weak, filterOf(0.5))
        assertEquals(WordFilter.Weak, filterOf(0.79))
        assertEquals(WordFilter.Mastered, filterOf(0.8))
        assertEquals(WordFilter.Mastered, filterOf(0.1, familiar = true))
    }

    @Test
    fun 到期判断() {
        assertTrue(isDue(KnowledgeState(pointId = "W", due = STUDYROOM_NOW), STUDYROOM_NOW))
        assertFalse(isDue(KnowledgeState(pointId = "W", due = STUDYROOM_NOW + 1), STUDYROOM_NOW))
        assertFalse(isDue(KnowledgeState(pointId = "W", state = MemoryState.NEW), STUDYROOM_NOW))
        assertFalse(isDue(null, STUDYROOM_NOW))
    }

    @Test
    fun 封面说明是词数与到期数_进度是已掌握比例() = runBlocking {
        val repos = studyRoomRepositories()
        val status = WordsBook(repos) { STUDYROOM_NOW }.status(wordsSpec())
        assertEquals("8 kata · 2 jatuh tempo", status.caption)
        assertEquals(3f / 8f, status.progress)
        assertTrue(status.bookmark)
    }

    @Test
    fun 没有作答时封面没有进度也不挂书签() = runBlocking {
        val repos = studyRoomRepositories(states = emptyMap())
        val status = WordsBook(repos) { STUDYROOM_NOW }.status(wordsSpec())
        assertEquals("0 kata · 0 jatuh tempo", status.caption)
        assertEquals(null, status.progress)
        assertFalse(status.bookmark)
    }

    @Test
    fun 状态读取失败时页面按空数据渲染() = runBlocking {
        val repos = studyRoomRepositories(statesError = IllegalStateException("boom"))
        val state = WordsBookModel(repos) { STUDYROOM_NOW }.state.first()
        assertTrue(state.loaded)
        assertTrue(state.view.rows.isEmpty())
        assertEquals(0, state.view.total)
    }

    private fun wordsSpec() = StudyRoomConfig.DEFAULT.books.first { it.id == WORDS_BOOK_ID }
}
