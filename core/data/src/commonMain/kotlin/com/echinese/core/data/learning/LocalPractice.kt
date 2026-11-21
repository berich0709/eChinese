package com.echinese.core.data.learning

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import com.echinese.core.model.content.Step
import com.echinese.core.model.learning.ItemRef
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.learning.TodayPlan
import com.echinese.core.model.learning.TodayPart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/*
 * 本机编排（演示阶段代替服务端）：按 practiceLesson 的来源从本机学习记录挑题，
 * 并生成「今天的学习」计划。挑出来的步骤统一 tag = review，由引擎显示「复习」标签。
 *
 * 题目定位：作答事件的 itemId = step.itemId ?: step.id；候选题来自课程树里的课时。
 * 事件没有 courseId（复习 / 练习事件）或课时不在课程树里时，用事件里的课时 id 直接取课时兜底，
 * 只接受确实被作答过的步骤（itemId 对得上），避免拿到无关内容。
 */

private const val KIND_ANSWER = "answer"
private const val SOURCE_DUE = "due"
private const val SOURCE_WRONG = "wrong"
private const val SOURCE_WEAK = "weak"
private const val SOURCE_WARMUP_PREFIX = "warmup:"
private const val SOURCE_UNIT_PREFIX = "unit:"
private const val PRACTICE_ID_PREFIX = "practice-"
private const val TAG_REVIEW = "review"

private const val NODE_TYPE_LESSON = "lesson"
private const val LESSON_ID_FIELD = "lessonId"
private const val SKILL_TAG_PREFIX = "skill"

private const val PART_REVIEW = "review"
private const val PART_LESSON = "lesson"
private const val PART_PRACTICE = "practice"

private const val WARMUP_MASTERY = 0.5f
private const val UNIT_MASTERY = 0.6f
private const val WARMUP_LIMIT = 2
private const val UNIT_LIMIT = 8
private const val WEAK_LIMIT = 5
private const val WRONG_LIMIT = 8
private const val TODAY_REVIEW_LIMIT = 3
private const val TODAY_PRACTICE_LIMIT = 3
private const val LESSON_MINUTES = 5

/** 这几类来源由本机学习记录编排；其余（words / tone / listening / hanzi …）仍交回 delegate。 */
internal fun isLocalPracticeSource(source: String): Boolean =
    source == SOURCE_WEAK || source == SOURCE_DUE || source == SOURCE_WRONG ||
        source.startsWith(SOURCE_WARMUP_PREFIX) || source.startsWith(SOURCE_UNIT_PREFIX)

/** 一道候选题（步骤 + 它所属的课时）。 */
private data class Candidate(val step: Step, val lessonId: String)

private data class LessonEntry(val nodeId: String, val lessonId: String, val candidates: List<Candidate>)

private class CourseContent(
    val courseId: String,
    val tree: NodeTree,
    val entries: List<LessonEntry>,
) {
    val candidates: List<Candidate> = entries.flatMap { it.candidates }.distinctBy { it.step.itemKey() }
}

private data class NextLesson(val node: Node, val lessonId: String)

/**
 * 按 [source] 从本机事件挑一节练习课：id = `practice-<source>`，步骤 tag = review。
 * [courses] 为空（没有数据库 / 预览）时返回空步骤；找不到可练的题也返回空步骤。
 * [courseIdHints] 是最近浏览过的课程（DbLearningRepository 传入），事件本身没有 courseId 时用它找课程树。
 */
internal suspend fun selectPracticeLesson(
    source: String,
    events: List<LearningEvent>,
    courses: CourseRepository?,
    zone: TimeZone,
    courseIdHints: List<String> = emptyList(),
): Lesson {
    val practiceId = PRACTICE_ID_PREFIX + source
    if (courses == null) return Lesson(practiceId)
    val mastery = computeMastery(events, zone)
    val wrong = localWrongItems(events)
    val contents = candidateCourseIds(events, courseIdHints).mapNotNull { loadCourse(courses, it) }
    // 课程树里已经有的课时不用再按事件重复加载；剩下的（练习课 / 别的课程）用事件里的课时 id 兜底。
    val knownLessons = contents.flatMapTo(HashSet()) { content -> content.entries.map { it.lessonId } }
    val eventCandidates = loadEventCandidates(courses, events, knownLessons)
    val allCandidates = (contents.flatMap { it.candidates } + eventCandidates).distinctBy { it.step.itemKey() }
    val steps = when {
        source.startsWith(SOURCE_WARMUP_PREFIX) ->
            warmupSteps(source.removePrefix(SOURCE_WARMUP_PREFIX), contents, eventCandidates, wrong, mastery)
        source.startsWith(SOURCE_UNIT_PREFIX) ->
            unitSteps(source.removePrefix(SOURCE_UNIT_PREFIX), contents, wrong, mastery)
        source == SOURCE_WEAK -> weakSteps(allCandidates, mastery)
        source == SOURCE_WRONG -> pickItems(wrong, allCandidates).take(WRONG_LIMIT)
        // 今日复习 = 错题 + 快忘的题（与 todayPlan 的复习段一致，避免计划有复习段、播放时却是空课）
        source == SOURCE_DUE -> {
            val picked = pickItems(wrong, allCandidates).take(WRONG_LIMIT)
            val keys = picked.mapTo(HashSet()) { it.itemKey() }
            picked + lowMasteryCandidates(allCandidates, mastery, WARMUP_MASTERY, keys).take(WRONG_LIMIT - picked.size)
        }
        else -> emptyList()
    }
    return Lesson(id = practiceId, steps = steps.map { it.copy(tag = TAG_REVIEW) })
}

/**
 * 「今天的学习」：复习（错题 + 快忘的题，最多 3）→ 下一节 Available 的课 → 针对薄弱点练习（最多 3）。
 * 分钟数 = 复习每题 0.5 + 课时 5 + 练习每题 0.5，向上取整；没有可做的内容时 parts 为空、minutes = 0。
 */
internal suspend fun buildTodayPlan(
    courseId: String,
    events: List<LearningEvent>,
    courses: CourseRepository?,
    zone: TimeZone,
): TodayPlan {
    if (courses == null) return TodayPlan(courseId)
    val content = loadCourse(courses, courseId) ?: return TodayPlan(courseId)
    val mastery = computeMastery(events, zone)
    val wrong = localWrongItems(events)

    val review = LinkedHashMap<String, Step>()
    pickItems(wrong, content.candidates).take(TODAY_REVIEW_LIMIT).forEach { review[it.itemKey()] = it }
    if (review.size < TODAY_REVIEW_LIMIT) {
        lowMasteryCandidates(content.candidates, mastery, WARMUP_MASTERY, review.keys)
            .take(TODAY_REVIEW_LIMIT - review.size)
            .forEach { review[it.itemKey()] = it }
    }

    val next = nextAvailableLesson(content.tree)
    val practice = weakestKnowledgeCategory(mastery)
        ?.let { category -> weakCandidates(content.candidates, mastery, category, TODAY_PRACTICE_LIMIT) }
        .orEmpty()

    val parts = buildList {
        if (review.isNotEmpty()) add(TodayPart(kind = PART_REVIEW, source = SOURCE_DUE, count = review.size))
        if (next != null) {
            add(TodayPart(kind = PART_LESSON, nodeId = next.node.id, lessonId = next.lessonId, title = next.node.title))
        }
        if (practice.isNotEmpty()) add(TodayPart(kind = PART_PRACTICE, source = SOURCE_WEAK, count = practice.size))
    }
    if (parts.isEmpty()) return TodayPlan(courseId)
    // ceil((复习题数 + 练习题数) * 0.5)：整数先加 1 再除以 2。
    val minutes = (review.size + practice.size + 1) / 2 + if (next != null) LESSON_MINUTES else 0
    return TodayPlan(courseId = courseId, parts = parts, minutes = minutes)
}

/** 掌握度最低的 knowledge 类别；`skill:listening` 按后缀归到 listening，其余按前缀（word / grammar / tone …）。 */
internal fun weakestKnowledgeCategory(mastery: Map<String, Float>): String? {
    val grouped = LinkedHashMap<String, MutableList<Float>>()
    mastery.forEach { (knowledge, value) ->
        val category = knowledgeCategory(knowledge) ?: return@forEach
        grouped.getOrPut(category) { mutableListOf() } += value
    }
    return grouped.entries
        .map { it.key to it.value.average().toFloat() }
        .minWithOrNull(compareBy<Pair<String, Float>> { it.second }.thenBy { it.first })
        ?.first
}

/** knowledge 标签的类别；没有前缀或后缀为空时返回 null。 */
internal fun knowledgeCategory(knowledge: String): String? {
    val at = knowledge.indexOf(':')
    if (at <= 0 || at == knowledge.lastIndex) return null
    val prefix = knowledge.substring(0, at)
    val suffix = knowledge.substring(at + 1)
    return if (prefix == SKILL_TAG_PREFIX) suffix else prefix
}

private fun warmupSteps(
    lessonId: String,
    contents: List<CourseContent>,
    eventCandidates: List<Candidate>,
    wrong: List<ItemRef>,
    mastery: Map<String, Float>,
): List<Step> {
    // 只在当前课所在的课程里挑（事件里的课时 id 兜底）；找不到课程树时不跨课程混题。
    val content = contents.firstOrNull { item -> item.entries.any { it.lessonId == lessonId } }
    val ownKeys = content?.entries?.firstOrNull { it.lessonId == lessonId }?.candidates
        ?.mapTo(mutableSetOf()) { it.step.itemKey() }
        ?: emptySet<String>()
    // 排除本课自己的题；课程树里没有这节课时，只用事件里确实作答过的题，lessonId 过滤也能兜住。
    val pool = (content?.candidates ?: eventCandidates).filter { it.lessonId != lessonId }
    val picked = LinkedHashMap<String, Step>()
    pickItems(wrong, pool).filter { it.itemKey() !in ownKeys }
        .take(WARMUP_LIMIT)
        .forEach { picked[it.itemKey()] = it }
    if (picked.size < WARMUP_LIMIT) {
        lowMasteryCandidates(pool, mastery, WARMUP_MASTERY, picked.keys + ownKeys)
            .take(WARMUP_LIMIT - picked.size)
            .forEach { picked[it.itemKey()] = it }
    }
    return picked.values.toList()
}

private fun unitSteps(
    unitNodeId: String,
    contents: List<CourseContent>,
    wrong: List<ItemRef>,
    mastery: Map<String, Float>,
): List<Step> {
    val content = contents.firstOrNull { item -> item.tree.nodes.any { it.id == unitNodeId } } ?: return emptyList()
    val byId = content.tree.nodes.associateBy { it.id }
    val unitEntries = content.entries.filter { isUnder(it.nodeId, unitNodeId, byId) }
    val pool = unitEntries.flatMap { it.candidates }.distinctBy { it.step.itemKey() }
    if (pool.isEmpty()) return emptyList()
    val picked = LinkedHashMap<String, Step>()
    pickItems(wrong, pool).take(UNIT_LIMIT).forEach { picked[it.itemKey()] = it }
    if (picked.size < UNIT_LIMIT) {
        lowMasteryCandidates(pool, mastery, UNIT_MASTERY, picked.keys)
            .take(UNIT_LIMIT - picked.size)
            .forEach { picked[it.itemKey()] = it }
    }
    return picked.values.toList()
}

private fun weakSteps(candidates: List<Candidate>, mastery: Map<String, Float>): List<Step> {
    val category = weakestKnowledgeCategory(mastery) ?: return emptyList()
    return weakCandidates(candidates, mastery, category, WEAK_LIMIT)
}

private fun weakCandidates(
    candidates: List<Candidate>,
    mastery: Map<String, Float>,
    category: String,
    limit: Int,
): List<Step> = candidates.asSequence()
    .mapNotNull { candidate -> categoryAffinity(candidate.step, category, mastery)?.let { candidate to it } }
    .sortedWith(compareBy<Pair<Candidate, Float>> { it.second }.thenBy { it.first.step.itemKey() })
    .map { it.first.step }
    .distinctBy { it.itemKey() }
    .take(limit)
    .toList()

/** 步骤与类别的相关度：优先看类别下 knowledge 的最低掌握度；只按 kind 命中时按 0（从未记录）。 */
private fun categoryAffinity(step: Step, category: String, mastery: Map<String, Float>): Float? {
    val tags = step.knowledge.filter { knowledgeCategory(it) == category }
    if (tags.isNotEmpty()) return tags.mapNotNull { mastery[it] }.minOrNull() ?: 0f
    return if (step.kind == category) 0f else null
}

private fun lowMasteryCandidates(
    candidates: List<Candidate>,
    mastery: Map<String, Float>,
    threshold: Float,
    excluded: Set<String>,
): List<Step> = candidates.asSequence()
    .filter { it.step.itemKey() !in excluded }
    .mapNotNull { candidate -> stepMastery(candidate.step, mastery)?.let { candidate to it } }
    .filter { it.second < threshold }
    .sortedWith(compareBy<Pair<Candidate, Float>> { it.second }.thenBy { it.first.step.itemKey() })
    .map { it.first.step }
    .distinctBy { it.itemKey() }
    .toList()

private fun stepMastery(step: Step, mastery: Map<String, Float>): Float? =
    step.knowledge.mapNotNull { mastery[it] }.minOrNull()

private fun pickItems(items: List<ItemRef>, candidates: List<Candidate>): List<Step> {
    if (items.isEmpty()) return emptyList()
    val byKey = candidates.associateBy { it.step.itemKey() }
    return items.mapNotNull { byKey[it.itemId]?.step }.distinctBy { it.itemKey() }
}

private fun nextAvailableLesson(tree: NodeTree): NextLesson? {
    fun walk(parentId: String?): NextLesson? {
        tree.children(parentId).forEach { node ->
            if (node.type == NODE_TYPE_LESSON && tree.states[node.id] is NodeState.Available) {
                node.lessonId()?.let { return NextLesson(node, it) }
            }
            walk(node.id)?.let { return it }
        }
        return null
    }
    return walk(null)
}

private fun candidateCourseIds(events: List<LearningEvent>, hints: List<String>): List<String> {
    val ids = LinkedHashSet<String>()
    hints.forEach { hint -> hint.takeIf { it.isNotBlank() }?.let(ids::add) }
    events.sortedByDescending { it.atMs }.forEach { event ->
        event.context.courseId?.takeIf { it.isNotBlank() }?.let(ids::add)
    }
    return ids.toList()
}

private suspend fun loadCourse(courses: CourseRepository, courseId: String): CourseContent? {
    val tree = loadTreeOrNull(courses, courseId) ?: return null
    val entries = mutableListOf<LessonEntry>()
    val seen = mutableSetOf<String>()
    tree.nodes.forEach { node ->
        val lessonId = node.lessonId() ?: return@forEach
        if (!seen.add(lessonId)) return@forEach
        val lesson = loadLessonOrNull(courses, lessonId) ?: return@forEach
        entries += LessonEntry(node.id, lessonId, candidatesOf(lesson, lessonId))
    }
    return CourseContent(courseId, tree, entries)
}

/** 事件里的课时 id → 课时；只收 itemId 确实对得上的步骤（避免把无关课时的题当成候选题）。 */
private suspend fun loadEventCandidates(
    courses: CourseRepository,
    events: List<LearningEvent>,
    skipLessonIds: Set<String>,
): List<Candidate> {
    val answered = events.asSequence()
        .filter { it.kind == KIND_ANSWER && it.itemId != null && it.context.id.isNotBlank() && it.context.id !in skipLessonIds }
        .toList()
    if (answered.isEmpty()) return emptyList()
    val candidates = mutableListOf<Candidate>()
    answered.groupBy { it.context.id }.forEach { (lessonId, lessonEvents) ->
        val lesson = loadLessonOrNull(courses, lessonId) ?: return@forEach
        val wanted = lessonEvents.mapNotNullTo(HashSet()) { it.itemId }
        lesson.steps.asSequence()
            .filter { it.scoring != null && it.itemKey() in wanted }
            .forEach { candidates += Candidate(it, lessonId) }
    }
    return candidates.distinctBy { it.step.itemKey() }
}

private suspend fun loadTreeOrNull(courses: CourseRepository, courseId: String): NodeTree? = try {
    courses.tree(courseId).first()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

private suspend fun loadLessonOrNull(courses: CourseRepository, lessonId: String): Lesson? = try {
    courses.lesson(lessonId)
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

private fun candidatesOf(lesson: Lesson, lessonId: String): List<Candidate> =
    lesson.steps.filter { it.scoring != null }.map { Candidate(it, lessonId) }

private fun isUnder(nodeId: String, ancestorId: String, byId: Map<String, Node>): Boolean {
    var id: String? = nodeId
    val visited = HashSet<String>()
    while (id != null && visited.add(id)) {
        if (id == ancestorId) return true
        id = byId[id]?.parentId
    }
    return false
}

private fun Node.lessonId(): String? =
    (payload[LESSON_ID_FIELD] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

private fun Step.itemKey(): String = itemId ?: id
