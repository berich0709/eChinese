package com.echinese.feature.learn.study

import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.Purpose
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus

/*
 * 学习 Tab 的课程表（产品设计 v1，sop/19 第 04 节）的状态与计算。
 *
 * 数据只来自 Repositories：goal / courseForLevel / outline / lessonProgress / dailySummaries。
 * 页面只有课程表：顶部课程名 + 连续天数、「今天这一课」、按单元列出课；复习归书房，不再算今日计划与分数。
 * 日期一律按设备时区算日历日（Dates.kt）；界面只渲染 [StudyHomeUiState]，不含任何仓库调用。
 */

/** 课程表首页的不可变状态；[loaded] 为 false 时界面画本地骨架（不是白屏），数据到了再换成内容。 */
internal data class StudyHomeUiState(
    val loaded: Boolean = false,
    val goal: Goal? = null,
    val courseId: String = "",
    val courseTitle: LocalizedText = LocalizedText.Empty,
    val courseMissing: Boolean = false,
    /** 取课失败（配了服务器但没网且没有缓存）：显示错误态与重试，不向上抛。 */
    val loadFailed: Boolean = false,
    /** 连续学习天数（设备时区日历日）。 */
    val streakDays: Int = 0,
    /** 「今天这一课」：当前课程里第一节没学完的课；全部学完时为 null。 */
    val today: TodayLessonUi? = null,
    /** 从当前单元开始的课程表（已学完的单元不再占首页空间，完整目录在 CourseRoute）。 */
    val units: List<UnitCardUi> = emptyList(),
    /** 课程总单元数，单元头显示「第 2 单元 · 2 / 3」。 */
    val unitCount: Int = 0,
)

/** 「今天这一课」卡：课名、场景 / 目标、预计时长与环节进度。 */
internal data class TodayLessonUi(
    val lessonId: String,
    val order: Int,
    val title: LocalizedText,
    val scene: LocalizedText = LocalizedText.Empty,
    val estMinutes: Int = 0,
    /** [LessonOutline.sections] 的顺序；完成的环节在进度条上点亮。 */
    val sections: List<LessonSectionUi> = emptyList(),
)

/** 一个单元：单元头（第 n / 总单元数、单元测验状态）与课列表。 */
internal data class UnitCardUi(
    val unitId: String,
    val order: Int,
    val title: LocalizedText,
    /** 单元末的单元测验是否已开放（大纲给了 testOutPaperId）。 */
    val unitTestOpen: Boolean = false,
    val lessons: List<UnitLessonUi> = emptyList(),
)

/** 单元里的一课：完成打勾、当前琥珀金、未解锁显示锁。 */
internal data class UnitLessonUi(
    val lessonId: String,
    val order: Int,
    val title: LocalizedText,
    /** [LessonStatus] 之一。 */
    val state: String,
    /** 是不是「今天这一课」（第一节没学完的课）。 */
    val current: Boolean = false,
    /** 已完成的环节数（当前课显示「学到第 k 个环节」）。 */
    val sectionsDone: Int = 0,
    val estMinutes: Int = 0,
    /** 完成时间；没完成时为 null。 */
    val completedAtMs: Long? = null,
)

/** 课的一个环节：[kind] 是 [SectionKind] 之一，[done] 为 true 时进度条点亮。 */
internal data class LessonSectionUi(val kind: String, val done: Boolean)

/**
 * 把 repos 仓库的数据拼成 [StudyHomeUiState]。
 *
 * 目标变化时重新取课程与大纲；进度变化时重算「今天这一课」与课程表，完成一个环节后首页立刻刷新。
 * 辅助请求失败按空数据降级，不阻塞整页。
 */
internal class StudyHomeModel(
    private val repos: Repositories,
    private val clock: Clock,
    private val zone: TimeZone = TimeZone.currentSystemDefault(),
) {
    /** 重试令牌：错误态点「重试」时 +1，重新取课程。 */
    private val retryToken = MutableStateFlow(0)

    /**
     * 上一次发出的状态。切回学习 Tab 时 [StudyTab] 的模型实例还在，界面先拿 [last] 画上一屏，
     * 再订阅 [state] 静默刷新（PF-1 ②）。
     */
    private val lastState = MutableStateFlow(StudyHomeUiState())

    /** 上一次状态的快照；[StudyTab] 用它作为 collectAsState 的初始值，避免切回 Tab 时闪一帧骨架。 */
    internal val last: StudyHomeUiState get() = lastState.value

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<StudyHomeUiState> = flow {
        // 重新订阅（切回 Tab）时先发上一次的状态：有内容就立刻显示，没有就是 loaded=false 的骨架态。
        emit(lastState.value)
        combine(repos.study.goal(), retryToken) { goal, _ -> goal }
            .flatMapLatest { goal ->
                if (goal == null) flowOf(StudyHomeUiState(loaded = true)) else homeFlow(goal)
            }
            .collect { value ->
                lastState.value = value
                emit(value)
            }
    }.distinctUntilChanged()

    /** 错误态的重试按钮：重新取课程与大纲；再失败仍是错误态。 */
    fun retry() {
        retryToken.update { it + 1 }
    }

    private fun homeFlow(goal: Goal): Flow<StudyHomeUiState> = flow {
        val loaded = try {
            val course = repos.courses.courseForLevel(goal.level, Purpose.primary(goal.purposes))
            if (course == null) {
                emit(StudyHomeUiState(loaded = true, goal = goal, courseMissing = true))
                return@flow
            }
            course to repos.courses.outline(course.id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 配了服务器、没网且没有缓存：学习页显示「课程加载失败」，不把异常抛给界面。
            emit(StudyHomeUiState(loaded = true, goal = goal, loadFailed = true))
            return@flow
        }
        val (course, outline) = loaded
        repos.study.lessonProgress(course.id)
            .distinctUntilChanged()
            .collect { progress -> emit(buildState(goal, course, outline, progress)) }
    }

    private suspend fun buildState(
        goal: Goal,
        course: CourseSummary,
        outline: CourseOutline,
        progress: List<LessonProgress>,
    ): StudyHomeUiState {
        val nowMs = clock.nowMs()
        val todayDate = localDate(nowMs, zone).toString()
        val weekStart = weekStartDate(nowMs, zone)
        val summaries = orNull { repos.study.dailySummaries(weekStart.toString(), todayDate) } ?: DailySummaries()
        val progressById = progress.associateBy { it.lessonId }
        val lesson = firstUnfinishedLesson(outline, progressById, goal.startLessonId)
        val unit = currentUnit(outline, lesson)
        return StudyHomeUiState(
            loaded = true,
            goal = goal,
            courseId = course.id,
            courseTitle = course.title,
            streakDays = summaries.streakDays,
            today = if (lesson != null && unit != null) todayLessonUi(lesson, progressById[lesson.id]) else null,
            units = scheduleUnits(outline, progressById, lesson),
            unitCount = outline.units.size,
        )
    }

    private fun todayLessonUi(lesson: LessonOutline, progress: LessonProgress?) = TodayLessonUi(
        lessonId = lesson.id,
        order = lesson.order,
        title = lesson.title,
        scene = lesson.scene,
        estMinutes = lesson.estMinutes,
        sections = lessonSections(lesson, progress),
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
    val lessons = orderedLessons(outline)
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

/**
 * 课程表：从当前课所在单元开始，按单元 / 课顺序列出。
 * 已学完的单元不再占首页空间（原型从当前单元开始；完整目录在 CourseRoute）；
 * 全部学完时列出最后一个单元，保留整门课的完成状态。
 */
internal fun scheduleUnits(
    outline: CourseOutline,
    progress: Map<String, LessonProgress>,
    current: LessonOutline?,
): List<UnitCardUi> {
    val units = outline.units.sortedBy { it.order }
    if (units.isEmpty()) return emptyList()
    val containing = current?.let { lesson -> units.indexOfFirst { unit -> unit.lessons.any { it.id == lesson.id } } }
    val start = containing?.takeIf { it >= 0 } ?: units.lastIndex
    return units.drop(start).map { unit -> unitCardUi(unit, progress, current?.id) }
}

private fun unitCardUi(
    unit: CourseUnit,
    progress: Map<String, LessonProgress>,
    currentLessonId: String?,
): UnitCardUi = UnitCardUi(
    unitId = unit.id,
    order = unit.order,
    title = unit.title,
    unitTestOpen = unit.testOutPaperId != null,
    lessons = unit.lessons.sortedBy { it.order }.map { lesson ->
        val lessonProgress = progress[lesson.id]
        UnitLessonUi(
            lessonId = lesson.id,
            order = lesson.order,
            title = lesson.title,
            state = lessonProgress?.state ?: LessonStatus.AVAILABLE,
            current = lesson.id == currentLessonId,
            sectionsDone = lessonSections(lesson, lessonProgress).count { it.done },
            estMinutes = lesson.estMinutes,
            completedAtMs = lessonProgress?.completedAt,
        )
    },
)

/**
 * 课的一行里的环节进度：按大纲给的环节顺序；整课完成时全部点亮，进行中的课只点亮已完成的环节。
 * 大纲没写环节时（旧内容）退回 5 个固定环节。
 */
internal fun lessonSections(lesson: LessonOutline, progress: LessonProgress?): List<LessonSectionUi> {
    val kinds = lesson.sections.map { it.kind }.ifEmpty { SectionKind.ALL }
    // 后端课程的环节 kind 是后端的环节 id（se_…），不是固定五种；整课完成时按本课实际的环节列表全部点亮。
    val done = if (progress?.state == LessonStatus.DONE) kinds.toSet() else progress?.sectionsDone.orEmpty().toSet()
    return kinds.map { kind -> LessonSectionUi(kind = kind, done = kind in done) }
}

/** 本周第一天（周一）的设备时区日历日。 */
internal fun weekStartDate(nowMs: Long, zone: TimeZone): LocalDate {
    val today = localDate(nowMs, zone)
    return today.minus(today.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
}

/** 按单元 order、课 order 排好的一课（不依赖仓库返回顺序）。 */
private fun orderedLessons(outline: CourseOutline): List<LessonOutline> =
    outline.units.sortedBy { it.order }.flatMap { unit -> unit.lessons.sortedBy { it.order } }
