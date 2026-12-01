package com.echinese.feature.exam.books

import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.Langs
import com.echinese.core.model.studyroom.StudyRoomConfig
import com.echinese.feature.exam.prep.PrepStrings
import com.echinese.feature.exam.prep.fullPrepRepositories
import com.echinese.feature.exam.prep.mockRows
import com.echinese.feature.exam.prep.testMockPapers
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * B-3 模考书：封面说明「n 套 · 最高 m」、每行「上次分数 · 时长」、做过的卷才有「报告」，
 * 书名头的预计分数从现有 ScoreRoute 进；数据用 V-15 的假仓库，不联网。
 */
class PapersBookTest {
    private val strings = Strings(Langs.ID, listOf(PrepStrings, DesignStrings, BooksStrings))
    private val book = StudyRoomConfig.DEFAULT.books.first { it.id == PAPERS_BOOK_TYPE }

    @Test
    fun 封面说明写套数与最高分() {
        val papers = mockRows(testMockPapers)

        assertEquals("3 set · tertinggi 138", papersCaption(papers, strings))
        assertEquals(
            "3 set · belum pernah",
            papersCaption(mockRows(testMockPapers.map { it.copy(lastResult = null) }), strings),
        )
        assertEquals("0 set · belum pernah", papersCaption(emptyList(), strings))
    }

    @Test
    fun 每行写上次分数与时长() {
        val papers = mockRows(testMockPapers)

        assertEquals("Terakhir 138 poin · 85 menit", paperRowMeta(papers.first { it.id == "mock-hsk3-1" }, strings))
        assertEquals("70 soal · sekitar 85 menit", paperRowMeta(papers.first { it.id == "mock-hsk3-2" }, strings))
    }

    @Test
    fun 只有做过的卷才有报告动作() = runTest {
        val state = PapersBookModel(fullPrepRepositories()).load()

        assertTrue(state.loaded)
        assertFalse(state.goalMissing)
        assertEquals(3, state.level)
        assertEquals(142.0, state.estimate?.total)
        val page = papersBookPage(book, state, strings)
        assertEquals(3, page.rows.size)
        assertEquals(listOf("Laporan"), page.rows.mapNotNull { it.action })
        assertEquals("mock-hsk3-1", page.rows.first { it.action != null }.id)
        assertEquals("3 set · tertinggi 138", page.caption)
    }

    @Test
    fun 书名头的预计分数行() = runTest {
        val estimate = PapersBookModel(fullPrepRepositories()).load().estimate

        assertEquals("Perkiraan 142 / 300", papersScoreText(estimate, strings))
        assertEquals("Skor perkiraan", papersScoreText(null, strings))
    }

    @Test
    fun 封面状态与页面一致() = runTest {
        val status = PapersBook(fullPrepRepositories()).status(book)

        assertEquals("3 set · tertinggi 138", status.caption)
    }
}
