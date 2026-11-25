package com.echinese.core.data.study

import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.study.Goal
import com.echinese.core.model.course.Item
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.study.TodayKind
import com.echinese.core.model.study.TodayPart
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.TodayReason
import kotlin.math.ceil

/*
 * 今天的提分清单（V-04，纯逻辑）。
 *
 * 三段（docs/tasks/V-04.md「今日计划」）：
 * ① review：到期考点 + 最近答错的题；最多 dailyMinutes / 2 题，至少 1 题才出现；
 * ② lesson_section：课程里第一个没完成的课的第一个没完成环节；
 * ③ drill：预计分数建议的题型，从分项卷里取 3 题。
 *
 * 分钟 = 复习与练习每题 0.5 分钟 + 环节 estMinutes，向上取整。
 * 题目查找只读输入里的课程 / 试卷内容；不读时钟、不碰数据库。
 */

internal const val DRILL_ITEM_COUNT = 3
internal const val PRACTICE_ITEM_MINUTES = 0.5
private const val DEFAULT_DAILY_MINUTES = 10

internal data class TodayPlanInput(
    /** 设备时区的 yyyy-MM-dd。 */
    val date: String,
    val goal: Goal?,
    val outline: CourseOutline?,
    /** 课时内容，按 outline 里的课 id 索引。 */
    val lessons: Map<String, CourseLesson>,
    /** 已存的课进度；没有记录的课按 available。 */
    val progress: Map<String, LessonProgress>,
    val states: Map<String, KnowledgeState>,
    val estimate: ScoreEstimate?,
    /** 分项卷（kind = section）里的全部题。 */
    val sectionItems: List<Item>,
    val nowMs: Long,
)

internal fun buildTodayPlan(input: TodayPlanInput): TodayPlan {
    val review = reviewPart(input)
    val lesson = lessonPart(input)
    val drill = drillPart(input)
    val parts = listOfNotNull(review, lesson, drill)

    val practiceItems = (review?.itemIds?.size ?: 0) + (drill?.itemIds?.size ?: 0)
    val lessonMinutes = lesson?.let { sectionEstMinutes(input, it) } ?: 0
    val minutes = ceil(practiceItems * PRACTICE_ITEM_MINUTES + lessonMinutes).toInt()
    val expectedGain = if (drill != null) input.estimate?.suggestion?.expectedGain ?: 0.0 else 0.0

    return TodayPlan(
        date = input.date,
        minutes = minutes,
        expectedGain = expectedGain,
        parts = parts,
    )
}

/**
 * ① 复习：先到期考点（due 从早到晚），再最近答错且还没掌握的题。
 * 到期考点优先用该考点最近答错的题，其次从课程内容里找主考点对应的题。
 * 同一道题只出现一次；最多 dailyMinutes / 2 题。
 */
private fun reviewPart(input: TodayPlanInput): TodayPart? {
    val cap = (input.goal?.dailyMinutes ?: DEFAULT_DAILY_MINUTES) / 2
    if (cap <= 0) return null

    val courseItems = input.outline?.units.orEmpty()
        .sortedBy { it.order }
        .flatMap { unit -> unit.lessons.sortedBy { it.order } }
        .flatMap { outline -> input.lessons[outline.id]?.sections.orEmpty().flatMap { it.items } }
    val answerable = courseItems.filter { it.scoring != null }
    val firstItemByPoint = answerable.groupBy { it.primaryPointId }.mapValues { (_, items) -> items.first().id }

    val dueStates = input.states.values
        .filter { !it.familiar && it.due?.let { due -> due <= input.nowMs } == true }
        .sortedWith(compareBy<KnowledgeState> { it.due ?: Long.MAX_VALUE }.thenBy { it.pointId })
    val wrongStates = input.states.values
        .filter { !it.mastered && it.lastWrongItemId != null }
        .sortedWith(compareByDescending<KnowledgeState> { it.lastReview ?: 0L }.thenBy { it.pointId })

    val picked = LinkedHashMap<String, String>()
    for (state in dueStates) {
        val itemId = state.lastWrongItemId ?: firstItemByPoint[state.pointId] ?: continue
        picked.putIfAbsent(itemId, TodayReason.DUE)
    }
    for (state in wrongStates) {
        val itemId = state.lastWrongItemId ?: continue
        picked.putIfAbsent(itemId, TodayReason.WRONG)
    }

    val selected = picked.entries.take(cap)
    if (selected.isEmpty()) return null
    return TodayPart(
        kind = TodayKind.REVIEW,
        title = REVIEW_TITLE,
        itemIds = selected.map { it.key },
        reason = if (selected.any { it.value == TodayReason.DUE }) TodayReason.DUE else TodayReason.WRONG,
    )
}

/** ② 下一个没完成的课的第一个没完成环节（从 startLessonId 开始）。 */
private fun lessonPart(input: TodayPlanInput): TodayPart? {
    val allLessons = input.outline?.units.orEmpty()
        .sortedBy { it.order }
        .flatMap { unit -> unit.lessons.sortedBy { it.order } }
    if (allLessons.isEmpty()) return null
    val startIndex = input.goal?.startLessonId
        ?.let { id -> allLessons.indexOfFirst { it.id == id }.takeIf { it >= 0 } }
        ?: 0
    val lesson = allLessons.drop(startIndex)
        .firstOrNull { (input.progress[it.id]?.state ?: LessonStatus.AVAILABLE) != LessonStatus.DONE }
        ?: return null
    val done = input.progress[lesson.id]?.sectionsDone.orEmpty()
    // 大纲没写 sections 时（测试 / 旧内容）退回五环节的固定顺序。
    val sectionKind = lesson.sections.firstOrNull { it.kind !in done }?.kind
        ?: if (lesson.sections.isEmpty()) SectionKind.ALL.firstOrNull { it !in done } else null
        ?: return null
    return TodayPart(
        kind = TodayKind.LESSON_SECTION,
        title = LESSON_TITLE,
        lessonId = lesson.id,
        sectionKind = sectionKind,
        reason = TodayReason.NEXT_LESSON,
    )
}

/** ③ 提分练习：最弱题型在分项卷里的 3 题。 */
private fun drillPart(input: TodayPlanInput): TodayPart? {
    val suggestion = input.estimate?.suggestion ?: return null
    val items = input.sectionItems
        .filter { it.qtypeId == suggestion.qtypeId }
        .distinctBy { it.id }
        .take(DRILL_ITEM_COUNT)
    if (items.isEmpty()) return null
    return TodayPart(
        kind = TodayKind.DRILL,
        title = DRILL_TITLE,
        itemIds = items.map { it.id },
        reason = TodayReason.WEAK_QTYPE,
    )
}

private fun sectionEstMinutes(input: TodayPlanInput, part: TodayPart): Int {
    val lessonId = part.lessonId ?: return 0
    val section = input.outline?.units.orEmpty()
        .flatMap { it.lessons }
        .firstOrNull { it.id == lessonId }
        ?.sections
        ?.firstOrNull { it.kind == part.sectionKind }
    return section?.estMinutes ?: 0
}

private val REVIEW_TITLE = LocalizedText.of(
    "id" to "Ulasan kosakata & kesalahan",
    "en" to "Review words & mistakes",
    "zh" to "复习词与错题",
)

private val LESSON_TITLE = LocalizedText.of(
    "id" to "Lanjutkan pelajaran",
    "en" to "Continue lesson",
    "zh" to "继续课程",
)

private val DRILL_TITLE = LocalizedText.of(
    "id" to "Latihan tipe soal lemah",
    "en" to "Weak question-type practice",
    "zh" to "薄弱题型练习",
)
