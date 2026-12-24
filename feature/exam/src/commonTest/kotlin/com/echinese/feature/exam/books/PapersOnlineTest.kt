package com.echinese.feature.exam.books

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
import com.echinese.core.model.account.Session
import com.echinese.feature.exam.prep.fullPrepRepositories
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PapersOnlineTest {

    @Test
    fun booksStrings三语键完全一致() {
        assertTrue(BooksStrings.problems().isEmpty(), BooksStrings.problems().joinToString())
    }

    @Test
    fun 已登录时合并正式考试与进行中作答和历史成绩() = runTest {
        val api = StubOnlineExamApi(
            examsResult = {
                listOf(
                    ExamSummaryDto("ex_1", "HSK 1 正式模考"),
                    ExamSummaryDto("ex_2", "HSK 2 正式模考"),
                )
            },
            attemptsResult = {
                listOf(
                    ExamAttemptListItemDto("at_active", "ex_1", "HSK 1 正式模考", "in_progress"),
                    ExamAttemptListItemDto("at_done", "ex_2", "HSK 2 正式模考", "finalized", total = 175.0, maxTotal = 200.0),
                )
            },
        )
        val repos = fullPrepRepositories().copy(examApi = api)
        repos.account.signIn(Session(userId = "u1", guest = false, accessToken = "tok"))

        val state = PapersBookModel(repos).load()
        assertEquals(3, state.papers.size, "本地演示卷仍并列保留")
        assertEquals(2, state.onlineExams.size)
        assertEquals("at_active", state.onlineExams[0].activeAttemptId)
        assertNull(state.onlineExams[1].activeAttemptId)
        assertEquals("at_done", state.onlineExams[1].latestCompletedAttemptId)
        assertEquals(175.0, state.onlineExams[1].latestScore)
    }

    @Test
    fun 后端返回404或403以及游客或离线时静默降级只显示本地演示卷() = runTest {
        val signedIn = Session(userId = "u1", guest = false, accessToken = "tok")
        val guest = Session(userId = "u-guest", guest = true)

        // 404 未部署 exam 模块
        val api404 = StubOnlineExamApi(
            examsResult = { throw ExamApiException(ExamApiException.HTTP_NOT_FOUND, ExamApiException.CODE_NOT_FOUND) },
        )
        val repos404 = fullPrepRepositories().copy(examApi = api404)
        repos404.account.signIn(signedIn)
        val state404 = PapersBookModel(repos404).load()
        assertTrue(state404.onlineExams.isEmpty())
        assertEquals(3, state404.papers.size)

        // 403 无权限
        val api403 = StubOnlineExamApi(
            examsResult = { throw ExamApiException(ExamApiException.HTTP_FORBIDDEN, "forbidden") },
        )
        assertTrue(loadOnlineExamRows(api403, signedIn).isEmpty())

        // 离线 network status = 0
        val apiOffline = StubOnlineExamApi(
            examsResult = { throw ExamApiException(0, message = "network") },
        )
        assertTrue(loadOnlineExamRows(apiOffline, signedIn).isEmpty())

        // 游客走公开接口，不请求需鉴权的 exams()；公开接口空时静默降级
        var called = false
        val apiGuest = StubOnlineExamApi(
            examsResult = {
                called = true
                listOf(ExamSummaryDto("ex_1", "HSK 1"))
            },
        )
        assertTrue(loadOnlineExamRows(apiGuest, guest).isEmpty())
        assertTrue(!called)
    }

    @Test
    fun 游客态调用publicExams展示多语标题与题数时长及格线摘要并标记需登录() = runTest {
        val guest = Session(userId = "u-guest", guest = true)
        var authedCalled = false
        var publicCalled = false
        val api = StubOnlineExamApi(
            publicExamsResult = {
                publicCalled = true
                listOf(
                    ExamSummaryDto(
                        id = "ex_pub_2",
                        title = "HSK 2 正式模考",
                        localizedTitle = mapOf("zh-Hans" to "HSK 2 正式模考", "en" to "HSK 2 Official Mock", "id" to "Ujian Resmi HSK 2"),
                        tags = listOf("hsk2"),
                        totalScore = 200.0,
                        passLine = 120.0,
                        partCount = 2,
                        questionCount = 60,
                        totalDurationSeconds = 3300,
                    ),
                )
            },
            examsResult = {
                authedCalled = true
                emptyList()
            },
        )

        val rows = loadOnlineExamRows(api, guest)
        assertTrue(publicCalled)
        assertTrue(!authedCalled)
        assertEquals(1, rows.size)
        val row = rows.single()
        assertTrue(row.requiresLogin)
        assertEquals("Ujian Resmi HSK 2", row.displayTitle("id"))
        assertEquals("HSK 2 Official Mock", row.displayTitle("en"))
        assertEquals("HSK 2 正式模考", row.displayTitle("zh"))
        assertEquals(60, row.questionCount)
        assertEquals(3300, row.totalDurationSeconds)
        assertEquals(120.0, row.passLine)

        val zhStrings = com.echinese.core.designsystem.i18n.Strings("zh", listOf(BooksStrings))
        assertEquals("60 题 · 55 分钟 · 及格线 120", onlineExamMetaText(row, zhStrings))
        val idStrings = com.echinese.core.designsystem.i18n.Strings("id", listOf(BooksStrings))
        assertEquals("60 soal · 55 menit · Lulus 120", onlineExamMetaText(row, idStrings))
    }
}

private class StubOnlineExamApi(
    private val publicExamsResult: suspend () -> List<ExamSummaryDto> = { emptyList() },
    private val examsResult: suspend () -> List<ExamSummaryDto> = { emptyList() },
    private val attemptsResult: suspend () -> List<ExamAttemptListItemDto> = { emptyList() },
) : ExamApi {
    override suspend fun publicExams(maxPages: Int): List<ExamSummaryDto> = publicExamsResult()
    override suspend fun exams(maxPages: Int): List<ExamSummaryDto> = examsResult()
    override suspend fun exam(examId: String): ExamDetailDto = error("unused")
    override suspend fun prepare(examId: String): PrepareAttemptDto = error("unused")
    override suspend fun start(attemptId: String, sessionId: String): ExamAttemptStateDto = error("unused")
    override suspend fun claim(attemptId: String): ClaimAttemptDto = error("unused")
    override suspend fun attempts(maxPages: Int): List<ExamAttemptListItemDto> = attemptsResult()
    override suspend fun attempt(attemptId: String, sessionId: String?): ExamAttemptDetailDto = error("unused")
    override suspend fun paper(attemptId: String): JsonObject = error("unused")
    override suspend fun saveAnswers(attemptId: String, request: SaveAnswersRequestDto): SaveAnswersResponseDto = error("unused")
    override suspend fun finishPart(attemptId: String, partId: String, sessionId: String): ExamAttemptStateDto = error("unused")
    override suspend fun submit(attemptId: String, sessionId: String): ExamAttemptStateDto = error("unused")
    override suspend fun result(attemptId: String): ExamAttemptResultDto = error("unused")
    override suspend fun review(attemptId: String): ExamAttemptReviewDto = error("unused")
    override suspend fun reviewContent(attemptId: String): JsonObject = error("unused")
    override fun mediaUrl(attemptId: String, assetId: String): String = "https://api.test/media/$assetId"
}
