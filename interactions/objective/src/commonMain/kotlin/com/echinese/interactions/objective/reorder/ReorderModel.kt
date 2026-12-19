package com.echinese.interactions.objective.reorder

import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.kit.OptionMediaContent
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** 组句的一个候选词：文字（可带拼音）+ 可选图片 + 可选音频（后端 ContentItem）。 */
data class ReorderToken(
    val id: String,
    val text: String? = null,
    val pinyin: String? = null,
    val image: MediaRef? = null,
    val imageAlt: String? = null,
    val alt: LocalizedText? = null,
    val audio: MediaRef? = null,
) {
    /** 标准答案转文字用的标签：文字优先，其次图片替代说明，最后 id。 */
    val label: String? get() = text ?: imageAlt ?: alt?.values?.values?.firstOrNull()

    fun content(): OptionMediaContent =
        OptionMediaContent(text, pinyin, image, imageAlt, alt, audio)
}

/** 组句 payload：候选词按原顺序排列，是否干扰词由 scoring.answers 决定，插件不需要知道。 */
data class ReorderPayload(val tokens: List<ReorderToken>)

/** 组句作答：答案线里 token 的顺序，编码为 {"order": [...]}，交给 order 规则判分。 */
data class ReorderResponse(val order: List<String>)

/** 候选区的一个位置：词块还在原位，或被选走留下虚线空影（不重排）。 */
data class ReorderPoolSlot(val token: ReorderToken, val selected: Boolean)

/** 答案线里一个词块的判分标记；未检查、考试或没有标准答案时为 [None]。 */
enum class ReorderMark { None, Right, Wrong }

/**
 * 组句的纯逻辑（不依赖 Compose，单测直接覆盖）：
 * 放进答案线、放回候选区、把 response 里的 id 映射回候选词、读标准答案并逐槽标记。
 * 未知 id、重复放入都原样返回，不产生非法作答。
 */
internal object ReorderLogic {
    fun place(current: ReorderResponse?, payload: ReorderPayload, tokenId: String): ReorderResponse? {
        if (payload.tokens.none { it.id == tokenId }) return current
        val order = current?.order.orEmpty()
        if (tokenId in order) return current
        return ReorderResponse(order + tokenId)
    }

    fun remove(current: ReorderResponse?, tokenId: String): ReorderResponse? {
        val next = current?.order.orEmpty().filterNot { it == tokenId }
        return next.takeIf { it.isNotEmpty() }?.let(::ReorderResponse)
    }

    fun selected(payload: ReorderPayload, current: ReorderResponse?): List<ReorderToken> {
        val byId = payload.tokens.associateBy { it.id }
        return current?.order.orEmpty().distinct().mapNotNull { byId[it] }
    }

    fun available(payload: ReorderPayload, current: ReorderResponse?): List<ReorderToken> {
        val picked = current?.order.orEmpty().toSet()
        return payload.tokens.filterNot { it.id in picked }
    }

    /** 候选区的完整原位列表：已选词块仍在原位置（界面画虚线空影），其它词块不重排。 */
    fun pool(payload: ReorderPayload, current: ReorderResponse?): List<ReorderPoolSlot> {
        val picked = current?.order.orEmpty().toSet()
        return payload.tokens.map { ReorderPoolSlot(it, it.id in picked) }
    }

    /** 从 order 规则结果的 detail.expected（标准顺序的 token id 数组）读标准顺序；坏数据返回空。 */
    fun expectedOrder(result: ScoreResult?): List<String> {
        val expected = (result as? ScoreResult.Graded)?.detail?.get("expected") as? JsonArray ?: return emptyList()
        return expected.mapNotNull { element ->
            (element as? JsonPrimitive)
                ?.takeIf { it.isString }
                ?.contentOrNull
                ?.takeIf { it.isNotBlank() }
        }
    }

    /** 检查后按标准顺序逐槽标记：没有标准答案时保持 [ReorderMark.None]。 */
    fun mark(index: Int, tokenId: String, expected: List<String>): ReorderMark = when {
        expected.isEmpty() -> ReorderMark.None
        expected.getOrNull(index) == tokenId -> ReorderMark.Right
        else -> ReorderMark.Wrong
    }
}
