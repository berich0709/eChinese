package com.echinese.feature.practice.today

import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.model.study.Goal
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.syllabus.PointKind
import com.echinese.core.model.study.TodayKind
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.syllabus.pointKindOf
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.TimeZone
import kotlin.math.roundToInt

/*
 * 练习首页（P15）的状态与计算。
 *
 * 数据只来自 Repositories（docs/tasks/V-13.md「数据」）：
 * - repos.study.today：今天的提分清单（分钟、各段题数、预计提分）；
 * - repos.study.knowledgeStates：到期数 = due ≤ 现在；错题数 = 有 lastWrongItemId 且 mastery < 0.8；
 * - repos.study.favorites：收藏数；
 * - repos.syllabus.points(目标级别, kind) × knowledgeStates：知识库三格的「掌握 x / y」。
 * 到期 / 错题的题 id 优先取考点最近答错的题，没有时从课程内容里按主考点找（最多 [MAX_REVIEW_ITEMS] 题）。
 * 日期按设备时区算日历日（Dates.kt）。界面只渲染 [PracticeHomeUiState]，不含任何仓库调用。
 */

/** 复习 / 错题入口最多带几题（任务卡：最多 10 题）。 */
internal const val MAX_REVIEW_ITEMS = 10

/** 知识库三格的顺序：词汇、汉字、语法。 */
internal val KNOWLEDGE_KINDS = listOf(PointKind.WORD, PointKind.CHAR, PointKind.GRAMMAR)

/** 知识点前缀认不出的考点，计入「其他」。 */
internal const val OTHER_KIND = "other"

/** 入口卡的分类计数：词 / 字 / 语法 / 话题 / 题型 / 其他。 */
internal data class KindCountUi(val kind: String, val count: Int)

/** 到期 / 错题入口卡的展示数据；[itemIds] 为 0 时置灰（点不动）。 */
internal data class PracticeEntryUi(
    val count: Int = 0,
    val itemIds: List<String> = emptyList(),
    val breakdown: List<KindCountUi> = emptyList(),
) {
    val enabled: Boolean get() = itemIds.isNotEmpty()
}

/** 今天卡的简版：[reviewCount] / [lessonSections] / [drillCount] 全为 0 时今天已完成。 */
internal data class TodaySummaryUi(
    val minutes: Int = 0,
    val expectedGain: Double = 0.0,
    val reviewCount: Int = 0,
    val lessonSections: Int = 0,
    val drillCount: Int = 0,
) {
    val done: Boolean get() = reviewCount <= 0 && lessonSections <= 0 && drillCount <= 0
}

/** 知识库一格：掌握数 / 总数；[fraction] 用于环形进度。 */
internal data class KnowledgeRowUi(
    val kind: String = PointKind.WORD,
    val mastered: Int = 0,
    val total: Int = 0,
) {
    val fraction: Float get() = if (total <= 0) 0f else (mastered.toFloat() / total).coerceIn(0f, 1f)
    val percent: Int get() = (fraction * 100).roundToInt()
}

/** 练习首页的不可变状态；[loaded] 为 false 表示还在取数据（不渲染假数字）。 */
internal data class PracticeHomeUiState(
    val loaded: Boolean = false,
    /** 没有目标：整页一张引导卡（知识库要知道目标级别才能算）。 */
    val goalMissing: Boolean = false,
    val level: Int = 0,
    /** 目标级别对应的 repos 课程 id；播放 id 的 courseId 用它。 */
    val courseId: String = "",
    /** 设备时区的 yyyy-MM-dd（PlayIds.today 用）。 */
    val date: String = "",
    val today: TodaySummaryUi = TodaySummaryUi(),
    val due: PracticeEntryUi = PracticeEntryUi(),
    val wrong: PracticeEntryUi = PracticeEntryUi(),
    val knowledge: List<KnowledgeRowUi> = KNOWLEDGE_KINDS.map { KnowledgeRowUi(kind = it) },
    val favorites: Int = 0,
)

/**
 * 把 repos 仓库的数据拼成 [PracticeHomeUiState]。
 *
 * 目标变化时重新取课程；掌握状态 / 收藏 / 考纲每次变化都重算整页，保证做完一组题回到这页数字立刻刷新。
 * 到期 / 错题的题 id 需要课程内容里「主考点 → 题」的索引，只在有到期考点缺最近错题时才加载（按课程缓存）。
 */
internal class PracticeHomeModel(
    private val repos: Repositories,
    private val clock: Clock,
    private val zone: TimeZone = TimeZone.currentSystemDefault(),
) {
    /** 考点 → 题 id 的索引（内容不变时复用，避免每次状态变化都扫一遍课程）。 */
    private var itemIndex: PointItemIndex? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<PracticeHomeUiState> = repos.study.goal()
        .flatMapLatest { goal ->
            if (goal == null) flowOf(PracticeHomeUiState(loaded = true, goalMissing = true)) else homeFlow(goal)
        }
        .distinctUntilChanged()

    private fun homeFlow(goal: Goal): Flow<PracticeHomeUiState> = flow {
        val courseId = loadOrNull { repos.courses.courseForLevel(goal.level, Purpose.primary(goal.purposes)) }?.id.orEmpty()
        val counters = combine(
            fallback(repos.study.knowledgeStates(), emptyMap()),
            fallback(repos.study.favorites(), emptySet()),
            fallback(repos.syllabus.points(goal.level, PointKind.WORD), emptyList()),
            fallback(repos.syllabus.points(goal.level, PointKind.CHAR), emptyList()),
            fallback(repos.syllabus.points(goal.level, PointKind.GRAMMAR), emptyList()),
        ) { states, favorites, words, chars, grammar ->
            Counters(states, favorites, words, chars, grammar)
        }.distinctUntilChanged()
        counters.collect { snap ->
            val nowMs = clock.nowMs()
            val date = localDate(nowMs, zone).toString()
            val plan = loadOrNull { repos.study.today(date) } ?: TodayPlan(date = date, minutes = 0)
            val due = dueStates(snap.states, nowMs)
            val pointItems = if (courseId.isNotEmpty() && due.any { it.lastWrongItemId == null }) {
                pointItemIndex(courseId).items
            } else {
                emptyMap()
            }
            emit(
                practiceHomeState(
                    level = goal.level,
                    courseId = courseId,
                    date = date,
                    plan = plan,
                    states = snap.states,
                    favorites = snap.favorites,
                    words = snap.words,
                    chars = snap.chars,
                    grammar = snap.grammar,
                    pointItems = pointItems,
                    nowMs = nowMs,
                ),
            )
        }
    }

    /** 课程内容里「主考点 → 第一道可判分的题」；按课程缓存，读不到内容时降级为空表。 */
    private suspend fun pointItemIndex(courseId: String): PointItemIndex {
        itemIndex?.takeIf { it.courseId == courseId }?.let { return it }
        val outline = loadOrNull { repos.courses.outline(courseId) }
        val items = LinkedHashMap<String, String>()
        if (outline != null) {
            val lessons = outline.units.sortedBy { it.order }
                .flatMap { unit -> unit.lessons.sortedBy { it.order } }
            for (lesson in lessons) {
                val content = loadOrNull { repos.courses.lesson(lesson.id) } ?: continue
                for (item in content.sections.flatMap { it.items }) {
                    // 只看可判分的题：展示类步骤不适合放复习 / 错题队列。
                    if (item.scoring != null) items.putIfAbsent(item.primaryPointId, item.id)
                }
            }
        }
        return PointItemIndex(courseId, items).also { itemIndex = it }
    }

    private data class Counters(
        val states: Map<String, KnowledgeState>,
        val favorites: Set<String>,
        val words: List<KnowledgePoint>,
        val chars: List<KnowledgePoint>,
        val grammar: List<KnowledgePoint>,
    )

    private data class PointItemIndex(val courseId: String, val items: Map<String, String>)
}

/** 把仓库数据拼成整页状态（纯函数，单测直接调用）。 */
internal fun practiceHomeState(
    level: Int,
    courseId: String,
    date: String,
    plan: TodayPlan,
    states: Map<String, KnowledgeState>,
    favorites: Set<String>,
    words: List<KnowledgePoint>,
    chars: List<KnowledgePoint>,
    grammar: List<KnowledgePoint>,
    pointItems: Map<String, String>,
    nowMs: Long,
): PracticeHomeUiState {
    val due = dueStates(states, nowMs)
    val wrong = wrongStates(states)
    return PracticeHomeUiState(
        loaded = true,
        level = level,
        courseId = courseId,
        date = date,
        today = todaySummary(plan),
        due = PracticeEntryUi(
            count = due.size,
            itemIds = dueItems(due, pointItems),
            breakdown = kindBreakdown(due),
        ),
        wrong = PracticeEntryUi(
            count = wrong.size,
            itemIds = wrongItems(wrong),
            breakdown = kindBreakdown(wrong),
        ),
        knowledge = listOf(
            knowledgeRow(PointKind.WORD, words, states),
            knowledgeRow(PointKind.CHAR, chars, states),
            knowledgeRow(PointKind.GRAMMAR, grammar, states),
        ),
        favorites = favorites.size,
    )
}

/** 到期复习的考点：due ≤ 现在；按到期时间、考点 id 排序（先到期先复习）。 */
internal fun dueStates(states: Map<String, KnowledgeState>, nowMs: Long): List<KnowledgeState> =
    states.values
        .filter { state -> state.due?.let { it <= nowMs } == true }
        .sortedWith(compareBy<KnowledgeState> { it.due ?: Long.MAX_VALUE }.thenBy { it.pointId })

/** 错题考点：有最近答错的题，且掌握度还没到「掌握」（0.8）。最近答错的排前面。 */
internal fun wrongStates(states: Map<String, KnowledgeState>): List<KnowledgeState> =
    states.values
        .filter { it.lastWrongItemId != null && it.mastery < KnowledgeState.MASTERED }
        .sortedWith(compareByDescending<KnowledgeState> { it.lastReview ?: 0L }.thenBy { it.pointId })

/**
 * 到期复习的题：考点最近答错的题优先，其次用课程内容里主考点对应的题；
 * 同一道题不重复，最多 [limit] 题。
 */
internal fun dueItems(
    states: List<KnowledgeState>,
    pointItems: Map<String, String> = emptyMap(),
    limit: Int = MAX_REVIEW_ITEMS,
): List<String> {
    val picked = LinkedHashSet<String>()
    for (state in states) {
        val itemId = state.lastWrongItemId ?: pointItems[state.pointId] ?: continue
        picked += itemId
        if (picked.size >= limit) break
    }
    return picked.toList()
}

/** 错题的题：每个考点最近答错的那道题，去重后最多 [limit] 题。 */
internal fun wrongItems(states: List<KnowledgeState>, limit: Int = MAX_REVIEW_ITEMS): List<String> =
    states.mapNotNull { it.lastWrongItemId }.distinct().take(limit)

/** 按考点类别计数（词 / 字 / 语法 / 话题 / 题型 / 其他），顺序固定，方便文案拼接。 */
internal fun kindBreakdown(states: List<KnowledgeState>): List<KindCountUi> {
    if (states.isEmpty()) return emptyList()
    val counts = states.groupingBy { pointKindOf(it.pointId) ?: OTHER_KIND }.eachCount()
    return (KNOWLEDGE_KINDS + listOf(PointKind.TOPIC, PointKind.QTYPE, OTHER_KIND))
        .mapNotNull { kind -> counts[kind]?.takeIf { it > 0 }?.let { KindCountUi(kind, it) } }
}

/** 知识库一格：该级考纲里这类考点的总数，以及此刻已掌握的个数。 */
internal fun knowledgeRow(
    kind: String,
    points: List<KnowledgePoint>,
    states: Map<String, KnowledgeState>,
): KnowledgeRowUi = KnowledgeRowUi(
    kind = kind,
    mastered = points.count { states[it.id]?.mastered == true },
    total = points.size,
)

/** 今天卡的简版：分钟、预计提分、复习题数、新内容段数、提分练习题数。 */
internal fun todaySummary(plan: TodayPlan): TodaySummaryUi = TodaySummaryUi(
    minutes = plan.minutes,
    expectedGain = plan.expectedGain,
    reviewCount = plan.parts.filter { it.kind == TodayKind.REVIEW }.sumOf { it.itemIds.size },
    lessonSections = plan.parts.count {
        it.kind == TodayKind.LESSON_SECTION && it.lessonId != null && it.sectionKind != null
    },
    drillCount = plan.parts.filter { it.kind == TodayKind.DRILL }.sumOf { it.itemIds.size },
)

/** 辅助请求失败按 [fallback] 降级；协程取消照常抛出，不吞掉。 */
private fun <T> fallback(flow: Flow<T>, value: T): Flow<T> = flow.catch { e ->
    if (e is CancellationException) throw e
    emit(value)
}

private suspend fun <T> loadOrNull(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
