package com.echinese.feature.learn.study

import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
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
 * 学习 Tab 的路线图（XLG-CS-6）：顶部目的标签 + 课程横向路线 + 单元横幅 + 之字形课路线 + 当前课气泡；
 * 整门学完时顶部换成总结卡。数据只来自 Repositories：goal / settings / courses / outline / lessonProgress /
 * dailySummaries / syllabus.pointsByIds / resume。界面只渲染 StudyHomeUiState，不含任何仓库调用。
 */

/** 横向课程路线上的节点状态：学完 = 绿，当前 = 琥珀金，没开始 = 灰。 */
internal enum class CourseRouteState { Done, Current, Todo }

/** 之字路线上课的状态：学完 = ok 绿，当前 = 琥珀金，没学 = 灰。 */
internal enum class LessonRouteState { Done, Current, Todo }

/** 当前课气泡主按钮：开始上课 / 继续上课（断点 stepIndex = 0 时按开始上课）。 */
internal enum class LessonBubbleAction { Start, Continue }

/** 横向课程路线的一门课：级别标签「HSK 1」与状态。 */
internal data class CourseRouteUi(
    val courseId: String,
    val level: Int,
    val state: CourseRouteState,
)

/** 路线上的一个圆钮：取字、状态、学完日期与课名。 */
internal data class LessonNodeUi(
    val lessonId: String,
    val order: Int,
    val title: LocalizedText,
    /** 本课第一个生词的字；没有生词时为 null，界面取课名第一个字。 */
    val wordChar: String? = null,
    val state: LessonRouteState = LessonRouteState.Todo,
    val completedAtMs: Long? = null,
)

/** 当前课气泡里的一个环节标签。 */
internal data class LessonBubbleSectionUi(
    val title: LocalizedText,
    val done: Boolean = false,
    val current: Boolean = false,
)

/** 当前课气泡（卡片 ③）：第几课、学到哪一环、学习目标、生词（前 4 + N）、主按钮。 */
internal data class LessonBubbleUi(
    val lessonId: String,
    val order: Int,
    val title: LocalizedText,
    /** 本机断点落在的环节标题；没有断点（或断点 0）时为 null。 */
    val currentSection: LocalizedText? = null,
    val sections: List<LessonBubbleSectionUi> = emptyList(),
    val goals: List<LocalizedText> = emptyList(),
    val words: List<String> = emptyList(),
    val moreWords: Int = 0,
    val action: LessonBubbleAction = LessonBubbleAction.Start,
)

/** 一个单元：横幅信息 + 之字形路线上的课（没有单元 / 合成单元不画横幅，路线照常）。 */
internal data class UnitRouteUi(
    val unitId: String,
    val order: Int,
    val title: LocalizedText,
    val showBanner: Boolean = true,
    val lessonCount: Int = 0,
    val wordCount: Int = 0,
    val done: Boolean = false,
    val lessons: List<LessonNodeUi> = emptyList(),
)

/** 整门课学完的总结卡（卡片 ④）。 */
internal data class CourseCompleteUi(
    val completedAtMs: Long? = null,
    val unitCount: Int = 0,
    val lessonCount: Int = 0,
    val wordCount: Int = 0,
    val goals: List<LocalizedText> = emptyList(),
    val nextCourseId: String? = null,
    val nextCourseTitle: LocalizedText = LocalizedText.Empty,
    val nextCourseLevel: Int = 0,
)

/** 学习页的不可变状态；[loaded] 为 false 时界面画本地骨架（不是白屏），数据到了再换成内容。 */
internal data class StudyHomeUiState(
    val loaded: Boolean = false,
    val goal: Goal? = null,
    /** 主目的（[Purpose] 之一）：目的标签与路线过滤都看它。 */
    val primaryPurpose: String = Purpose.EXAM,
    /** 主目的下没有课程（卡片 ⓪E）：路线改显示考级路线，上方提示先学考级课程。 */
    val purposeFallback: Boolean = false,
    val courseId: String = "",
    val courseTitle: LocalizedText = LocalizedText.Empty,
    val courseMissing: Boolean = false,
    /** 取课失败（配了服务器但没网且没有缓存）：显示错误态与重试，不向上抛。 */
    val loadFailed: Boolean = false,
    /** 连续学习天数（设备时区日历日）。 */
    val streakDays: Int = 0,
    /** 该目的下的全部课程（按级别排序），点节点切当前课程。 */
    val route: List<CourseRouteUi> = emptyList(),
    /** 当前课程的全部单元（从第一单元开始按顺序列出，长课程用 LazyColumn）。 */
    val units: List<UnitRouteUi> = emptyList(),
    /** 当前课（第一节没学完的课）；整门学完时为 null。 */
    val currentLessonId: String? = null,
    /** 当前课气泡；没有当前课时为 null。 */
    val bubble: LessonBubbleUi? = null,
    /** 整门课学完的总结；没学完时为 null。 */
    val complete: CourseCompleteUi? = null,
)

/**
 * 把 repos 仓库的数据拼成 [StudyHomeUiState]。
 *
 * 目标 / 当前课程设置变化时重新取课程与大纲；进度变化时重算路线、当前课气泡与完成态，完成一课后首页立刻刷新。
 * 当前课内容先按当前课的进度发出来（PF-1 快速出内容），路线里其它课的状态随进度流随后刷新。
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

    internal val last: StudyHomeUiState get() = lastState.value

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<StudyHomeUiState> = flow {
        // 重新订阅（切回 Tab）时先发上一次的状态：有内容就立刻显示，没有就是 loaded=false 的骨架态。
        emit(lastState.value)
        combine(
            repos.study.goal(),
            repos.settings.settings,
            retryToken,
        ) { goal, settings, _ -> HomeInput(goal, settings.currentCourseId) }
            .flatMapLatest { input ->
                val goal = input.goal
                if (goal == null) {
                    flowOf(StudyHomeUiState(loaded = true))
                } else {
                    homeFlow(goal, input.currentCourseId)
                }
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

    /** 点横向路线节点 / 推荐下一门：写 settings.currentCourseId，学习页按当前课程设置重新取课（卡片 ⓪D）。 */
    suspend fun selectCourse(courseId: String) {
        try {
            repos.settings.update { it.copy(currentCourseId = courseId) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 写设置失败不阻塞学习页；下次点仍可再试。
        }
    }

    private fun homeFlow(goal: Goal, currentCourseId: String?): Flow<StudyHomeUiState> = flow {
        val allCourses = try {
            repos.courses.courses()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emit(StudyHomeUiState(loaded = true, goal = goal, loadFailed = true))
            return@flow
        }
        val primary = Purpose.primary(goal.purposes)
        val primaryRoute = routeCoursesForPurpose(allCourses, primary)
        val fallback = primaryRoute.isEmpty()
        val effectivePurpose = if (fallback) Purpose.EXAM else primary
        val route = if (fallback) routeCoursesForPurpose(allCourses, Purpose.EXAM) else primaryRoute
        val current = try {
            currentCourseForHome(allCourses, currentCourseId, effectivePurpose)
                ?: repos.courses.courseForLevel(goal.level, effectivePurpose)
                ?: route.firstOrNull { it.level >= goal.level }
                ?: route.lastOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emit(
                StudyHomeUiState(
                    loaded = true,
                    goal = goal,
                    primaryPurpose = primary,
                    purposeFallback = fallback,
                    loadFailed = true,
                ),
            )
            return@flow
        }
        if (current == null) {
            emit(
                StudyHomeUiState(
                    loaded = true,
                    goal = goal,
                    primaryPurpose = primary,
                    purposeFallback = fallback,
                    route = buildCourseRoute(route, null, emptyMap()),
                    courseMissing = true,
                ),
            )
            return@flow
        }
        val outline = try {
            repos.courses.outline(current.id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emit(
                StudyHomeUiState(
                    loaded = true,
                    goal = goal,
                    primaryPurpose = primary,
                    purposeFallback = fallback,
                    loadFailed = true,
                ),
            )
            return@flow
        }
        val points = loadOrNull {
            repos.syllabus.pointsByIds(orderedLessons(outline).flatMap { it.newPointIds }.distinct())
        }.orEmpty().associateBy { it.id }
        val nowMs = clock.nowMs()
        val today = localDate(nowMs, zone).toString()
        val weekStart = weekStartDate(nowMs, zone).toString()
        val streakDays = loadOrNull { repos.study.dailySummaries(weekStart, today) }?.streakDays ?: 0
        val level = if (current.level > 0) current.level else outline.level
        val tracked = listOf(current) + route.filter { it.id != current.id }
        val allFlows = tracked.map { course -> courseProgressFlow(course.id) }
        // 先用当前课的第一份进度把内容画出来（PF-1 快速出内容）；路线里其它课的完成状态随后刷新。
        val initialProgress = courseProgressFlow(current.id).first()
        emit(
            homeState(
                goal = goal,
                primary = primary,
                fallback = fallback,
                effectivePurpose = effectivePurpose,
                routeCourses = route,
                current = current,
                outline = outline,
                points = points,
                progressByCourse = mapOf(current.id to initialProgress.second),
                streakDays = streakDays,
                level = level,
            ),
        )
        combine(allFlows) { array -> array.associate { it.first to it.second } }.collect { progressByCourse ->
            emit(
                homeState(
                    goal = goal,
                    primary = primary,
                    fallback = fallback,
                    effectivePurpose = effectivePurpose,
                    routeCourses = route,
                    current = current,
                    outline = outline,
                    points = points,
                    progressByCourse = progressByCourse,
                    streakDays = streakDays,
                    level = level,
                ),
            )
        }
    }

    private suspend fun homeState(
        goal: Goal,
        primary: String,
        fallback: Boolean,
        effectivePurpose: String,
        routeCourses: List<CourseSummary>,
        current: CourseSummary,
        outline: CourseOutline,
        points: Map<String, KnowledgePoint>,
        progressByCourse: Map<String, List<LessonProgress>>,
        streakDays: Int,
        level: Int,
    ): StudyHomeUiState {
        val currentProgress = progressByCourse[current.id].orEmpty()
        val progressById = currentProgress.associateBy { it.lessonId }
        val lessons = orderedLessons(outline)
        val lessonNumbers = lessons.mapIndexed { index, item -> item.id to index + 1 }.toMap()
        val lesson = firstUnfinishedLesson(outline, progressById, goal.startLessonId)
        val resumeStep = lesson?.let { resumeStepOf(it.id) }
        val nextCourse = if (lesson == null && lessons.isNotEmpty()) {
            loadOrNull { repos.courses.courseForLevel(level + 1, effectivePurpose) }
        } else {
            null
        }
        val complete = if (lesson == null) courseComplete(outline, currentProgress, nextCourse) else null
        return StudyHomeUiState(
            loaded = true,
            goal = goal,
            primaryPurpose = primary,
            purposeFallback = fallback,
            courseId = current.id,
            courseTitle = current.title,
            streakDays = streakDays,
            route = buildCourseRoute(routeCourses, current.id, progressByCourse),
            units = outline.units.sortedBy { it.order }.map { unit ->
                buildUnitRoute(unit, progressById, lesson?.id, points, lessonNumbers)
            },
            currentLessonId = lesson?.id,
            bubble = lesson?.let {
                buildLessonBubble(it, lessonNumbers[it.id] ?: it.order, progressById[it.id], resumeStep, points)
            },
            complete = complete,
        )
    }

    /** 当前课的本机断点步骤下标；读不到 / 异常按没有断点处理。 */
    private suspend fun resumeStepOf(lessonId: String): Int? = try {
        repos.resume.load(PlayIds.lesson(lessonId))?.stepIndex?.takeIf { it >= 0 }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /** 一门课的进度流（按下标包成 pair，方便 combine 多门课）；流失败 / 不发射时按空进度降级。 */
    private fun courseProgressFlow(courseId: String): Flow<Pair<String, List<LessonProgress>>> = flow {
        var emitted = false
        try {
            repos.study.lessonProgress(courseId).collect { list ->
                emitted = true
                emit(courseId to list)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (!emitted) {
                emitted = true
                emit(courseId to emptyList())
            }
        }
        if (!emitted) emit(courseId to emptyList())
    }

    /** 辅助请求失败按空数据降级；协程取消照常抛出，不吞掉。 */
    private suspend fun <T> loadOrNull(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private data class HomeInput(val goal: Goal?, val currentCourseId: String?)
}

/** 本周第一天（周一）的设备时区日历日。 */
internal fun weekStartDate(nowMs: Long, zone: TimeZone): LocalDate {
    val today = localDate(nowMs, zone)
    return today.minus(today.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
}
