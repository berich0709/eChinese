package com.echinese.feature.exam.hall

import com.echinese.core.data.exam.ClaimAttemptDto
import com.echinese.core.data.exam.ExamApi
import com.echinese.core.data.exam.ExamApiException
import com.echinese.core.data.exam.ExamAttemptAnswerDto
import com.echinese.core.data.exam.ExamAttemptComponentDto
import com.echinese.core.data.exam.ExamAttemptDetailDto
import com.echinese.core.data.exam.ExamAttemptListItemDto
import com.echinese.core.data.exam.ExamAttemptMediaDto
import com.echinese.core.data.exam.ExamAttemptPartStateDto
import com.echinese.core.data.exam.ExamAttemptResultDto
import com.echinese.core.data.exam.ExamAttemptReviewDto
import com.echinese.core.data.exam.ExamAttemptStateDto
import com.echinese.core.data.exam.ExamDetailDto
import com.echinese.core.data.exam.ExamPartSummaryDto
import com.echinese.core.data.exam.ExamResultPartDto
import com.echinese.core.data.exam.ExamResultValueDto
import com.echinese.core.data.exam.ExamReviewPointDto
import com.echinese.core.data.exam.ExamSummaryDto
import com.echinese.core.data.exam.PrepareAttemptDto
import com.echinese.core.data.exam.SaveAnswerResultDto
import com.echinese.core.data.exam.SaveAnswersRequestDto
import com.echinese.core.data.exam.SaveAnswersResponseDto
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.platform.api.Clock
import com.echinese.core.platform.api.MediaAsset
import com.echinese.core.platform.api.MediaCache
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class OnlineExamControllerTest {

    @Test
    fun 准备阶段发现不支持的组件版本直接提示需更新App() = runTest {
        val api = FakeOnlineExamApi(
            components = listOf(ExamAttemptComponentDto("choice", 1), ExamAttemptComponentDto("speaking-ai", 2)),
        )
        val controller = OnlineExamController(
            api = api,
            media = okMediaCache(),
            clock = Clock { 1_700_000_000_000L },
            uiLang = { Langs.ZH },
            scope = this,
            answerThrottleMs = 0L,
            resultPollIntervalMs = 0L,
        )
        controller.load("ex_1")
        advanceUntilIdle()

        val phase = assertIs<OnlineExamPhase.NeedAppUpdate>(controller.phase.value)
        assertEquals("speaking-ai", phase.unsupported.single().type)
        assertEquals(2, phase.unsupported.single().version)
    }

    @Test
    fun 完整正式考试闭环_准备开考保存接管交卷轮询出分与逐题解析() = runTest {
        val api = FakeOnlineExamApi(
            components = listOf(ExamAttemptComponentDto("choice", 1)),
        )
        val controller = OnlineExamController(
            api = api,
            media = okMediaCache(),
            clock = Clock { 1_700_000_000_000L },
            uiLang = { Langs.ZH },
            scope = this,
            answerThrottleMs = 0L,
            resultPollIntervalMs = 0L,
        )

        // 1. 准备
        controller.load("ex_1")
        advanceUntilIdle()
        val prep = assertIs<OnlineExamPhase.Preparing>(controller.phase.value)
        assertTrue(prep.mediaProgress.allOk)

        // 2. 开考
        controller.startExam()
        advanceUntilIdle()
        val running = assertIs<OnlineExamPhase.Running>(controller.phase.value)
        assertEquals("sess_1", running.sessionId)
        assertEquals(1, running.converted.questionMeta.size)

        // 3. 首次保存模拟网络失败 → 保留待重发；重试成功且 clientSeq 递增
        api.failNextSaveNetwork = true
        controller.onPluginAnswerChanged("q_1", buildJsonObject { put("answer", "o1") })
        advanceUntilIdle()
        assertEquals(AnswerSyncStatus.Failed, assertIs<OnlineExamPhase.Running>(controller.phase.value).syncStatus)

        controller.retrySyncAnswers()
        advanceUntilIdle()
        assertEquals(AnswerSyncStatus.Saved, assertIs<OnlineExamPhase.Running>(controller.phase.value).syncStatus)
        // attempt 恢复时服务端已有 clientSeq=1，因此新修改必须严格递增为 2。
        assertEquals(2, api.savedRequests.last().answers.single().clientSeq)

        // 4. 下一次保存触发 409 exam_session_replaced → 接管换新 sessionId 后继续发送
        api.failNextSaveSessionReplaced = true
        controller.onPluginAnswerChanged("q_1", buildJsonObject { put("answer", "o2") })
        advanceUntilIdle()
        val replaced = assertIs<OnlineExamPhase.Running>(controller.phase.value)
        assertTrue(replaced.sessionReplaced)

        controller.claimReplacedSession()
        advanceUntilIdle()
        val afterClaim = assertIs<OnlineExamPhase.Running>(controller.phase.value)
        assertFalse(afterClaim.sessionReplaced)
        assertEquals("sess_2", afterClaim.sessionId)
        assertEquals("sess_2", api.savedRequests.last().sessionId)
        assertEquals(3, api.savedRequests.last().answers.single().clientSeq)

        // 5. 交卷 → 第一次 result=null（判分中）→ 轮询出分并拉回看解析
        api.pendingResultPolls = 1
        controller.submitExam()
        advanceUntilIdle()

        val resultPhase = assertIs<OnlineExamPhase.Result>(controller.phase.value)
        assertEquals(100.0, resultPhase.result.result?.total)
        assertEquals(true, resultPhase.result.result?.passed)
        assertEquals(1, resultPhase.review?.points?.size)
        assertEquals("苹果", resultPhase.reviewDetails["q_1"]?.answerSummary)
        assertEquals(2, api.resultCallCount, "第 1 次 pending 后自动轮询第 2 次拿到成绩")
    }

    @Test
    fun 未验证邮箱403触发邮箱验证引导态() = runTest {
        val api = FakeOnlineExamApi(components = emptyList()).apply { failExamVerification = true }
        val controller = OnlineExamController(
            api = api,
            media = okMediaCache(),
            clock = Clock { 1_700_000_000_000L },
            uiLang = { "zh" },
            scope = this,
        )
        controller.load("ex_1")
        advanceUntilIdle()

        val err = assertIs<OnlineExamPhase.Error>(controller.phase.value)
        assertTrue(err.needsVerification)
        assertEquals("exam.hall.online.verify_required", err.messageKey)
        assertTrue(err.canRetry)
    }

    private fun okMediaCache(): MediaCache = object : MediaCache {
        override suspend fun prefetch(urls: List<String>, wifiOnly: Boolean): Int = urls.size
        override suspend fun prefetchAssets(assets: List<MediaAsset>, wifiOnly: Boolean): Int = assets.size
    }
}

private class FakeOnlineExamApi(
    private val components: List<ExamAttemptComponentDto>,
) : ExamApi {
    var failNextSaveNetwork = false
    var failNextSaveSessionReplaced = false
    var failExamVerification = false
    var pendingResultPolls = 0
    var resultCallCount = 0
    val savedRequests = mutableListOf<SaveAnswersRequestDto>()
    private var currentSession = "sess_1"

    private val attemptState = ExamAttemptStateDto(
        id = "at_1",
        examId = "ex_1",
        status = "in_progress",
        serverTime = "2026-12-01T08:00:00Z",
        startedAt = "2026-12-01T08:00:00Z",
        currentPartId = "pt_1",
        parts = listOf(
            ExamAttemptPartStateDto("pt_1", "2026-12-01T08:00:00Z", "2026-12-01T08:10:00Z", null),
        ),
    )

    override suspend fun exams(maxPages: Int): List<ExamSummaryDto> = listOf(ExamSummaryDto("ex_1", "HSK 1 正式考试"))

    override suspend fun exam(examId: String): ExamDetailDto {
        if (failExamVerification) {
            throw ExamApiException(ExamApiException.HTTP_FORBIDDEN, ExamApiException.CODE_CONTACT_VERIFICATION_REQUIRED)
        }
        return ExamDetailDto(
            id = examId,
            title = "HSK 1 正式考试",
            totalScore = 100.0,
            passLine = 60.0,
            parts = listOf(ExamPartSummaryDto("pt_1", mapOf("zh-Hans" to "阅读"), "countdown", 600, 1)),
        )
    }

    override suspend fun prepare(examId: String): PrepareAttemptDto = PrepareAttemptDto(
        attempt = attemptState.copy(status = "preparing"),
        sessionId = currentSession,
        media = listOf(ExamAttemptMediaDto("m_1", "image/png", 1024)),
        components = components,
    )

    override suspend fun start(attemptId: String, sessionId: String): ExamAttemptStateDto = attemptState

    override suspend fun claim(attemptId: String): ClaimAttemptDto {
        currentSession = "sess_2"
        return ClaimAttemptDto(currentSession)
    }

    override suspend fun attempts(maxPages: Int): List<ExamAttemptListItemDto> = emptyList()

    override suspend fun attempt(attemptId: String, sessionId: String?): ExamAttemptDetailDto = ExamAttemptDetailDto(
        id = attemptId,
        examId = "ex_1",
        status = "in_progress",
        serverTime = "2026-12-01T08:00:00Z",
        startedAt = "2026-12-01T08:00:00Z",
        currentPartId = "pt_1",
        parts = attemptState.parts,
        answers = listOf(
            ExamAttemptAnswerDto("q_1", buildJsonObject { put("selectedOptionIds", EJson.parseToJsonElement("""["o1"]""")) }, 1, "2026-12-01T08:00:10Z"),
        ),
    )

    override suspend fun paper(attemptId: String): JsonObject = EJson.parseToJsonElement(
        """
        {
          "id": "pp_1", "kind": "paper", "subject": "zh",
          "title": {"zh-Hans": "HSK 1 正式考试"}, "contentSchemaVersion": 2,
          "parts": [{
            "id": "pt_1", "title": {"zh-Hans": "阅读"}, "maxScore": 100,
            "timing": {"mode": "countdown", "seconds": 600},
            "sections": [{
              "id": "se_1", "pointScore": 100,
              "items": [{
                "id": "q_1", "kind": "question",
                "stem": {"instruction": {"key": "stem.choose"}},
                "materials": [],
                "answer": {
                  "id": "ci_1", "type": "choice", "version": 1,
                  "payload": {
                    "mode": "single", "optionsLanguage": "source",
                    "options": [{"id": "o1", "text": "苹果"}, {"id": "o2", "text": "香蕉"}]
                  }
                }
              }]
            }]
          }]
        }
        """.trimIndent(),
    ).jsonObject

    override suspend fun saveAnswers(attemptId: String, request: SaveAnswersRequestDto): SaveAnswersResponseDto {
        if (failNextSaveNetwork) {
            failNextSaveNetwork = false
            throw ExamApiException(0, message = "network")
        }
        if (failNextSaveSessionReplaced) {
            failNextSaveSessionReplaced = false
            throw ExamApiException(ExamApiException.HTTP_CONFLICT, ExamApiException.CODE_SESSION_REPLACED)
        }
        savedRequests += request
        return SaveAnswersResponseDto(
            results = request.answers.map { SaveAnswerResultDto(it.questionId, "saved") },
            attempt = attemptState,
        )
    }

    override suspend fun finishPart(attemptId: String, partId: String, sessionId: String): ExamAttemptStateDto = attemptState

    override suspend fun submit(attemptId: String, sessionId: String): ExamAttemptStateDto =
        attemptState.copy(status = "submitted")

    override suspend fun result(attemptId: String): ExamAttemptResultDto {
        resultCallCount += 1
        val finalized = resultCallCount > pendingResultPolls
        return ExamAttemptResultDto(
            attemptId = attemptId,
            examId = "ex_1",
            examTitle = "HSK 1 正式考试",
            status = if (finalized) "finalized" else "submitted",
            reviewPolicy = "full",
            result = if (finalized) {
                ExamResultValueDto(
                    total = 100.0,
                    maxTotal = 100.0,
                    passLine = 60.0,
                    passed = true,
                    parts = listOf(ExamResultPartDto("pt_1", mapOf("zh-Hans" to "阅读"), 100.0, 100.0)),
                )
            } else {
                null
            },
        )
    }

    override suspend fun review(attemptId: String): ExamAttemptReviewDto = ExamAttemptReviewDto(
        attemptId = attemptId,
        status = "finalized",
        reviewPolicy = "full",
        points = listOf(ExamReviewPointDto("q_1", "ci_1", "pt_1", "se_1", 1, "correct", 100.0, 100.0)),
    )

    override suspend fun reviewContent(attemptId: String): JsonObject = EJson.parseToJsonElement(
        """
        {
          "id": "pp_1", "kind": "paper", "subject": "zh",
          "title": {"zh-Hans": "HSK 1 正式考试"}, "contentSchemaVersion": 2,
          "parts": [{
            "id": "pt_1", "title": {"zh-Hans": "阅读"}, "maxScore": 100,
            "timing": {"mode": "countdown", "seconds": 600},
            "sections": [{
              "id": "se_1", "pointScore": 100,
              "items": [{
                "id": "q_1", "kind": "question",
                "stem": {"instruction": {"key": "stem.choose"}},
                "materials": [],
                "answer": {
                  "id": "ci_1", "type": "choice", "version": 1,
                  "payload": {
                    "mode": "single", "optionsLanguage": "source",
                    "options": [{"id": "o1", "text": "苹果"}, {"id": "o2", "text": "香蕉"}],
                    "correctOptionIds": ["o1"]
                  }
                },
                "explanation": {"zh-Hans": "正确答案是苹果。"}
              }]
            }]
          }]
        }
        """.trimIndent(),
    ).jsonObject

    override fun mediaUrl(attemptId: String, assetId: String): String = "https://api.test/v1/exam/attempts/$attemptId/media/$assetId"
}
