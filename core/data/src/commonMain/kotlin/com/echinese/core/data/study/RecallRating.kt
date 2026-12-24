package com.echinese.core.data.study

import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.AttemptContext
import com.echinese.core.model.study.AttemptSource
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/*
 * 自评式复习（微复习翻卡的「忘记 / 模糊 / 认识」，REQ-012）写成普通作答，交给掌握度计算（KnowledgeCalc）。
 *
 * - 忘记 = 答错；模糊 = 答对但「吃力」（response.recall = hard，稳定度增长小于正常答对）；认识 = 正常答对；
 * - 自评不是做题：不改 lastWrongItemId（错题本只收真正做错的题），题 id 用 `recall:<考点 id>`；
 * - 来源记 review，context.id = `micro:<来源>`，tag = review。
 */

/** 自评档位写进 Attempt.response 的键与取值。 */
object RecallRatings {
    const val KEY = "recall"
    const val AGAIN = "again"
    const val HARD = "hard"
    const val GOOD = "good"

    /** 自评作答的题 id 前缀（不是题库里的题）。 */
    const val ITEM_PREFIX = "recall:"
}

/** 这条作答是不是自评（翻卡）而不是做题。 */
internal fun Attempt.isRecallRating(): Boolean = itemId.startsWith(RecallRatings.ITEM_PREFIX)

/** 自评「模糊」：答对但吃力。 */
internal fun Attempt.isHardRecall(): Boolean =
    correct == true && (response?.get(RecallRatings.KEY) as? JsonPrimitive)?.contentOrNull == RecallRatings.HARD

/**
 * 一次自评 → 作答记录。[rating] 是 [RecallRatings] 的 AGAIN / HARD / GOOD；[seq] 保证同一毫秒内多次评分的 id 不撞。
 */
fun recallAttempt(
    pointId: String,
    rating: String,
    atMs: Long,
    seq: Int,
    contextId: String,
    durationMs: Long = 0,
): Attempt = Attempt(
    id = "recall:$pointId:$atMs:$seq",
    atMs = atMs,
    itemId = RecallRatings.ITEM_PREFIX + pointId,
    pointIds = listOf(pointId),
    response = JsonObject(mapOf(RecallRatings.KEY to JsonPrimitive(rating))),
    correct = rating != RecallRatings.AGAIN,
    score = when (rating) {
        RecallRatings.AGAIN -> 0.0
        RecallRatings.HARD -> HARD_SCORE
        else -> 1.0
    },
    durationMs = durationMs,
    context = AttemptContext(source = AttemptSource.REVIEW, id = contextId, tag = AttemptSource.REVIEW),
)

/** 「模糊」的展示分（0–1）；判分仍按 correct = true。 */
private const val HARD_SCORE = 0.5
