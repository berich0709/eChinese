package com.echinese.core.model.learning

import com.echinese.core.model.score.ScoreResult
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * 学习事件：所有作答、完成、查词、跳过都记一条。掌握度、错题、复习、报告都从事件推算（服务端为准）。
 * [kind] 是开放集合：answer / complete / lookup / skip / retry_failed / view ……
 */
@Serializable
data class LearningEvent(
    /** 客户端生成的唯一 id，用于同步去重。 */
    val id: String,
    val atMs: Long,
    val kind: String,
    val context: EventContext,
    val itemId: String? = null,
    val itemVersion: Int? = null,
    val stepType: String? = null,
    /** 结构化的作答结果（不是分数），以后可以重新判分。 */
    val response: JsonObject? = null,
    val result: ScoreResult? = null,
    val durationMs: Long? = null,
    val knowledge: List<String> = emptyList(),
    val extra: JsonObject? = null,
)

/** 事件发生的场景。[source] 是开放集合：lesson / review / exam / assignment / practice …… */
@Serializable
data class EventContext(
    val source: String,
    val id: String,
    val courseId: String? = null,
)

