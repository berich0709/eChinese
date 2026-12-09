package com.echinese.interactions.objective.fillblank

import com.echinese.core.model.score.ScoreResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/** 一个空在检查后的标记；未检查或数据里没有标准答案时为 [None]。 */
internal enum class FillMark { None, Right, Wrong }

/**
 * 选词 / 打字填空的纯逻辑（不依赖 Compose，单测直接覆盖）。
 *
 * 作答按空序号存内容：点选空存候选词 id，打字空存学习者输入。包含填入、替换、取回、打字更新、
 * 自动跳到下一个点选空、候选区剩余词，以及从 per_blank 结果的 detail 里读标准答案和逐空对错。
 */
internal object FillBlankLogic {
    /** 按 [FillBlankPayload.blankCount] 规整作答列表；缺失、空白字符串都当成未作答。 */
    fun blanks(payload: FillBlankPayload, response: FillBlankResponse?): List<String?> =
        List(payload.blankCount) { index ->
            response?.blanks?.getOrNull(index)?.takeIf { it.isNotBlank() }
        }

    /** 第一道没填的点选空（点选才有「当前空」的概念）；全部填完或只有打字空返回 null。 */
    fun firstEmptyIndex(payload: FillBlankPayload, response: FillBlankResponse?): Int? {
        val filled = blanks(payload, response)
        return filled.indices.firstOrNull { !payload.isInput(it) && filled[it] == null }
    }

    /**
     * 在点选空里找 [from] 之后下一个要选中的空：先找它后面的空，再从头找；
     * 全部填完返回 null。这样从中间开始填也会自动跳到剩下的空。
     */
    fun nextEmptyIndex(payload: FillBlankPayload, response: FillBlankResponse?, from: Int): Int? {
        val filled = blanks(payload, response)
        val indices = ((from + 1) until payload.blankCount) + (0..from)
        return indices.firstOrNull { !payload.isInput(it) && filled.getOrNull(it) == null }
    }

    /**
     * 把 [candidateId] 填进点选空 [blankIndex]。已有的词会被替换（回到候选区）；
     * 未知空、打字空、未知候选词、或这个词已经填在别的点选空里时原样返回，绝不产生重复作答。
     */
    fun fill(
        current: FillBlankResponse?,
        payload: FillBlankPayload,
        blankIndex: Int,
        candidateId: String,
    ): FillBlankResponse? {
        if (blankIndex !in 0 until payload.blankCount || payload.isInput(blankIndex)) return current
        if (payload.candidates.none { it.id == candidateId }) return current
        val filled = blanks(payload, current).toMutableList()
        if (filled.indices.any { it != blankIndex && !payload.isInput(it) && filled[it] == candidateId }) {
            return current
        }
        filled[blankIndex] = candidateId
        return FillBlankResponse(filled)
    }

    /** 取回一个点选空里的词。 */
    fun clear(current: FillBlankResponse?, payload: FillBlankPayload, blankIndex: Int): FillBlankResponse? {
        if (blankIndex !in 0 until payload.blankCount || payload.isInput(blankIndex)) return current
        val filled = blanks(payload, current).toMutableList()
        filled[blankIndex] = null
        return FillBlankResponse(filled)
    }

    /** 更新一个打字空的文本；空文本按未作答处理。非打字空原样返回。 */
    fun setText(current: FillBlankResponse?, payload: FillBlankPayload, blankIndex: Int, text: String): FillBlankResponse? {
        if (blankIndex !in 0 until payload.blankCount || !payload.isInput(blankIndex)) return current
        val filled = blanks(payload, current).toMutableList()
        filled[blankIndex] = text.takeIf { it.isNotEmpty() }
        return FillBlankResponse(filled)
    }

    /** 还留在候选区的词（含干扰项）。打字空里的文本不算用掉了候选词。 */
    fun available(payload: FillBlankPayload, response: FillBlankResponse?): List<FillCandidate> {
        val used = blanks(payload, response)
            .filterIndexed { index, value -> value != null && !payload.isInput(index) }
            .filterNotNull()
            .toSet()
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

    /**
     * 判分规则给的逐空对错（per_blank 的 detail.results）。归一化 / 数字比较由规则负责，
     * 界面按它标对错才和得分一致；没有这条 detail（旧数据）时返回空，回退到 [acceptedAnswers] 文本比较。
     */
    fun blankResults(result: ScoreResult?): List<Boolean?> {
        val results = ((result as? ScoreResult.Graded)?.detail?.get("results") as? JsonArray) ?: return emptyList()
        return results.map { (it as? JsonPrimitive)?.booleanOrNull }
    }

    /** 检查后逐空标对错；有判分结果的逐空对错时优先用它。没有作答时保持 [FillMark.None]。 */
    fun mark(answer: String?, accepted: Set<String>, correct: Boolean? = null): FillMark = when {
        answer == null -> FillMark.None
        correct != null -> if (correct) FillMark.Right else FillMark.Wrong
        accepted.isEmpty() -> FillMark.None
        answer in accepted -> FillMark.Right
        else -> FillMark.Wrong
    }
}
