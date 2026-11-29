package com.echinese.feature.practice.points

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.syllabus.PointKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update

/*
 * P18 知识库的状态与数据。
 *
 * 数据只来自 Repositories：syllabus.points(等级, 类别) 提供目标级别的考点，收藏（FAVORITE_KIND）按收藏 id
 * 用 pointsByIds 跨级别取；study.knowledgeStates() 提供掌握状态，study.favorites() 提供收藏；
 * 所属课来自 courses.outline(级别课程) 里每课的 newPointIds。
 * 筛选（类别 / 课 / 掌握状态）是页面自己的状态：用户点筛选条只改这三个值，仓库数据一变整页重算。
 * 「练这些」在点击时才算题：用当前筛选结果的前 10 个考点，从课程内容里找主考点对应的可判分题，
 * 播放 id 用 PlayIds.items("points", 题 id)。按钮是否可点同样要求至少找到一道题（不是列表非空即可）。
 */

/** 页面自己的筛选状态（不可变，单向数据流）。 */
internal data class PointsFilters(
    val kind: String = PointKind.WORD,
    val status: PointStatus = PointStatus.All,
    /** null = 全部课。 */
    val lessonId: String? = null,
)

/** 知识库的不可变页面状态；[loaded] 为 false 时只显示顶栏，不渲染假数字。 */
internal data class PointsUiState(
    val loaded: Boolean = false,
    val level: Int = 0,
    val kind: String = PointKind.WORD,
    /** 播放 id 里的 courseId（目标级别的课程）；没有课程时为空，底部按钮置灰。 */
    val courseId: String = "",
    val status: PointStatus = PointStatus.All,
    val counts: Map<PointStatus, Int> = emptyMap(),
    val lessons: List<LessonFilterUi> = emptyList(),
    val lessonId: String? = null,
    val rows: List<PointRowUi> = emptyList(),
    /** 当前筛选下能否「练这些」：至少找到一道可判分的题（由 [PointsModel.state] 计算）。 */
    val practiceEnabled: Boolean = false,
) {
    val favorite: Boolean get() = kind == FAVORITE_KIND

    /** 当前筛选的考点数（底部「练这些（n）」的 n）。 */
    val count: Int get() = rows.size

    /** 收藏页跨级别展示，不标示目标级别的「HSK n」标签（否则会误导成只有这一级）。 */
    val showLevelChip: Boolean get() = !favorite

    fun countOf(status: PointStatus): Int = counts[status] ?: 0
}

/** 「练这些」的播放目标：课程 id + PlayIds.items 生成的播放 id。 */
internal data class PointsPracticeTarget(val courseId: String, val playId: String)

internal class PointsModel(
    private val repos: Repositories,
    private val level: Int,
    initialKind: String,
) {
    private val filters = MutableStateFlow(PointsFilters(kind = normalizeKind(initialKind)))

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<PointsUiState> = flow {
        val courseId = loadPointsOrNull { repos.courses.courseForLevel(level, primaryPurpose()) }?.id.orEmpty()
        val outline = if (courseId.isEmpty()) null else loadPointsOrNull { repos.courses.outline(courseId) }
        val lessons = pointLessons(outline)
        val outlineLessons = lessonsOf(outline)
        combine(
            filters.flatMapLatest { pointFlow(it.kind) },
            pointsFlowOf { repos.study.knowledgeStates() },
            pointsFlowOf { repos.study.favorites() },
            filters,
        ) { points, states, favorites, filter ->
            val view = pointsUiState(level, courseId, filter, lessons, points, states, favorites)
            // 「练这些」要求当前筛选里至少有一个考点能在目标级别课程里找到可判分的题。
            val itemIds = itemIdsForPoints(
                pointIds = view.rows.map { it.id }.distinct().take(MAX_PRACTICE_POINTS),
                lessons = outlineLessons,
            )
            view.copy(practiceEnabled = itemIds.isNotEmpty())
        }
            .distinctUntilChanged()
            .collect { emit(it) }
    }

    /** 切类别时清空课筛选：每类的课集合不同，留着旧选择会让列表看起来「莫名少了」。 */
    fun selectKind(kind: String) {
        filters.update { it.copy(kind = normalizeKind(kind), lessonId = null) }
    }

    fun selectStatus(status: PointStatus) {
        filters.update { it.copy(status = status) }
    }

    /** null = 全部课。 */
    fun selectLesson(lessonId: String?) {
        filters.update { it.copy(lessonId = lessonId) }
    }

    /**
     * 「练这些」：按当前筛选取最多 [MAX_PRACTICE_POINTS] 个考点，每个考点取一道可判分的题
     * （课程内容里主考点匹配的第一道题），拼成 PlayIds.items 播放 id。没有可播放的题时返回 null。
     */
    suspend fun practice(): PointsPracticeTarget? {
        val filter = filters.value
        val courseId = loadPointsOrNull { repos.courses.courseForLevel(level, primaryPurpose()) }?.id ?: return null
        val outline = loadPointsOrNull { repos.courses.outline(courseId) } ?: return null
        val lessons = pointLessons(outline)
        val points = firstOrEmpty(pointFlow(filter.kind), emptyList())
        val states = firstOrEmpty(pointsFlowOf { repos.study.knowledgeStates() }, emptyMap())
        val favorites = firstOrEmpty(pointsFlowOf { repos.study.favorites() }, emptySet())
        val pointIds = pointsView(points, states, favorites, filter.kind, filter.lessonId, filter.status, lessons)
            .rows
            .map { it.id }
            .distinct()
            .take(MAX_PRACTICE_POINTS)
        val itemIds = itemIdsForPoints(pointIds, lessonsOf(outline))
        if (itemIds.isEmpty()) return null
        return PointsPracticeTarget(courseId, PlayIds.items(PRACTICE_KEY, itemIds))
    }

    /** 当前目标的主目的；没有目标时按考级处理（与 courseForLevel 的默认值一致）。 */
    private fun primaryPurpose(): String =
        repos.study.goal().value?.let { Purpose.primary(it.purposes) } ?: Purpose.EXAM

    /** 当前类别（收藏 = 按收藏 id 跨级别取的考点）的考点流。 */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun pointFlow(kind: String): Flow<List<KnowledgePoint>> = when (kind) {
        // 收藏跨级别：低级别收藏也要显示，不能再按目标级别的 points(level, …) 过滤。
        FAVORITE_KIND -> pointsFlowOf { repos.study.favorites() }
            .distinctUntilChanged()
            .mapLatest { ids -> loadPointsOrNull { repos.syllabus.pointsByIds(ids.toList()) }.orEmpty() }

        else -> pointsFlowOf { repos.syllabus.points(level, kind) }
    }

    /** 按 point 顺序找题：每个考点只取第一道可判分的题，找不到的考点跳过。 */
    private suspend fun itemIdsForPoints(pointIds: List<String>, lessons: List<LessonOutline>): List<String> {
        if (pointIds.isEmpty()) return emptyList()
        val wanted = pointIds.toSet()
        val found = LinkedHashMap<String, String>()
        for (lesson in lessons) {
            val content = loadPointsOrNull { repos.courses.lesson(lesson.id) } ?: continue
            for (item in content.sections.flatMap { it.items }) {
                // 只取可判分的题：展示类步骤不适合放进练习队列。
                if (item.scoring == null || item.primaryPointId !in wanted) continue
                found.putIfAbsent(item.primaryPointId, item.id)
            }
            if (found.keys.containsAll(wanted)) break
        }
        return pointIds.mapNotNull { found[it] }.distinct()
    }
}

/** 把仓库数据拼成整页状态（纯函数，单测直接调用）。 */
internal fun pointsUiState(
    level: Int,
    courseId: String,
    filters: PointsFilters,
    lessons: Map<String, PointLesson>,
    points: List<KnowledgePoint>,
    states: Map<String, KnowledgeState>,
    favorites: Set<String>,
): PointsUiState {
    val view = pointsView(points, states, favorites, filters.kind, filters.lessonId, filters.status, lessons)
    return PointsUiState(
        loaded = true,
        level = level,
        kind = filters.kind,
        courseId = courseId,
        status = filters.status,
        counts = view.counts,
        lessons = view.lessons,
        lessonId = filters.lessonId?.takeIf { id -> view.lessons.any { it.lessonId == id } },
        rows = view.rows,
    )
}

/** 辅助请求失败降级为空数据（与练习首页一致）；协程取消照常抛出。 */
internal fun <T> pointsFlowOf(block: () -> Flow<T>): Flow<T> = try {
    block().catch { e ->
        if (e is CancellationException) throw e
        // 仓库流本身出错时不再发数据，页面按空列表显示。
    }
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    flow { }
}

internal suspend fun <T> loadPointsOrNull(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

internal suspend fun <T> firstOrEmpty(flow: Flow<T>, empty: T): T = try {
    flow.first()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    empty
}
