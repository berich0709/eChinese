package com.echinese.shell.ai

import com.echinese.core.data.ai.AiScenarioAvailability
import com.echinese.core.model.ai.AiCapabilities
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiSlotConfig
import com.echinese.core.model.ai.AiSlots

/*
 * AI 插槽的显示规则（产品设计 v1，sop/19 第 08 节）。
 *
 * 纯函数：宿主只读它算出的结果，单测直接覆盖「总开关 / 插槽开关 / 未知插槽 / 展开设置」四种情况。
 * - 总开关 aiEnabled = false：全部不显示；
 * - 客户端不认识的插槽、或配置里没有这个插槽：不显示；
 * - 插槽 enabled = false：不显示；
 * - capabilities 里客户端不认识的能力被忽略；一个都不认识时不显示；
 * - aiExpanded = false 时先显示入口（Entry），true 或页面要求展开时直接请求（Request）。
 */

/** 客户端认识的插槽（core:model AiSlots 的全部常量）。未登记的字符串一律不画。 */
internal val AiSlotKnownIds: Set<String> = setOf(
    AiSlots.STEP_AFTER_ANSWER,
    AiSlots.STEP_FREE_RESPONSE,
    AiSlots.TEXT_SENTENCE,
    AiSlots.ENTRY_DETAIL,
    AiSlots.SESSION_COMPLETE,
    AiSlots.NOTEBOOK_ITEM,
    AiSlots.DESK_RECOMMEND,
)

/** 客户端认识的能力；配置里不认识的直接忽略（后端先上、客户端后跟时不崩溃）。 */
internal val AiSlotKnownCapabilities: Set<String> = setOf(
    AiCapabilities.EXPLAIN,
    AiCapabilities.CORRECT,
    AiCapabilities.SIMILAR,
    AiCapabilities.SUMMARY,
    AiCapabilities.EXAMPLES,
    AiCapabilities.REASON,
)

/** 卡片的初始形态：入口（点了才请求）或直接请求。 */
internal enum class AiSlotMode { Entry, Request }

/** 一次显示的完整计划：[capability] 是默认动作，[actions] 是结果卡片底部的其它动作。 */
internal data class AiSlotPlan(
    val mode: AiSlotMode,
    val capability: String,
    val actions: List<String>,
)

/**
 * 算出插槽该怎么显示；返回 null 表示什么都不画。
 * [expandRequested] 是页面通过 payload 的 [AI_SLOT_PAYLOAD_EXPAND][com.echinese.core.designsystem.components.ai.AI_SLOT_PAYLOAD_EXPAND] 要求的直接展开；
 * [remoteAvailability] 来自后端 `GET /v1/ai/availability` 探针缓存：仅当后端明确声明该场景 `available = false`
 * 时隐藏插槽；未声明、离线或 403/404 降级（空表）时完全保持本地配置行为。
 */
internal fun aiSlotPlan(
    slot: String,
    configs: List<AiSlotConfig>,
    aiEnabled: Boolean,
    aiExpanded: Boolean,
    expandRequested: Boolean,
    remoteAvailability: Map<String, AiScenarioAvailability> = emptyMap(),
): AiSlotPlan? {
    if (!aiEnabled) return null
    if (slot !in AiSlotKnownIds) return null
    val remote = remoteAvailability[slot] ?: remoteAvailability[aiSlotScenarioId(slot)]
    if (remote != null && !remote.available) return null
    val config = configs.firstOrNull { it.slot == slot } ?: return null
    if (!config.enabled) return null
    val known = config.capabilities.filter { it in AiSlotKnownCapabilities }
    if (known.isEmpty()) return null
    return AiSlotPlan(
        mode = if (aiExpanded || expandRequested) AiSlotMode.Request else AiSlotMode.Entry,
        capability = known.first(),
        actions = known.drop(1),
    )
}

/** 插槽标题的文案 key；不认识的插槽用通用标题。 */
internal fun aiSlotTitleKey(slot: String): String = when (slot) {
    AiSlots.STEP_AFTER_ANSWER -> "ai.slot.step_after_answer.title"
    AiSlots.TEXT_SENTENCE -> "ai.slot.text_sentence.title"
    AiSlots.SESSION_COMPLETE -> "ai.slot.session_complete.title"
    AiSlots.NOTEBOOK_ITEM -> "ai.slot.notebook_item.title"
    AiSlots.STEP_FREE_RESPONSE -> "ai.slot.step_free_response.title"
    AiSlots.ENTRY_DETAIL -> "ai.slot.entry_detail.title"
    AiSlots.DESK_RECOMMEND -> "ai.slot.desk_recommend.title"
    else -> "ai.slot.default.title"
}

/** 入口那一行文字的文案 key；没展开时整张卡片点它才请求。 */
internal fun aiSlotEntryKey(slot: String): String = when (slot) {
    AiSlots.STEP_AFTER_ANSWER -> "ai.slot.step_after_answer.entry"
    AiSlots.TEXT_SENTENCE -> "ai.slot.text_sentence.entry"
    AiSlots.SESSION_COMPLETE -> "ai.slot.session_complete.entry"
    AiSlots.NOTEBOOK_ITEM -> "ai.slot.notebook_item.entry"
    AiSlots.STEP_FREE_RESPONSE -> "ai.slot.step_free_response.entry"
    AiSlots.ENTRY_DETAIL -> "ai.slot.entry_detail.entry"
    AiSlots.DESK_RECOMMEND -> "ai.slot.desk_recommend.entry"
    else -> "ai.slot.default.entry"
}

/** 能力 → 结果卡片底部动作文字。 */
internal fun aiActionKey(capability: String): String = when (capability) {
    AiCapabilities.EXPLAIN -> "ai.action.explain"
    AiCapabilities.CORRECT -> "ai.action.correct"
    AiCapabilities.SIMILAR -> "ai.action.similar"
    AiCapabilities.SUMMARY -> "ai.action.summary"
    AiCapabilities.EXAMPLES -> "ai.action.examples"
    AiCapabilities.REASON -> "ai.action.reason"
    "why_wrong" -> "ai.action.why_wrong"
    "daily_examples" -> "ai.action.daily_examples"
    "word_breakdown" -> "ai.action.word_breakdown"
    else -> "ai.action.more"
}

/** 失败原因 → 提示文案 key。 */
internal fun aiFailureKey(failure: AiFailure): String = when (failure) {
    AiFailure.Offline -> "ai.failure.offline"
    AiFailure.QuotaExceeded -> "ai.failure.quota"
    AiFailure.Unavailable -> "ai.failure.unavailable"
}
