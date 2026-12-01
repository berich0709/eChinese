package com.echinese.core.model.ai

import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.route.Route
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * AI 老师的协议模型（讨论记录第 21 轮）。AI 是一个角色：课时里的鼓励、答错讲解、聊天都是同一位老师。
 * 所有 AI 调用经服务端代理，客户端只认这些模型和 core:data 的 AiService；回复文字是内容，不是界面文案。
 */
@Serializable
enum class AiRole {
    @SerialName("user") User,
    @SerialName("assistant") Assistant,
}

/** 对话里的一条消息。[correction] 是老师对用户上一句中文的纠正（情景对话里常见）。 */
@Serializable
data class AiMessage(
    val id: String,
    val role: AiRole,
    val text: String,
    val atMs: Long,
    val correction: AiCorrection? = null,
)

/** 纠正：用户原句、改正后的句子、一句说明（跟随讲解语言）。 */
@Serializable
data class AiCorrection(
    val original: String,
    val corrected: String,
    val note: String? = null,
)

/** 流式回复的一块：文字增量、纠正、结束、失败。界面按到达顺序拼接 [Delta]。 */
sealed interface AiChunk {
    data class Delta(val text: String) : AiChunk
    data class Correction(val correction: AiCorrection) : AiChunk
    data object Done : AiChunk
    data class Failed(val reason: AiFailure) : AiChunk
}

/** 失败原因：离线、次数用完（权益）、服务不可用。界面据此给出不同提示。 */
enum class AiFailure { Offline, QuotaExceeded, Unavailable }

/**
 * 一次请求的上下文：讲解语言、学生等级、当前课程；情景对话带 [scenarioId]。
 * 服务端据此限定回答范围（只用学生等级以内的词汇）。
 */
data class AiContext(
    val lang: LangCode,
    val hskLevel: String? = null,
    val courseId: String? = null,
    val scenarioId: String? = null,
)

/**
 * 情景对话：按单元话题角色扮演（如「在饭馆」AI 扮服务员）。
 * [opening] 是 AI 的第一句中文；[goals] 是用户要完成的小目标（点一份菜、问价格……），界面显示为清单。
 */
@Serializable
data class AiScenario(
    val id: String,
    val title: LocalizedText,
    val aiRole: LocalizedText,
    val userRole: LocalizedText,
    val goals: List<LocalizedText> = emptyList(),
    val opening: String,
    val hskLevel: String? = null,
    /** 对应的课程单元节点 id；学完这个单元后推荐。 */
    val unitId: String? = null,
)

/** AI 次数（权益）：[limit] 为 null 表示不限。 */
@Serializable
data class AiQuota(
    val used: Int = 0,
    val limit: Int? = null,
) {
    val exhausted: Boolean get() = limit != null && used >= limit
}

/**
 * AI 课文（产品设计 v1，docs/sop/19 第 06 节）：按用户级别、只用学过的词生成的一篇短文或对话。
 * [sentences] 逐句（中文 + 拼音 + 讲解语言翻译）；[newWords] 是不超过 2 个的新词（界面标金线）；[questions] 读后单选题。
 */
@Serializable
data class AiText(
    val id: String,
    val title: String,
    val sentences: List<AiTextSentence>,
    val newWords: List<String> = emptyList(),
    val questions: List<AiTextQuestion> = emptyList(),
    /** 用了多少个学过的词（界面显示「用了你学过的 n 个词」）。 */
    val knownWordCount: Int = 0,
)

@Serializable
data class AiTextSentence(val zh: String, val pinyin: String = "", val translation: String = "")

@Serializable
data class AiTextQuestion(val prompt: String, val options: List<String>, val answerIndex: Int)
