package com.echinese.core.data.study

import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.learn.LearnLessonProgress
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.syllabus.SyllabusLevel
import kotlinx.datetime.LocalDate

/*
 * 远端课级进度 → 本机课进度（CT-3 第 ④ 条）。
 *
 * 后端只有「哪节课开始 / 完成 / 最近活动」，没有环节、星级；合并时只补「已完成」：
 * - 远端没有 completedAt → 不动（开始时间没有本地落点，课程表只关心完成）；
 * - 本地已经有 completedAt → 不覆盖（本地更新的记录优先）；
 * - 本地没有完成 → 补 completedAt + state = DONE，保留本地已有的 sectionsDone / stars。
 */
interface LessonProgressMerger {
    suspend fun mergeCompleted(progress: List<LearnLessonProgress>)
}

/** 纯合并：返回要写回的进度；null 表示不需要写。 */
internal fun mergedCompletedProgress(current: LessonProgress?, remote: LearnLessonProgress): LessonProgress? {
    val completedAt = remote.completedAtMs ?: return null
    if (current?.completedAt != null) return null
    return (current ?: LessonProgress(lessonId = remote.lessonId)).copy(
        state = LessonStatus.DONE,
        completedAt = completedAt,
    )
}

/** 读本机进度、合并、写回；返回是否有变化。调用方负责串行化（LocalStudyRepository 的锁）。 */
internal fun mergeCompletedProgress(store: StudyStore, remote: LearnLessonProgress): Boolean {
    val current = loadLessonProgress(store, remote.lessonId)
    val merged = mergedCompletedProgress(current, remote) ?: return false
    saveLessonProgress(store, merged)
    return true
}

// ── LocalStudyRepository 的私有小工具：挪到顶层，主类保持在 400 行以内（lint L3）。 ──

internal fun placementStartLesson(outline: CourseOutline?, passed: Boolean): String? {
    val units = outline?.units.orEmpty().sortedBy { it.order }
    val unit = if (passed) units.getOrNull(1) ?: units.firstOrNull() else units.firstOrNull()
    return unit?.lessons?.sortedBy { it.order }?.firstOrNull()?.id
}

internal fun starsFor(correctRate: Double): Int = when {
    correctRate >= 0.9 -> 3
    correctRate >= 0.7 -> 2
    else -> 1
}

internal fun parseDate(value: String): LocalDate? = runCatching { LocalDate.parse(value) }.getOrNull()

internal const val DEFAULT_STUDY_LEVEL = 1
internal const val PLACEMENT_PASS_RATE = 0.8

/** 定级没有考纲级别时的空估算（与 LocalStudyRepository 的 V-04 行为一致）。 */
internal fun emptyEstimateFor(level: Int, levelInfo: SyllabusLevel?, at: String): ScoreEstimate = ScoreEstimate(
    level = level,
    total = 0.0,
    totalMax = (levelInfo?.totalMax ?: 0).toDouble(),
    passLine = passLineOf(levelInfo),
    isEstimate = true,
    at = at,
)
