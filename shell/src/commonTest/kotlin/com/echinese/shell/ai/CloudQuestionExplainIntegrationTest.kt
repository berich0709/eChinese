package com.echinese.shell.ai

import com.echinese.core.data.ai.CloudAiDiagnosticReportDto
import com.echinese.core.data.ai.CloudAiError
import com.echinese.core.data.ai.CloudAiErrorKind
import com.echinese.core.data.ai.CloudAiExplainChips
import com.echinese.core.data.ai.CloudAiQuestionExplainExampleDto
import com.echinese.core.data.ai.CloudAiQuestionExplainRequest
import com.echinese.core.data.ai.CloudAiQuestionExplainResponseDto
import com.echinese.core.data.ai.CloudAiQuestionExplainWordDto
import com.echinese.core.data.ai.CloudAiQuotaResponseDto
import com.echinese.core.data.ai.CloudAiQuotaSnapshotDto
import com.echinese.core.data.ai.CloudAiResult
import com.echinese.core.data.ai.CloudLearningAiApi
import com.echinese.core.data.api.AiService
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.Langs
import com.echinese.core.model.account.Session
import com.echinese.core.model.ai.AiCapabilities
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiQuota
import com.echinese.core.model.ai.AiScenario
import com.echinese.core.model.ai.AiSlots
import com.echinese.core.model.play.Step
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** REQ-024：ShellAiSlotHost 真实后端错题追问 + 剩余配额 + 429 配额耗尽 + 404/未登录/本地 Mock 无缝回退单测。 */
class CloudQuestionExplainIntegrationTest {

    private val strings = Strings(Langs.ZH, listOf(AiSlotStrings))
    private val authedSession = Session(userId = "u-1", accessToken = "tok.sig")
    private val guestSession = Session(userId = "u-guest", guest = true, accessToken = "ignored")

    private val backendLessonPayload = buildJsonObject {
        put("courseId", "course-hsk3")
        put("contentVersion", "1.0.0")
        put("lessonId", "lesson-01")
        put("questionId", "q-real-1")
        put("answer", "opt-b")
        put("lang", "zh")
    }

    private val localMockPayload = buildJsonObject {
        put("stepId", "S-mock-1")
        put("answer", "A")
        put("expected", "B")
    }

    @Test
    fun payload解析正确区分真实后端课内题与模考回看题与本地Mock题() {
        val lessonReq = buildCloudQuestionExplainRequest(
            slot = AiSlots.STEP_AFTER_ANSWER,
            capability = AiCapabilities.EXPLAIN,
            payload = backendLessonPayload,
            fallbackCourseId = "fallback-course",
            explainLang = "zh",
        )
        assertIs<CloudAiQuestionExplainRequest.LessonQuestion>(lessonReq)
        assertEquals("course-hsk3", lessonReq.courseId)
        assertEquals("1.0.0", lessonReq.contentVersion)
        assertEquals("lesson-01", lessonReq.lessonId)
        assertEquals("q-real-1", lessonReq.questionId)
        assertEquals(CloudAiExplainChips.WHY_WRONG, lessonReq.chipId)
        assertEquals("zh-Hans", lessonReq.locale)

        val examPayload = buildJsonObject {
            put("attemptId", "att-88")
            put("lastWrongItemId", "q-exam-7")
            put("pointId", "pt-3")
        }
        val examReq = buildCloudQuestionExplainRequest(
            slot = AiSlots.NOTEBOOK_ITEM,
            capability = AiCapabilities.EXAMPLES,
            payload = examPayload,
            fallbackCourseId = "",
            explainLang = "id",
        )
        assertIs<CloudAiQuestionExplainRequest.ExamReview>(examReq)
        assertEquals("att-88", examReq.attemptId)
        assertEquals("q-exam-7", examReq.questionId)
        assertEquals("pt-3", examReq.pointId)
        assertEquals(CloudAiExplainChips.DAILY_EXAMPLES, examReq.chipId)
        assertEquals("id", examReq.locale)

        // 本地 Mock 题不含 contentVersion / lessonId -> 返回 null，触发本地回退
        assertNull(
            buildCloudQuestionExplainRequest(
                slot = AiSlots.STEP_AFTER_ANSWER,
                capability = AiCapabilities.EXPLAIN,
                payload = localMockPayload,
                fallbackCourseId = "hsk2",
                explainLang = "zh",
            ),
        )
        // 非错题插槽（如 text.sentence）不走 question-explain
        assertNull(
            buildCloudQuestionExplainRequest(
                slot = AiSlots.TEXT_SENTENCE,
                capability = AiCapabilities.EXPLAIN,
                payload = backendLessonPayload,
                fallbackCourseId = "hsk2",
                explainLang = "zh",
            ),
        )
    }

    @Test
    fun 已登录后端真题优先调云端并展示结构化错因与剩余配额() = runTest {
        var localCalls = 0
        var cloudCalls = 0
        val localAi = stubLocalAi { localCalls++; flowOf(AiChunk.Delta("local-mock"), AiChunk.Done) }
        val cloudAi = stubCloudAi {
            cloudCalls++
            CloudAiResult.Success(
                CloudAiQuestionExplainResponseDto(
                    chipId = CloudAiExplainChips.WHY_WRONG,
                    locale = "zh-Hans",
                    headline = "语序混淆",
                    explanation = "时间词应放在动词前。",
                    examples = listOf(CloudAiQuestionExplainExampleDto("我明天去。", "Wǒ míngtiān qù.", "I go tomorrow.")),
                    wordBreakdown = listOf(CloudAiQuestionExplainWordDto("明天", "míngtiān", meaning = "tomorrow")),
                    grammarWatchout = "不要把时间词放到句尾",
                    quota = CloudAiQuotaSnapshotDto(dailyLimit = 20, used = 5, remaining = 15),
                ),
            )
        }

        val outcome = resolveAiSlotContent(
            slot = AiSlots.STEP_AFTER_ANSWER,
            capability = AiCapabilities.EXPLAIN,
            payload = backendLessonPayload,
            explainLang = "zh",
            courseId = "course-hsk3",
            strings = strings,
            localAi = localAi,
            cloudLearningAi = cloudAi,
            session = authedSession,
        )

        val done = assertIs<SlotResultUi.Done>(outcome)
        assertEquals(1, cloudCalls)
        assertEquals(0, localCalls)
        assertTrue(done.text.contains("语序混淆"))
        assertTrue(done.text.contains("时间词应放在动词前"))
        assertTrue(done.text.contains("不要把时间词放到句尾"))
        assertTrue(done.text.contains("我明天去。"))
        assertEquals(15, done.quota?.remaining)
        assertEquals(20, done.quota?.dailyLimit)
        assertEquals(listOf(CloudAiExplainChips.DAILY_EXAMPLES, CloudAiExplainChips.WORD_BREAKDOWN), done.actionsOverride)
    }

    @Test
    fun 后端返回429配额耗尽直接提示配额不足而非回退Mock() = runTest {
        var localCalls = 0
        val localAi = stubLocalAi { localCalls++; flowOf(AiChunk.Delta("local-mock"), AiChunk.Done) }
        val cloudAi = stubCloudAi {
            CloudAiResult.Failure(CloudAiError(CloudAiErrorKind.QuotaExceeded, 429, "learning_ai_quota_exceeded"))
        }

        val outcome = resolveAiSlotContent(
            slot = AiSlots.STEP_AFTER_ANSWER,
            capability = AiCapabilities.EXPLAIN,
            payload = backendLessonPayload,
            explainLang = "zh",
            courseId = "course-hsk3",
            strings = strings,
            localAi = localAi,
            cloudLearningAi = cloudAi,
            session = authedSession,
        )

        val failed = assertIs<SlotResultUi.Failed>(outcome)
        assertEquals(AiFailure.QuotaExceeded, failed.failure)
        assertEquals(0, localCalls)
    }

    @Test
    fun 后端404或游客或本地Mock题无缝回退既有AiService() = runTest {
        var localCalls = 0
        var cloudCalls = 0
        val localAi = stubLocalAi { localCalls++; flowOf(AiChunk.Delta("local-fallback-reply"), AiChunk.Done) }
        val cloud404 = stubCloudAi {
            cloudCalls++
            CloudAiResult.Failure(CloudAiError(CloudAiErrorKind.NotFound, 404, "not_found"))
        }

        // 1. 云端 404 -> 回退本地 AiService
        val from404 = assertIs<SlotResultUi.Done>(
            resolveAiSlotContent(
                slot = AiSlots.STEP_AFTER_ANSWER,
                capability = AiCapabilities.EXPLAIN,
                payload = backendLessonPayload,
                explainLang = "zh",
                courseId = "course-hsk3",
                strings = strings,
                localAi = localAi,
                cloudLearningAi = cloud404,
                session = authedSession,
            ),
        )
        assertEquals("local-fallback-reply", from404.text)
        assertNull(from404.quota)
        assertEquals(1, cloudCalls)
        assertEquals(1, localCalls)

        // 2. 游客 -> 不发云端请求，直接回退本地 AiService
        val fromGuest = assertIs<SlotResultUi.Done>(
            resolveAiSlotContent(
                slot = AiSlots.STEP_AFTER_ANSWER,
                capability = AiCapabilities.EXPLAIN,
                payload = backendLessonPayload,
                explainLang = "zh",
                courseId = "course-hsk3",
                strings = strings,
                localAi = localAi,
                cloudLearningAi = cloud404,
                session = guestSession,
            ),
        )
        assertEquals("local-fallback-reply", fromGuest.text)
        assertEquals(1, cloudCalls, "游客不应触发云端请求")
        assertEquals(2, localCalls)

        // 3. 本地 Mock 题 -> 不发云端请求，直接走本地 AiService
        val fromMock = assertIs<SlotResultUi.Done>(
            resolveAiSlotContent(
                slot = AiSlots.STEP_AFTER_ANSWER,
                capability = AiCapabilities.EXPLAIN,
                payload = localMockPayload,
                explainLang = "zh",
                courseId = "hsk2",
                strings = strings,
                localAi = localAi,
                cloudLearningAi = cloud404,
                session = authedSession,
            ),
        )
        assertEquals("local-fallback-reply", fromMock.text)
        assertEquals(1, cloudCalls, "本地 Mock 题不应触发云端请求")
        assertEquals(3, localCalls)
        assertNotNull(fromMock.text)
    }

    private fun stubLocalAi(onSlot: () -> Flow<AiChunk>): AiService = object : AiService {
        override val quota: StateFlow<AiQuota> = MutableStateFlow(AiQuota(used = 0, limit = 10))
        override fun slot(slot: String, capability: String, context: AiContext, payload: JsonObject): Flow<AiChunk> = onSlot()
        override fun reply(history: List<AiMessage>, context: AiContext): Flow<AiChunk> = flowOf(AiChunk.Done)
        override fun explain(step: Step, response: JsonObject?, answerText: String?, context: AiContext): Flow<AiChunk> =
            flowOf(AiChunk.Done)
        override suspend fun scenarios(courseId: String): List<AiScenario> = emptyList()
        override fun thread(threadId: String): Flow<List<AiMessage>> = flowOf(emptyList())
        override suspend fun append(threadId: String, message: AiMessage) = Unit
        override suspend fun clearThread(threadId: String) = Unit
    }

    private fun stubCloudAi(
        onExplain: suspend (CloudAiQuestionExplainRequest) -> CloudAiResult<CloudAiQuestionExplainResponseDto>,
    ): CloudLearningAiApi = object : CloudLearningAiApi {
        override suspend fun quota(session: Session?): CloudAiResult<CloudAiQuotaResponseDto> = error("unused")
        override suspend fun explainQuestion(
            session: Session?,
            request: CloudAiQuestionExplainRequest,
        ): CloudAiResult<CloudAiQuestionExplainResponseDto> = onExplain(request)

        override suspend fun examDiagnostics(
            session: Session?,
            attemptId: String,
            locale: String,
            retryFailed: Boolean,
        ): CloudAiResult<CloudAiDiagnosticReportDto> = error("unused")
    }
}
