package com.echinese.feature.practice.points

import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.syllabus.PointKind
import kotlin.math.roundToInt

/*
 * P18 知识库的领域逻辑（纯函数，单测直接覆盖）：
 * - 掌握状态分组：未学（没有状态）/ 薄弱（mastery < 0.5）/ 学习中（0.5–0.8）/ 已掌握（mastered）；
 * - 筛选：类别（词 / 字 / 语法 / 收藏）× 课（大纲里 newPointIds 含该考点的课）× 掌握状态；
 * - 列表行：词显示汉字 + 拼音 + 释义，字显示汉字 + 拼音，语法显示句型 + 标题 + 讲解；
 * - 「练这些」最多取 10 个考点，一个考点对应一道可判分的题（primaryPointId）。
 * 界面只读算好的 [PointsView]，不在组合函数里做这些计算。
 */

/** 知识库的掌握状态筛选；[All] 只用于筛选条，不参与考点分组。 */
internal enum class PointStatus(val key: String) {
    All("all"),
    Weak("weak"),
    Learning("learning"),
    Mastered("mastered"),
    New("new"),
    ;

    companion object {
        /** 筛选条顺序：全部 / 薄弱 / 学习中 / 已掌握 / 未学（任务卡 V-14）。 */
        val FILTERS: List<PointStatus> = listOf(All, Weak, Learning, Mastered, New)
    }
}

/** PointsRoute.kind = favorite：显示收藏的考点（不限类别）。 */
internal const val FAVORITE_KIND = "favorite"

/** PlayIds.items 的来源 key（知识库「练这些」）。 */
internal const val PRACTICE_KEY = "points"

/** 「练这些」最多带几个考点的题（任务卡：最多 10 个）。 */
internal const val MAX_PRACTICE_POINTS = 10

/** 薄弱线下沿：mastery < 0.5 算薄弱（0.5–0.8 是学习中，0.8 以上或「已熟悉」是已掌握）。 */
internal const val WEAK_LIMIT = 0.5

/** 多读音 / 拼音之间的分隔符（不是界面文案，是拼音的拼写分隔）。 */
internal const val PINYIN_SEPARATOR = " / "

/** 掌握状态分组：没有记录 = 未学；已熟悉或 mastery ≥ 0.8 = 已掌握；< 0.5 = 薄弱；其余 = 学习中。 */
internal fun pointStatus(state: KnowledgeState?): PointStatus = when {
    state == null -> PointStatus.New
    state.mastered -> PointStatus.Mastered
    state.mastery < WEAK_LIMIT -> PointStatus.Weak
    else -> PointStatus.Learning
}

/** PointsRoute 的 kind 只认三种考点类别与收藏，其余降级为词汇（链接 / 旧数据不崩溃）。 */
internal fun normalizeKind(kind: String): String = when (kind) {
    PointKind.CHAR, PointKind.GRAMMAR, FAVORITE_KIND -> kind
    else -> PointKind.WORD
}

// ── 所属课 ──

/** 考点所属的课：课 id、课序号（原型「第 4 课」）、课名。 */
internal data class PointLesson(val id: String, val order: Int, val title: LocalizedText = LocalizedText.Empty)

/** 大纲里的课：单元、课都按 order 排序，不依赖仓库返回顺序。 */
internal fun lessonsOf(outline: CourseOutline?): List<LessonOutline> =
    outline?.units.orEmpty()
        .sortedBy { it.order }
        .flatMap { unit -> unit.lessons.sortedBy { it.order } }

/**
 * 考点 id → 所属课：课程大纲里 newPointIds 含该考点的第一课（按单元、课顺序）。
 * 一个考点出现在多课时取最早的一课；大纲取不到时返回空表（页面照常显示，只是没有所属课）。
 */
internal fun pointLessons(outline: CourseOutline?): Map<String, PointLesson> {
    val result = LinkedHashMap<String, PointLesson>()
    for (lesson in lessonsOf(outline)) {
        val ref = PointLesson(id = lesson.id, order = lesson.order, title = lesson.title)
        lesson.newPointIds.forEach { pointId -> result.putIfAbsent(pointId, ref) }
    }
    return result
}

/** 筛选条里的课选项：课 + 当前列表里属于该课的考点数。 */
internal data class LessonFilterUi(val lessonId: String, val order: Int, val count: Int)

/** 当前类别下出现过的课，按课顺序排列（没有考点落在课里的课不出现）。 */
internal fun lessonFilters(points: List<KnowledgePoint>, lessons: Map<String, PointLesson>): List<LessonFilterUi> {
    val counts = LinkedHashMap<String, LessonFilterUi>()
    for (point in points) {
        val lesson = lessons[point.id] ?: continue
        val current = counts[lesson.id]
        counts[lesson.id] = if (current == null) {
            LessonFilterUi(lesson.id, lesson.order, 1)
        } else {
            current.copy(count = current.count + 1)
        }
    }
    return counts.values.sortedWith(compareBy({ it.order }, { it.lessonId }))
}

// ── 列表行 ──

/**
 * 知识库列表的一行。词：[label] 汉字、[hint] 拼音、[meaning] 释义；
 * 字：[label] 汉字、[hint] 拼音；语法：[label] 句型、[title] 标题、[meaning] 讲解。
 */
internal data class PointRowUi(
    val id: String,
    val kind: String,
    val label: String,
    val hint: String,
    val title: LocalizedText,
    val meaning: LocalizedText,
    val mastery: Double,
    val mastered: Boolean,
) {
    val percent: Int get() = (mastery * 100).roundToInt()
}

/** 一个考点 → 一行；话题 / 题型 / 不认识的考点不进知识库列表。 */
internal fun pointRow(point: KnowledgePoint, state: KnowledgeState?): PointRowUi? {
    val mastery = (state?.mastery ?: 0.0).coerceIn(0.0, 1.0)
    val mastered = state?.mastered == true
    return when (point) {
        is KnowledgePoint.Word -> PointRowUi(
            id = point.id,
            kind = PointKind.WORD,
            label = point.hanzi,
            hint = point.pinyin,
            title = LocalizedText.Empty,
            meaning = point.meaning,
            mastery = mastery,
            mastered = mastered,
        )

        is KnowledgePoint.Char -> PointRowUi(
            id = point.id,
            kind = PointKind.CHAR,
            label = point.char,
            hint = point.pinyin.filter { it.isNotBlank() }.joinToString(PINYIN_SEPARATOR),
            title = LocalizedText.Empty,
            meaning = LocalizedText.Empty,
            mastery = mastery,
            mastered = mastered,
        )

        is KnowledgePoint.Grammar -> PointRowUi(
            id = point.id,
            kind = PointKind.GRAMMAR,
            label = point.pattern.ifBlank { point.id },
            hint = "",
            title = point.title,
            meaning = point.explain,
            mastery = mastery,
            mastered = mastered,
        )

        else -> null
    }
}

/** 整页列表的计算结果：课选项、筛选计数（课筛选之后）、当前状态的可见行。 */
internal data class PointsView(
    val lessons: List<LessonFilterUi>,
    val counts: Map<PointStatus, Int>,
    val rows: List<PointRowUi>,
)

/**
 * 知识库列表：先按收藏（kind = favorite）与课收窄，再算各掌握状态的数量，最后按选中的状态出行。
 * 课筛选只对当前列表里真实存在的课生效（切类别后旧选择自动失效）。
 */
internal fun pointsView(
    points: List<KnowledgePoint>,
    states: Map<String, KnowledgeState>,
    favorites: Set<String>,
    kind: String,
    lessonId: String?,
    status: PointStatus,
    lessons: Map<String, PointLesson>,
): PointsView {
    val base = if (kind == FAVORITE_KIND) points.filter { it.id in favorites } else points
    val lessonOptions = lessonFilters(base, lessons)
    val selectedLesson = lessonId?.takeIf { id -> lessonOptions.any { it.lessonId == id } }
    val scoped = if (selectedLesson == null) {
        base
    } else {
        base.filter { point -> lessons[point.id]?.id == selectedLesson }
    }
    val counts = PointStatus.FILTERS.associateWith { filter ->
        if (filter == PointStatus.All) {
            scoped.size
        } else {
            scoped.count { point -> pointStatus(states[point.id]) == filter }
        }
    }
    val rows = scoped
        .filter { point -> status == PointStatus.All || pointStatus(states[point.id]) == status }
        .mapNotNull { point -> pointRow(point, states[point.id]) }
    return PointsView(lessons = lessonOptions, counts = counts, rows = rows)
}
