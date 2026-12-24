package com.echinese.core.data.study

import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.MemoryState
import kotlin.math.min

/*
 * 掌握度计算（V-03 契约）：从作答重放得到用户 × 考点的 KnowledgeState。
 *
 * 算法照任务卡实现，便于以后原样换成服务端：
 * - 只看 correct 不为 null 的作答，按时间排序；一条作答对它的全部 pointIds 生效；
 * - difficulty 初值 5、stability 初值 0；
 * - 答对：stability 首次 1 天、之后 ×2.5（上限 365），difficulty −0.3；
 * - 答错：stability = max(0.2, stability × 0.3)，difficulty +1，lapses +1；
 * - difficulty 夹在 1–10；reps = 作答题数；lastReview = 最后一次作答时间；
 * - due = lastReview + stability 天；
 * - state：没作答 new；最后一次答错且之前到过 review 为 relearning；
 *   reps ≥ 2 且最后一次答对为 review；其余 learning；
 * - mastery = 0.7 × 最近 5 次正确率 + 0.3 × min(1, stability / 7)；
 * - familiar 为 true 时 mastery = 1 且 due = null；lastWrongItemId = 最近一次答错的题。
 * - REQ-012 自评作答（RecallRating.kt）：「模糊」按吃力的答对算（稳定度增长小），「忘记」不改 lastWrongItemId。
 *
 * 纯函数：不读时钟、不碰数据库，now 只用于 updatedAt。
 */

private const val DAY_MS = 86_400_000.0
private const val INITIAL_DIFFICULTY = 5.0
private const val MIN_DIFFICULTY = 1.0
private const val MAX_DIFFICULTY = 10.0
private const val CORRECT_DIFFICULTY_STEP = 0.3
private const val WRONG_DIFFICULTY_STEP = 1.0
private const val FIRST_STABILITY_DAYS = 1.0
private const val STABILITY_GROWTH = 2.5
/** 自评「模糊」（答对但吃力，REQ-012）：首次稳定度减半、之后只 ×1.2，difficulty +0.15。 */
private const val HARD_FIRST_STABILITY_DAYS = 0.5
private const val HARD_STABILITY_GROWTH = 1.2
private const val HARD_DIFFICULTY_STEP = 0.15
private const val MAX_STABILITY_DAYS = 365.0
private const val WRONG_STABILITY_FACTOR = 0.3
private const val MIN_STABILITY_DAYS = 0.2
private const val RECENT_WINDOW = 5
private const val REVIEW_MIN_REPS = 2
private const val MASTERY_ACCURACY_WEIGHT = 0.7
private const val MASTERY_STABILITY_WEIGHT = 0.3
private const val MASTERY_STABILITY_DAYS = 7.0

/**
 * 按考点算掌握状态。[attempts] 是全部本机作答（顺序不限），[familiar] 是用户标记「已熟悉」的考点，
 * [now] 写入 updatedAt。
 *
 * 只出现在结果里的考点：有正确的判分作答（correct 不为 null），或用户标记了已熟悉。
 * 后者没有作答记录，state 保持 new、reps 为 0，但 mastery 为 1、due 为 null。
 */
fun knowledgeStates(
    attempts: List<Attempt>,
    familiar: Set<String>,
    now: Long,
): Map<String, KnowledgeState> {
    // 时间升序；同一个时间点的保持传入顺序（sortedBy 是稳定排序）。
    val ordered = attempts.filter { it.correct != null }.sortedBy { it.atMs }
    val byPoint = LinkedHashMap<String, MutableList<Attempt>>()
    for (attempt in ordered) {
        // 一条作答对全部考点生效；pointIds 里重复出现的考点只算一次。
        for (pointId in attempt.pointIds.distinct()) {
            byPoint.getOrPut(pointId) { mutableListOf() }.add(attempt)
        }
    }

    val result = LinkedHashMap<String, KnowledgeState>(byPoint.size + familiar.size)
    for ((pointId, history) in byPoint) {
        result[pointId] = stateOf(pointId, history, familiar = pointId in familiar, now = now)
    }
    for (pointId in familiar) {
        if (pointId !in result) result[pointId] = familiarOnly(pointId, now)
    }
    return result
}

private fun stateOf(
    pointId: String,
    history: List<Attempt>,
    familiar: Boolean,
    now: Long,
): KnowledgeState {
    var difficulty = INITIAL_DIFFICULTY
    var stability = 0.0
    var reps = 0
    var lapses = 0
    var lastReview: Long? = null
    var lastCorrect: Boolean? = null
    var lastWrongItemId: String? = null
    // 曾经到达过 review（reps ≥ 2 且当时答对）：之后答错要判 relearning。
    var reachedReview = false

    for (attempt in history) {
        val correct = attempt.correct == true
        if (correct && attempt.isHardRecall()) {
            stability = if (stability == 0.0) {
                HARD_FIRST_STABILITY_DAYS
            } else {
                min(MAX_STABILITY_DAYS, stability * HARD_STABILITY_GROWTH)
            }
            difficulty = (difficulty + HARD_DIFFICULTY_STEP).coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY)
        } else if (correct) {
            stability = if (stability == 0.0) {
                FIRST_STABILITY_DAYS
            } else {
                min(MAX_STABILITY_DAYS, stability * STABILITY_GROWTH)
            }
            difficulty = (difficulty - CORRECT_DIFFICULTY_STEP).coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY)
        } else {
            stability = maxOf(MIN_STABILITY_DAYS, stability * WRONG_STABILITY_FACTOR)
            difficulty = (difficulty + WRONG_DIFFICULTY_STEP).coerceIn(MIN_DIFFICULTY, MAX_DIFFICULTY)
            lapses++
            // 自评「忘记」不是做错题：不进错题本（保留上一次真正做错的题）。
            if (!attempt.isRecallRating()) lastWrongItemId = attempt.itemId
        }
        reps++
        lastReview = attempt.atMs
        lastCorrect = correct
        if (reps >= REVIEW_MIN_REPS && correct) reachedReview = true
    }

    val state = when {
        lastCorrect == null -> MemoryState.NEW
        lastCorrect == false && reachedReview -> MemoryState.RELEARNING
        reps >= REVIEW_MIN_REPS && lastCorrect == true -> MemoryState.REVIEW
        else -> MemoryState.LEARNING
    }

    // 最近 5 次正确率；作答不足 5 次时按实际次数算。
    val recent = history.takeLast(RECENT_WINDOW)
    val accuracy = recent.count { it.correct == true }.toDouble() / recent.size
    var mastery = MASTERY_ACCURACY_WEIGHT * accuracy +
        MASTERY_STABILITY_WEIGHT * min(1.0, stability / MASTERY_STABILITY_DAYS)
    var due: Long? = lastReview?.let { it + (stability * DAY_MS).toLong() }
    if (familiar) {
        mastery = 1.0
        due = null
    }

    return KnowledgeState(
        pointId = pointId,
        mastery = mastery.coerceIn(0.0, 1.0),
        stability = stability,
        difficulty = difficulty,
        due = due,
        state = state,
        reps = reps,
        lapses = lapses,
        lastReview = lastReview,
        familiar = familiar,
        lastWrongItemId = lastWrongItemId,
        updatedAt = now,
    )
}

/** 没作答过、只被标记「已熟悉」的考点。 */
private fun familiarOnly(pointId: String, now: Long): KnowledgeState = KnowledgeState(
    pointId = pointId,
    mastery = 1.0,
    stability = 0.0,
    difficulty = INITIAL_DIFFICULTY,
    due = null,
    state = MemoryState.NEW,
    reps = 0,
    lapses = 0,
    lastReview = null,
    familiar = true,
    lastWrongItemId = null,
    updatedAt = now,
)
