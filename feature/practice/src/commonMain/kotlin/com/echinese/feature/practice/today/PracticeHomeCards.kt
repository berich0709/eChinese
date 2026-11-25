package com.echinese.feature.practice.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.RingProgress
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.syllabus.PointKind

/** 分类小字最多列两类（词 / 语法），再多会换行，原型里也只列两类。 */
private const val MAX_BREAKDOWN_KINDS = 2

/**
 * 到期复习 / 错题的入口卡（原型 .stat）：标题、大号数字、按考点类别的明细。
 * 0 题时置灰：背景用页面底色、数字用 muted，且不响应点击。
 */
@Composable
internal fun EntryCard(
    title: String,
    entry: PracticeEntryUi,
    numberColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val enabled = entry.enabled
    val detail = breakdownText(entry, s)
    ECard(
        modifier = modifier,
        onClick = if (enabled) onClick else null,
        raised = enabled,
        background = if (enabled) t.colors.card else t.colors.bg,
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Column {
            EText(
                text = title,
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 1,
            )
            EText(
                text = entry.count.coerceAtLeast(0).toString(),
                modifier = Modifier.padding(top = t.spacing.xs),
                style = TextStyles.H1,
                color = if (enabled) numberColor else t.colors.muted,
                maxLines = 1,
            )
            EText(
                text = detail,
                modifier = Modifier.padding(top = t.spacing.xs),
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 1,
            )
        }
    }
}

/** 知识库三格：图标、标题、掌握 x / y、金色掌握度圆环；点一行去 PointsRoute(级别, kind)。 */
@Composable
internal fun KnowledgeCard(rows: List<KnowledgeRowUi>, onOpen: (String) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            EText(text = s["practice.home.kb.title"], style = TextStyles.H2)
            rows.forEach { row -> KnowledgeRow(row, onOpen) }
        }
    }
}

@Composable
private fun KnowledgeRow(row: KnowledgeRowUi, onOpen: (String) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.md))
            .clickable(role = Role.Button) { onOpen(row.kind) }
            .padding(vertical = t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        IconBlock(
            icon = knowledgeIcon(row.kind),
            tint = knowledgeTint(row.kind),
            background = knowledgeBackground(row.kind),
        )
        Column(Modifier.weight(1f)) {
            EText(
                text = s["practice.home.kb.${row.kind}"],
                style = TextStyles.Title,
                color = t.colors.ink,
                maxLines = 1,
            )
            EText(
                text = s.format("practice.home.kb.mastered", row.mastered, row.total),
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 1,
            )
        }
        RingProgress(
            progress = row.fraction,
            size = RingSize,
            strokeWidth = RingStroke,
            color = t.colors.gold,
        ) {
            EText(
                text = s.format("practice.home.percent", row.percent),
                style = TextStyles.Micro,
                color = t.colors.ink,
                maxLines = 1,
            )
        }
    }
}

/** 收藏入口：图标、标题、收藏词条数、右箭头；点整卡去 PointsRoute(级别, "favorite")。 */
@Composable
internal fun FavoritesCard(count: Int, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconBlock(icon = EIcons.Star, tint = t.colors.goldDark, background = t.colors.goldSoft)
            Column(Modifier.weight(1f).padding(start = t.spacing.md)) {
                EText(
                    text = s["practice.home.favorite.title"],
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                EText(
                    text = s.format("practice.home.favorite.sub", count.coerceAtLeast(0)),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
            EIcon(EIcons.ChevR, t.colors.muted, size = 18.dp)
        }
    }
}

/** 分类明细：「词 12 · 语法 6」；没有到期 / 错题时显示「暂无」。 */
internal fun breakdownText(entry: PracticeEntryUi, strings: Strings): String {
    if (entry.count <= 0) return strings["practice.home.empty"]
    val separator = strings["practice.home.separator"]
    return entry.breakdown.take(MAX_BREAKDOWN_KINDS).joinToString(separator) { part ->
        "${strings["practice.home.kind.${part.kind}"]} ${part.count}"
    }
}

/** 图标块（原型 .ico）：40dp 方块、token 中圆角、22dp 单色图标。 */
@Composable
private fun IconBlock(icon: ImageVector, tint: Color, background: Color) {
    val t = LocalTokens.current
    Box(
        Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(t.radii.md))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        EIcon(icon, tint, size = 22.dp)
    }
}

private fun knowledgeIcon(kind: String): ImageVector = when (kind) {
    PointKind.CHAR -> EIcons.Pen
    PointKind.GRAMMAR -> EIcons.Grid
    else -> EIcons.Cards
}

@Composable
private fun knowledgeTint(kind: String): Color {
    val colors = LocalTokens.current.colors
    return when (kind) {
        PointKind.CHAR -> colors.goldDark
        PointKind.GRAMMAR -> colors.blue
        else -> colors.brand
    }
}

@Composable
private fun knowledgeBackground(kind: String): Color {
    val colors = LocalTokens.current.colors
    return when (kind) {
        PointKind.CHAR -> colors.goldSoft
        PointKind.GRAMMAR -> colors.blueSoft
        else -> colors.brandSoft
    }
}

/** 掌握度圆环（原型 .ring）：44dp 外径、5dp 环宽，金色进度。 */
private val RingSize = 44.dp
private val RingStroke = 5.dp
