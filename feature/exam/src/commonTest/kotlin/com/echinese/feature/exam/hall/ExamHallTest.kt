package com.echinese.feature.exam.hall

import com.echinese.core.data.exam.ClaimAttemptDto
import com.echinese.core.data.exam.ExamApi
import com.echinese.core.data.exam.ExamApiException
import com.echinese.core.data.exam.ExamAttemptDetailDto
import com.echinese.core.data.exam.ExamAttemptListItemDto
import com.echinese.core.data.exam.ExamAttemptResultDto
import com.echinese.core.data.exam.ExamAttemptReviewDto
import com.echinese.core.data.exam.ExamAttemptStateDto
import com.echinese.core.data.exam.ExamDetailDto
import com.echinese.core.data.exam.ExamSummaryDto
import com.echinese.core.data.exam.PrepareAttemptDto
import com.echinese.core.data.exam.SaveAnswersRequestDto
import com.echinese.core.data.exam.SaveAnswersResponseDto
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.LocalizedText
import com.echinese.feature.exam.prep.ExamPrepStrings
import com.echinese.feature.exam.prep.fullPrepRepositories
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExamHallTest {
    @Test
    fun examV6StringTablesHaveThreeLanguageParity() {
        assertTrue(ExamHallStrings.problems().isEmpty(), ExamHallStrings.problems().joinToString())
        assertTrue(ExamPrepStrings.problems().isEmpty(), ExamPrepStrings.problems().joinToString())
    }

    @Test
    fun filterExamHallPapersSeparatesMockSectionAndUnit() {
        val papers = listOf(
            ExamHallPaperItem("p1", 1, "mock", LocalizedText(mapOf("zh" to "全真卷 1")), 40, 40, 156, true, false),
            ExamHallPaperItem("p2", 1, "section", LocalizedText(mapOf("zh" to "听力专项")), 20, 15, null, false, false),
            ExamHallPaperItem("p3", 1, "unit_test", LocalizedText(mapOf("zh" to "阶段测")), 15, 10, null, false, false),
        )
        assertEquals(3, filterExamHallPapers(papers, ExamHallFilter.All).size)
        assertEquals(listOf("p1"), filterExamHallPapers(papers, ExamHallFilter.Mock).map { it.id })
        assertEquals(listOf("p2"), filterExamHallPapers(papers, ExamHallFilter.Section).map { it.id })
        assertEquals(listOf("p3"), filterExamHallPapers(papers, ExamHallFilter.Unit).map { it.id })
    }

    @Test
    fun `接入云端考试API时大厅只展示服务端考试绝不混入本地Mock卷`() = runTest {
        val cloudOnly = listOf(
            ExamSummaryDto("ex_cloud_1", "HSK 1 全真模考", questionCount = 20, totalDurationSeconds = 1800, totalScore = 200.0),
            ExamSummaryDto("ex_cloud_2", "HSK 2 专项训练", questionCount = 12, totalDurationSeconds = 900, totalScore = 100.0),
        )
        val repos = fullPrepRepositories().copy(examApi = HallStubExamApi(publicResult = { cloudOnly }))

        val state = loadLearnerExamHallState(repos, signedIn = false)

        assertTrue(state.loaded)
        assertFalse(state.failed)
        assertEquals(listOf("ex_cloud_1", "ex_cloud_2"), state.exams.map { it.id })
        assertTrue(state.exams.all { it.isOnline }, "真实模式下考试大厅不应出现本地离线试卷")
    }

    @Test
    fun `接入云端考试API且拉取失败时返回错误态不悄悄降级成本地Mock卷`() = runTest {
        val repos = fullPrepRepositories().copy(
            examApi = HallStubExamApi(publicResult = { throw ExamApiException(0, message = "offline") }),
        )

        val state = loadLearnerExamHallState(repos, signedIn = false)

        assertTrue(state.loaded)
        assertTrue(state.failed)
        assertTrue(state.exams.isEmpty())
    }

    @Test
    fun `未配置云端考试API的纯Mock模式仍正常加载本地试卷`() = runTest {
        val repos = fullPrepRepositories().copy(examApi = null)

        val state = loadLearnerExamHallState(repos, signedIn = false)

        assertTrue(state.loaded)
        assertFalse(state.failed)
        assertTrue(state.exams.isNotEmpty())
        assertTrue(state.exams.all { !it.isOnline })
    }

    private class HallStubExamApi(
        private val publicResult: suspend () -> List<ExamSummaryDto> = { emptyList() },
        private val examsResult: suspend () -> List<ExamSummaryDto> = publicResult,
    ) : ExamApi {
        override suspend fun publicExams(maxPages: Int): List<ExamSummaryDto> = publicResult()
        override suspend fun exams(maxPages: Int): List<ExamSummaryDto> = examsResult()
        override suspend fun exam(examId: String): ExamDetailDto = error("unused")
        override suspend fun prepare(examId: String): PrepareAttemptDto = error("unused")
        override suspend fun start(attemptId: String, sessionId: String): ExamAttemptStateDto = error("unused")
        override suspend fun claim(attemptId: String): ClaimAttemptDto = error("unused")
        override suspend fun attempts(maxPages: Int): List<ExamAttemptListItemDto> = emptyList()
        override suspend fun attempt(attemptId: String, sessionId: String?): ExamAttemptDetailDto = error("unused")
        override suspend fun paper(attemptId: String): JsonObject = error("unused")
        override suspend fun saveAnswers(attemptId: String, request: SaveAnswersRequestDto): SaveAnswersResponseDto = error("unused")
        override suspend fun finishPart(attemptId: String, partId: String, sessionId: String): ExamAttemptStateDto = error("unused")
        override suspend fun submit(attemptId: String, sessionId: String): ExamAttemptStateDto = error("unused")
        override suspend fun result(attemptId: String): ExamAttemptResultDto = error("unused")
        override suspend fun review(attemptId: String): ExamAttemptReviewDto = error("unused")
        override suspend fun reviewContent(attemptId: String): JsonObject = error("unused")
        override fun mediaUrl(attemptId: String, assetId: String): String = ""
    }
}
