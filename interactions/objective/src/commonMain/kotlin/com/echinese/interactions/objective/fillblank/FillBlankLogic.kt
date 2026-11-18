package com.echinese.interactions.objective.fillblank

import com.echinese.core.model.score.ScoreResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** 一个空在检查后的标记；未检查或数据里没有标准答案时为 [None]。 */
internal enum class FillMark { None, Right, Wrong }

/**
 * 选词填空的纯逻辑（不依赖 Compose，单测直接覆盖）。
 *
 * 作答按空序号存候选词 id：填入、替换、取回、自动跳到下一个空、候选区剩余词，
 * 以及从 per_blank 结果的 detail.expected 里读标准答案。
 */
internal object FillBlankLogic {
    /** 按 [FillBlankPayload.blankCount] 规整作答列表；缺失、空白字符串都当成未作答。 */
    fun blanks(payload: FillBlankPayload, response: FillBlankResponse?): List<String?> =
        List(payload.blankCount) { index ->
            response?.blanks?.getOrNull(index)?.takeIf { it.isNotBlank() }
        }

    /** 第一道没填的空；全部填完返回 null。 */
    fun firstEmptyIndex(payload: FillBlankPayload, response: FillBlankResponse?): Int? =
        blanks(payload, response).indexOfFirst { it == null }.takeIf { it >= 0 }

    /**
     * 填完 [from] 之后下一个要选中的空：先找它后面的空，再从头找；
     * 全部填完返回 null。这样从中间开始填也会自动跳到剩下的空。
     */
    fun nextEmptyIndex(payload: FillBlankPayload, response: FillBlankResponse?, from: Int): Int? {
        val filled = blanks(payload, response)
        val indices = ((from + 1) until payload.blankCount) + (0..from)
        return indices.firstOrNull { filled.getOrNull(it) == null }
    }

    /**
     * 把 [candidateId] 填进 [blankIndex]。已有的词会被替换（回到候选区）；
     * 未知空、未知候选词、或这个词已经填在别的空里时原样返回，绝不产生重复作答。
     */
    fun fill(
        current: FillBlankResponse?,
        payload: FillBlankPayload,
        blankIndex: Int,
        candidateId: String,
    ): FillBlankResponse? {
        if (blankIndex !in 0 until payload.blankCount) return current
        if (payload.candidates.none { it.id == candidateId }) return current
        val filled = blanks(payload, current).toMutableList()
        if (filled.indices.any { it != blankIndex && filled[it] == candidateId }) return current
        filled[blankIndex] = candidateId
        return FillBlankResponse(filled)
    }

    /** 取回一个空里的词。 */
    fun clear(current: FillBlankResponse?, payload: FillBlankPayload, blankIndex: Int): FillBlankResponse? {
        if (blankIndex !in 0 until payload.blankCount) return current
        val filled = blanks(payload, current).toMutableList()
        filled[blankIndex] = null
        return FillBlankResponse(filled)
    }

    /** 还留在候选区的词（含干扰项）。 */
    fun available(payload: FillBlankPayload, response: FillBlankResponse?): List<FillCandidate> {
        val used = blanks(payload, response).filterNotNull().toSet()
        return payload.candidates.filterNot { it.id in used }
    }

    /** 全部空都填满才产生可提交的作答；否则返回 null，让引擎禁用「检查」。 */
    fun completeResponse(payload: FillBlankPayload, response: FillBlankResponse?): FillBlankResponse? {
        val filled = blanks(payload, response)
        if (filled.isEmpty() || filled.any { it == null }) return null
        return FillBlankResponse(filled)
    }

    /**
     * 从 per_blank 结果的 detail.expected 里读每个空所有可接受的答案。
     * expected 形如 [["bei"], ["C", "D"]]；也兼容单个字符串的写法。
     */
    fun acceptedAnswers(result: ScoreResult?): List<Set<String>> {
        val expected = ((result as? ScoreResult.Graded)?.detail?.get("expected") as? JsonArray)
            ?: return emptyList()
        return expected.map { blank ->
            when (blank) {
                is JsonArray -> blank.mapNotNullTo(mutableSetOf()) { (it as? JsonPrimitive)?.contentOrNull }
                is JsonPrimitive -> setOfNotNull(blank.contentOrNull)
                else -> emptySet()
            }
        }
    }

    /** 检查后逐空标对错；没有作答或没有标准答案时保持 [FillMark.None]。 */
    fun mark(answer: String?, accepted: Set<String>): FillMark = when {
        answer == null || accepted.isEmpty() -> FillMark.None
        answer in accepted -> FillMark.Right
        else -> FillMark.Wrong
    }
}
