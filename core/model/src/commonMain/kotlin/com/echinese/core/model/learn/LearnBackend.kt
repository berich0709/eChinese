package com.echinese.core.model.learn

import kotlinx.serialization.Serializable

/*
 * 契约 · 后端（~/code/learn）学习端接口的客户端模型（docs/sop/24-拉取后端内容方案.md）。
 * 只放壳与仓库之间要传的东西；后端课程文档（CourseDocument / 组件 payload）的解析模型留在 core:data 内部。
 */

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
    /** 只有 activity_answered 有：correct / incorrect / partial。 */
    val outcome: String? = null,
)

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
