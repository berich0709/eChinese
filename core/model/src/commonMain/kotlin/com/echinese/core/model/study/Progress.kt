package com.echinese.core.model.study

import kotlinx.serialization.Serializable

/*
 * 契约 repos · 进度与预计分数（docs/api/openapi.yaml「进度与预计分数」「口语」）。
 * 预计分数是估算：新版 HSK 官方分值与合格线未公布前 isEstimate = true，界面必须标「估算」。
 */

/** FSRS 状态。 */
object MemoryState {
    const val NEW = "new"
    const val LEARNING = "learning"
    const val REVIEW = "review"
    const val RELEARNING = "relearning"
}

/** 用户 × 考点的掌握状态（字段借 FSRS）。 */
@Serializable
data class KnowledgeState(
    val pointId: String,
    /** 展示用掌握度 0–1。 */
    val mastery: Double = 0.0,
    val stability: Double = 0.0,
    val difficulty: Double = 0.0,
    /** 下次复习时间。 */
    val due: Long? = null,
    /** [MemoryState] 之一。 */
    val state: String = MemoryState.NEW,
    val reps: Int = 0,
    val lapses: Int = 0,
    val lastReview: Long? = null,
    /** 用户标记「已熟悉」，不再安排复习。 */
    val familiar: Boolean = false,
    val lastWrongItemId: String? = null,
    val updatedAt: Long = 0,
) {
    /** 掌握度达到这个值算「掌握」（目录「掌握 x / y」、覆盖率）。 */
    val mastered: Boolean get() = familiar || mastery >= MASTERED

    companion object {
        const val MASTERED = 0.8
    }
}

@Serializable
data class ScoreEstimate(
    val level: Int,
    val total: Double,
    val totalMax: Double,
    val passLine: Double? = null,
    val isEstimate: Boolean = true,
    /** listening / reading / writing … 各 0–100。 */
    val parts: Map<String, Double> = emptyMap(),
    val qtypes: List<QtypeRate> = emptyList(),
    val coverage: Coverage = Coverage(),
    /** 最快提分建议。 */
    val suggestion: ScoreSuggestion? = null,
    /** yyyy-MM-dd */
    val at: String = "",
)

@Serializable
data class QtypeRate(val qtypeId: String, val rate: Double)

@Serializable
data class Coverage(
    val words: CoverageCount = CoverageCount(),
    val grammar: CoverageCount = CoverageCount(),
    val chars: CoverageCount = CoverageCount(),
)

@Serializable
data class CoverageCount(val mastered: Int = 0, val total: Int = 0)

@Serializable
data class ScoreSuggestion(val qtypeId: String, val itemCount: Int = 0, val expectedGain: Double = 0.0)

/** 口语评测结果（逐字反馈）。 */
@Serializable
data class SpeechAssessment(
    val assessmentId: String? = null,
    val score: Double,
    val chars: List<SpeechChar> = emptyList(),
)

@Serializable
data class SpeechChar(
    val index: Int,
    val char: String,
    val pinyin: String = "",
    val ok: Boolean = true,
    /** tone / initial / final / fluency / null */
    val issue: String? = null,
    val expectedTone: Int? = null,
    val heardTone: Int? = null,
)
