package com.echinese.feature.practice.points

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.RingProgress
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.syllabus.PointKind

/**
 * P18 知识库：类别切换（词汇 / 汉字 / 语法）+ 掌握状态筛选（带数量）+ 课筛选 + 考点列表 +「练这些」。
 *
 * 整页只读 [PointsUiState]，点击只回调；导航与播放都在 [PointsEntry]。收藏（kind = favorite）时
 * 不显示类别切换，顶栏标题改为「收藏」；列表为空时显示空态，底部按钮置灰。
 */
@Composable
internal fun PointsScreen(
    state: PointsUiState,
    onBack: () -> Unit,
    onKind: (String) -> Unit,
    onStatus: (PointStatus) -> Unit,
    onLesson: (String?) -> Unit,
    onPoint: (String) -> Unit,
    onPractice: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        PointsTopBar(
            title = s[if (state.favorite) "practice.points.favorite_title" else "practice.points.title"],
            backLabel = s["practice.points.back"],
            onBack = onBack,
        )
        if (!state.loaded) return@Column
        if (!state.favorite) {
            KindSwitch(
                selected = state.kind,
                onKind = onKind,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = t.spacing.page, vertical = t.spacing.xs),
            )
        }
        StatusFilters(
            state = state,
            onStatus = onStatus,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = t.spacing.page, vertical = t.spacing.xs),
        )
        if (state.lessons.isNotEmpty()) {
            LessonFilters(state = state, onLesson = onLesson)
        }
        if (state.rows.isEmpty()) {
            PointEmpty(Modifier.weight(1f).fillMaxWidth())
        } else {
            PointList(
                rows = state.rows,
                onPoint = onPoint,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
            )
        }
        PrimaryButton(
            text = s.format("practice.points.practice", state.count),
            onClick = onPractice,
            enabled = state.practiceEnabled,
            modifier = Modifier.padding(horizontal = t.spacing.page, vertical = t.spacing.md),
        )
    }
}

@Composable
private fun PointsTopBar(title: String, backLabel: String, onBack: () -> Unit) {
    val t = LocalTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = t.spacing.sm, end = t.spacing.page, top = t.spacing.xs, bottom = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(icon = EIcons.ChevL, contentDescription = backLabel, onClick = onBack)
        EText(
            text = title,
            modifier = Modifier.weight(1f).padding(start = t.spacing.xs),
            style = TextStyles.Title,
            color = t.colors.ink,
            maxLines = 1,
        )
    }
}

/** 类别切换（原型 .seg）：浅轨道 + 选中项的白色胶囊。 */
@Composable
private fun KindSwitch(selected: String, onKind: (String) -> Unit, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        modifier
            .clip(RoundedCornerShape(t.radii.md))
            .background(t.colors.line)
            .padding(t.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        KINDS.forEach { kind ->
            val on = kind == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(t.radii.sm))
                    .background(if (on) t.colors.card else t.colors.line)
                    .clickable(role = Role.Tab) { onKind(kind) }
                    .padding(vertical = t.spacing.sm),
                contentAlignment = Alignment.Center,
            ) {
                EText(
                    text = s["practice.points.kind.$kind"],
                    style = TextStyles.Label,
                    color = if (on) t.colors.ink else t.colors.muted,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 掌握状态筛选条：全部 / 薄弱 / 学习中 / 已掌握 / 未学，每个都带当前列表里的数量。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusFilters(state: PointsUiState, onStatus: (PointStatus) -> Unit, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        PointStatus.FILTERS.forEach { status ->
            Chip(
                text = statusChipText(status, state.countOf(status), s),
                tone = if (state.status == status) ChipTone.Brand else ChipTone.Grey,
                onClick = { onStatus(status) },
            )
        }
    }
}

/** 课筛选：全部课 + 当前类别里有考点的课（按课顺序）；收藏页跨级别，不显示目标级别的等级标签。 */
@Composable
private fun LessonFilters(state: PointsUiState, onLesson: (String?) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    LazyRow(
        Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = t.spacing.page, vertical = t.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        if (state.showLevelChip) {
            item(key = LEVEL_KEY) {
                // 等级由 PointsRoute 决定（P18 从目标级别进入），这里只标示当前范围。
                Chip(text = s.format("practice.points.level", state.level), tone = ChipTone.Prem)
            }
        }
        item(key = ALL_LESSONS_KEY) {
            Chip(
                text = s["practice.points.lesson.all"],
                tone = if (state.lessonId == null) ChipTone.Brand else ChipTone.Grey,
                onClick = { onLesson(null) },
            )
        }
        items(state.lessons, key = { lesson -> lesson.lessonId }) { lesson ->
            Chip(
                text = s.format("practice.points.lesson", lesson.order),
                tone = if (state.lessonId == lesson.lessonId) ChipTone.Brand else ChipTone.Grey,
                onClick = { onLesson(lesson.lessonId) },
            )
        }
    }
}

/** 考点列表：整块一张卡，行间 1dp 分隔线；只渲染可见行（LazyColumn）。 */
@Composable
private fun PointList(rows: List<PointRowUi>, onPoint: (String) -> Unit, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    ECard(
        modifier = modifier,
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.xs),
    ) {
        LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(rows, key = { _, row -> row.id }) { index, row ->
                Column(Modifier.fillMaxWidth()) {
                    if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(t.colors.line))
                    PointRowItem(row = row, onClick = { onPoint(row.id) })
                }
            }
        }
    }
}

/** 一行：拼音 / 标题、汉字 / 句型、释义、右侧掌握度小圈（原型 .it + .ring）。 */
@Composable
private fun PointRowItem(row: PointRowUi, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = s.lang
    val hint = row.title[lang].ifBlank { row.hint }
    val meaning = row.meaning[LocalExplainLang.current]
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            if (hint.isNotBlank()) {
                EText(text = hint, style = TextStyles.Pinyin, color = t.colors.brandInk, maxLines = 1)
            }
            EText(
                text = row.label,
                style = if (row.kind == PointKind.GRAMMAR) TextStyles.Title else TextStyles.HanziS,
                color = t.colors.ink,
                maxLines = 2,
            )
            if (meaning.isNotBlank()) {
                EText(text = meaning, style = TextStyles.Small, color = t.colors.muted, maxLines = 2)
            }
        }
        RingProgress(
            progress = row.mastery.toFloat(),
            size = RowRingSize,
            strokeWidth = RowRingStroke,
            color = t.colors.gold,
        ) {
            EText(
                text = s.format("practice.points.percent", row.percent),
                style = TextStyles.Micro,
                color = t.colors.ink,
                maxLines = 1,
            )
        }
    }
}

/** 列表为空：一句提示，不显示假数据。 */
@Composable
private fun PointEmpty(modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(modifier, contentAlignment = Alignment.Center) {
        EText(
            text = s["practice.points.empty"],
            modifier = Modifier.padding(horizontal = t.spacing.page),
            style = TextStyles.Body,
            color = t.colors.muted,
        )
    }
}

/** 筛选条的文案：「薄弱 23」（键 practice.points.chip.count = "{0} {1}"）。 */
internal fun statusChipText(status: PointStatus, count: Int, strings: Strings): String =
    strings.format(
        "practice.points.chip.count",
        strings["practice.points.filter.${status.key}"],
        count,
    )

/** 类别切换的顺序（任务卡：词汇 / 汉字 / 语法）。 */
internal val KINDS: List<String> = listOf(PointKind.WORD, PointKind.CHAR, PointKind.GRAMMAR)

/** 等级 /「全部课」在 LazyRow 里的 key，避免和课 id 冲突。 */
private const val LEVEL_KEY = "level"
private const val ALL_LESSONS_KEY = "all"

/** 掌握度小圈（原型 .ring）：44dp 外径、5dp 环宽、金色进度。 */
private val RowRingSize = 44.dp
private val RowRingStroke = 5.dp
