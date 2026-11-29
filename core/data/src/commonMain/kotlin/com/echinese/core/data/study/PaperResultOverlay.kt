package com.echinese.core.data.study

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.Item
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.course.PaperContent

/*
 * Q-06 ④：试卷列表叠加本机交卷成绩。
 *
 * 备考页 P20 的模考行读 CourseRepository.papers() 的 lastResult；内容接口只带
 * 演示 / 服务端给的最近成绩，本机交卷写在 [PaperHistory] 里，所以交完卷页面仍显示
 * 「还没做过」（缺陷 B-9）。这个装饰器只改 papers()，其余方法原样转给被包裹的仓库；
 * 本机成绩与内容成绩都有时取更晚的一次。
 */

/** 在内容仓库的试卷列表上合并本机最近一次交卷成绩。 */
class PaperResultOverlay(
    private val courses: CourseRepository,
    private val history: PaperHistory,
) : CourseRepository {

    override suspend fun courses(): List<CourseSummary> = courses.courses()

    override suspend fun courseForLevel(level: Int, purpose: String): CourseSummary? = courses.courseForLevel(level, purpose)

    override suspend fun outline(courseId: String): CourseOutline = courses.outline(courseId)

    override suspend fun lesson(lessonId: String): CourseLesson = courses.lesson(lessonId)

    override suspend fun items(ids: List<String>): List<Item> = courses.items(ids)

    override suspend fun papers(level: Int?, kind: String?): List<PaperSummary> =
        courses.papers(level, kind).map { summary ->
            summary.withLatest(history.results(summary.id, 1).firstOrNull())
        }

    override suspend fun paper(paperId: String): PaperContent = courses.paper(paperId)
}

/** 本机成绩不早于内容里的成绩时用它，否则保留内容里的。 */
private fun PaperSummary.withLatest(local: PaperResult?): PaperSummary {
    if (local == null) return this
    val content = lastResult
    return copy(lastResult = if (content != null && content.atMs > local.atMs) content else local)
}
