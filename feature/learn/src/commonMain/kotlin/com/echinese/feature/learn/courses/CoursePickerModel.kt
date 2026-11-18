package com.echinese.feature.learn.courses

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.commerce.ContentRef
import com.echinese.core.model.commerce.Entitlement
import com.echinese.core.model.commerce.covers
import com.echinese.core.model.content.Course
import com.echinese.feature.learn.LearnModel
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlin.math.roundToInt

/** 课程行在面板里的四种状态；当前课优先于「已完成」，未拥有权益优先于所有状态。 */
enum class CourseRowStatus { Done, Current, Available, Locked }

/** 一行课程的不可变展示数据。[completion] 是 0f–1f 的完成度。 */
data class CourseRowState(
    val course: Course,
    val completion: Float,
    val status: CourseRowStatus,
)

/** 面板的两组课程；顺序与仓库返回顺序一致，不在客户端排序。 */
data class CoursePickerUiState(
    val main: List<CourseRowState> = emptyList(),
    val special: List<CourseRowState> = emptyList(),
)

/**
 * 课程切换面板的数据：课程列表 + 每门课的完成度 + 权益 + 当前课。
 *
 * 当前课与学习 Tab 使用同一条规则 [LearnModel.pickCourse]（设置里的 currentCourseId，
 * 没有就取第一门主线课）；权益用 [covers] 按注入的时钟判断，面板本身不读系统时间。
 */
class CoursePickerModel(private val repos: Repositories, private val clock: Clock) {
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<CoursePickerUiState> =
        combine(
            repos.courses.courses(LearnModel.DEFAULT_SUBJECT),
            repos.settings.settings,
            repos.entitlements.entitlements,
        ) { courses, settings, entitlements ->
            val currentId = LearnModel.pickCourse(courses, settings.currentCourseId)?.id
            PickerInput(courses, currentId, entitlements)
        }.flatMapLatest { input ->
            val visible = input.courses.filter { it.kind == KIND_MAIN || it.kind == KIND_SPECIAL }
            if (visible.isEmpty()) {
                flowOf(CoursePickerUiState())
            } else {
                combine(visible.map { repos.learning.progress(it.id) }) { snapshots ->
                    val completions = visible.mapIndexed { index, course -> course.id to snapshots[index].completion }.toMap()
                    buildCoursePickerState(
                        courses = visible,
                        currentCourseId = input.currentCourseId,
                        entitlements = input.entitlements,
                        nowMs = clock.nowMs(),
                        completions = completions,
                    )
                }
            }
        }

    /** 切换课程（写设置，学习 Tab 随设置流自动刷新）。 */
    suspend fun selectCourse(courseId: String) {
        repos.settings.update { it.copy(currentCourseId = courseId) }
    }

    private data class PickerInput(
        val courses: List<Course>,
        val currentCourseId: String?,
        val entitlements: List<Entitlement>,
    )

    private companion object {
        const val KIND_MAIN = "main"
        const val KIND_SPECIAL = "special"
    }
}

/**
 * 是否拥有某门课：offerIds 为空即免费；否则任一权益的 scope = course 且 refIds 覆盖课程 id。
 * 时间窗由 [covers] 判断。
 */
internal fun ownsCourse(course: Course, entitlements: List<Entitlement>, nowMs: Long): Boolean =
    course.offerIds.isEmpty() || entitlements.covers(ContentRef("course", course.id), nowMs)

/**
 * 行状态：没有权益 → 锁定；否则当前课 → 当前；完成度 = 1 → 完成；其余可学。
 * 当前课即使已经 100% 也保持「当前」，避免面板刚切过去就显示完成。
 */
internal fun courseRowStatus(
    course: Course,
    completion: Float,
    currentCourseId: String?,
    owned: Boolean,
): CourseRowStatus = when {
    !owned -> CourseRowStatus.Locked
    course.id == currentCourseId -> CourseRowStatus.Current
    completion >= 1f -> CourseRowStatus.Done
    else -> CourseRowStatus.Available
}

/** 完成度转百分比（四舍五入，NaN 和越界值都收敛到 0–100）。 */
internal fun completionPercent(completion: Float): Int =
    if (completion.isNaN()) 0 else (completion.coerceIn(0f, 1f) * 100).roundToInt()

/**
 * 左侧方块文字：有等级时去掉「HSK」前缀（HSK 2 → 2、HSK 7–9 → 7–9）；
 * 专项课没有等级，退到当前语言的课程标题首字。
 */
internal fun courseBadgeLabel(course: Course, lang: String): String {
    val level = course.level?.trim().orEmpty()
    if (level.isNotEmpty()) return level.removePrefix("HSK").trim()
    return course.title[lang].trim().take(1)
}

/** 把仓库数据拼成两组课程行；不在客户端排序，main / special 之外的课程类型暂不展示。 */
internal fun buildCoursePickerState(
    courses: List<Course>,
    currentCourseId: String?,
    entitlements: List<Entitlement>,
    nowMs: Long,
    completions: Map<String, Float>,
): CoursePickerUiState {
    val rows = courses.map { course ->
        val completion = completions[course.id] ?: 0f
        CourseRowState(
            course = course,
            completion = completion,
            status = courseRowStatus(course, completion, currentCourseId, ownsCourse(course, entitlements, nowMs)),
        )
    }
    return CoursePickerUiState(
        main = rows.filter { it.course.kind == "main" },
        special = rows.filter { it.course.kind == "special" },
    )
}
