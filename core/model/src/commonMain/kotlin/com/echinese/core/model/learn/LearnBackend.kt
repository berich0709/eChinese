package com.echinese.core.model.learn

import kotlinx.serialization.Serializable

/*
 * 契约 · 后端（~/code/learn）学习端接口的客户端模型（docs/sop/24-拉取后端内容方案.md）。
 * 只放壳与仓库之间要传的东西；后端课程文档（CourseDocument / 组件 payload）的解析模型留在 core:data 内部。
 */

/** 课程详情（GET /v1/catalog/courses/{courseId}）返回的课时大纲摘要项（REQ-021）。 */
@Serializable
data class LearnCatalogLessonSummary(
    val lessonId: String,
    val unitId: String? = null,
    val unitTitle: Map<String, String>? = null,
    val title: Map<String, String> = emptyMap(),
    val order: Int = 0,
)

/** 课程目录的一项（GET /v1/catalog/courses）。[contentVersion] / [contentHash] 为 null = 还没有已发布版本，不可用。 */
@Serializable
data class LearnCatalogCourse(
    val courseId: String,
    val packId: String,
    val subject: String,
    /** 后端只有源语言标题，可能为 null。 */
    val title: String? = null,
    val contentVersion: String? = null,
    val contentHash: String? = null,
    val publishedAt: String? = null,
    /** 可见性：public / unlisted（REQ-021；旧后端缺省按 public）。 */
    val visibility: String = "public",
    /** 多语言课程标题（优先按当前语言展示，无则回退 [title]）。 */
    val localizedTitle: Map<String, String> = emptyMap(),
    /** 多语言课程简介。 */
    val summary: Map<String, String> = emptyMap(),
    val unitCount: Int = 0,
    val lessonCount: Int = 0,
    val estimatedMinutes: Int = 0,
    val translationLocales: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    /** 课程水彩封面相对或完整 URL（如 `/v1/catalog/media/{objectId}`）；无封面时为 null。 */
    val coverUrl: String? = null,
    /** 服务端格式化好的级别徽标（如 `HSK 1` / `L0`）；缺省由客户端按 level / tags 推导。 */
    val levelLabel: String? = null,
    /** 详情接口（GET /v1/catalog/courses/{courseId}）返回的课时大纲摘要列表。 */
    val lessons: List<LearnCatalogLessonSummary> = emptyList(),
)

/** 上报给 POST /v1/learning/events/batch 的一条事件。[type] 见 [LearnEventType]。 */
@Serializable
data class LearnEvent(
    /** 8–64 位 [A-Za-z0-9._:-]，同一用户内唯一（幂等键）。 */
    val eventId: String,
    val courseId: String,
    val lessonId: String,
    /** 作答时所学内容的版本（semver）。 */
    val contentVersion: String,
    /** UTC ISO 8601，带 Z。 */
    val occurredAt: String,
    val type: String,
    /** 只有 activity_answered 有：后端题目 id（q_…）。 */
    val questionId: String? = null,
    /** 旧版（后端事件 v1）的整题结果；后端 12-13 起不再接受，新代码用 [points]。 */
    val outcome: String? = null,
    /**
     * 只有 activity_answered 有（后端事件 v2）：逐计分点结果，1–64 个，pointId 不重复。
     * pointId：choice / input / order = 作答组件实例 id（ci_…）；cloze = 每个空位（bl_…）；match = 每个左项（ct_…）。
     */
    val points: List<LearnScorePoint> = emptyList(),
    /** 只有 activity_answered 有：本题作答用时（毫秒，0–86_400_000，不含暂停），没有就不报。 */
    val durationMs: Long? = null,
)

/** 一个计分点的结果。[outcome] 见 [LearnEventOutcome]；0 ≤ [score] ≤ [maxScore]。 */
@Serializable
data class LearnScorePoint(
    val pointId: String,
    val outcome: String,
    val score: Double,
    val maxScore: Double,
)

object LearnEventOutcome {
    const val CORRECT = "correct"
    const val INCORRECT = "incorrect"
    const val PARTIAL = "partial"
    /** 等远程判分（写作题），本地判分不会产出。 */
    const val PENDING = "pending"
}

object LearnEventType {
    const val LESSON_STARTED = "lesson_started"
    const val LESSON_COMPLETED = "lesson_completed"
    const val ACTIVITY_ANSWERED = "activity_answered"
}

/**
 * 一批上报的结果。[accepted] + [duplicates] 都算已送达（可从队列删除）；
 * [rejected] 是后端判定为坏数据的 eventId（409 / 422 里列出的），丢弃不再重试。
 * 网络错误、401 等可重试情况不返回本类，由实现抛异常。
 */
data class LearnEventResult(
    val accepted: List<String> = emptyList(),
    val duplicates: List<String> = emptyList(),
    val rejected: List<String> = emptyList(),
)

/** GET /v1/learning/progress 的一课。时间为毫秒，null = 没有。 */
data class LearnLessonProgress(
    val lessonId: String,
    val startedAtMs: Long? = null,
    val completedAtMs: Long? = null,
    val lastActivityAtMs: Long? = null,
)

/** GET /v1/catalog/courses/{courseId}/versions 的一条版本历史（version_seq 倒序，最新在前）。 */
@Serializable
data class LearnCourseVersion(
    val contentVersion: String,
    val contentHash: String? = null,
    val publishedAt: String? = null,
    val isActive: Boolean = false,
)

/** GET /v1/delivery/packs/{packId}/releases 的一条内容包发布记录摘要。 */
@Serializable
data class LearnPackRelease(
    val contentVersion: String,
    val contentHash: String? = null,
    val publishedAt: String? = null,
)
