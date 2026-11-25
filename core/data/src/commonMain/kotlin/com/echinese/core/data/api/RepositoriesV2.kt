package com.echinese.core.data.api

import com.echinese.core.model.v2.Attempt
import com.echinese.core.model.v2.CourseLesson
import com.echinese.core.model.v2.CourseOutline
import com.echinese.core.model.v2.CourseSummary
import com.echinese.core.model.v2.DailySummaries
import com.echinese.core.model.v2.Goal
import com.echinese.core.model.v2.Item
import com.echinese.core.model.v2.KnowledgePoint
import com.echinese.core.model.v2.KnowledgeState
import com.echinese.core.model.v2.LessonProgress
import com.echinese.core.model.v2.PaperResult
import com.echinese.core.model.v2.PaperSummary
import com.echinese.core.model.v2.PaperV2
import com.echinese.core.model.v2.PlacementResult
import com.echinese.core.model.v2.ScoreEstimate
import com.echinese.core.model.v2.SpeechAssessment
import com.echinese.core.model.v2.SyllabusLevel
import com.echinese.core.model.v2.TodayPlanV2
import com.echinese.core.model.v2.WeeklyPlan
import com.echinese.core.model.v2.WeeklyReport
import com.echinese.core.model.LangCode
import com.echinese.core.model.config.AppConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/*
 * 契约 v2 · 仓库：界面（feature:*）只依赖这些接口。
 * 实现是「本地优先」：内容按版本缓存；作答先写本机 attempt 表再批量上传；
 * 离线时掌握度、今日计划、预计分数由本机作答算出（结构与服务端一致），联网后以服务端为准（docs/sop/08-接口设计.md 第三节）。
 */

/** 考纲与考点（知识库、词条、课页「本课考点」）。 */
interface SyllabusRepository {
    suspend fun levels(): List<SyllabusLevel>
    /** 某级的考点；[kind] 为 null 时全部类别。 */
    fun points(level: Int, kind: String? = null): Flow<List<KnowledgePoint>>
    suspend fun point(pointId: String): KnowledgePoint?
    /** 按 id 批量取（找不到的跳过，顺序同 [ids]）。 */
    suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint>
    suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType>
}

/** 课程、课时、题、试卷。 */
interface CourseRepositoryV2 {
    suspend fun courses(): List<CourseSummary>
    /** 某级的课程（一个级别一门课）；没有时为 null。 */
    suspend fun courseForLevel(level: Int): CourseSummary? = courses().firstOrNull { it.level == level }
    suspend fun outline(courseId: String): CourseOutline
    suspend fun lesson(lessonId: String): CourseLesson
    suspend fun items(ids: List<String>): List<Item>
    suspend fun papers(level: Int? = null, kind: String? = null): List<PaperSummary>
    suspend fun paper(paperId: String): PaperV2
}

/** 学习者：目标、作答、进度、掌握度、预计分数、计划、记录、收藏。 */
interface StudyRepository {
    /** 当前目标；首次使用未设置时为 null（进入引导）。 */
    fun goal(): StateFlow<Goal?>
    suspend fun setGoal(goal: Goal)
    /** 快速测试交卷：返回预计分数、起点课、本周计划，并写入目标的 startLessonId。 */
    suspend fun submitPlacement(paperId: String, attempts: List<Attempt>): PlacementResult
    /** 最近一次快速测试结果（P04 结果页）；没做过为 null。 */
    suspend fun lastPlacement(): PlacementResult?

    /** 记录作答（先写本机，后台上传）；返回受影响考点的新状态（课完成页「掌握 +x」）。 */
    suspend fun record(attempts: List<Attempt>): List<KnowledgeState>
    /** 环节完成（课页打勾）。[correctRate] 0–1。 */
    suspend fun completeSection(lessonId: String, sectionKind: String, correctRate: Double? = null): LessonProgress
    fun lessonProgress(courseId: String): Flow<List<LessonProgress>>
    suspend fun submitPaper(paperId: String, attempts: List<Attempt>, startedAt: Long, finishedAt: Long): PaperResult

    /** 考点 id → 掌握状态（没学过的考点不在表里）。 */
    fun knowledgeStates(): Flow<Map<String, KnowledgeState>>
    suspend fun setFamiliar(pointId: String, familiar: Boolean)
    /** 当前预计分数；没有目标或没有作答时为 null。 */
    fun scoreEstimate(): Flow<ScoreEstimate?>
    /** 预计分数历史（含两端日期，yyyy-MM-dd）。 */
    suspend fun scoreHistory(from: String, to: String): List<ScoreEstimate>

    /** 今天的提分清单；[date] 为设备时区的 yyyy-MM-dd。 */
    suspend fun today(date: String): TodayPlanV2
    suspend fun weeklyPlan(): WeeklyPlan
    suspend fun dailySummaries(from: String, to: String): DailySummaries
    suspend fun weeklyReport(week: String): WeeklyReport

    fun favorites(): Flow<Set<String>>
    suspend fun setFavorite(pointId: String, on: Boolean)
}

/** 跟读评测。 */
interface SpeechRepository {
    suspend fun assess(itemId: String, referenceText: String, audio: ByteArray): SpeechAssessment
    suspend fun appeal(assessmentId: String, charIndexes: List<Int>)
}

/**
 * 演示数据（只在演示包提供）：给投资人 / 合作方演示时一键载入「已学 3 周」的学习记录，或清空后演示新用户流程。
 * 学习记录是整台设备一份（不分账号），所以用显式按钮而不是按登录账号自动切换。
 */
interface DemoDataTools {
    /** 清空本机学习记录后，写入约 3 周的目标、作答、课进度、预计分数快照、收藏、模考成绩。 */
    suspend fun loadDemoHistory()
    /** 清空本机全部 v2 学习记录（目标、作答、课进度、快照、收藏、成绩），回到新用户状态。 */
    suspend fun clearAll()
}

/** v2 仓库集合（AppGraph 按数据源组装；与 v1 [Repositories] 过渡期并存）。 */
data class RepositoriesV2(
    val syllabus: SyllabusRepository,
    val courses: CourseRepositoryV2,
    val study: StudyRepository,
    val speech: SpeechRepository,
    /** 演示数据工具；正式包为 null（界面不显示演示专区）。 */
    val demo: DemoDataTools? = null,
)

/**
 * 服务端下发的界面文案（需求池 14）：按语言给一张「覆盖表」，App 把它作为 Strings 的 overrides 叠在内置文案上。
 * 先发缓存（本地库），再拉远端；没有缓存也没有网络时发空表（只用内置三语）。新语言（内置没有的）完全靠它。
 */
interface UiStringsRepository {
    fun strings(lang: LangCode): Flow<Map<String, String>>
}

/** 远端配置（需求池 13 / 14 / 18）：先缓存后远端；拿不到时用 AppConfig 默认值。 */
interface AppConfigRepository {
    val config: Flow<AppConfig>
    suspend fun refresh()
}
