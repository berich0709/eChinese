package com.echinese.interactions.objective.match

import com.echinese.core.model.score.ScoreResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** 一道问句在检查后的标记；未检查或数据里没有标准答案时为 [None]。 */
internal enum class PoolMark { None, Right, Wrong }

/**
 * 句库匹配（layout = pool）的纯逻辑：作答列表、选择、清空、自动跳到下一道空问句、完成判定，
 * 以及从 per_blank 结果的 detail.expected 里读标准答案。
 *
 * 作答按问句顺序存 [MatchResponse.blanks]，元素是回答 id（A–E）或 null。
 * 同一个回答只能出现一次：分配到新问句时会从原问句移走。
 */
internal object MatchPoolLogic {
    /** 按问句数量规整作答列表；缺失和空串都当成未作答。 */
    fun blanks(payload: MatchPayload, response: MatchResponse): List<String?> =
        List(payload.left.size) { index ->
            response.blanks.getOrNull(index)?.takeIf { it.isNotBlank() }
        }

    fun answerOf(payload: MatchPayload, response: MatchResponse, questionId: String): String? {
        val index = payload.left.indexOfFirst { it.id == questionId }
        return if (index < 0) null else blanks(payload, response).getOrNull(index)
    }

    fun usedOptions(payload: MatchPayload, response: MatchResponse): Set<String> =
        blanks(payload, response).filterNotNull().toSet()

    /**
     * 把 [optionId] 填进 [questionId]；如果这个回答已经在别的问句里，先从原问句移走。
     * 问句或回答不存在时原样返回，绝不产生非法作答。
     */
    fun assign(payload: MatchPayload, response: MatchResponse, questionId: String, optionId: String): MatchResponse {
        val index = payload.left.indexOfFirst { it.id == questionId }
        if (index < 0) return response
        if (payload.right.none { it.id == optionId }) return response
        val answers = blanks(payload, response).toMutableList()
        answers.indices.forEach { i ->
            if (i != index && answers[i] == optionId) answers[i] = null
        }
        answers[index] = optionId
        return MatchResponse(blanks = answers)
    }

    /** 清空一道问句。 */
    fun clear(payload: MatchPayload, response: MatchResponse, questionId: String): MatchResponse {
        val index = payload.left.indexOfFirst { it.id == questionId }
        if (index < 0) return response
        val answers = blanks(payload, response).toMutableList()
        answers[index] = null
        return MatchResponse(blanks = answers)
    }

    /** 填完一道后要跳到哪道问句：按题目顺序找第一道没作答的；全填完返回 null。 */
    fun nextEmptyQuestion(payload: MatchPayload, response: MatchResponse): String? {
        val answers = blanks(payload, response)
        val index = payload.left.indices.firstOrNull { answers.getOrNull(it) == null }
        return index?.let { payload.left[it].id }
    }

    /** 所有问句都填了才算完成；重复回答不算完成（正常操作不会产生）。 */
    fun isComplete(payload: MatchPayload, response: MatchResponse): Boolean {
        val answers = blanks(payload, response)
        return payload.left.isNotEmpty() &&
            answers.all { it != null } &&
            answers.filterNotNull().distinct().size == answers.size
    }

    /** 作答为空时上报 null，让引擎禁用「检查」。 */
    fun reported(response: MatchResponse): MatchResponse? =
        response.takeIf { it.blanks.any { blank -> !blank.isNullOrBlank() } }

    /** 从 per_blank 结果的 detail.expected（每个空的可接受答案数组）取每个空的标准答案。 */
    fun expectedBlanks(result: ScoreResult?): List<String?> {
        val expected = ((result as? ScoreResult.Graded)?.detail?.get("expected") as? JsonArray) ?: return emptyList()
        return expected.map { blank ->
            when (blank) {
                is JsonArray -> (blank.firstOrNull() as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                is JsonPrimitive -> blank.contentOrNull?.takeIf { it.isNotBlank() }
                else -> null
            }
        }
    }

    /** 检查后逐空标对错；没有作答或没有标准答案时保持 [PoolMark.None]。 */
    fun mark(answer: String?, expected: String?): PoolMark = when {
        answer == null || expected == null -> PoolMark.None
        answer == expected -> PoolMark.Right
        else -> PoolMark.Wrong
    }
}
