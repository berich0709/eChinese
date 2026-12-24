package com.echinese.feature.practice.microreview

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.learning.CloudLearningApi
import com.echinese.core.data.learning.CloudReviewPreviewsDto
import com.echinese.core.data.learning.CloudReviewQueueItemDto
import com.echinese.core.data.learning.CloudReviewRating
import com.echinese.core.data.learning.CloudReviewSync
import com.echinese.core.data.learning.SubmitCloudReviewRequestDto
import com.echinese.core.data.learning.generateClientReviewId
import com.echinese.core.data.study.RecallRatings
import com.echinese.core.data.study.recallAttempt
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.syllabus.KnowledgePoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Instant

/** Figma R-04 人话评分（本地 3 档；云端 FSRS 队列附带 4 档策略间隔预览，支持 Easy）。 */
enum class MicroRating { Forgot, Vague, Known, Easy }

/**
 * REQ-012：一次评分 → 作答记录（忘记 = 答错，模糊 = 吃力的答对，认识 / 很熟练 = 答对），由 FSRS 算下次复习时间；
 * 「认识」不再永久标熟。[seq] 用当前卡片序号，同一毫秒内的连续评分 id 不撞。
 */
internal fun microReviewAttempt(card: MicroCard, rating: MicroRating, nowMs: Long, seq: Int, source: String): Attempt =
    recallAttempt(
        pointId = card.pointId,
        rating = when (rating) {
            MicroRating.Forgot -> RecallRatings.AGAIN
            MicroRating.Vague -> RecallRatings.HARD
            MicroRating.Known, MicroRating.Easy -> RecallRatings.GOOD
        },
        atMs = nowMs,
        seq = seq,
        contextId = "micro:$source",
    )

/** 本地微复习评分 → 后端 FSRS 评分值（1..4）。 */
internal fun cloudRatingValue(rating: MicroRating): Int = when (rating) {
    MicroRating.Forgot -> CloudReviewRating.AGAIN
    MicroRating.Vague -> CloudReviewRating.HARD
    MicroRating.Known -> CloudReviewRating.GOOD
    MicroRating.Easy -> CloudReviewRating.EASY
}

/** 一张微复习卡片：翻面前严格隐藏拼音，翻面后呈现读音、释义与首条语境例句；云端卡附带复习项 id 与 4 档间隔预览。 */
data class MicroCard(
    val pointId: String,
    val level: Int,
    val hanzi: String,
    val pinyin: String,
    val meaning: LocalizedText,
    val audio: MediaRef? = null,
    val exampleText: String = "",
    val exampleTranslation: LocalizedText = LocalizedText.Empty,
    val requeued: Boolean = false,
    val cloudReviewItemId: String? = null,
    val cloudPreviews: CloudReviewPreviewsDto? = null,
    val cloudSourceFlags: List<String> = emptyList(),
    val cloudRemedialOrder: Int? = null,
    val cloudRemedialTitle: LocalizedText = LocalizedText.Empty,
)

/** 全屏 3 分钟微复习不可变状态机（纯函数转换，便于 commonTest 覆盖）。 */
data class MicroReviewState(
    val queue: List<MicroCard> = emptyList(),
    val index: Int = 0,
    val flipped: Boolean = false,
    val knownCount: Int = 0,
    val forgotCount: Int = 0,
    val totalInitial: Int = 0,
) {
    val current: MicroCard? get() = queue.getOrNull(index)
    val finished: Boolean get() = queue.isNotEmpty() && index >= queue.size
    val progressFraction: Float
        get() = if (queue.isEmpty()) 0f else (index.toFloat() / queue.size.toFloat()).coerceIn(0f, 1f)

    fun reveal(): MicroReviewState = if (current == null) this else copy(flipped = true)

    fun rate(rating: MicroRating): MicroReviewState {
        val card = current ?: return this
        val nextQueue = if (rating == MicroRating.Forgot && !card.requeued) {
            queue + card.copy(requeued = true)
        } else {
            queue
        }
        val isKnown = rating == MicroRating.Known || rating == MicroRating.Easy
        return copy(
            queue = nextQueue,
            index = index + 1,
            flipped = false,
            knownCount = knownCount + if (isKnown) 1 else 0,
            forgotCount = forgotCount + if (rating == MicroRating.Forgot) 1 else 0,
        )
    }

    /** 暂停当前云端卡片后平滑跳过进入下一张。 */
    fun suspendCurrent(): MicroReviewState =
        if (current == null) this else copy(index = index + 1, flipped = false)

    companion object {
        fun of(cards: List<MicroCard>): MicroReviewState = MicroReviewState(
            queue = cards,
            totalInitial = cards.size,
        )
    }
}

private const val MAX_MICRO_CARDS = 8
private const val DEFAULT_SUBJECT = "zh"

/**
 * 组装本轮 3 分钟微复习词卡（最多 8 词）：
 * 1. 已登录非游客且注入了 [cloudLearning] 时，先自动幂等补传离线评分队列，再优先拉取云端到期复习队列；
 * 2. 若未登录 / 游客 / 后端 404 / 离线 / 云端队列为空，则 100% 无缝回退现有本地微复习队列。
 */
internal suspend fun loadMicroReviewCards(
    repos: Repositories,
    source: String,
    cloudLearning: CloudLearningApi? = null,
    cloudReviewSync: CloudReviewSync? = null,
): List<MicroCard> {
    val level = (repos.study.goal().value?.level ?: 1).coerceAtLeast(1)
    val session = repos.account.session.value
    if (session != null && !session.guest && cloudLearning != null) {
        safe { withTimeoutOrNull(3_000L) { repos.flushLearnEvents?.invoke() } }
        if (cloudReviewSync != null) {
            safe { cloudReviewSync.flush() }
        }
        val locale = repos.settings.settings.value.explainLang
        val cloudQueue = safe {
            cloudLearning.reviewQueue(subject = DEFAULT_SUBJECT, locale = locale, limit = MAX_MICRO_CARDS)
        }
        val activeCloud = cloudQueue?.items.orEmpty().filterNot { it.suspended }.take(MAX_MICRO_CARDS)
        if (activeCloud.isNotEmpty()) {
            val localWords = safe {
                repos.syllabus.pointsByIds(activeCloud.map { it.entryId }.distinct())
            }.orEmpty().filterIsInstance<KnowledgePoint.Word>().associateBy { it.id }
            return activeCloud.map { item -> item.toMicroCard(localWords[item.entryId], level) }
        }
    }

    val states = safe { repos.study.knowledgeStates().first() }.orEmpty()
    val candidateIds = when (source) {
        "wrong" -> states.values.filter { it.lastWrongItemId != null }.sortedByDescending { it.updatedAt }.map { it.pointId }
        else -> states.values.filter { !it.mastered }.sortedBy { it.mastery }.map { it.pointId }
    }.take(MAX_MICRO_CARDS)

    val fromStates = if (candidateIds.isNotEmpty()) {
        safe { repos.syllabus.pointsByIds(candidateIds) }.orEmpty().filterIsInstance<KnowledgePoint.Word>()
    } else {
        emptyList()
    }
    val words = if (fromStates.size >= 3) {
        fromStates
    } else {
        val existingIds = fromStates.map { it.id }.toSet()
        val fallback = safe { repos.syllabus.points(level, "word").first() }.orEmpty()
            .filterIsInstance<KnowledgePoint.Word>()
            .filter { it.id !in existingIds }
        (fromStates + fallback).take(MAX_MICRO_CARDS)
    }
    return words.map { w ->
        val ex = w.examples.firstOrNull()
        MicroCard(
            pointId = w.id,
            level = w.level.coerceAtLeast(1),
            hanzi = w.hanzi,
            pinyin = w.pinyin,
            meaning = w.meaning,
            audio = w.audio,
            exampleText = ex?.text.orEmpty(),
            exampleTranslation = ex?.translation ?: LocalizedText.Empty,
        )
    }
}

/** 提交云端复习评分（有 [cloudReviewSync] 时离线自动持久化入队，无则直连提交并静默降级）。 */
internal suspend fun submitMicroReviewCloud(
    card: MicroCard,
    rating: MicroRating,
    nowMs: Long,
    seq: Int,
    cloudLearning: CloudLearningApi?,
    cloudReviewSync: CloudReviewSync?,
): Boolean {
    val itemId = card.cloudReviewItemId ?: return false
    val ratingValue = cloudRatingValue(rating)
    val clientReviewId = generateClientReviewId(nowMs, seq)
    val reviewedAt = Instant.fromEpochMilliseconds(nowMs).toString()
    if (cloudReviewSync != null) {
        return safe {
            cloudReviewSync.submitOrQueue(
                reviewItemId = itemId,
                rating = ratingValue,
                clientReviewId = clientReviewId,
                reviewedAt = reviewedAt,
            )
        } == true
    }
    if (cloudLearning == null) return false
    return safe {
        cloudLearning.submitReview(
            SubmitCloudReviewRequestDto(
                clientReviewId = clientReviewId,
                reviewItemId = itemId,
                rating = ratingValue,
                reviewedAt = reviewedAt,
            ),
        )
    } != null
}

/** 暂停一张云端复习卡片（PATCH /v1/learning/review/items/{id}）；失败静默降级。 */
internal suspend fun suspendMicroReviewCloud(
    card: MicroCard,
    cloudLearning: CloudLearningApi?,
): Boolean {
    val itemId = card.cloudReviewItemId ?: return false
    if (cloudLearning == null) return false
    return safe { cloudLearning.setReviewItemSuspended(itemId, suspended = true) } != null
}

private fun CloudReviewQueueItemDto.toMicroCard(
    localWord: KnowledgePoint.Word?,
    fallbackLevel: Int,
): MicroCard {
    val ex = localWord?.examples?.firstOrNull()
    val remedial = remedialLessons.firstOrNull()
    val cloudTranslations = knowledge?.translations.orEmpty()
    val meaning = if (cloudTranslations.isNotEmpty()) {
        LocalizedText(cloudTranslations)
    } else {
        localWord?.meaning ?: LocalizedText.Empty
    }
    return MicroCard(
        pointId = entryId.ifBlank { id },
        level = localWord?.level?.coerceAtLeast(1) ?: fallbackLevel,
        hanzi = knowledge?.title?.takeIf { it.isNotBlank() } ?: localWord?.hanzi ?: entryId,
        pinyin = knowledge?.subtitle?.takeIf { it.isNotBlank() } ?: localWord?.pinyin.orEmpty(),
        meaning = meaning,
        audio = localWord?.audio,
        exampleText = ex?.text.orEmpty(),
        exampleTranslation = ex?.translation ?: LocalizedText.Empty,
        cloudReviewItemId = id,
        cloudPreviews = previews,
        cloudSourceFlags = sourceFlags,
        cloudRemedialOrder = remedial?.lessonOrder,
        cloudRemedialTitle = remedial?.lessonTitle?.takeIf { it.isNotEmpty() }?.let(::LocalizedText) ?: LocalizedText.Empty,
    )
}

private suspend fun <T> safe(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
