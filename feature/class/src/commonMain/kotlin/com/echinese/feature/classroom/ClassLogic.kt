package com.echinese.feature.classroom

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.calendarDaysBetween
import com.echinese.core.designsystem.i18n.formatDate
import com.echinese.core.model.classroom.Assignment
import com.echinese.core.model.classroom.ClassInfo
import com.echinese.core.model.classroom.Notice
import com.echinese.core.model.classroom.ScheduledExam
import com.echinese.core.model.route.Route
import kotlinx.datetime.TimeZone

/** 统一考试相对当前时刻的三种状态（开考时间段是左闭右开）。 */
internal enum class ExamAvailability { NotOpen, Open, Closed }

/** opensAtMs ≤ now < closesAtMs 为进行中；之前未开放，之后已结束。 */
internal fun examAvailability(opensAtMs: Long, closesAtMs: Long, nowMs: Long): ExamAvailability = when {
    nowMs < opensAtMs -> ExamAvailability.NotOpen
    nowMs < closesAtMs -> ExamAvailability.Open
    else -> ExamAvailability.Closed
}

/** 只有进行中的统一考试能进入作答页；未开放和已结束都不可点。 */
internal fun examRoute(exam: ScheduledExam, availability: ExamAvailability): Route? =
    if (availability == ExamAvailability.Open) Route.PaperRoute(exam.paperId, "exam") else null

/** 右侧按钮的文案键。 */
internal fun examButtonKey(availability: ExamAvailability): String = when (availability) {
    ExamAvailability.NotOpen -> "class.exam.button_not_open"
    ExamAvailability.Open -> "class.exam.button_start"
    ExamAvailability.Closed -> "class.exam.button_closed"
}

/** 作业右上角只显示一个胶囊：老师评分 > 进行中的进度 > 已完成。 */
internal sealed interface AssignmentBadge {
    data class Progress(val done: Int, val total: Int) : AssignmentBadge
    data class TeacherScore(val score: Int) : AssignmentBadge
    data object Done : AssignmentBadge
}

internal fun assignmentBadge(assignment: Assignment): AssignmentBadge? {
    assignment.teacherScore?.let { return AssignmentBadge.TeacherScore(it) }
    if (!assignment.done && assignment.progressTotal > 0) {
        return AssignmentBadge.Progress(
            done = assignment.progressDone.coerceIn(0, assignment.progressTotal),
            total = assignment.progressTotal,
        )
    }
    if (assignment.done) return AssignmentBadge.Done
    return null
}

/** 作业类型对应的图标文案；未知类型降级为普通作业，不崩溃。 */
internal fun assignmentKindKey(kind: String): String = when (kind.lowercase()) {
    "lesson" -> "class.kind.lesson"
    "writing" -> "class.kind.writing"
    "speaking" -> "class.kind.speaking"
    "paper" -> "class.kind.paper"
    "section" -> "class.kind.section"
    else -> "class.kind.other"
}

/** 机构行的第二行：班级名 · 时间 · 老师，缺字段时自动省略。 */
internal fun classMeta(info: ClassInfo, strings: Strings): String = listOfNotNull(
    info.name.takeIf { it.isNotBlank() },
    info.schedule?.takeIf { it.isNotBlank() },
    info.teacherName?.takeIf { it.isNotBlank() }?.let { strings.format("class.teacher_name", it) },
).joinToString(strings["class.meta.separator"])

/** 作业副标题：类型 + 截止提示（没有截止时间时只显示类型）。 */
internal fun assignmentSubtitle(
    assignment: Assignment,
    nowMs: Long,
    strings: Strings,
    zone: TimeZone = TimeZone.currentSystemDefault(),
): String = listOfNotNull(
    strings[assignmentKindKey(assignment.kind)],
    assignment.dueAtMs?.let { assignmentDueLabel(it, nowMs, strings, zone) },
).joinToString(strings["class.meta.separator"])

/** 截止提示按设备时区的日历日算：明天 / 今天 / 还有 N 天 / 已逾期。 */
internal fun assignmentDueLabel(
    dueAtMs: Long,
    nowMs: Long,
    strings: Strings,
    zone: TimeZone = TimeZone.currentSystemDefault(),
): String {
    val days = calendarDaysBetween(nowMs, dueAtMs, zone)
    return when {
        days < 0 -> strings["class.due_past"]
        days == 0 -> strings["class.due_today"]
        days == 1 -> strings["class.due_tomorrow"]
        else -> strings.format("class.due_in", days)
    }
}

/** 老师评语：作业模型里没有老师名，用班级的老师名作为评语作者。 */
internal fun commentText(comment: String, teacherName: String?, strings: Strings): String =
    if (teacherName.isNullOrBlank()) comment else strings.format("class.comment", teacherName, comment)

/** 通知底部：作者 · 日期（设计系统按设备时区格式化）。 */
internal fun noticeMeta(notice: Notice, strings: Strings): String {
    val date = strings.formatDate(notice.atMs)
    return when {
        notice.author.isBlank() -> date
        else -> strings.format("class.notice.meta", notice.author, date)
    }
}
