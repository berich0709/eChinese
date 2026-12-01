package com.echinese.core.model.study

import com.echinese.core.model.course.SectionKind

import com.echinese.core.model.LocalizedText
import kotlinx.serialization.Serializable

/*
 * 契约 repos · 目标与计划（docs/api/openapi.yaml「目标与计划」，docs/sop/05-产品设计.md P02–P05）。
 * 日期一律用 ISO 字符串（2026-12-13、2026-W47），由 designsystem 的 Dates 换算显示。
 */

@Serializable
data class Goal(
    /** HSK 1–9。考级目的：目标级别；职场 / 日常生活：当前水平（定级或选课决定，界面不让用户设 HSK 目标）。 */
    val level: Int,
    /**
     * 学习目的（首次使用的问卷，最多 3 项，第一项为主）：[Purpose] 之一。决定后端给这个人哪条课程路线（[CourseSummary.track]）、
     * Tab 顺序与首页侧重；底层模块（课、题型、词汇、考试）三类人共用。空表示老用户还没选，按 exam 处理。
     */
    val purposes: List<String> = emptyList(),
    /** 考试日期（yyyy-MM-dd），不知道时为 null。 */
    val examDate: String? = null,
    /** 5 / 10 / 15 / 20。 */
    val dailyMinutes: Int = 10,
    val startLessonId: String? = null,
)

@Serializable
data class PlacementResult(
    val estimate: ScoreEstimate,
    val startLessonId: String,
    val plan: WeeklyPlan? = null,
)

@Serializable
data class WeeklyPlan(
    /** 2026-W47 */
    val week: String = "",
    val lessonIds: List<String> = emptyList(),
    val drills: List<DrillQuota> = emptyList(),
    val mockPaperId: String? = null,
    /** 按计划考前预计分数。 */
    val projectedScoreAtExam: Int? = null,
    /** 是否落后于计划。 */
    val behind: Boolean = false,
    /** 按计划考前到不了及格线时，为达到及格线每天需要学多少分钟（5 的倍数）；能达到或无法估算时为 null。 */
    val requiredDailyMinutes: Int? = null,
)

@Serializable
data class DrillQuota(val qtypeId: String, val count: Int)

/** 今日计划部分类型。 */
/** 学习目的（sop/16 §2.4）：考级留学 / 职场 / 华裔。服务端可以新增，客户端不认识的值按 exam 处理。 */
object Purpose {
    /** 考级 / 留学：唯一需要设 HSK 目标级别和考试日期的目的。 */
    const val EXAM = "exam"
    /** 职场。 */
    const val WORK = "work"
    /** 日常生活（12-01 产品负责人：原「华裔家庭」改为「日常生活」）。 */
    const val DAILY = "daily"
    /** 旧值，读到时按 [DAILY] 处理（本机已存的目标、旧配置）。 */
    const val HERITAGE = "heritage"
    val ALL = listOf(EXAM, WORK, DAILY)
    fun normalize(purpose: String): String = if (purpose == HERITAGE) DAILY else purpose
    /** 主目的：第一项（旧值先换成新值），没有时 exam。 */
    fun primary(purposes: List<String>): String = purposes.map(::normalize).firstOrNull { it in ALL } ?: EXAM
    /** 只有考级目的需要设 HSK 目标；职场、日常生活的级别由定级或选课决定。 */
    fun needsHskGoal(purposes: List<String>): Boolean = primary(purposes) == EXAM
}

object TodayKind {
    const val REVIEW = "review"
    const val LESSON_SECTION = "lesson_section"
    const val DRILL = "drill"
}

/** 安排原因：due（到期复习）/ wrong（错题）/ weak_qtype（薄弱题型）/ next_lesson（下一课）。 */
object TodayReason {
    const val DUE = "due"
    const val WRONG = "wrong"
    const val WEAK_QTYPE = "weak_qtype"
    const val NEXT_LESSON = "next_lesson"
}

/** 今日计划（repos）。离线时客户端按本地状态生成同结构的计划。 */
@Serializable
data class TodayPlan(
    /** yyyy-MM-dd */
    val date: String,
    val minutes: Int,
    /** 做完预计提分（估算）。 */
    val expectedGain: Double = 0.0,
    val parts: List<TodayPart> = emptyList(),
)

@Serializable
data class TodayPart(
    /** [TodayKind] 之一。 */
    val kind: String,
    val title: LocalizedText = LocalizedText.Empty,
    /** review / drill 的题。 */
    val itemIds: List<String> = emptyList(),
    val lessonId: String? = null,
    /** [SectionKind] 之一。 */
    val sectionKind: String? = null,
    /** [TodayReason] 之一。 */
    val reason: String? = null,
)
