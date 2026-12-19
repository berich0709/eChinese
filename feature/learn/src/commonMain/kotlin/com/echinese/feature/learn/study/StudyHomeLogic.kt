package com.echinese.feature.learn.study

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.SectionOutline
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.syllabus.KnowledgePoint

/*
 * 学习页改版（XLG-CS-6）的纯计算：课程路线过滤与排序、圆钮取字、单元生词合计、
 * 当前课气泡（学习目标 / 生词 / 本机断点对应的环节 / 开始或继续）、整门学完的统计。
 * 不访问仓库、不读组合环境，单测直接调用；语言与界面文案在界面层用 [Strings] 取。
 */

/** 一门课的路线过滤：track = 主目的或通用（空），按级别排序（卡片 ⑤b）。 */
internal fun routeCoursesForPurpose(courses: List<CourseSummary>, purpose: String): List<CourseSummary> {
    val target = Purpose.normalize(purpose)
    return courses.filter { course ->
        course.track.isBlank() || Purpose.normalize(course.track) == target
    }.sortedBy { it.level }
}

/** currentCourseId 有值且该课的 track 等于主目的或为空时用它（卡片 ⓪D）；否则由 courseForLevel 兜底。 */
internal fun currentCourseForHome(
    courses: List<CourseSummary>,
    currentCourseId: String?,
    purpose: String,
): CourseSummary? {
    val id = currentCourseId ?: return null
    val target = Purpose.normalize(purpose)
    return courses.firstOrNull { it.id == id }
        ?.takeIf { it.track.isBlank() || Purpose.normalize(it.track) == target }
}

/** 按单元 order、课 order 排好的一课（不依赖仓库返回顺序）。 */
internal fun orderedLessons(outline: CourseOutline): List<LessonOutline> =
    outline.units.sortedBy { it.order }.flatMap { unit -> unit.lessons.sortedBy { it.order } }

/**
 * 当前课：从定级起点 [startLessonId]（没有或找不到时从第一课）开始，按单元顺序、课顺序第一个还没完成的课
 * （没有进度记录的课算未完成）。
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

/** 单元生词数 = 本单元各课 newPointIds 去重合计（卡片 ⓪B、①）。 */
internal fun unitWordCount(unit: CourseUnit): Int =
    unit.lessons.flatMap { lesson -> lesson.newPointIds }.distinct().size

/** 后端把直属课时归成合成单元（`…:loose:…`）：这种单元不画横幅，路线照常（卡片 ①）。 */
internal fun isLooseUnit(unit: CourseUnit): Boolean = ":loose:" in unit.id

/** 圆钮上的字：本课第一个生词（Word / Char）的第一个字；没有生词时返回 null（界面取课名第一个字）。 */
internal fun firstVocabChar(lesson: LessonOutline, points: Map<String, KnowledgePoint>): String? {
    for (id in lesson.newPointIds) {
        val text = when (val point = points[id]) {
            is KnowledgePoint.Word -> point.hanzi
            is KnowledgePoint.Char -> point.char
            else -> null
        }
        if (text == null) continue
        text.trim().firstOrNull()?.let { return it.toString() }
    }
    return null
}

/** 圆钮最终显示的字：先取本课第一个生词的字，没有生词取课名第一个字（卡片 ②）。 */
internal fun lessonNodeChar(node: LessonNodeUi, lang: LangCode): String {
    node.wordChar?.takeIf { it.isNotBlank() }?.let { return it }
    return node.title[lang].trim().firstOrNull()?.toString()
        ?: node.lessonId.trim().firstOrNull()?.toString()
        ?: "·"
}

/** 课的状态：学完 = ok 绿；当前（第一节没学完的课）= 琥珀金；其余没学 = 灰。 */
internal fun lessonRouteState(
    lesson: LessonOutline,
    progress: LessonProgress?,
    currentLessonId: String?,
): LessonRouteState = when {
    progress?.state == LessonStatus.DONE -> LessonRouteState.Done
    lesson.id == currentLessonId -> LessonRouteState.Current
    else -> LessonRouteState.Todo
}

/** 路线上一门课的状态：整门学完绿；当前课琥珀金；其余灰（卡片 ⑤b）。 */
internal fun courseRouteState(
    courseId: String,
    currentCourseId: String?,
    progress: List<LessonProgress>,
): CourseRouteState {
    val done = progress.isNotEmpty() && progress.all { it.state == LessonStatus.DONE }
    return when {
        done -> CourseRouteState.Done
        courseId == currentCourseId -> CourseRouteState.Current
        else -> CourseRouteState.Todo
    }
}

internal fun buildCourseRoute(
    courses: List<CourseSummary>,
    currentCourseId: String?,
    progressByCourse: Map<String, List<LessonProgress>>,
): List<CourseRouteUi> = courses.map { course ->
    CourseRouteUi(
        courseId = course.id,
        level = course.level,
        state = courseRouteState(course.id, currentCourseId, progressByCourse[course.id].orEmpty()),
    )
}

internal fun buildUnitRoute(
    unit: CourseUnit,
    progressById: Map<String, LessonProgress>,
    currentLessonId: String?,
    points: Map<String, KnowledgePoint>,
    lessonNumbers: Map<String, Int>,
): UnitRouteUi {
    val lessons = unit.lessons.sortedBy { it.order }
    val nodes = lessons.map { lesson ->
        val progress = progressById[lesson.id]
        LessonNodeUi(
            lessonId = lesson.id,
            // 课号用整门课的顺序（后端大纲的 lesson.order 是单元内序号，学习页要「第 3 课」这种全局编号）。
            order = lessonNumbers[lesson.id] ?: lesson.order,
            title = lesson.title,
            wordChar = firstVocabChar(lesson, points),
            state = lessonRouteState(lesson, progress, currentLessonId),
            completedAtMs = progress?.completedAt,
        )
    }
    return UnitRouteUi(
        unitId = unit.id,
        order = unit.order,
        title = unit.title,
        showBanner = !isLooseUnit(unit),
        lessonCount = lessons.size,
        wordCount = unitWordCount(unit),
        done = lessons.isNotEmpty() && lessons.all { progressById[it.id]?.state == LessonStatus.DONE },
        lessons = nodes,
    )
}

/** 本机断点（0 起的步骤下标）落在哪个环节：按大纲环节的题数累积；断点为 0 / 越界时返回 null。 */
internal fun resumeSection(sections: List<SectionOutline>, stepIndex: Int?): SectionOutline? {
    if (stepIndex == null || stepIndex <= 0 || sections.isEmpty()) return null
    var passed = 0
    for (section in sections) {
        val count = section.itemCount.coerceAtLeast(0)
        if (count == 0) continue
        passed += count
        if (stepIndex < passed) return section
    }
    return null
}

/**
 * 当前课气泡：第几课、学到哪个环节（本机断点）、学习目标（最多 2 条由界面截取）、
 * 生词（前 4 个 + 「+N」）、主按钮开始 / 继续（断点 stepIndex = 0 按开始上课）。
 */
internal fun buildLessonBubble(
    lesson: LessonOutline,
    order: Int,
    progress: LessonProgress?,
    resumeStep: Int?,
    points: Map<String, KnowledgePoint>,
): LessonBubbleUi {
    val ordered = lesson.sections
    val kinds = ordered.map { it.kind }
    val done = if (progress?.state == LessonStatus.DONE) {
        kinds.toSet()
    } else {
        progress?.sectionsDone.orEmpty().filter { it in kinds }.toSet()
    }
    val breakSection = resumeSection(ordered, resumeStep)
    val started = done.isNotEmpty() || (resumeStep ?: 0) > 0
    val current = if (started) breakSection ?: ordered.firstOrNull { it.kind !in done } else null
    val sections = ordered.map { section ->
        LessonBubbleSectionUi(
            title = section.summary,
            done = section.kind in done,
            current = section.kind == current?.kind,
        )
    }
    val vocab = lesson.newPointIds.mapNotNull { id -> vocabLabel(points[id]) }.distinct()
    val shown = vocab.take(BUBBLE_WORD_LIMIT)
    return LessonBubbleUi(
        lessonId = lesson.id,
        order = order,
        title = lesson.title,
        currentSection = breakSection?.summary,
        sections = sections,
        goals = lesson.goals,
        words = shown,
        moreWords = (vocab.size - shown.size).coerceAtLeast(0),
        action = lessonBubbleAction(resumeStep, progress),
    )
}

/** 生词显示字：词取汉字，字取单字；语法等不算生词。 */
private fun vocabLabel(point: KnowledgePoint?): String? = when (point) {
    is KnowledgePoint.Word -> point.hanzi.trim().ifBlank { null }
    is KnowledgePoint.Char -> point.char.trim().ifBlank { null }
    else -> null
}

/** 主按钮：有断点（> 0）或有进度 → 继续上课；断点停在 0 或没开始 → 开始上课（FX-8 C1）。 */
internal fun lessonBubbleAction(resumeStep: Int?, progress: LessonProgress?): LessonBubbleAction = when {
    resumeStep != null -> if (resumeStep > 0) LessonBubbleAction.Continue else LessonBubbleAction.Start
    progress?.state == LessonStatus.IN_PROGRESS -> LessonBubbleAction.Continue
    !progress?.sectionsDone.isNullOrEmpty() -> LessonBubbleAction.Continue
    else -> LessonBubbleAction.Start
}

internal fun bubbleActionLabel(action: LessonBubbleAction, strings: Strings): String = strings[
    when (action) {
        LessonBubbleAction.Start -> "learn.study.bubble.start"
        LessonBubbleAction.Continue -> "learn.study.bubble.continue"
    },
]

/** 环节标题：后端大纲的 summary；缺失时退回通用「环节」。 */
internal fun sectionTitle(text: LocalizedText, strings: Strings): String =
    text[strings.lang].trim().ifBlank { strings["learn.study.section.other"] }

/** 气泡眉标：有断点显示「第 N 课 · 学到「环节」」，否则列出本课环节（第 N 课 · 环节一 · 环节二）。 */
internal fun bubbleKicker(bubble: LessonBubbleUi, strings: Strings): String {
    val current = bubble.currentSection?.let { sectionTitle(it, strings) }
    if (!current.isNullOrBlank()) {
        return strings.format("learn.study.bubble.progress", bubble.order, current)
    }
    val titles = bubble.sections.map { sectionTitle(it.title, strings) }.filter { it.isNotBlank() }
    if (titles.isNotEmpty()) {
        return strings.format("learn.study.bubble.overview", bubble.order, titles.joinToString(" · "))
    }
    return strings.format("learn.study.lesson.label", bubble.order)
}

/** 单元横幅的小字：第 N 单元 · 课数 · 生词数；整单元学完时显示「已学完」。 */
internal fun unitKicker(unit: UnitRouteUi, strings: Strings): String = if (unit.done) {
    strings.format("learn.study.unit.kicker_done", unit.order, unit.wordCount)
} else {
    strings.format("learn.study.unit.kicker", unit.order, unit.lessonCount, unit.wordCount)
}

/** 学习目的标签：取 Goal.purposes 的主目的。 */
internal fun purposeLabel(purpose: String, strings: Strings): String {
    val normalized = Purpose.normalize(purpose).takeIf { it in Purpose.ALL } ?: Purpose.EXAM
    return strings["learn.study.purpose.$normalized"]
}

/** 整门课学完的总结卡：课成日期、单元 / 课 / 生词数、课程目标、推荐下一门（没有就不显示）。 */
internal fun courseComplete(
    outline: CourseOutline,
    progress: List<LessonProgress>,
    nextCourse: CourseSummary?,
): CourseCompleteUi? {
    val lessons = orderedLessons(outline)
    if (lessons.isEmpty()) return null
    val progressById = progress.associateBy { it.lessonId }
    if (!lessons.all { progressById[it.id]?.state == LessonStatus.DONE }) return null
    return CourseCompleteUi(
        completedAtMs = progress.mapNotNull { it.completedAt }.maxOrNull(),
        unitCount = outline.units.size,
        lessonCount = lessons.size,
        wordCount = lessons.flatMap { it.newPointIds }.distinct().size,
        goals = outline.goals,
        nextCourseId = nextCourse?.id,
        nextCourseTitle = nextCourse?.title ?: LocalizedText.Empty,
        nextCourseLevel = nextCourse?.level ?: 0,
    )
}

private const val BUBBLE_WORD_LIMIT = 4
