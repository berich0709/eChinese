package com.echinese.feature.classroom

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.ExamButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.formatClock
import com.echinese.core.designsystem.i18n.formatCountdown
import com.echinese.core.designsystem.i18n.formatShortDate
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Palette
import com.echinese.core.model.LangCode
import com.echinese.core.model.classroom.Assignment
import com.echinese.core.model.classroom.ClassInfo
import com.echinese.core.model.classroom.Notice
import com.echinese.core.model.classroom.ScheduledExam
import com.echinese.core.model.route.Route

/** 机构行：主色 3D 方块 + 机构名 + 「班级名 · 时间 · 老师」。 */
@Composable
internal fun ClassOrgRow(info: ClassInfo) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().padding(bottom = t.spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ECard(
            modifier = Modifier.size(56.dp),
            raised = true,
            background = t.colors.brand,
            borderColor = t.colors.brand,
            radius = t.radii.lg,
            padding = PaddingValues(0.dp),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EIcon(EIcons.Building, t.colors.onBrand, size = 28.dp)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            EText(info.orgName, style = TextStyles.H2, maxLines = 2)
            EText(classMeta(info, strings), style = TextStyles.Small, color = t.colors.muted, maxLines = 2)
        }
    }
}

/** 深蓝统一考试卡：小标、标题、开考时间段、倒计时和右侧按钮。 */
@Composable
internal fun ClassExamCard(exam: ScheduledExam, nowMs: Long, lang: LangCode, onStart: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val availability = examAvailability(exam.opensAtMs, exam.closesAtMs, nowMs)
    val status = when (availability) {
        ExamAvailability.NotOpen -> strings.format(
            "class.exam.opens_in",
            strings.formatCountdown(nowMs, exam.opensAtMs),
        )
        ExamAvailability.Open -> strings["class.exam.open"]
        ExamAvailability.Closed -> strings["class.exam.closed"]
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.lg))
            .background(Brush.verticalGradient(listOf(t.colors.exam, t.colors.exam2)))
            .padding(t.spacing.lg),
    ) {
        EText(
            text = strings["class.exam.label"].uppercase(),
            style = TextStyles.Micro,
            color = t.colors.onBrand.copy(alpha = CARD_LABEL_ALPHA),
        )
        EText(
            text = exam.title[lang].ifBlank { strings["class.exam.title_fallback"] },
            modifier = Modifier.padding(top = t.spacing.xs),
            style = TextStyles.Title,
            color = t.colors.onBrand,
            maxLines = 2,
        )
        EText(
            text = strings.format(
                "class.exam.time",
                strings.formatShortDate(exam.opensAtMs),
                formatClock(exam.opensAtMs),
                formatClock(exam.closesAtMs),
            ),
            modifier = Modifier.padding(top = t.spacing.xs),
            style = TextStyles.Small,
            color = t.colors.onBrand.copy(alpha = CARD_TEXT_ALPHA),
            maxLines = 2,
        )
        Row(
            Modifier.fillMaxWidth().padding(top = t.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EIcon(EIcons.Clock, t.colors.onBrand, size = 18.dp)
            EText(
                text = status,
                modifier = Modifier.weight(1f),
                style = TextStyles.Small.copy(fontWeight = FontWeight.Bold),
                color = t.colors.onBrand,
                maxLines = 2,
            )
            if (availability == ExamAvailability.Open) {
                ExamButton(strings["class.exam.button_start"], onClick = onStart)
            } else {
                Chip(strings[examButtonKey(availability)], tone = ChipTone.Grey)
            }
        }
    }
}

/** 作业行：类型图标 + 标题 / 类型与截止 + 右上角状态胶囊 + 老师评语。 */
@Composable
internal fun ClassAssignmentRow(
    assignment: Assignment,
    teacherName: String?,
    nowMs: Long,
    onOpen: (Route) -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val badge = assignmentBadge(assignment)
    val target = assignment.target
    val onClick: (() -> Unit)? = target?.let { route -> { onOpen(route) } }
    ECard(
        modifier = Modifier.fillMaxWidth().padding(bottom = t.spacing.sm),
        onClick = onClick,
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            verticalAlignment = Alignment.Top,
        ) {
            AssignmentKindIcon(assignment.kind)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                    verticalAlignment = Alignment.Top,
                ) {
                    EText(
                        text = assignment.title,
                        modifier = Modifier.weight(1f),
                        style = TextStyles.Title,
                        maxLines = 2,
                    )
                    badge?.let { AssignmentChip(it) }
                }
                EText(
                    text = assignmentSubtitle(assignment, nowMs, strings),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 2,
                )
                val comment = assignment.teacherComment?.takeIf { it.isNotBlank() }
                if (comment != null) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = t.spacing.xs)
                            .clip(RoundedCornerShape(t.radii.sm))
                            .background(t.colors.bg)
                            .padding(horizontal = t.spacing.sm, vertical = t.spacing.sm),
                    ) {
                        EText(
                            text = commentText(comment, teacherName, strings),
                            style = TextStyles.Small,
                            color = t.colors.ink2,
                        )
                    }
                }
            }
        }
    }
}

/** 通知卡：正文 + 作者与日期。 */
@Composable
internal fun ClassNoticeCard(notice: Notice) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth().padding(bottom = t.spacing.sm),
        radius = t.radii.lg,
        padding = PaddingValues(t.spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            EText(notice.text, style = TextStyles.Body, color = t.colors.ink)
            EText(noticeMeta(notice, strings), style = TextStyles.Small, color = t.colors.muted)
        }
    }
}

/** 没有班级时的空态：图标、说明、加入班级入口（扫码页）。 */
@Composable
internal fun ClassEmptyState(onJoin: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xl),
        raised = true,
        padding = PaddingValues(horizontal = t.spacing.xl, vertical = t.spacing.xxl),
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(t.radii.lg))
                    .background(t.colors.brandSoft),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(EIcons.Building, t.colors.brand, size = 32.dp)
            }
            EText(strings["class.empty.title"], style = TextStyles.H2, align = TextAlign.Center)
            EText(
                text = strings["class.empty.body"],
                style = TextStyles.Body,
                color = t.colors.muted,
                align = TextAlign.Center,
            )
            PrimaryButton(strings["class.empty.join"], onClick = onJoin)
        }
    }
}

@Composable
private fun AssignmentKindIcon(kind: String) {
    val t = LocalTokens.current
    val (background, tint) = assignmentColors(kind, t.colors)
    Box(
        Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(t.radii.md))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        EIcon(assignmentIcon(kind), tint, size = 22.dp)
    }
}

@Composable
private fun AssignmentChip(badge: AssignmentBadge) {
    val strings = LocalStrings.current
    when (badge) {
        is AssignmentBadge.Progress -> Chip(
            strings.format("class.progress", badge.done, badge.total),
            tone = ChipTone.Brand,
        )
        is AssignmentBadge.TeacherScore -> Chip(
            strings.format("class.score", badge.score),
            tone = ChipTone.Free,
        )
        AssignmentBadge.Done -> Chip(strings["class.done"], tone = ChipTone.Grey)
    }
}

private fun assignmentIcon(kind: String): ImageVector = when (kind.lowercase()) {
    "lesson" -> EIcons.Learn
    "writing" -> EIcons.Pen
    "speaking" -> EIcons.Mic
    "paper", "section" -> EIcons.Headph
    else -> EIcons.Book
}

private fun assignmentColors(kind: String, colors: Palette): Pair<Color, Color> = when (kind.lowercase()) {
    "lesson" -> colors.brandSoft to colors.brand
    "writing" -> colors.okBg to colors.okDark
    "speaking" -> colors.goldSoft to colors.goldDark
    "paper", "section" -> colors.blueSoft to colors.blue
    else -> colors.brandSoft to colors.brand
}

private const val CARD_LABEL_ALPHA = 0.7f
private const val CARD_TEXT_ALPHA = 0.8f
