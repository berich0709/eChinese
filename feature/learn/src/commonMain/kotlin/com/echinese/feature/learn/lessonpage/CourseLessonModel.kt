package com.echinese.feature.learn.lessonpage

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.syllabus.PointKind
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.course.SectionOutline
import com.echinese.core.model.syllabus.pointKindOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow

/*
 * P08 课页的状态与计算（docs/sop/05-产品设计.md P08）。
 *
 * 数据只来自 Repositories：outline() 取课与环节列表，lessonProgress(courseId) 提供环节完成，
 * knowledgeStates() 提供「掌握 x / y」，syllabus.pointsByIds(newPointIds) 提供新词 / 语法标签；
 * 后端课的字词考点由内容层从课程字词快照组出来（syllabus.pointsByIds 按大纲 newPointIds 取），
 * 这里只认考纲返回的考点：列表与「掌握 x / y」都以列出来的考点为唯一来源。
 * 界面只渲染 [CourseLessonUiState]，不含任何仓库调用。
 */

/** 主按钮的形态（原型 P08：开始学习 / 继续：语法 / 从头再上一遍 / 从第 N 题继续）。 */
internal enum class CourseLessonActionKind { Start, Continue, Replay, Resume }

internal data class CourseLessonAction(
    val kind: CourseLessonActionKind,
    /** Continue 时要进入的环节；Start / Replay 是整课，为 null。 */
    val section: String? = null,
    /** 环节标题：后端课程的 kind 是 se_ id，按钮上的环节名用大纲里的 summary。 */
    val sectionSummary: LocalizedText = LocalizedText.Empty,
    /** Resume 时断点在第几题（1 起）。 */
    val step: Int = 0,
)

/** 一个考点标签：词显示汉字 + 拼音，语法显示标题（缺失时用 pattern）。 */
internal data class CoursePointUi(
    val id: String,
    val hanzi: String = "",
    val pinyin: String = "",
    val title: LocalizedText = LocalizedText.Empty,
    val pattern: String = "",
    val grammar: Boolean = false,
)

/** 一个环节卡：名称由界面按 kind 取文案，summary / 题数 / 分钟来自大纲。 */
internal data class CourseSectionUi(
    val kind: String,
    val summary: LocalizedText = LocalizedText.Empty,
    val itemCount: Int = 0,
    val estMinutes: Int = 0,
    val done: Boolean = false,
    val current: Boolean = false,
)

/** 课页的不可变状态；[loaded] 为 false 时只显示顶栏，不渲染假内容。 */
internal data class CourseLessonUiState(
    val loaded: Boolean = false,
    val missing: Boolean = false,
    val order: Int = 0,
    val title: LocalizedText = LocalizedText.Empty,
    val scene: LocalizedText = LocalizedText.Empty,
    val estMinutes: Int = 0,
    val mastered: Int = 0,
    val pointCount: Int = 0,
    /** 列出的考点里是否查得到至少一条掌握状态；查不到时头图改显示「本课 N 个生词」。 */
    val masteryKnown: Boolean = false,
    val words: List<CoursePointUi> = emptyList(),
    val chars: List<CoursePointUi> = emptyList(),
    val grammar: List<CoursePointUi> = emptyList(),
    val sections: List<CourseSectionUi> = emptyList(),
    val action: CourseLessonAction = CourseLessonAction(CourseLessonActionKind.Start),
)

/**
 * 取课程大纲、这一课、考点与进度 / 掌握度，拼成课页状态。
 * 大纲与考点只取一次；进度或掌握度变化时重算整页，从课时页返回后勾选与掌握数立刻刷新。
 */
internal class CourseLessonModel(
    private val repos: Repositories,
    private val courseId: String,
    private val lessonId: String,
) {
    val state: Flow<CourseLessonUiState> = flow {
        val outline = loadOrNull { repos.courses.outline(courseId) }
        val lesson = outline?.let { findLesson(it, lessonId) }
        if (outline == null || lesson == null) {
            emit(CourseLessonUiState(loaded = true, missing = true))
            return@flow
        }
        val pointIds = lesson.newPointIds.distinct()
        val points = loadOrNull { repos.syllabus.pointsByIds(pointIds) }.orEmpty()
        // 整课断点（与 LessonEntry 用同一个播放 id 保存）；读不到、下标非法或停在第 1 步（0）时按没有断点显示
        // （XLG-CS-6 修 XLG-FX-8 评审 C1：stepIndex = 0 不能显示「从第 1 题继续」）。
        val resumeStep = loadOrNull { repos.resume.load(lessonResumeKey(lessonId)) }
            ?.stepIndex
            ?.takeIf { it > 0 }
        combine(
            safeFlow { repos.study.lessonProgress(courseId) },
            safeFlow { repos.study.knowledgeStates() },
        ) { progress, states -> progress to states }
            .distinctUntilChanged()
            .collect { (progress, states) ->
                emit(
                    courseLessonState(
                        lesson = lesson,
                        progress = progress.firstOrNull { it.lessonId == lesson.id },
                        states = states,
                        points = points,
                        resumeStep = resumeStep,
                    ),
                )
            }
    }
}

/** 按 id 找课；单元与课都按 order 排序，不依赖仓库返回顺序。 */
internal fun findLesson(outline: CourseOutline, lessonId: String): LessonOutline? =
    outline.units.sortedBy { it.order }
        .flatMap { unit -> unit.lessons.sortedBy { it.order } }
        .firstOrNull { it.id == lessonId }

/** 把大纲、进度、掌握度与考点拼成课页状态。 */
internal fun courseLessonState(
    lesson: LessonOutline,
    progress: LessonProgress?,
    states: Map<String, KnowledgeState>,
    points: List<KnowledgePoint>,
    /** 整课断点的步骤下标（0 起）；null 表示没有断点。 */
    resumeStep: Int? = null,
): CourseLessonUiState {
    // 后端课程的环节 kind 是后端的环节 id（se_…），按本课实际的环节列表显示；本地演示课就是固定五种。
    // 大纲没写环节（旧内容）时仍退回五种，显示与以前一致。
    val ordered = lesson.sections.ifEmpty { SectionKind.ALL.map { SectionOutline(kind = it) } }
    val kinds = ordered.map { it.kind }
    val done = progress?.sectionsDone.orEmpty().filter { it in kinds }.toSet()
    // 只有学过一部分时才把下一个环节标成「进行中」；没开始过的课所有环节都是灰的。
    val current = nextSection(ordered, done)?.takeIf { done.isNotEmpty() }?.kind
    val sections = ordered.map { section ->
        CourseSectionUi(
            kind = section.kind,
            summary = section.summary,
            itemCount = section.itemCount,
            estMinutes = sectionEstMinutes(section),
            done = section.kind in done,
            current = section.kind == current,
        )
    }
    val pointIds = lesson.newPointIds.distinct()
    val byId = points.associateBy { it.id }
    // 考点列表只认大纲 newPointIds：按声明顺序出考纲返回的考点，考纲外的点多出来也不列出。
    val tagged = pointIds.mapNotNull { id -> byId[id]?.let(::coursePointUi) }
    // 词一行、汉字一行：本课单字词已经占用的字（如 W-杯 与 C-杯 同时出现）只在词行显示，汉字行不再重复。
    val words = tagged.filter { !it.grammar && pointKindOf(it.id) != PointKind.CHAR }
    val singleCharWords = words.map { it.hanzi }.filter { it.length == 1 }.toSet()
    val chars = tagged.filter { pointKindOf(it.id) == PointKind.CHAR && it.hanzi !in singleCharWords }
    val grammar = tagged.filter { it.grammar }
    // 「掌握 x / y」与考点列表同一来源：分母就是列出来的标签条数（汉字行去重后隐藏的字不算），
    // 分子是这些考点里已掌握的数量；没有考点时分母为 0，页面两处都不显示数字。
    val listed = words + chars + grammar
    // 后端课的掌握状态按 lessonId 记，字词考点可能一条都对不上：此时头图不显示「掌握 x / y」。
    val masteryKnown = listed.any { states.containsKey(it.id) }
    return CourseLessonUiState(
        loaded = true,
        order = lesson.order,
        title = lesson.title,
        scene = lesson.scene,
        estMinutes = lesson.estMinutes,
        mastered = listed.count { states[it.id]?.mastered == true },
        pointCount = listed.size,
        masteryKnown = masteryKnown,
        words = words,
        chars = chars,
        grammar = grammar,
        sections = sections,
        action = resumeStep?.takeIf { it > 0 }?.let { CourseLessonAction(CourseLessonActionKind.Resume, step = it + 1) }
            ?: courseLessonAction(ordered, done),
    )
}

/** 整课播放 id（断点键）：课时详情页与 LessonEntry 的 Lesson.id 必须一致。 */
internal fun lessonResumeKey(lessonId: String): String = PlayIds.lesson(lessonId)

/**
 * 环节预计分钟：内容里给了 [SectionOutline.estMinutes] 就直接用；没给时按题数估，
 * 每题 1 分钟（mock 课程里各环节的 estMinutes 与题数同量级，估出来不会跳），没有题时为 0。
 * 课页每个环节都据此显示「N 题 · 约 M 分钟」。
 */
internal fun sectionEstMinutes(section: SectionOutline): Int =
    if (section.estMinutes > 0) section.estMinutes else section.itemCount.coerceAtLeast(0)

/** 第一个没完成的环节；全部完成时为 null。顺序按本课实际的环节列表。 */
internal fun nextSection(sections: List<SectionOutline>, done: Set<String>): SectionOutline? =
    sections.firstOrNull { it.kind !in done }

/** 第一个没完成的环节 kind（只传 kind 时用）；全部完成时为 null。 */
internal fun nextSectionKind(sections: List<String>, done: Set<String>): String? =
    sections.firstOrNull { it !in done }

/**
 * 主按钮：没开始 → 开始学习（整课）；有环节完成 → 继续下一个没完成的环节（单环节）；
 * 全部完成 → 从头再上一遍（整课）。
 */
internal fun courseLessonAction(sections: List<SectionOutline>, done: Set<String>): CourseLessonAction {
    val next = nextSection(sections, done)
    return when {
        next == null -> CourseLessonAction(CourseLessonActionKind.Replay)
        done.isEmpty() -> CourseLessonAction(CourseLessonActionKind.Start)
        else -> CourseLessonAction(CourseLessonActionKind.Continue, next.kind, next.summary)
    }
}

/** 考点 → 标签数据：语法单独一组，词 / 字合并到「新词」。 */
private fun coursePointUi(point: KnowledgePoint): CoursePointUi? = when (point) {
    is KnowledgePoint.Word -> CoursePointUi(id = point.id, hanzi = point.hanzi, pinyin = point.pinyin)
    is KnowledgePoint.Char -> CoursePointUi(
        id = point.id,
        hanzi = point.char,
        pinyin = point.pinyin.firstOrNull().orEmpty(),
    )
    is KnowledgePoint.Grammar -> CoursePointUi(
        id = point.id,
        title = point.title,
        pattern = point.pattern,
        grammar = true,
    )
    is KnowledgePoint.Topic -> CoursePointUi(id = point.id, title = point.title)
    is KnowledgePoint.QuestionType -> CoursePointUi(id = point.id, title = point.name)
    is KnowledgePoint.Unknown -> null
}

/** 辅助请求失败按空数据降级；协程取消照常抛出，不吞掉。 */
private suspend fun <T> loadOrNull(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

/** 仓库连 Flow 都拿不到时按空流降级（页面显示没进度，而不是整页失败）。 */
private fun <T> safeFlow(block: () -> Flow<T>): Flow<T> = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    emptyFlow()
}
