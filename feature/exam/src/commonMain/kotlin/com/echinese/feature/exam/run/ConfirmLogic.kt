package com.echinese.feature.exam.run

import com.echinese.core.model.play.Paper
import com.echinese.core.model.play.Section

/*
 * 返回拦截与交卷确认的纯逻辑：确认种类、文案键、未答数量。
 * 不读 Compose、不读会话状态，方便在 commonTest 里直接覆盖边界情况。
 */

/** 要弹的确认种类：退出考试、交本分部、交整卷。 */
internal enum class ConfirmKind { Exit, SubmitSection, Submit }

/**
 * 一次确认的渲染数据。[titleKey] / [messageKey] / [primaryKey] / [dangerKey] 都是 ExamStrings 的键；
 * 主按钮永远是「留在这页」（继续作答 / 再检查一下），危险按钮才是真正退出或交卷的动作。
 */
internal data class ConfirmSpec(
    val kind: ConfirmKind,
    val titleKey: String,
    val messageKey: String,
    val primaryKey: String,
    val dangerKey: String,
    val unanswered: Int,
)

/** 考试进行中拦截系统返回；交卷结束（finished）后放行，由导航宿主直接出栈。 */
internal fun interceptBack(finished: Boolean): Boolean = !finished

/** 系统返回键要弹的确认；已交卷时没有确认。 */
internal fun backConfirmation(finished: Boolean, practice: Boolean): ConfirmSpec? =
    if (finished) null else exitConfirmation(practice)

/** 退出确认：考试模式说明计时继续、作答保留；练习模式说明进度不保存。 */
internal fun exitConfirmation(practice: Boolean): ConfirmSpec = ConfirmSpec(
    kind = ConfirmKind.Exit,
    titleKey = "exam.confirm.exit_title",
    messageKey = if (practice) "exam.confirm.exit_practice" else "exam.confirm.exit_message",
    primaryKey = "exam.confirm.exit_stay",
    dangerKey = "exam.confirm.exit_leave",
    unanswered = 0,
)

/** 整卷未答数量：所有分部里没有作答的题；已交分部的题也按 responses 统计。 */
internal fun unansweredTotal(paper: Paper, answered: Set<String>): Int =
    paper.sections.flatMap { it.itemIds() }.count { it !in answered }

/** 本分部未答数量；分部下标越界时按 0 题处理。 */
internal fun unansweredInSection(paper: Paper, answered: Set<String>, section: Int): Int =
    paper.sections.getOrNull(section)?.itemIds().orEmpty().count { it !in answered }

/** 交整卷确认：N 为整卷未答数，未答为 0 时文案不再提示题数。 */
internal fun submitConfirmation(paper: Paper, answered: Set<String>): ConfirmSpec {
    val left = unansweredTotal(paper, answered)
    return ConfirmSpec(
        kind = ConfirmKind.Submit,
        titleKey = "exam.confirm.submit_title",
        messageKey = if (left == 0) "exam.confirm.submit_message_none" else "exam.confirm.submit_message",
        primaryKey = "exam.confirm.submit_check",
        dangerKey = "exam.confirm.submit_confirm",
        unanswered = left,
    )
}

/** 交本部分确认：N 为本分部未答数，文案说明交后不能再修改。 */
internal fun sectionConfirmation(paper: Paper, answered: Set<String>, section: Int): ConfirmSpec {
    val left = unansweredInSection(paper, answered, section)
    return ConfirmSpec(
        kind = ConfirmKind.SubmitSection,
        titleKey = "exam.confirm.section_title",
        messageKey = if (left == 0) "exam.confirm.section_message_none" else "exam.confirm.section_message",
        primaryKey = "exam.confirm.submit_check",
        dangerKey = "exam.confirm.section_confirm",
        unanswered = left,
    )
}

private fun Section.itemIds(): List<String> = groups.flatMap { group -> group.items.map { it.id } }
