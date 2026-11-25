package com.echinese.core.model.study

import com.echinese.core.model.course.SectionKind

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/*
 * 契约 repos · 学习记录（docs/api/openapi.yaml「学习记录」）。
 * 作答是原始事件，只增不改、永久保留；掌握度、复习、预计分数都由它算出。
 */

/** 作答来源。 */
object AttemptSource {
    const val LESSON = "lesson"
    const val TODAY = "today"
    const val REVIEW = "review"
    const val PAPER = "paper"
    const val PLACEMENT = "placement"
    const val DRILL = "drill"
}

@Serializable
data class Attempt(
    /** 客户端生成，服务端按它幂等去重。 */
    val id: String,
    val atMs: Long,
    val itemId: String,
    val itemVersion: Int = 1,
    /** 作答时题目所挂考点的快照（主考点在前）。 */
    val pointIds: List<String> = emptyList(),
    /** 插件的结构化作答。 */
    val response: JsonObject? = null,
    /** 本地判分结果；待服务端判分时为 null。 */
    val correct: Boolean? = null,
    val score: Double? = null,
    val durationMs: Long = 0,
    val context: AttemptContext,
)

@Serializable
data class AttemptContext(
    /** [AttemptSource] 之一。 */
    val source: String,
    /** 课时 / 试卷 / 计划 id。 */
    val id: String? = null,
    val courseId: String? = null,
    /** [SectionKind] 之一。 */
    val sectionKind: String? = null,
    /** review / retry / null。 */
    val tag: String? = null,
)

/** 批量上传结果：受影响考点的新状态（课完成页显示「掌握 +x」）。 */
@Serializable
data class AttemptBatchResult(
    /** 已入库的作答 id（含重复提交的）；客户端据此删除本地待传队列。 */
    val acceptedIds: List<String> = emptyList(),
    val states: List<KnowledgeState> = emptyList(),
    val lessonProgress: List<LessonProgress> = emptyList(),
)

/** 课时状态。 */
object LessonStatus {
    const val LOCKED = "locked"
    const val AVAILABLE = "available"
    const val IN_PROGRESS = "in_progress"
    const val DONE = "done"
}

@Serializable
data class LessonProgress(
    val lessonId: String,
    val sectionsDone: List<String> = emptyList(),
    /** 0–3 */
    val stars: Int = 0,
    /** [LessonStatus] 之一。 */
    val state: String = LessonStatus.AVAILABLE,
    val completedAt: Long? = null,
)

@Serializable
data class PaperResult(
    val paperId: String,
    val total: Double,
    val totalMax: Double = 0.0,
    /** listening / reading / writing … → 分数。 */
    val parts: Map<String, Double> = emptyMap(),
    val atMs: Long,
    /** 官方分值未公布前为 true。 */
    val isEstimate: Boolean = true,
    /** 失分最多的考点。 */
    val weakPointIds: List<String> = emptyList(),
)

/** 分页结果（考点、掌握状态的增量同步）。 */
@Serializable
data class Page<T>(val items: List<T> = emptyList(), val nextCursor: String? = null)

@Serializable
data class Favorite(val pointId: String, val atMs: Long)

@Serializable
data class DailySummaries(
    val streakDays: Int = 0,
    val days: List<DaySummary> = emptyList(),
)

@Serializable
data class DaySummary(
    /** yyyy-MM-dd */
    val date: String,
    val minutes: Int = 0,
    val lessons: Int = 0,
    val attempts: Int = 0,
    val streakExtended: Boolean = false,
)

@Serializable
data class WeeklyReport(
    val week: String,
    val displayName: String = "",
    val level: Int = 0,
    val studyDays: Int = 0,
    val minutes: Int = 0,
    val newWords: Int = 0,
    val scoreFrom: Double = 0.0,
    val scoreTo: Double = 0.0,
    val passLine: Double? = null,
    /** 周一到周日每天的分钟数（7 个）。 */
    val dailyMinutes: List<Int> = emptyList(),
    /** 家长免登录查看链接。 */
    val shareUrl: String? = null,
)

/** 用户设置（repos）。pinyinDisplay：all / new_words / off。 */
@Serializable
data class LearnerSettings(
    val uiLang: String = "id",
    val explainLang: String = "id",
    val pinyinDisplay: String = "all",
    val soundOn: Boolean = true,
    val hapticsOn: Boolean = true,
    val reminderMinuteOfDay: Int? = null,
    val dataSaver: Boolean = false,
    val wifiOnlyDownload: Boolean = true,
)
