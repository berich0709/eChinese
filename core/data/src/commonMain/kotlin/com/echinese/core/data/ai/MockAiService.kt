package com.echinese.core.data.ai

import com.echinese.core.data.api.AiService
import com.echinese.core.model.ai.AiText
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiQuota
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.ai.AiScenario
import com.echinese.core.model.play.Step
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject

/**
 * 演示用的 AI 老师（林老师）：预设回复 + 逐字流出，不联网、不加依赖。
 * 接入服务端代理后只替换本类，AiService 契约和界面不动。
 *
 * - 流式方法先检查离线 / 次数：离线第一块 [AiChunk.Failed]（Offline），次数用完是 QuotaExceeded；
 *   成功时若干 Delta（情景对话可能有 Correction），最后 Done。每次成功的流式请求消耗一次 quota。
 * - 情景对话按 `context.scenarioId` 走脚本；opening 由 [scenarios] 提供，reply 不重复发。
 * - thread / append / clearThread 是内存实现，以后换数据库时接口不变。
 *
 * @param online 网络状态（AppGraph 传 platform.device.online）
 * @param clock 注入的时钟；[append] 的消息缺 id / 时间时用它补齐
 * @param limit AI 次数上限；null 表示演示版不限
 */
class MockAiService(
    private val online: StateFlow<Boolean>,
    private val clock: Clock,
    limit: Int? = null,
) : AiService {
    private val _quota = MutableStateFlow(AiQuota(used = 0, limit = limit))
    override val quota: StateFlow<AiQuota> = _quota

    private val threads = MutableStateFlow<Map<String, List<AiMessage>>>(emptyMap())
    private val threadLock = Mutex()
    private val quotaLock = Mutex()
    private var seq = 0

    /** AI 课文每次生成轮换一篇，换一篇再调用时不会拿到同一篇。 */
    private var readingTurn = 0

    override fun reply(history: List<AiMessage>, context: AiContext): Flow<AiChunk> = flow {
        val failure = begin()
        if (failure != null) {
            emit(AiChunk.Failed(failure))
            return@flow
        }
        val userText = lastUserText(history)
        val script = context.scenarioId?.takeIf { it.isNotBlank() }?.let { ScenarioScripts.byId(it) }
        if (script != null) {
            val reply = script.reply(history, userText, context.lang)
            reply.correction?.let { emit(AiChunk.Correction(it)) }
            emitText(reply.text)
        } else {
            emitText(presetReply(routeIntent(userText), userText, context.lang))
        }
    }

    override fun explain(
        step: Step,
        response: JsonObject?,
        answerText: String?,
        context: AiContext,
    ): Flow<AiChunk> = flow {
        val failure = begin()
        if (failure != null) {
            emit(AiChunk.Failed(failure))
            return@flow
        }
        emitText(explainText(step, answerText, context.lang))
    }

    /**
     * AI 插槽（产品设计 v1，sop/19 第 08 节）：按配置的 capability 给预设回复，逐字流出。
     * explain / correct 固定三栏，summary 两三句；上下文读 payload，语言读 context.lang。
     */
    override fun slot(slot: String, capability: String, context: AiContext, payload: JsonObject): Flow<AiChunk> = flow {
        val failure = begin()
        if (failure != null) {
            emit(AiChunk.Failed(failure))
            return@flow
        }
        emitText(slotReply(slot, capability, context, payload))
    }

    override suspend fun scenarios(courseId: String): List<AiScenario> {
        // 演示内容覆盖六个情景大类（sop/21 第 03 节）；AiScenario 没有 courseId 字段，先统一返回。
        return ScenarioScripts.scenarios()
    }

    /**
     * AI 课文：离线返回 null；按 HSK 级别挑最接近的一篇，之后每次调用轮换到下一篇（「换一篇」）。
     * knownWordCount 只数课文用词表 [MockReadingTexts.samples] 与 knownWords 的交集，不把单字硬凑成词。
     */
    override suspend fun readingText(context: AiContext, knownWords: List<String>): AiText? {
        if (!online.value) return null
        val level = context.hskLevel.orEmpty().filter { it.isDigit() }.toIntOrNull() ?: 1
        val base = MockReadingTexts.nearestIndex(level)
        val index = base + readingTurn
        readingTurn += 1
        return MockReadingTexts.textAt(index, context.lang, knownWords)
    }

    /**
     * 精选课文：按级别给最近的一篇，不消耗次数、离线也能读（页面在 AI 生成失败时用它兜底）。
     * knownWordCount 用空词表计算（契约不带学过的词；界面只用于离线兜底，不展示「用了几个学过的词」）。
     */
    override suspend fun curatedTexts(context: AiContext): List<AiText> {
        val level = context.hskLevel.orEmpty().filter { it.isDigit() }.toIntOrNull() ?: 1
        return listOf(MockReadingTexts.forLevel(level, context.lang))
    }

    override fun thread(threadId: String): Flow<List<AiMessage>> = threads.map { it[threadId].orEmpty() }

    override suspend fun append(threadId: String, message: AiMessage) {
        threadLock.withLock {
            val stored = normalize(message)
            val current = threads.value[threadId].orEmpty()
            threads.value = threads.value + (threadId to (current + stored).sortedBy { it.atMs })
        }
    }

    override suspend fun clearThread(threadId: String) {
        threadLock.withLock {
            threads.value = threads.value - threadId
        }
    }

    /** 离线 / 次数检查与扣次数放在同一个锁里，避免并发请求超发。 */
    private suspend fun begin(): AiFailure? = quotaLock.withLock {
        when {
            !online.value -> AiFailure.Offline
            quota.value.exhausted -> AiFailure.QuotaExceeded
            else -> {
                _quota.value = quota.value.copy(used = quota.value.used + 1)
                null
            }
        }
    }

    private fun lastUserText(history: List<AiMessage>): String =
        history.lastOrNull { it.role == AiRole.User }?.text.orEmpty()

    private fun normalize(message: AiMessage): AiMessage {
        if (message.id.isNotBlank() && message.atMs > 0) return message
        val now = clock.nowMs()
        return message.copy(
            id = message.id.ifBlank { "m-$now-${seq++}" },
            atMs = if (message.atMs > 0) message.atMs else now,
        )
    }

    /** 每 40ms 发 2–4 个字符，最后发 Done；测试用 TestScope 虚拟时间。 */
    private suspend fun FlowCollector<AiChunk>.emitText(text: String) {
        val safe = fitReply(text)
        var offset = 0
        var index = 0
        while (offset < safe.length) {
            val remaining = safe.length - offset
            val size = when {
                remaining <= 4 -> remaining
                remaining == 5 -> 3
                else -> CHUNK_SIZES[index % CHUNK_SIZES.size]
            }
            delay(CHUNK_DELAY_MS)
            emit(AiChunk.Delta(safe.substring(offset, offset + size)))
            offset += size
            index++
        }
        emit(AiChunk.Done)
    }

    private companion object {
        const val CHUNK_DELAY_MS = 40L
        val CHUNK_SIZES = intArrayOf(3, 2, 4)
    }
}
