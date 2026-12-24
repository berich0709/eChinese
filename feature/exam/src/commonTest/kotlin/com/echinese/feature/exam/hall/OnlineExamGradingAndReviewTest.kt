package com.echinese.feature.exam.hall

import com.echinese.core.data.api.MemoryAccount
import com.echinese.core.data.api.MemorySettings
import com.echinese.core.data.api.NoEntitlements
import com.echinese.core.data.api.NoEvents
import com.echinese.core.data.api.NoLookup
import com.echinese.core.data.api.NoPlay
import com.echinese.core.data.api.NoResume
import com.echinese.core.data.api.NoUiStrings
import com.echinese.core.data.api.DefaultConfig
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.content.CachedCourseRepository
import com.echinese.core.data.content.CachedSyllabusRepository
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.exam.ExamApi
import com.echinese.core.data.exam.ExamAttemptDetailDto
import com.echinese.core.data.exam.ExamAttemptListItemDto
import com.echinese.core.data.exam.ExamAttemptResultDto
import com.echinese.core.data.exam.ExamAttemptReviewDto
import com.echinese.core.data.exam.ExamAttemptStateDto
import com.echinese.core.data.exam.ExamDetailDto
import com.echinese.core.data.exam.ExamGradingProgressDto
import com.echinese.core.data.exam.ExamObjectiveScoreDto
import com.echinese.core.data.exam.ExamReviewPointDto
import com.echinese.core.data.exam.ExamRubricBreakdownDto
import com.echinese.core.data.exam.ExamSummaryDto
import com.echinese.core.data.exam.PrepareAttemptDto
import com.echinese.core.data.exam.SaveAnswersRequestDto
import com.echinese.core.data.exam.SaveAnswersResponseDto
import com.echinese.core.data.study.LocalStudyRepository
import com.echinese.core.data.study.MemoryStudyStore
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.account.Session
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class OnlineExamGradingAndReviewTest {

    @Test
    fun `写作等待老师评分awaiting_teacher时立即结束轮询并进入客观题初评结果态`() = runTest {
        var resultCalls = 0
        val fakeApi = object : StubExamApi() {
            override suspend fun result(attemptId: String): ExamAttemptResultDto {
                resultCalls += 1
                return ExamAttemptResultDto(
                    attemptId = attemptId,
                    examId = "exam_hsk3",
                    examTitle = "HSK 3 进阶冲刺模拟卷",
                    status = "grading",
                    result = null,
                    grading = ExamGradingProgressDto(
                        objective = ExamObjectiveScoreDto(score = 60.0, maxScore = 100.0),
                        writing = "awaiting_teacher",
                        pendingCount = 1,
                    ),
                )
            }
        }
        var current: OnlineExamPhase = OnlineExamPhase.Loading
        val poller = OnlineResultPoller(
            uiLang = { Langs.ZH },
            scope = this,
            pollIntervalMs = 0L,
            currentPhase = { current },
            emitPhase = { current = it },
        )
        poller.start(fakeApi, "att_putri", "HSK 3 进阶冲刺模拟卷")
        advanceUntilIdle()

        assertEquals(1, resultCalls, "awaiting_teacher 应在首次拉到后立即停止轮询")
        val phase = assertIs<OnlineExamPhase.Result>(current)
        assertNull(phase.result.result)
        assertEquals("awaiting_teacher", phase.result.grading?.writing)
        assertEquals(60.0, phase.result.grading?.objective?.score)
    }

    @Test
    fun `老师人工批改出分后逐题回看完整提取human评语与评分维度breakdown`() = runTest {
        val fakeApi = object : StubExamApi() {
            override suspend fun attempts(limit: Int): List<ExamAttemptListItemDto> = listOf(
                ExamAttemptListItemDto(
                    id = "att_kevin",
                    examId = "exam_hsk3",
                    examTitle = "HSK 3 进阶冲刺模拟卷",
                    status = "finalized",
                    total = 170.0,
                    maxTotal = 200.0,
                ),
            )

            override suspend fun review(attemptId: String): ExamAttemptReviewDto = ExamAttemptReviewDto(
                attemptId = attemptId,
                status = "finalized",
                reviewPolicy = "full",
                points = listOf(
                    ExamReviewPointDto(
                        questionId = "q_hsk3rw000004",
                        pointId = "ci_hsk3rw000004",
                        partId = "pt_writing",
                        sectionId = "se_writing",
                        number = 8,
                        outcome = "partial",
                        score = 85.0,
                        maxScore = 100.0,
                        source = "human",
                        breakdown = listOf(
                            ExamRubricBreakdownDto("rb_1", 34.0, 40.0),
                            ExamRubricBreakdownDto("rb_2", 25.0, 30.0),
                            ExamRubricBreakdownDto("rb_3", 26.0, 30.0),
                        ),
                        feedback = "经过写得很清楚，三个词都用上了。可以再写一两句他是什么样的人。",
                    ),
                ),
            )

            override suspend fun reviewContent(attemptId: String): JsonObject =
                EJson.decodeFromString(JsonObject.serializer(), """{"kind":"paper","contentSchemaVersion":2,"parts":[]}""")
        }

        val content = MockContentApi()
        val syllabus = CachedSyllabusRepository(content, null)
        val courses = CachedCourseRepository(content, null)
        val study = LocalStudyRepository(MemoryStudyStore(), courses, syllabus, Clock { 1_766_000_000_000L })
        val repos = Repositories(
            syllabus = syllabus,
            courses = courses,
            study = study,
            speech = com.echinese.core.data.mock.MockSpeechRepository(),
            play = NoPlay,
            events = NoEvents,
            lookup = NoLookup,
            account = MemoryAccount(Session(userId = "u-kevin", accessToken = "tok")),
            settings = MemorySettings(),
            entitlements = NoEntitlements,
            config = DefaultConfig,
            strings = NoUiStrings,
            resume = NoResume,
            examApi = fakeApi,
        )

        val state = loadAttemptReviewState(repos, paperId = "exam_hsk3", attemptId = "att_kevin", lang = Langs.ZH)
        assertTrue(state.loaded)
        val q = state.questions.single()
        assertEquals("human", q.gradingSource)
        assertEquals(85.0, q.score)
        assertEquals(100.0, q.maxScore)
        assertEquals(3, q.rubricBreakdown.size)
        assertTrue(q.teacherFeedback.orEmpty().contains("经过写得很清楚"))
    }

    private open class StubExamApi : ExamApi {
        override suspend fun publicExams(maxPages: Int): List<ExamSummaryDto> = emptyList()
        override suspend fun publicExam(examId: String): ExamDetailDto? = null
        override suspend fun exams(maxPages: Int): List<ExamSummaryDto> = emptyList()
        override suspend fun exam(examId: String): ExamDetailDto = error("unused")
        override suspend fun attempts(maxPages: Int): List<ExamAttemptListItemDto> = emptyList()
        override suspend fun prepare(examId: String): PrepareAttemptDto = error("unused")
        override suspend fun start(attemptId: String, sessionId: String): ExamAttemptStateDto = error("unused")
        override suspend fun claim(attemptId: String) = error("unused")
        override suspend fun attempt(attemptId: String, sessionId: String?): ExamAttemptDetailDto = error("unused")
        override suspend fun paper(attemptId: String): JsonObject = error("unused")
        override suspend fun saveAnswers(attemptId: String, request: SaveAnswersRequestDto): SaveAnswersResponseDto = error("unused")
        override suspend fun finishPart(attemptId: String, partId: String, sessionId: String): ExamAttemptStateDto = error("unused")
        override suspend fun submit(attemptId: String, sessionId: String): ExamAttemptStateDto = error("unused")
        override suspend fun result(attemptId: String): ExamAttemptResultDto = error("unused")
        override suspend fun review(attemptId: String): ExamAttemptReviewDto = error("unused")
        override suspend fun reviewContent(attemptId: String): JsonObject = error("unused")
        override fun mediaUrl(attemptId: String, assetId: String): String = assetId
    }
}
