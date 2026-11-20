package com.echinese.engine.lesson.ui.ai

import com.echinese.core.data.api.AiService
import com.echinese.core.model.ai.AiAdvice
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiQuota
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.ai.AiScenario
import com.echinese.core.model.content.Step
import com.echinese.core.model.learning.ProgressSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AiExplainControllerTest {
    @Test fun 打开时流式讲解并把完整回复写入线程() = runTest {
        val service = FakeAiService(explainText = listOf("Menu", " itu", " daftar makanan."))
        val controller = AiExplainController(service, this)

        controller.open(request())
        advanceUntilIdle()

        assertEquals(listOf("Menu itu daftar makanan."), controller.state.messages.map { it.text })
        assertEquals(AiRole.Assistant, controller.state.messages.single().role)
        assertFalse(controller.state.busy)
        assertEquals(1, service.explainCalls)
        val appended = service.appended.single()
        assertEquals("explain/s1", appended.first)
        assertEquals("Menu itu daftar makanan.", appended.second.text)
    }

    @Test fun 已有线程时直接显示历史且不重新请求讲解() = runTest {
        val history = listOf(AiMessage("m1", AiRole.Assistant, "Penjelasan lama.", 1))
        val service = FakeAiService().apply { seed("explain/s1", history) }
        val controller = AiExplainController(service, this)

        controller.open(request())
        advanceUntilIdle()

        assertEquals(history, controller.state.messages)
        assertFalse(controller.state.busy)
        assertEquals(0, service.explainCalls)
        assertEquals(0, service.replyCalls)
    }

    @Test fun 追问走reply并写入用户与老师两条消息() = runTest {
        val service = FakeAiService()
        val controller = AiExplainController(service, this)
        controller.open(request())
        advanceUntilIdle()

        controller.onInputChange("  contoh lain  ")
        controller.send()
        advanceUntilIdle()

        assertEquals(1, service.replyCalls)
        assertEquals(3, service.appended.size)
        assertEquals(AiRole.User, service.appended[1].second.role)
        assertEquals("contoh lain", service.appended[1].second.text)
        assertEquals("Balasan: contoh lain", service.appended[2].second.text)
        assertEquals(3, controller.state.messages.size)
        assertEquals("Balasan: contoh lain", controller.state.messages.last().text)
        assertFalse(controller.state.busy)
    }

    @Test fun 讲解失败时显示失败原因并可以重试() = runTest {
        val service = FakeAiService(explainFailure = AiFailure.QuotaExceeded)
        val controller = AiExplainController(service, this)

        controller.open(request())
        advanceUntilIdle()
        assertEquals(AiFailure.QuotaExceeded, controller.state.failure)
        assertTrue(controller.state.messages.isEmpty())
        assertFalse(controller.state.busy)

        controller.retry()
        advanceUntilIdle()
        assertEquals(2, service.explainCalls)
        assertEquals(AiFailure.QuotaExceeded, controller.state.failure)
        assertFalse(controller.state.busy)
    }

    @Test fun 线程最后一条是用户消息时自动补回复() = runTest {
        val history = listOf(AiMessage("m1", AiRole.User, "kenapa?", 1))
        val service = FakeAiService().apply { seed("explain/s1", history) }
        val controller = AiExplainController(service, this)

        controller.open(request())
        advanceUntilIdle()

        assertEquals(1, service.replyCalls)
        assertEquals(2, controller.state.messages.size)
        assertEquals("Balasan: kenapa?", controller.state.messages.last().text)
    }

    @Test fun 空白输入不发送也不消耗请求() = runTest {
        val service = FakeAiService()
        val controller = AiExplainController(service, this)
        controller.open(request())
        advanceUntilIdle()

        controller.onInputChange("   ")
        controller.send()
        advanceUntilIdle()

        assertEquals(0, service.replyCalls)
        assertEquals("   ", controller.state.input)
    }

    private fun request() = AiExplainRequest(
        stepId = "s1",
        step = Step(id = "s1", type = "ai_test"),
        response = null,
        answerText = "菜单",
        lang = "id",
    )
}

/**
 * 测试用 AI 服务：流式回复是一次性同步发出的（测试里不需要 delay），
 * 线程按 [seed] 预置，append 记录调用顺序。
 */
private class FakeAiService(
    private val explainText: List<String> = listOf("Penjelasan."),
    private val explainFailure: AiFailure? = null,
    private val replyPrefix: String = "Balasan: ",
) : AiService {
    override val quota: MutableStateFlow<AiQuota> = MutableStateFlow(AiQuota())
    var explainCalls = 0
        private set
    var replyCalls = 0
        private set
    val appended = mutableListOf<Pair<String, AiMessage>>()
    private val threads = mutableMapOf<String, List<AiMessage>>()

    fun seed(threadId: String, messages: List<AiMessage>) {
        threads[threadId] = messages
    }

    override fun explain(
        step: Step,
        response: JsonObject?,
        answerText: String?,
        context: AiContext,
    ): Flow<AiChunk> {
        explainCalls++
        return stream(explainFailure, explainText)
    }

    override fun reply(history: List<AiMessage>, context: AiContext): Flow<AiChunk> {
        replyCalls++
        val last = history.lastOrNull { it.role == AiRole.User }?.text.orEmpty()
        return stream(null, listOf(replyPrefix + last))
    }

    private fun stream(failure: AiFailure?, parts: List<String>): Flow<AiChunk> = flow {
        if (failure != null) {
            emit(AiChunk.Failed(failure))
            return@flow
        }
        parts.forEach { emit(AiChunk.Delta(it)) }
        emit(AiChunk.Done)
    }

    override suspend fun scenarios(courseId: String): List<AiScenario> = emptyList()

    override suspend fun advice(courseId: String, snapshot: ProgressSnapshot, context: AiContext): AiAdvice =
        AiAdvice(text = "")

    override fun thread(threadId: String): Flow<List<AiMessage>> = flowOf(threads[threadId].orEmpty())

    override suspend fun append(threadId: String, message: AiMessage) {
        appended += threadId to message
        threads[threadId] = threads[threadId].orEmpty() + message
    }

    override suspend fun clearThread(threadId: String) {
        threads.remove(threadId)
    }
}
