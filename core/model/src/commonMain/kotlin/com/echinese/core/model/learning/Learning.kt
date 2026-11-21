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

/** 指向一道题（错题本、生词本、复习队列使用）。 */
@Serializable
data class ItemRef(
    val itemId: String,
    val itemVersion: Int? = null,
    val knowledge: List<String> = emptyList(),
)

/** 今日复习队列（服务端按 SRS 算好，下发未来几天的量，离线时直接用）。 */
@Serializable
data class ReviewQueue(
    val dueToday: List<ItemRef> = emptyList(),
    val upcoming: Map<String, List<ItemRef>> = emptyMap(),
)

/** 学习进度快照：用于路径刷新、HUD 和完成页。 */
@Serializable
data class ProgressSnapshot(
    val courseId: String,
    val xpTotal: Int = 0,
    val xpToday: Int = 0,
    val streakDays: Int = 0,
    val dailyGoalMinutes: Int = 10,
    val minutesToday: Int = 0,
    val reviewDue: Int = 0,
    /** 课程完成度 0..1（课程切换面板的进度条）；服务端计算。 */
    val completion: Float = 0f,
    /** 已掌握词数、累计学习分钟（「我的」页统计）；服务端计算。 */
    val wordsMastered: Int = 0,
    val studyMinutesTotal: Int = 0,
    /** 掌握度：知识点类别 → 0..1。 */
    val mastery: Map<String, Float> = emptyMap(),
)

/**
 * 「今天的学习」计划（学练融合）：服务端按进度、错题、薄弱点排好的几段，客户端一口气连续播放。
 * [minutes] 是整份计划的预计分钟。
 */
@Serializable
data class TodayPlan(
    val courseId: String,
    val parts: List<TodayPart> = emptyList(),
    val minutes: Int = 0,
)

/**
 * 计划里的一段。[kind]：review（复习错题 / 快忘的词）、lesson（路径上的下一课）、practice（针对薄弱点）。
 * review / practice 用 [source] 调 LearningRepository.practiceLesson；lesson 用 [nodeId] + [lessonId] 打开课时。
 * [count] 是题数（lesson 为 0），[title] 给计划卡显示，例如「第 3 课：在饭馆 · 句子」「听力」。
 */
@Serializable
data class TodayPart(
    val kind: String,
    val source: String? = null,
    val nodeId: String? = null,
    val lessonId: String? = null,
    val count: Int = 0,
    val title: com.echinese.core.model.LocalizedText = com.echinese.core.model.LocalizedText.Empty,
)
