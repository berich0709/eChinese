package com.echinese.core.model.score

import com.echinese.core.model.KindSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * 判分结果（封闭集合），JSON 用 "kind" 区分：graded / pending / ungraded。
 * - [Graded]：已出分；score >= max 为全对，0 < score < max 为部分对；
 * - [Pending]：待出分（服务端 AI 或老师批改），之后由数据层回填；
 * - [Ungraded]：展示类步骤，或只记录不判分；不认识的 kind 也降级为它。
 */
@Serializable(with = ScoreResultSerializer::class)
sealed interface ScoreResult {
    @Serializable
    data class Graded(val score: Double, val max: Double = 1.0, val detail: JsonObject? = null) : ScoreResult {
        val correct: Boolean get() = score >= max
    }

    @Serializable
    data class Pending(val by: Grader, val ticket: String? = null) : ScoreResult

    @Serializable
    data object Ungraded : ScoreResult
}

@Serializable
enum class Grader {
    @SerialName("remote") Remote,
    @SerialName("teacher") Teacher,
}

object ScoreResultSerializer : KindSerializer<ScoreResult>(
    serialName = "ScoreResult",
    kinds = mapOf(
        "graded" to ScoreResult.Graded.serializer(),
        "pending" to ScoreResult.Pending.serializer(),
        "ungraded" to ScoreResult.Ungraded.serializer(),
    ),
    kindOf = {
        when (it) {
            is ScoreResult.Graded -> "graded"
            is ScoreResult.Pending -> "pending"
            ScoreResult.Ungraded -> "ungraded"
        }
    },
    unknown = ScoreResult.Ungraded,
)
