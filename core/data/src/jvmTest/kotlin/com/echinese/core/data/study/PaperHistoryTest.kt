package com.echinese.core.data.study

import com.echinese.core.model.study.PaperResult
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * V-16：交卷成绩保留最近两次（P23 报告要「和上次比」）。
 *
 * 直接测存储层：每次交卷覆盖「最近一次」，把上一次挪到 prev；同一天内连续两次交卷也能比。
 */
class PaperHistoryTest {

    @Test
    fun 交卷保留最近两次成绩() {
        val store = MemoryStudyStore()

        savePaperResult(store, PAPER_ID, result(total = 121.0, atMs = 1_000))
        assertEquals(listOf(121.0), loadPaperResults(store, PAPER_ID).map { it.total })

        savePaperResult(store, PAPER_ID, result(total = 138.0, atMs = 2_000))
        assertEquals(listOf(138.0, 121.0), loadPaperResults(store, PAPER_ID).map { it.total })
        assertEquals(138.0, loadPaperResult(store, PAPER_ID)?.total)

        // 第三次交卷只留最近两条：150 / 138，121 不再保留。
        savePaperResult(store, PAPER_ID, result(total = 150.0, atMs = 3_000))
        assertEquals(listOf(150.0, 138.0), loadPaperResults(store, PAPER_ID).map { it.total })
    }

    @Test
    fun 没交过卷时历史为空() {
        assertEquals(emptyList(), loadPaperResults(MemoryStudyStore(), PAPER_ID))
        assertEquals(emptyList(), loadPaperResults(MemoryStudyStore(), "other-paper"))
    }

    @Test
    fun 分数与交卷时间原样读回() {
        val store = MemoryStudyStore()
        val saved = result(total = 138.0, atMs = 2_000)

        savePaperResult(store, PAPER_ID, saved)

        assertEquals(saved, loadPaperResults(store, PAPER_ID).single())
    }

    private fun result(total: Double, atMs: Long): PaperResult = PaperResult(
        paperId = PAPER_ID,
        total = total,
        totalMax = 300.0,
        parts = mapOf("listening" to 49.0, "reading" to 60.0, "writing" to 29.0),
        atMs = atMs,
        isEstimate = true,
        weakPointIds = listOf("G-3-量词-01"),
    )

    private companion object {
        const val PAPER_ID = "mock-hsk3-1"
    }
}
