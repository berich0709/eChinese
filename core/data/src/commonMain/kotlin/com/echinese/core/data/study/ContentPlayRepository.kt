package com.echinese.core.data.study

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.PlayRepository
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.Paper
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.course.PlayIds
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.first

/**
 * 复习取题（重构 W-05）：从学习记录算出要复习的题 id，再拼成 `PlayIds.items("review:due" | "review:wrong", ids)`。
 * 与播放无关，单独抽出来，便于页面只依赖「取题 + 播放」两个能力。
 */
interface ReviewItemSource {
    /** 复习来源（due / wrong，…）；不认识的来源返回空列表。 */
    suspend fun itemIds(source: String): List<String>
}

/** 复习来源：到期考点（due）与最近答错的题（wrong）。 */
internal const val REVIEW_SOURCE_DUE = "due"
internal const val REVIEW_SOURCE_WRONG = "wrong"

/** 没有目标时按默认每天 10 分钟算（与 [buildTodayPlan] 的默认值一致）。 */
private const val DEFAULT_DAILY_MINUTES = 10

class ContentPlayRepository(
    private val courses: CourseRepository,
    private val syllabus: SyllabusRepository,
    private val study: StudyRepository,
    private val clock: Clock = defaultStudyClock(),
) : PlayRepository, ReviewItemSource {

    private val lessons = LessonAssembler(courses, syllabus, study)
    private val papers = PaperAssembler(courses, syllabus)

    /** 考点 → 第一道可判分的题；按目标级别缓存，内容读取失败时降级为空表。 */
    private var itemIndex: PointItemIndex? = null

    override suspend fun lesson(playId: String): Lesson? {
        // 不是播放 id（旧课时 / 网页深链等）时返回 null，由宿主显示错误态。
        val target = PlayIds.parse(playId) ?: return null
        return tryOrNull { lessons.assemble(playId, target) }
    }

    override suspend fun paper(paperId: String): Paper? = tryOrNull { papers.paper(paperId) }

    /**
     * 复习取题：
     * - due：掌握状态到期（due ≤ 现在）的考点，优先用该考点最近答错的题，其次用课程内容里主考点对应的题；
     * - wrong：最近一次答错、之后还没到「掌握」的考点，取最近答错的题。
     * 最多 dailyMinutes / 2 题（与 [buildTodayPlan] 的复习段一致），同一道题只出现一次。
     */
    override suspend fun itemIds(source: String): List<String> {
        if (source != REVIEW_SOURCE_DUE && source != REVIEW_SOURCE_WRONG) return emptyList()
        val states = tryOrNull { study.knowledgeStates().first() } ?: return emptyList()
        if (states.isEmpty()) return emptyList()
        val goal = study.goal().value
        val limit = (goal?.dailyMinutes ?: DEFAULT_DAILY_MINUTES) / 2
        if (limit <= 0) return emptyList()
        return when (source) {
            REVIEW_SOURCE_DUE -> dueReviewItems(states, pointItemIds(goal), clock.nowMs(), limit)
            else -> wrongReviewItems(states, limit)
        }
    }

    /** 课程内容里「主考点 → 第一道可判分的题」；按目标级别缓存。 */
    private suspend fun pointItemIds(goal: Goal?): Map<String, String> {
        val level = goal?.level
        itemIndex?.takeIf { it.level == level }?.let { return it.items }
        val items = LinkedHashMap<String, String>()
        val summaries = if (level != null) {
            listOfNotNull(tryOrNull { courses.courseForLevel(level) })
        } else {
            tryOrNull { courses.courses() }.orEmpty()
        }
        for (summary in summaries) {
            val outline = tryOrNull { courses.outline(summary.id) } ?: continue
            val lessonsInOrder = outline.units.sortedBy { it.order }
                .flatMap { unit -> unit.lessons.sortedBy { it.order } }
            for (lesson in lessonsInOrder) {
                val content = tryOrNull { courses.lesson(lesson.id) } ?: continue
                for (item in content.sections.flatMap { it.items }) {
                    // 只看可判分的题：展示类步骤不适合放进复习。
                    if (item.scoring != null) items.putIfAbsent(item.primaryPointId, item.id)
                }
            }
        }
        return PointItemIndex(level, items).also { itemIndex = it }.items
    }

    private data class PointItemIndex(val level: Int?, val items: Map<String, String>)
}

/**
 * due 复习的题：到期考点按到期时间从早到晚，优先取该考点最近答错的题，其次取内容里主考点对应的题；
 * 同一道题不重复，最多 [limit] 题。
 */
internal fun dueReviewItems(
    states: Map<String, KnowledgeState>,
    pointItems: Map<String, String>,
    nowMs: Long,
    limit: Int,
): List<String> {
    if (limit <= 0) return emptyList()
    val due = states.values
        .filter { !it.familiar && it.due?.let { due -> due <= nowMs } == true }
        .sortedWith(compareBy<KnowledgeState> { it.due ?: Long.MAX_VALUE }.thenBy { it.pointId })
    val picked = LinkedHashSet<String>()
    for (state in due) {
        val itemId = state.lastWrongItemId ?: pointItems[state.pointId] ?: continue
        picked += itemId
        if (picked.size >= limit) break
    }
    return picked.toList()
}

/** wrong 复习的题：最近一次答错、还没到「掌握」的考点，最近答错的排前面；同一道题不重复，最多 [limit] 题。 */
internal fun wrongReviewItems(states: Map<String, KnowledgeState>, limit: Int): List<String> {
    if (limit <= 0) return emptyList()
    return states.values
        .filter { !it.mastered && it.lastWrongItemId != null }
        .sortedWith(compareByDescending<KnowledgeState> { it.lastReview ?: 0L }.thenBy { it.pointId })
        .mapNotNull { it.lastWrongItemId }
        .distinct()
        .take(limit)
}
