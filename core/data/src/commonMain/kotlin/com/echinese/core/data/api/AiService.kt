package com.echinese.core.data.api

import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiQuota
import com.echinese.core.model.ai.AiScenario
import com.echinese.core.model.ai.AiText
import com.echinese.core.model.play.Step
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonObject

/**
 * ★ AI 老师服务（讨论记录第 21 轮）。正式实现走服务端代理（密钥不进客户端、模型可换）；
 * 演示阶段用 Mock（预设回复 + 逐字流出）。
 *
 * - 所有流式方法：离线时第一块就是 [AiChunk.Failed]（Offline），次数用完是 QuotaExceeded；
 *   正常时若干 [AiChunk.Delta] / [AiChunk.Correction]，最后一块是 [AiChunk.Done]。每次成功的请求消耗一次 [quota]。
 * - 对话按线程保存在本机（[thread] / [append]），离线也能翻看。线程 id 约定：`free`（自由问答）、
 *   `scenario/<scenarioId>`（情景对话）、`explain/<stepId>`（课时讲解追问）。
 */
interface AiService {
    val quota: StateFlow<AiQuota>

    /** 一轮对话：[history] 是整段对话（最后一条是本轮用户消息），流式返回老师的回复。 */
    fun reply(history: List<AiMessage>, context: AiContext): Flow<AiChunk>

    /**
     * 讲解一道题：为什么对 / 错、关键词的意思、一个类似例句。
     * [response] 是用户作答（插件的结构化 JSON，可能为空）；[answerText] 是标准答案的可读文字。
     */
    fun explain(step: Step, response: JsonObject?, answerText: String?, context: AiContext): Flow<AiChunk>

    /** 某门课可用的情景对话（按单元顺序）。 */
    suspend fun scenarios(courseId: String): List<AiScenario>


    /** 本机保存的对话线程（按时间顺序）。 */
    fun thread(threadId: String): Flow<List<AiMessage>>

    suspend fun append(threadId: String, message: AiMessage)

    suspend fun clearThread(threadId: String)

    /**
     * AI 课文：按 [context] 的级别，只用 [knownWords]（学过的词，汉字）生成一篇；新词不超过 2 个。
     * 离线或失败时返回 null（界面改用内置精选课文或提示需要联网）。
     */
    suspend fun readingText(context: AiContext, knownWords: List<String>): AiText? = null

    /** 老师审核过的精选课文（离线或 AI 不可用时用），按级别筛；本机内置，不消耗次数。 */
    suspend fun curatedTexts(context: AiContext): List<AiText> = emptyList()

    /**
     * AI 插槽的统一入口：[slot] / [capability] 见 AiSlots / AiCapabilities；[payload] 是插槽给的上下文
     * （例如 step.after_answer：题目 id、用户作答、标准答案；session.complete：本次作答摘要）。流式返回，约定同上。
     * 默认实现返回 Unavailable（界面不显示卡片）。
     */
    fun slot(slot: String, capability: String, context: AiContext, payload: JsonObject): Flow<AiChunk> =
        kotlinx.coroutines.flow.flowOf(AiChunk.Failed(com.echinese.core.model.ai.AiFailure.Unavailable))
}
