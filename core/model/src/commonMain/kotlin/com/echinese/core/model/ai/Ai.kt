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
    /** 情景大类（竞品借鉴 sop/21）：self_intro / food / shopping / transport / family / work；为空归「其他」。 */
    val category: String? = null,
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

/**
 * AI 插槽（产品设计 v1，docs/sop/19 第 08 节）：内容对象声明「这里可以放 AI」，后端配置决定每个插槽开哪种能力、给谁、每天几次，
 * 客户端只有一个统一的 AI 组件负责显示（designsystem slot 的 AiSlot）。关掉 AI 时所有插槽不显示，标准内容照常。
 */
object AiSlots {
    /** 任何一道题答完：纠错、再出一道类似的。 */
    const val STEP_AFTER_ANSWER = "step.after_answer"
    /** 口语、书写、造句：评分、逐句纠错。 */
    const val STEP_FREE_RESPONSE = "step.free_response"
    /** 课文与阅读的任意一句：解释、换个说法。 */
    const val TEXT_SENTENCE = "text.sentence"
    /** 词条页：更多例句、近义词辨析。 */
    const val ENTRY_DETAIL = "entry.detail"
    /** 课、练习、测评完成页：小结、下一步建议。 */
    const val SESSION_COMPLETE = "session.complete"
    /** 错题本、生词本的一条：讲错题、出变式题。 */
    const val NOTEBOOK_ITEM = "notebook.item"
    /** 书房书桌：推荐理由。 */
    const val DESK_RECOMMEND = "desk.recommend"
}

/** 能力 id（插槽里可配的 AI 动作）。 */
object AiCapabilities {
    const val EXPLAIN = "explain"
    const val CORRECT = "correct"
    const val SIMILAR = "similar"
    const val SUMMARY = "summary"
    const val EXAMPLES = "examples"
    const val REASON = "reason"
}

/**
 * 一个插槽的配置（AppConfig.aiSlots）。[capabilities] 第一个是默认动作，其余显示为卡片底部的动作按钮；
 * [dailyLimit] 为 null 表示不限；[enabled] = false 时这个插槽整体不显示。客户端不认识的插槽 / 能力直接忽略。
 */
@Serializable
data class AiSlotConfig(
    val slot: String,
    val capabilities: List<String>,
    val enabled: Boolean = true,
    val dailyLimit: Int? = null,
)
