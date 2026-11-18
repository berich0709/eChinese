package com.echinese.feature.learn.courses

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode

/**
 * 课程切换面板的内容（原型 #s-course）：标题、主线课 / 专项课分组、可滚动的课程行。
 *
 * 面板最高占屏幕 [PANEL_MAX_FRACTION]，配合 designsystem 的 [BottomSheet] 使用。
 * 列表用 LazyColumn 只组合可见行；课程行的高度和间距对齐原型 .crow。
 */
@Composable
internal fun CoursePickerSheet(
    state: CoursePickerUiState,
    onDismiss: () -> Unit,
    onCourseClick: (CourseRowState) -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val lang = strings.lang
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // BottomSheet 自带上/下内边距、把手和把手下方的间距；扣掉这些固定高度后，
        // 面板总高度正好不超过屏幕的 85%（BottomSheet 自身的上限是 88%）。
        val listHeight = (maxHeight * PANEL_MAX_FRACTION - SHEET_CHROME_HEIGHT).coerceAtLeast(MIN_LIST_HEIGHT)
        BottomSheet(onDismiss = onDismiss) {
            Column(Modifier.fillMaxWidth()) {
                EText(
                    strings["learn.course.title"],
                    style = TextStyles.H2,
                    maxLines = 1,
                )
                Spacer(Modifier.height(t.spacing.xs))
                LazyColumn(Modifier.fillMaxWidth().height(listHeight)) {
                    item(key = "main", contentType = "group") {
                        GroupLabel(strings["learn.course.main"])
                    }
                    items(state.main, key = { it.course.id }, contentType = { "course" }) { row ->
                        CourseRow(row, lang, onClick = { onCourseClick(row) })
                    }
                    item(key = "special", contentType = "group") {
                        GroupLabel(strings["learn.course.special"])
                    }
                    items(state.special, key = { it.course.id }, contentType = { "course" }) { row ->
                        CourseRow(row, lang, onClick = { onCourseClick(row) })
                    }
                }
            }
        }
    }
}

/** 分组标题（原型 .label）：小号大写字重，细分隔节奏由上下内边距提供。 */
@Composable
private fun GroupLabel(text: String) {
    val t = LocalTokens.current
    EText(
        text.uppercase(),
        modifier = Modifier.padding(top = t.spacing.xl, bottom = t.spacing.sm),
        style = TextStyles.Label,
        color = t.colors.muted,
        maxLines = 1,
    )
}

/**
 * 一门课的整行：左侧等级方块、中间标题与状态说明、右侧按状态显示绿勾 / 箭头 / Premium。
 * 当前课整行品牌色高亮、带描边和迷你进度条；锁定课方块置灰。
 */
@Composable
private fun CourseRow(row: CourseRowState, lang: LangCode, onClick: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val current = row.status == CourseRowStatus.Current
    val shape = RoundedCornerShape(t.radii.lg)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (current) t.colors.brandSoft else t.colors.card)
            .then(if (current) Modifier.border(ROW_BORDER, t.colors.brand, shape) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = t.spacing.md, vertical = t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ROW_GAP),
    ) {
        Badge(row)
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(BADGE_TEXT_GAP),
        ) {
            EText(
                row.course.title[lang],
                style = TextStyles.Title,
                maxLines = 1,
            )
            rowSubtitle(row, strings)?.let { subtitle ->
                EText(
                    subtitle,
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
            if (current) {
                MiniBar(
                    progress = row.completion,
                    modifier = Modifier.padding(top = BAR_TOP_GAP).width(BAR_WIDTH),
                    height = BAR_HEIGHT,
                )
            }
        }
        when (row.status) {
            CourseRowStatus.Done -> DoneMark()
            CourseRowStatus.Current -> Unit
            CourseRowStatus.Available -> EIcon(EIcons.ChevR, t.colors.muted, size = ARROW_SIZE)
            CourseRowStatus.Locked -> Chip(strings["learn.course.premium"], tone = ChipTone.Prem)
        }
    }
}

/** 左侧等级方块：有等级显示去掉 HSK 前缀的数字，专项课显示标题首字；当前 / 锁定换色。 */
@Composable
private fun Badge(row: CourseRowState) {
    val t = LocalTokens.current
    val label = courseBadgeLabel(row.course, LocalStrings.current.lang)
    val container = when (row.status) {
        CourseRowStatus.Current -> t.colors.brand
        CourseRowStatus.Locked -> t.colors.lock
        CourseRowStatus.Done, CourseRowStatus.Available -> t.colors.brandSoft
    }
    val content = when (row.status) {
        CourseRowStatus.Current -> t.colors.onBrand
        CourseRowStatus.Locked -> t.colors.lockInk
        CourseRowStatus.Done, CourseRowStatus.Available -> t.colors.brandInk
    }
    val style = if (label.length > 1) {
        TextStyles.Small.copy(fontWeight = FontWeight.ExtraBold)
    } else {
        TextStyles.Body.copy(fontWeight = FontWeight.ExtraBold)
    }
    Box(
        Modifier
            .size(BADGE_SIZE)
            .clip(RoundedCornerShape(t.radii.md))
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        EText(label, style = style, color = content, maxLines = 1)
    }
}

/**
 * 状态说明：完成显示完成度，当前显示学习进度，可学 / 锁定显示单元与课时统计。
 * 课程没有统计（专项课常见）时返回 null，不显示「0 unit · 0 pelajaran」这种假数据。
 */
private fun rowSubtitle(row: CourseRowState, strings: Strings): String? = when (row.status) {
    CourseRowStatus.Done -> strings.format("learn.course.done", completionPercent(row.completion))
    CourseRowStatus.Current -> strings.format("learn.course.current", completionPercent(row.completion))
    CourseRowStatus.Available, CourseRowStatus.Locked -> {
        val course = row.course
        if (course.unitCount <= 0 && course.lessonCount <= 0) {
            null
        } else {
            strings.format("learn.course.stats", course.unitCount, course.lessonCount)
        }
    }
}

/** 完成标记（原型 .okdot）：绿底圆形 + 白勾。 */
@Composable
private fun DoneMark() {
    val t = LocalTokens.current
    Box(
        Modifier
            .size(CHECK_SIZE)
            .clip(CircleShape)
            .background(t.colors.ok),
        contentAlignment = Alignment.Center,
    ) {
        EIcon(EIcons.Check, t.colors.onBrand, size = CHECK_GLYPH)
    }
}

private const val PANEL_MAX_FRACTION = 0.85f

private val SHEET_CHROME_HEIGHT = 85.dp
private val MIN_LIST_HEIGHT = 160.dp
private val BADGE_SIZE = 46.dp
private val BADGE_TEXT_GAP = 2.dp
private val ROW_BORDER = 2.dp
private val ROW_GAP = 14.dp
private val BAR_WIDTH = 150.dp
private val BAR_HEIGHT = 6.dp
private val BAR_TOP_GAP = 6.dp
private val CHECK_SIZE = 26.dp
private val CHECK_GLYPH = 16.dp
private val ARROW_SIZE = 22.dp
