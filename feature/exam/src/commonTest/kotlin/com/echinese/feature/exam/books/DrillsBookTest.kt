package com.echinese.feature.exam.books

import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.studyroom.StudyRoomConfig
import com.echinese.core.model.syllabus.Skill
import com.echinese.feature.exam.prep.PrepStrings
import com.echinese.feature.exam.prep.fullPrepRepositories
import com.echinese.feature.exam.prep.noGoalRepositories
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * B-3 题型专项书：章节 = 听 / 读 / 写，每行一个题型（正确率与「最弱」标记），
 * 底部「练这些 · n」对当前部分的题计数；数据用 V-15 / V-16 的假仓库，不联网。
 */
class DrillsBookTest {
    private val strings = Strings(Langs.ID, listOf(PrepStrings, DesignStrings, BooksStrings))
    private val book = StudyRoomConfig.DEFAULT.books.first { it.id == DRILLS_BOOK_TYPE }

    @Test
    fun 文案三语一致() {
        assertTrue(BooksStrings.problems().isEmpty(), BooksStrings.problems().toString())
    }

    @Test
    fun 章节按听读写且默认选第一个() = runTest {
        val state = DrillsBookModel(fullPrepRepositories()).load()

        assertTrue(state.loaded)
        assertFalse(state.goalMissing)
        assertEquals(3, state.level)
        val page = drillsBookPage(book, state, null, strings)
        assertEquals(listOf("Mendengar", "Membaca", "Menulis"), page.tabs.map { it.label })
        assertTrue(page.tabs.first().selected)
        assertEquals("HSK 3 · 6 tipe soal", page.caption)
        assertEquals(listOf("Q-3-listening-1", "Q-3-listening-2"), page.rows.map { it.id })
        assertEquals("2 soal · 68%", page.rows[0].meta)
        assertEquals("Latihan · 3", page.practiceText)
        assertTrue(page.practiceEnabled)
    }

    @Test
    fun 最弱题型在写作章节里标出() = runTest {
        val state = DrillsBookModel(fullPrepRepositories()).load()

        val page = drillsBookPage(book, state, Skill.WRITING, strings)
        val weakest = page.rows.single { it.weak }

        assertEquals("Q-3-writing-2", weakest.id)
        assertEquals("Paling lemah", weakest.note)
        assertEquals("10 soal · 18%", weakest.meta)
        assertEquals(0.18f, weakest.mastery, 0.001f)
        assertEquals("Latihan · 10", page.practiceText)
        // 写作章节的两个题型里只有正确率最低的那个被标为最弱。
        assertEquals(listOf("Q-3-writing-2"), page.rows.filter { it.weak }.map { it.id })
    }

    @Test
    fun 没有目标时显示引导不显示假数据() = runTest {
        val state = DrillsBookModel(noGoalRepositories()).load()

        assertTrue(state.loaded)
        assertTrue(state.goalMissing)
        val page = drillsBookPage(book, state, null, strings)
        assertTrue(page.tabs.isEmpty())
        assertTrue(page.rows.isEmpty())
        assertEquals("", page.caption)
        assertFalse(page.practiceEnabled)
    }

    @Test
    fun 封面说明是听读写() = runTest {
        val status = DrillsBook(fullPrepRepositories()).status(book)

        assertEquals("Mendengar · Membaca · Menulis", status.caption)
    }
}
