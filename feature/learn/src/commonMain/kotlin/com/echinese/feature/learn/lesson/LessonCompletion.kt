package com.echinese.feature.learn.lesson

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.LangCode
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.study.TodayKind
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.ui.done.LearnedPoint
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepResolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/*
 * 完成页数据（P14）：预计分数前后变化、学会的考点、课程大纲里的下一课。
 *
 * 只处理课时与今天的播放（[PlayIds.Target.Lesson] / [PlayIds.Target.Today]）：
 * 题组（快速测试 / 分项练习）与取不到大纲时，完成页只保留首轮统计与「再练一遍本课」，
 * 所有请求失败都降级为「没有这一块」，不阻塞完成页。
 */

/** 课程大纲里的下一课（P14 主按钮「下一课」→ [com.echinese.core.model.route.Route.CourseLessonRoute]）。 */
data class CourseNextLesson(val lessonId: String)

/** 完成页额外数据；字段为空时对应区块不显示。 */
internal data class LessonCompletionData(
    val nextCourseLesson: CourseNextLesson? = null,
    val scoreFrom: Int? = null,
    val scoreTo: Int? = null,
    val learnedPoints: List<LearnedPoint> = emptyList(),
    val quizRate: Float? = null,
)

/**
 * 首轮结束时加载完成页数据：先尽量等环节完成落库（作答桥接异步写），
 * 再取一次预计分数与掌握状态。等待超时也不阻塞完成页，按当时的数据显示。
 */
internal class LessonCompletionLoader(
    private val repos: Repositories,
    private val courseId: String,
    private val playId: String,
    private val fullLesson: Lesson,
    private val catalog: StepCatalog?,
    private val scoreFrom: Int?,
) {
    suspend fun load(firstPass: LessonState): LessonCompletionData {
        val parsed = PlayIds.parse(playId)
        val target = parsed as? PlayIds.Target.Lesson
        val quizRate = if (target != null && catalog != null) {
            quizCorrectRate(firstPass, fullLesson, catalog)
        } else {
            null
        }
        // 今天的播放（P17）：只要预计分数前后与学会的考点，没有下一课和小测再练。
        if (parsed is PlayIds.Target.Today) {
            return loadToday(parsed)
        }
        if (target == null) {
            return LessonCompletionData(scoreFrom = scoreFrom, quizRate = quizRate)
        }
        val outline = loadOrNull { repos.courses.outline(courseId) }
            ?: return LessonCompletionData(scoreFrom = scoreFrom, quizRate = quizRate)
        val lesson = findLesson(outline, target.lessonId)
        awaitSections(target, lesson)
        val scoreTo = loadOrNull { repos.study.scoreEstimate().first() }?.total?.roundToInt()
        val learned = lesson?.let { loadLearnedPoints(it.newPointIds) }.orEmpty()
        return LessonCompletionData(
            nextCourseLesson = lesson?.let { nextCourseLesson(outline, it.id) },
            scoreFrom = scoreFrom,
            scoreTo = scoreTo,
            learnedPoints = learned,
            quizRate = quizRate,
        )
    }

    /**
     * 今天完成页（P17）的数据：预计分数（前后两端，前端在开始播放前记下）、今天涉及的考点里此刻已掌握的。
     * 今日计划的复习 / 提分练习按题取考点，新内容段按大纲里该课的 newPointIds 取。
     */
    private suspend fun loadToday(target: PlayIds.Target.Today): LessonCompletionData {
        val scoreTo = loadOrNull { repos.study.scoreEstimate().first() }?.total?.roundToInt()
        return LessonCompletionData(
            scoreFrom = scoreFrom,
            scoreTo = scoreTo,
            learnedPoints = todayLearnedPoints(target.date),
        )
    }

    /** 今日计划里出现过的考点，此刻已经掌握的，按大纲顺序取显示名。 */
    private suspend fun todayLearnedPoints(date: String): List<LearnedPoint> {
        val states = loadOrNull { repos.study.knowledgeStates().first() } ?: return emptyList()
        val plan = loadOrNull { repos.study.today(date) } ?: return emptyList()
        val pointIds = buildList {
            val itemIds = plan.parts
                .filter { it.kind == TodayKind.REVIEW || it.kind == TodayKind.DRILL }
                .flatMap { it.itemIds }
            if (itemIds.isNotEmpty()) {
                loadOrNull { repos.courses.items(itemIds) }.orEmpty().forEach { addAll(it.allPointIds) }
            }
            val lessonIds = plan.parts
                .filter { it.kind == TodayKind.LESSON_SECTION }
                .mapNotNull { it.lessonId }
            if (lessonIds.isNotEmpty()) {
                val outline = loadOrNull { repos.courses.outline(courseId) }
                outline?.units.orEmpty()
                    .flatMap { it.lessons }
                    .filter { it.id in lessonIds }
                    .forEach { addAll(it.newPointIds) }
            }
        }
        val mastered = pointIds.distinct().filter { states[it]?.mastered == true }
        if (mastered.isEmpty()) return emptyList()
        val points = loadOrNull { repos.syllabus.pointsByIds(mastered) } ?: return emptyList()
        return points.mapNotNull { it.toLearnedPoint() }
    }

    /**
     * 等环节完成写进本机进度。作答桥接在 complete 事件里异步写，直接读预计分数可能读早；
     * 最多等 [COMPLETION_WAIT_MS]，超时按没等到处理。
     */
    private suspend fun awaitSections(target: PlayIds.Target.Lesson, lesson: LessonOutline?) {
        val expected = completionSections(target.section, lesson)
        try {
            withTimeoutOrNull(COMPLETION_WAIT_MS) {
                repos.study.lessonProgress(courseId).first { progress ->
                    val current = progress.firstOrNull { it.lessonId == target.lessonId }
                    current != null && expected.all { it in current.sectionsDone }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 进度读取失败不影响完成页；分数与考点按当时的数据显示
        }
    }

    /** 本课 newPointIds 中此刻 mastered 的考点，按大纲顺序取显示名。 */
    private suspend fun loadLearnedPoints(pointIds: List<String>): List<LearnedPoint> {
        val states = loadOrNull { repos.study.knowledgeStates().first() } ?: return emptyList()
        val mastered = pointIds.distinct().filter { states[it]?.mastered == true }
        if (mastered.isEmpty()) return emptyList()
        val points = loadOrNull { repos.syllabus.pointsByIds(mastered) } ?: return emptyList()
        return points.mapNotNull { it.toLearnedPoint() }
    }

    private companion object {
        /** 等异步环节完成的时长；超时只影响分数 / 考点是否立刻反映本次作答。 */
        const val COMPLETION_WAIT_MS = 1_500L
    }
}

/**
 * 完成页等待的环节集合：单环节播放只等那一个；整课播放按本课大纲里的全部环节
 * （后端课的 kind 是 se_…）；大纲没写环节时回退固定的 5 个环节（本地演示课 / 旧内容）。
 */
internal fun completionSections(section: String?, lesson: LessonOutline?): List<String> {
    if (section != null) return listOf(section)
    val kinds = lesson?.sections.orEmpty().map { it.kind }.filter { it.isNotBlank() }.distinct()
    return kinds.ifEmpty { SectionKind.ALL }
}

/** 课程大纲里按单元 order + 课 order 排好，取当前课的下一节；找不到当前课或已是最后一课时为 null。 */
internal fun nextCourseLesson(outline: CourseOutline, lessonId: String): CourseNextLesson? =
    nextCourseLessonOutline(outline, lessonId)?.let { CourseNextLesson(it.id) }

/** 课程大纲里按单元 order + 课 order 排好，取当前课的下一节大纲；找不到当前课或已是最后一课时为 null。 */
internal fun nextCourseLessonOutline(outline: CourseOutline, lessonId: String): LessonOutline? {
    val ordered = outline.units.sortedBy { it.order }
        .flatMap { unit -> unit.lessons.sortedBy { it.order } }
    val index = ordered.indexOfFirst { it.id == lessonId }
    if (index < 0) return null
    return ordered.getOrNull(index + 1)
}

/**
 * 完成页「下一课」卡的副标题：优先用后端下发的 [LessonOutline.teaser]，为空时回退到本课场景 [LessonOutline.scene]。
 * 两者都空时返回空串（卡片只显示眉标与标题）。
 */
internal fun nextLessonSubtitle(lesson: LessonOutline, lang: LangCode): String =
    lesson.teaser[lang].ifBlank { lesson.scene[lang] }

/**
 * 本课小测的首轮正确率（0–1），没有可判分的小测题时为 null。
 * 首轮 = 本次作答；跳过的题不进分母，展示类与不支持的题不算。
 */
internal fun quizCorrectRate(state: LessonState, lesson: Lesson, catalog: StepCatalog): Float? {
    val quiz = lesson.steps.filter { it.section == SectionKind.QUIZ }
    if (quiz.isEmpty()) return null
    val answerable = quiz.filter { step ->
        val skipped = step.skippable?.let { it in state.skippedCategories } == true
        if (skipped) {
            false
        } else {
            val resolution = StepResolver.resolve(step, catalog, StepMode.Learn)
            (resolution as? Resolution.Playable)?.plugin?.answerable == true
        }
    }
    if (answerable.isEmpty()) return null
    val wrong = state.wrongStepIds.toSet()
    return answerable.count { it.id !in wrong }.toFloat() / answerable.size
}

/** 考点 → 完成页标签：词 / 字显示汉字，语法显示标题（缺失时退回 pattern），并带上语法例句。 */
internal fun KnowledgePoint.toLearnedPoint(): LearnedPoint? = when (this) {
    is KnowledgePoint.Word -> LearnedPoint(id = id, hanzi = hanzi)
    is KnowledgePoint.Char -> LearnedPoint(id = id, hanzi = char)
    is KnowledgePoint.Grammar -> LearnedPoint(
        id = id,
        title = title,
        fallback = pattern,
        grammar = true,
        pattern = pattern,
    )
    is KnowledgePoint.Topic -> LearnedPoint(id = id, title = title)
    is KnowledgePoint.QuestionType -> LearnedPoint(id = id, title = name)
    is KnowledgePoint.Unknown -> null
}

/** 按 id 找课；单元与课都按 order 排序，不依赖仓库返回顺序。 */
private fun findLesson(outline: CourseOutline, lessonId: String): LessonOutline? =
    outline.units.sortedBy { it.order }
        .flatMap { unit -> unit.lessons.sortedBy { it.order } }
        .firstOrNull { it.id == lessonId }

/** 辅助请求失败按 null 降级；协程取消照常抛出，不吞掉。 */
private suspend fun <T> loadOrNull(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
