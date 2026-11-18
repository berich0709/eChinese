package com.echinese.feature.practice

import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PracticeModelTest {
    @Test
    fun 预计用时按每题25秒向上取整到分钟() {
        assertEquals(0, estimatedReviewMinutes(0))
        assertEquals(1, estimatedReviewMinutes(1))
        assertEquals(1, estimatedReviewMinutes(2))
        assertEquals(2, estimatedReviewMinutes(3))
        assertEquals(6, estimatedReviewMinutes(14))
        assertEquals(25, estimatedReviewMinutes(60))
    }

    @Test
    fun 项数为负数时按零处理() {
        assertEquals(0, estimatedReviewMinutes(-3))
    }

    @Test
    fun 界面状态用同一规则计算复习分钟() {
        assertEquals(6, PracticeUiState(dueToday = 14).reviewMinutes)
        assertEquals(0, PracticeUiState(dueToday = 0).reviewMinutes)
    }

    @Test
    fun 从Mock仓库读出三个数量() = runTest {
        val model = PracticeModel(mockRepositories(Clock { 0L }))
        val state = model.state.first()
        assertEquals(14, state.dueToday)
        assertEquals(9, state.wrongCount)
        assertEquals(126, state.wordCount)
        assertEquals(6, state.reviewMinutes)
    }
}
