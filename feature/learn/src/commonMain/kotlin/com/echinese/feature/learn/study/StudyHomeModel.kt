package com.echinese.feature.learn.study

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.study.ReviewItemSource
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.calendarDaysBetween
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.Goal
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.study.TodayKind
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlin.math.roundToInt

/*
 * 学习 Tab 首页（P05）的状态与计算。
 *
 * 数据只来自 Repositories：goal / scoreEstimate / today / lessonProgress / dailySummaries /
 * courseForLevel + outline。日期一律按设备时区算日历日（Dates.kt）；
 * 界面只渲染 [StudyHomeUiState]，不含任何仓库调用。
 */

/** 首页的不可变状态；[loaded] 为 false 表示还在取数据（不渲染卡片，避免闪假数据）。 */
internal data class StudyHomeUiState(
    val loaded: Boolean = false,
    val goal: Goal? = null,
    val courseId: String = "",
    val courseMissing: Boolean = false,
    val examDaysLeft: Int? = null,
    val streakDays: Int = 0,
    val score: ScoreEstimate? = null,
    val today: TodayCardUi = TodayCardUi(),
    val currentLesson: ContinueLessonUi? = null,
    val unit: UnitCardUi? = null,
)

/** 今天卡：分钟数、预计提分与各段（复习 / 课环节 / 提分练习）。 */
internal data class TodayCardUi(
    val date: String = "",
    val minutes: Int = 0,
    val expectedGain: Double = 0.0,
    val parts: List<TodayPartUi> = emptyList(),
) {
    val done: Boolean get() = parts.isEmpty()
    val gain: Int get() = expectedGain.roundToInt()
}

/** 一段今日计划的展示数据；[title] 是服务端给的内容标题，文案拼接在 UI 层做。 */
internal data class TodayPartUi(
    val kind: String,
    val itemCount: Int = 0,
    val reason: String? = null,
    val lessonOrder: Int? = null,
    val sectionKind: String? = null,
    val title: LocalizedText = LocalizedText.Empty,
    val qtypeName: LocalizedText? = null,
)

/** 继续学习卡：当前课、所属单元与 5 段环节进度。 */
internal data class ContinueLessonUi(
    val lessonId: String,
    val lessonOrder: Int,
    val lessonTitle: LocalizedText,
    val unitOrder: Int,
    val unitTitle: LocalizedText,
    val segments: List<SectionSegmentUi>,
)

internal enum class SectionSegmentState { Done, Current, Todo }

internal data class SectionSegmentUi(val kind: String, val state: SectionSegmentState)

/** 本单元卡：单元名、各课与完成状态，以及单元末尾的复习节点。 */
internal data class UnitCardUi(
    val unitId: String,
    val unitOrder: Int,
    val title: LocalizedText,
    val lessons: List<UnitLessonUi>,
    /** 到期 + 错题去重后的复习题数；> 0 时在课列表末尾显示「复习 n 题」节点。 */
    val reviewCount: Int = 0,
)

internal data class UnitLessonUi(
    val lessonId: String,
    val order: Int,
    val title: LocalizedText,
    /** [LessonStatus] 之一。 */
    val state: String,
    /** 本课的环节（[LessonOutline.sections] 的顺序）；已完成环节在图标上显示为实心。 */
    val sections: List<LessonSectionUi> = emptyList(),
)

/** 课的一行里的一个环节图标：[kind] 是 [SectionKind] 之一，[done] 为 true 时画实心。 */
internal data class LessonSectionUi(val kind: String, val done: Boolean)

/**
 * 把 repos 仓库的数据拼成 [StudyHomeUiState]。
 *
 * 目标变化时重新取课程与大纲；进度 / 预计分数每次变化都重算今日计划与每日汇总，
 * 保证完成一个环节后首页立刻刷新。任何一次辅助请求失败都按空数据降级，不阻塞整页。
 *
 * [reviewItems] 是单元末尾复习节点的题源（到期 / 错题）；默认空实现只为预览与不关心复习的
 * 单测，生产由 [StudyTab] 传入 shell 持有的 ReviewItemSource。
 */
internal class StudyHomeModel(
    private val repos: Repositories,
    private val clock: Clock,
    private val zone: TimeZone = TimeZone.currentSystemDefault(),
    private val reviewItems: ReviewItemSource = NoReviewItems,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<StudyHomeUiState> = repos.study.goal()
        .flatMapLatest { goal ->
            if (goal == null) flowOf(StudyHomeUiState(loaded = true)) else homeFlow(goal)
        }
        .distinctUntilChanged()

    private fun homeFlow(goal: Goal): Flow<StudyHomeUiState> = flow {
        val course = repos.courses.courseForLevel(goal.level, Purpose.primary(goal.purposes))
        if (course == null) {
            emit(StudyHomeUiState(loaded = true, goal = goal, courseMissing = true))
            return@flow
        }
        val outline = repos.courses.outline(course.id)
        combine(
            repos.study.lessonProgress(course.id),
            repos.study.scoreEstimate(),
        ) { progress, score -> progress to score }
            .distinctUntilChanged()
            .collect { (progress, score) ->
                emit(buildState(goal, course.id, outline, progress, score))
            }
    }

    private suspend fun buildState(
        goal: Goal,
        courseId: String,
        outline: CourseOutline,
        progress: List<LessonProgress>,
        score: ScoreEstimate?,
    ): StudyHomeUiState {
        val nowMs = clock.nowMs()
        val todayDate = localDate(nowMs, zone).toString()
        val weekStart = weekStartDate(nowMs, zone)
        val plan = orNull { repos.study.today(todayDate) } ?: TodayPlan(date = todayDate, minutes = 0)
        val summaries = orNull { repos.study.dailySummaries(weekStart.toString(), todayDate) } ?: DailySummaries()
        val progressById = progress.associateBy { it.lessonId }
        val lesson = firstUnfinishedLesson(outline, progressById, goal.startLessonId)
        val unit = currentUnit(outline, lesson)
        val daysLeft = examDaysLeft(goal.examDate, nowMs, zone)
        val parts = resolveTodayParts(plan, outline, goal.purposes, daysLeft)
        // 没有当前单元就没有课列表，也不显示复习节点；有单元时才去算复习题数。
        val reviewCount = if (unit != null) loadReviewNodeCount() else 0
        return StudyHomeUiState(
            loaded = true,
            goal = goal,
            courseId = courseId,
            examDaysLeft = daysLeft,
            streakDays = summaries.streakDays,
            score = score,
            today = TodayCardUi(
                date = plan.date.ifBlank { todayDate },
                minutes = plan.minutes,
                // 预计提分来自题型练习段（TodayPlanner）；这一段被过滤掉时不再显示提分。
                expectedGain = if (parts.any { it.kind == TodayKind.DRILL }) plan.expectedGain else 0.0,
                parts = parts,
            ),
            currentLesson = if (lesson != null && unit != null) continueLessonUi(lesson, unit, progressById[lesson.id]) else null,
            unit = unit?.let { unitCardUi(it, progressById, reviewCount) },
        )
    }

    /** 复习节点题数：到期 + 错题，任一来源失败按空表降级（不阻塞首页）。 */
    private suspend fun loadReviewNodeCount(): Int {
        val due = orNull { reviewItems.itemIds(REVIEW_SOURCE_DUE) }.orEmpty()
        val wrong = orNull { reviewItems.itemIds(REVIEW_SOURCE_WRONG) }.orEmpty()
        return reviewNodeCount(due, wrong)
    }

    /**
     * 今日计划的各段：课环节补上「第 k 课」，提分练习补上题型名（考纲里的 Q-…）。
     * 第三段（考试题型练习）后端以后按学习目的下发，这里按卡片的规则先过滤：只在考级目的、考期 8 周内出现。
     */
    private suspend fun resolveTodayParts(
        plan: TodayPlan,
        outline: CourseOutline,
        purposes: List<String>,
        daysLeft: Int?,
    ): List<TodayPartUi> {
        val lessons = outline.units.sortedBy { it.order }.flatMap { it.lessons.sortedBy { it.order } }
        val parts = plan.parts.filter { part ->
            part.kind != TodayKind.DRILL || showExamDrill(purposes, daysLeft)
        }
        val drillIds = parts.filter { it.kind == TodayKind.DRILL }.flatMap { it.itemIds }
        val qtypeName = drillQtypeName(drillIds)
        return parts.map { part ->
            val lesson = part.lessonId?.let { id -> lessons.firstOrNull { it.id == id } }
            TodayPartUi(
                kind = part.kind,
                itemCount = part.itemIds.size,
                reason = part.reason,
                lessonOrder = lesson?.order,
                sectionKind = part.sectionKind,
                title = part.title,
                qtypeName = if (part.kind == TodayKind.DRILL) qtypeName else null,
            )
        }
    }

    /** 提分练习段的题型名：取第一道题的 qtypeId，再查考纲里的题型（找不到就不显示题型名）。 */
    private suspend fun drillQtypeName(itemIds: List<String>): LocalizedText? {
        if (itemIds.isEmpty()) return null
        val items = orNull { repos.courses.items(itemIds) }.orEmpty()
        val qtypeId = items.firstNotNullOfOrNull { it.qtypeId } ?: return null
        val point = orNull { repos.syllabus.point(qtypeId) }
        return (point as? KnowledgePoint.QuestionType)?.name
    }

    private fun continueLessonUi(lesson: LessonOutline, unit: CourseUnit, progress: LessonProgress?) =
        ContinueLessonUi(
            lessonId = lesson.id,
            lessonOrder = lesson.order,
            lessonTitle = lesson.title,
            unitOrder = unit.order,
            unitTitle = unit.title,
            segments = sectionSegments(progress),
        )

    private fun unitCardUi(unit: CourseUnit, progress: Map<String, LessonProgress>, reviewCount: Int) =
        UnitCardUi(
            unitId = unit.id,
            unitOrder = unit.order,
            title = unit.title,
            lessons = unit.lessons.sortedBy { it.order }.map { lesson ->
                val lessonProgress = progress[lesson.id]
                UnitLessonUi(
                    lessonId = lesson.id,
                    order = lesson.order,
                    title = lesson.title,
                    state = lessonProgress?.state ?: LessonStatus.AVAILABLE,
                    sections = lessonSections(lesson, lessonProgress),
                )
            },
            reviewCount = reviewCount,
        )

    /** 辅助请求失败按空数据降级；协程取消照常抛出，不吞掉。 */
    private suspend fun <T> orNull(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}

// ── 纯计算（单测直接调用） ──

/**
 * 当前课：从定级起点 [startLessonId]（没有或找不到时从第一课）开始，按单元顺序、课顺序第一个还没完成的课
 * （没有进度记录的课算未完成）。与今日计划（TodayPlanner）的「下一课」规则一致。
 */
internal fun firstUnfinishedLesson(
    outline: CourseOutline,
    progress: Map<String, LessonProgress>,
    startLessonId: String? = null,
): LessonOutline? {
    val lessons = outline.units.sortedBy { it.order }.flatMap { it.lessons.sortedBy { it.order } }
    val start = startLessonId?.let { id -> lessons.indexOfFirst { it.id == id }.takeIf { it >= 0 } } ?: 0
    return lessons.drop(start).firstOrNull { progress[it.id]?.state != LessonStatus.DONE }
}

/** 当前课所属单元；全部完成时显示最后一个单元。 */
internal fun currentUnit(outline: CourseOutline, lesson: LessonOutline?): CourseUnit? {
    val containing = lesson?.let { target ->
        outline.units.firstOrNull { unit -> unit.lessons.any { it.id == target.id } }
    }
    return containing ?: outline.units.sortedBy { it.order }.lastOrNull()
}

/** 5 段环节进度：已完成绿色、第一个没完成的为「进行中」、其余未做。 */
internal fun sectionSegments(progress: LessonProgress?): List<SectionSegmentUi> {
    val done = progress?.sectionsDone.orEmpty().toSet()
    val currentIndex = SectionKind.ALL.indexOfFirst { it !in done }
    return SectionKind.ALL.mapIndexed { index, kind ->
        val state = when {
            kind in done -> SectionSegmentState.Done
            index == currentIndex -> SectionSegmentState.Current
            else -> SectionSegmentState.Todo
        }
        SectionSegmentUi(kind, state)
    }
}

/**
 * 课的一行里的环节图标：按大纲给的环节顺序；整课完成时全部实心，进行中的课只把已完成的环节画实心。
 * 大纲没写环节时（旧内容）退回 5 个固定环节。
 */
internal fun lessonSections(lesson: LessonOutline, progress: LessonProgress?): List<LessonSectionUi> {
    val kinds = lesson.sections.map { it.kind }.ifEmpty { SectionKind.ALL }
    val done = if (progress?.state == LessonStatus.DONE) SectionKind.ALL.toSet() else progress?.sectionsDone.orEmpty().toSet()
    return kinds.map { kind -> LessonSectionUi(kind = kind, done = kind in done) }
}

/** 复习来源（与 [ReviewItemSource] / [com.echinese.core.model.route.Route.ReviewRoute] 的约定一致）。 */
internal const val REVIEW_SOURCE_DUE = "due"
internal const val REVIEW_SOURCE_WRONG = "wrong"

/**
 * 单元末尾复习节点的题数：到期题 + 错题去重（同一道题两边都有只算一次）。
 * 两个来源都是题 id 列表，计数只看去重后的数量。
 */
internal fun reviewNodeCount(due: List<String>, wrong: List<String>): Int = (due + wrong).distinct().size

/** 只有 > 0 道复习题时才在单元课列表末尾显示「复习 n 题」节点。 */
internal fun showReviewNode(count: Int): Boolean = count > 0

/**
 * 今日第三段（考试题型练习）只在考级目的、考期 8 周内出现；考试已过或没有考试日期时不出现。
 * 后端以后按学习目的下发，这里先按卡片规则兜底过滤。
 */
internal fun showExamDrill(purposes: List<String>, examDaysLeft: Int?): Boolean =
    Purpose.primary(purposes) == Purpose.EXAM && examDaysLeft != null && examDaysLeft in 0..EXAM_DRILL_DAYS

/** 考试倒计时（日历日）；没有考试日期或日期格式不对时为 null。 */
internal fun examDaysLeft(examDate: String?, nowMs: Long, zone: TimeZone): Int? {
    val date = examDate?.takeIf { it.isNotBlank() }?.let { parseDate(it) } ?: return null
    return calendarDaysBetween(nowMs, date.atStartOfDayIn(zone).toEpochMilliseconds(), zone)
}

/** 本周第一天（周一）的设备时区日历日。 */
internal fun weekStartDate(nowMs: Long, zone: TimeZone): LocalDate {
    val today = localDate(nowMs, zone)
    return today.minus(today.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
}

/** 环节的界面名；不认识的环节类型返回 null（调用方回退到内容标题）。 */
internal fun sectionLabel(kind: String?, strings: Strings): String? = when (kind) {
    SectionKind.DIALOGUE -> strings["learn.study.section.dialogue"]
    SectionKind.WORDS -> strings["learn.study.section.words"]
    SectionKind.GRAMMAR -> strings["learn.study.section.grammar"]
    SectionKind.PRACTICE -> strings["learn.study.section.practice"]
    SectionKind.QUIZ -> strings["learn.study.section.quiz"]
    else -> null
}

/** 预计提分显示：整数不带小数点，非整数保留一位。 */
internal fun formatGain(value: Double): String {
    val tenths = (value * 10).roundToInt()
    return if (tenths % 10 == 0) (tenths / 10).toString() else (tenths / 10.0).toString()
}

/** 分数显示：四舍五入到整数。 */
internal fun formatScore(value: Double): String = value.roundToInt().toString()

/** 考期在 8 周内才把考试题型练习放进「今天」。 */
private const val EXAM_DRILL_DAYS = 56

private fun parseDate(value: String): LocalDate? = runCatching { LocalDate.parse(value) }.getOrNull()

/** 没有接入复习题源时（预览 / 不关心复习的单测）的空实现：永远没有可复习的题。 */
private object NoReviewItems : ReviewItemSource {
    override suspend fun itemIds(source: String): List<String> = emptyList()
}
