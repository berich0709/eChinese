package com.echinese.feature.learn.catalog

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.course.SectionKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

/*
 * P06 课程目录的状态与计算。
 *
 * 数据只来自 Repositories：courseForLevel 之外的 courses() / outline() 取标题与大纲，
 * lessonProgress(courseId) 提供每个环节的完成情况，knowledgeStates() 提供考点掌握度；
 * 「掌握 x / y」只数本课 newPointIds 里 mastered 的考点（契约 KnowledgeState.mastered）。
 * 界面只渲染 [CatalogUiState]，不含任何仓库调用。
 */

/** 目录页的不可变状态；[loaded] 为 false 表示还在取数据（不渲染假列表）。 */
internal data class CatalogUiState(
    val loaded: Boolean = false,
    /** 大纲取不到（离线 / 课程下线）：整页一句提示，不显示假进度。 */
    val missing: Boolean = false,
    val title: LocalizedText = LocalizedText.Empty,
    val level: Int = 0,
    val doneLessons: Int = 0,
    val totalLessons: Int = 0,
    val units: List<CatalogUnitUi> = emptyList(),
    /** 后端课程最新发布版本号摘要（如 v0.1.0）；本地演示课或离线无记录为 null。 */
    val latestVersion: String? = null,
)

/** 一个单元分组：单元标题行（右侧「指南」）+ 本单元的课。 */
internal data class CatalogUnitUi(
    val unitId: String,
    val order: Int,
    val title: LocalizedText,
    val lessons: List<CatalogLessonUi>,
)

/** 一课：序号、课名、场景、本课环节点、「掌握 x / y」与状态。 */
internal data class CatalogLessonUi(
    val lessonId: String,
    val order: Int,
    val title: LocalizedText,
    val scene: LocalizedText,
    val segments: List<CatalogSegmentState>,
    val mastered: Int,
    val pointCount: Int,
    val status: CatalogLessonStatus,
)

/** 环节点的三种状态（原型 .secs 的 d / c / 空）。 */
internal enum class CatalogSegmentState { Done, Current, Todo }

/** 课状态；[None] 表示没开始，目录里不显示状态文字。 */
internal enum class CatalogLessonStatus { None, InProgress, Done }

/**
 * 取课程、大纲，再把进度流与掌握度流拼成 [CatalogUiState]。
 * 大纲只取一次；进度或掌握度每次变化都重算整页，保证从课页返回后勾选与掌握数立刻刷新。
 */
internal class CatalogModel(
    private val repos: Repositories,
    private val courseId: String,
) {
    val state: Flow<CatalogUiState> = flow {
        val course = loadOrNull { repos.courses.courses().firstOrNull { it.id == courseId } }
        val outline = loadOrNull { repos.courses.outline(courseId) }
        if (outline == null) {
            emit(
                CatalogUiState(
                    loaded = true,
                    missing = true,
                    title = course?.title ?: LocalizedText.Empty,
                    level = course?.level ?: 0,
                ),
            )
            return@flow
        }
        val level = course?.level ?: outline.level
        val title = course?.title ?: LocalizedText.Empty
        val versions = loadOrNull { repos.catalog?.courseVersions(courseId) }.orEmpty()
        val latestVersion = (versions.firstOrNull { it.isActive } ?: versions.firstOrNull())
            ?.contentVersion?.takeIf { it.isNotBlank() }?.let { "v$it" }
        combine(
            safeFlow { repos.study.lessonProgress(courseId) },
            safeFlow { repos.study.knowledgeStates() },
        ) { progress, states -> progress to states }
            .distinctUntilChanged()
            .collect { (progress, states) ->
                emit(catalogState(title, level, outline, progress, states, latestVersion))
            }
    }
}

/** 把大纲、进度、掌握度拼成目录页状态。单元 / 课按 order 升序，与仓库返回顺序无关。 */
internal fun catalogState(
    title: LocalizedText,
    level: Int,
    outline: CourseOutline,
    progress: List<LessonProgress>,
    states: Map<String, KnowledgeState>,
    latestVersion: String? = null,
): CatalogUiState {
    val progressById = progress.associateBy { it.lessonId }
    val units = outline.units.sortedBy { it.order }.map { unit ->
        CatalogUnitUi(
            unitId = unit.id,
            order = unit.order,
            title = unit.title,
            lessons = unit.lessons.sortedBy { it.order }.map { lesson ->
                catalogLessonUi(lesson, progressById[lesson.id], states)
            },
        )
    }
    val lessons = units.flatMap { it.lessons }
    return CatalogUiState(
        loaded = true,
        title = title,
        level = level,
        doneLessons = lessons.count { it.status == CatalogLessonStatus.Done },
        totalLessons = lessons.size,
        units = units,
        latestVersion = latestVersion,
    )
}

/** 一课展示数据：掌握数只数 mastered 的考点，环节点按 sectionsDone 算。 */
internal fun catalogLessonUi(
    lesson: LessonOutline,
    progress: LessonProgress?,
    states: Map<String, KnowledgeState>,
): CatalogLessonUi {
    val pointIds = lesson.newPointIds.distinct()
    return CatalogLessonUi(
        lessonId = lesson.id,
        order = lesson.order,
        title = lesson.title,
        scene = lesson.scene,
        segments = catalogSegments(progress, lesson.sections.map { it.kind }),
        mastered = masteredCount(pointIds, states),
        pointCount = pointIds.size,
        status = catalogLessonStatus(progress),
    )
}

/** 「掌握 x / y」的 x：本课 newPointIds 中掌握（mastered）的考点数；重点 id 只算一次。 */
internal fun masteredCount(pointIds: List<String>, states: Map<String, KnowledgeState>): Int =
    pointIds.distinct().count { states[it]?.mastered == true }

/**
 * 本课实际环节的进度点：已完成的显示为 Done，第一个没完成的为 Current，其余 Todo。
 * [kinds] 为空时退回固定的 5 个环节（本地演示课 / 旧内容）。
 * 没有进度（没开始）或进度里没有认识的环节时全部为灰；课已完成时全部点亮
 * （远端合并只写了完成状态与完成时间，没有补 sectionsDone）。
 */
internal fun catalogSegments(
    progress: LessonProgress?,
    kinds: List<String> = SectionKind.ALL,
): List<CatalogSegmentState> {
    val sections = kinds.filter { it.isNotBlank() }.ifEmpty { SectionKind.ALL }
    if (progress?.state == LessonStatus.DONE) return sections.map { CatalogSegmentState.Done }
    val done = progress?.sectionsDone.orEmpty().filter { it in sections }.toSet()
    if (done.isEmpty()) return sections.map { CatalogSegmentState.Todo }
    val current = sections.indexOfFirst { it !in done }
    return sections.mapIndexed { index, kind ->
        when {
            kind in done -> CatalogSegmentState.Done
            index == current -> CatalogSegmentState.Current
            else -> CatalogSegmentState.Todo
        }
    }
}

/** 课状态：完成优先；有未完成环节也算进行中（老进度可能没有把 state 写成 in_progress）。 */
internal fun catalogLessonStatus(progress: LessonProgress?): CatalogLessonStatus = when {
    progress == null -> CatalogLessonStatus.None
    progress.state == LessonStatus.DONE -> CatalogLessonStatus.Done
    progress.state == LessonStatus.IN_PROGRESS || progress.sectionsDone.isNotEmpty() -> CatalogLessonStatus.InProgress
    else -> CatalogLessonStatus.None
}

/** 总进度条比例：没有课或数据异常时为 0，避免除以 0。 */
internal fun completionFraction(done: Int, total: Int): Float =
    if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)

/** 辅助请求失败按空数据降级；协程取消照常抛出，不吞掉。 */
internal suspend fun <T> loadOrNull(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

/** 仓库连 Flow 都拿不到时按空流降级（页面显示没进度，而不是整页失败）。 */
internal fun <T> safeFlow(block: () -> Flow<T>): Flow<T> = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    emptyFlow()
}
