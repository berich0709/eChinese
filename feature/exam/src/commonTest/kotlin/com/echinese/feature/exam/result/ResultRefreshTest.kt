package com.echinese.feature.exam.result

import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.Langs
import com.echinese.engine.exam.api.ExamResult
import com.echinese.feature.exam.ExamModel
import com.echinese.feature.exam.ExamStrings
import com.echinese.feature.exam.PaperRowState
import com.echinese.feature.exam.paperSubtitle
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 成绩回写后的考试 Tab 数据：重新进入考试 Tab 时 ExamModel 会按仓库重新组装状态，
 * 列表行应变成「已完成 · 分数」，预估分取最近一次模考成绩。
 */
class ResultRefreshTest {
    private val now = 1_795_600_000_000L

    @Test
    fun 交卷回写后列表显示已完成分数且预估分更新() = runTest {
        val clock = FakeClock(now)
        val repos = mockRepositories(clock)
        val examResult = ExamResult(
            paperId = "pp-hsk4-m2",
            total = 190,
            totalMax = 300,
            passed = true,
            sections = emptyList(),
            items = emptyMap(),
            pendingItemIds = emptyList(),
            durationSec = 5880,
        )

        ResultRecorder(repos.papers).record(examResult)
        val state = ExamModel(repos, clock).state.first()
        val row = state.mockPapers.first { it.summary.id == "pp-hsk4-m2" }

        assertEquals(PaperRowState.Completed, row.state)
        assertEquals(190, row.summary.lastScore)
        assertEquals(true, row.summary.lastPassed)
        val strings = Strings(Langs.ID, listOf(ExamStrings, DesignStrings))
        assertEquals("Selesai · 190 / 300 · Lulus", paperSubtitle(row, state.totalMax, strings))
        assertEquals(190, state.predictedScore)
        assertEquals(300, state.totalMax)
    }
}
