package com.echinese.feature.learn.lesson

import com.echinese.core.data.api.LessonResumeStore
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.RichCourseCatalogDiscovery
import com.echinese.core.data.exam.normalizedLocalizedText
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.course.SectionOutline
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.route.Route
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.engine.lesson.LessonResumeStats
import com.echinese.engine.lesson.reportEmptyLesson
import com.echinese.engine.lesson.resumeLesson
import com.echinese.engine.lesson.ui.done.LearnedWord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/**
 * 课时页加载出来的数据：课时 + 副标题 + 断点。进度按步骤保存，下次进入从退出那一步继续：
 * [lesson] 已经是用 [resumeLesson] 截好的剩余步骤，[resumeFrom] 是原课时里的起始下标，
 * [resumeStats] 是断点里已经答过的统计（完成页加回去）。
 */
internal data class LessonEntryData(
    val lesson: Lesson,
    val subtitle: String?,
    val resumeFrom: Int = 0,
    val resumeStats: LessonResumeStats = LessonResumeStats.Empty,
    /** 本课在课程大纲里的序号与标题（完成页大标题「第 5 课　点菜」）。 */
    val lessonOrder: Int = 0,
    val lessonTitle: LocalizedText = LocalizedText.Empty,
    /** 大纲里的下一课（完成页 NextCard 的文案与「继续下一课」）。 */
    val nextLesson: LessonOutline? = null,
    /** 本课的环节（大纲里的标题）：后端课程的环节 kind 是 se_ id，播放页用标题作标签。 */
    val sections: List<SectionOutline> = emptyList(),
    /** 本课学到的词：取完整课时的 word_card（续播课时只有剩余步骤，不能拿它算）。 */
    val learnedWords: List<LearnedWord> = emptyList(),
    /** 完整课时（未按断点裁剪）：完成页小测正确率与学到的词都看它。 */
    val fullLesson: Lesson = lesson,
    /** 本课开始前的预计分数；取不到时为 null，完成页不显示预计分数卡。 */
    val scoreFrom: Int? = null,
)

/**
 * 课时 + 副标题 + 断点。副标题取课程大纲里父单元与本课的中文标题（如「在饭馆 · 点菜」）；
 * 播放目标不是整课 / 单环节、大纲取不到或中文标题缺失时不显示，不影响课时播放。
 * 断点下标无效（越界）时按从头开始处理，坏统计 JSON 由 [LessonResumeStats.fromJson] 降级为 0。
 */
internal suspend fun loadLessonEntry(
    repos: Repositories,
    route: Route.LessonRoute,
    resume: LessonResumeStore? = null,
): LessonEntryData? {
    // 先按已知 courseId 拉取本课所属课程大纲，确保 LearnCourseContent.lessonCourses 已建立单课索引，
    // 避免直开课时触发 findCourseOfLesson 串行下载全部 12 门课程包。
    val outline = if (route.courseId.isNotBlank()) loadOutline(repos, route.courseId) else null
    val lesson = try {
        repos.play.lesson(route.lessonId)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        return null
    } ?: return null
    // P1-16：宿主识别出空课时时也上报一次，之后由 LessonEntry 直接显示空态（不创建空播放器）。
    if (lesson.steps.isEmpty()) reportEmptyLesson(lesson.id)
    val target = PlayIds.parse(route.lessonId)
    // 课时与今天的播放都记下开始前的预计分数：完成页要显示「a → b」。
    val scoreFrom = if (target is PlayIds.Target.Lesson || target is PlayIds.Target.Today) {
        loadScoreFrom(repos)
    } else {
        null
    }
    val stored = try {
        resume?.load(lesson.id)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
    val valid = stored?.takeIf { it.stepIndex in lesson.steps.indices }
    val from = valid?.stepIndex ?: 0
    val stats = valid?.let { LessonResumeStats.fromJson(it.statsJson) } ?: LessonResumeStats.Empty
    val rawLessonId = (target as? PlayIds.Target.Lesson)?.lessonId
    val outlineLesson = lessonInOutline(outline, rawLessonId)
    val richLessons = if (outlineLesson == null && rawLessonId != null) {
        runCatching {
            (repos.catalog as? RichCourseCatalogDiscovery)?.let { rich ->
                (rich.cachedCatalogCourseDetail(route.courseId) ?: rich.catalogCourseDetail(route.courseId))?.lessons
            }
        }.getOrNull().orEmpty().sortedBy { it.order }
    } else {
        emptyList()
    }
    val richIdx = if (rawLessonId != null) richLessons.indexOfFirst { it.lessonId == rawLessonId } else -1
    val richCur = richLessons.getOrNull(richIdx)
    val richNext = if (richIdx >= 0) richLessons.getOrNull(richIdx + 1) else null
    val resolvedNext = when {
        outline != null && outlineLesson != null -> nextCourseLessonOutline(outline, outlineLesson.id)
        richNext != null -> LessonOutline(
            id = richNext.lessonId,
            order = richNext.order.takeIf { it > 0 } ?: (richIdx + 2),
            title = normalizedLocalizedText(richNext.title),
        )
        else -> null
    }
    val stepWords = learnedWords(lesson)
    val pointWords = if (outlineLesson != null && outlineLesson.newPointIds.isNotEmpty()) {
        runCatching { repos.syllabus.pointsByIds(outlineLesson.newPointIds) }
            .getOrNull()
            .orEmpty()
            .filterIsInstance<KnowledgePoint.Word>()
            .map { w -> LearnedWord(hanzi = w.hanzi, pinyin = w.pinyin, meaning = w.meaning, audio = w.audio, id = w.id) }
    } else {
        emptyList()
    }
    val mergedWords = (stepWords + pointWords).distinctBy { it.hanzi }.take(12)
    return LessonEntryData(
        lesson = resumeLesson(lesson, from),
        subtitle = lessonSubtitle(outline, target),
        resumeFrom = from,
        resumeStats = stats,
        lessonOrder = outlineLesson?.order ?: richCur?.order ?: (if (richIdx >= 0) richIdx + 1 else 0),
        lessonTitle = outlineLesson?.title ?: richCur?.let { normalizedLocalizedText(it.title) } ?: LocalizedText.Empty,
        nextLesson = resolvedNext,
        sections = outlineLesson?.sections.orEmpty(),
        learnedWords = mergedWords,
        fullLesson = lesson,
        scoreFrom = scoreFrom,
    )
}

/** 课程大纲里按单元 order、课 order 找一课。 */
private fun lessonInOutline(outline: CourseOutline?, lessonId: String?): LessonOutline? {
    if (outline == null || lessonId == null) return null
    return outline.units.sortedBy { it.order }
        .flatMap { unit -> unit.lessons.sortedBy { it.order } }
        .firstOrNull { it.id == lessonId }
}

/** 副标题：大纲里本课所属单元与本课的中文标题（「单元 · 课」）；无单元直属课时只取课名。 */
private fun lessonSubtitle(outline: CourseOutline?, target: PlayIds.Target?): String? {
    val lessonId = (target as? PlayIds.Target.Lesson)?.lessonId ?: return null
    if (outline == null) return null
    val unit = outline.units.firstOrNull { unit -> unit.lessons.any { it.id == lessonId } } ?: return null
    val lesson = unit.lessons.firstOrNull { it.id == lessonId } ?: return null
    val lessonTitle = lesson.title[Langs.ZH].takeIf { it.isNotBlank() } ?: return null
    if (unit.id.contains(":loose:")) return lessonTitle
    val unitTitle = unit.title[Langs.ZH].takeIf { it.isNotBlank() } ?: return lessonTitle
    return "$unitTitle · $lessonTitle"
}

/** 课程大纲；取不到时按 null 降级（完成页仍可显示，只是没有课名与下一课）。 */
private suspend fun loadOutline(repos: Repositories, courseId: String): CourseOutline? = try {
    repos.courses.outline(courseId)
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

/** 开始播放前记下当前预计分数；取不到按 null 处理（完成页只是不显示预计分数卡）。 */
private suspend fun loadScoreFrom(repos: Repositories): Int? = try {
    repos.study.scoreEstimate().first()?.total?.roundToInt()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
