package com.echinese.feature.practice.studyroom

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.basic.StatusBadge
import com.echinese.core.designsystem.components.basic.StyleACoverCard
import com.echinese.core.designsystem.components.basic.StyleACoverTone
import com.echinese.core.designsystem.components.shelf.CoverTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Palette
import com.echinese.core.model.studyroom.ShelfKind

/**
 * 书房瓷白统一视觉卡片组（对齐 Figma v6 与学习 / 探索 / 我的三页）：
 * - 积累层（[AccumulatePorcelainGrid]）：2×2 瓷白资产卡（错题本 / 生词本 / 收藏 + 3 分钟微复习）；
 * - 训练层（[TrainingStyleAList]）：16:9 Style A 水粉封面卡（模考 / 题型专项 / 定级测试）；
 * - 资料层（[ReferenceSpineGrid]）：2×2 瓷白书脊卡（左侧 4dp 语义色书脊条 + 瓷白卡片）。
 */

@Composable
internal fun PorcelainShelfHeader(
    shelf: ShelfUi,
    onToggleShelf: (ShelfKind) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val moreLabel = when {
        !shelf.canExpand -> null
        shelf.expanded -> s["studyroom.shelf.collapse"]
        else -> s.format("studyroom.shelf.more", shelf.books.size)
    }
    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EText(
            text = s[shelfTitleKey(shelf.kind)],
            style = TextStyles.Title,
            color = t.colors.ink,
            maxLines = 1,
        )
        if (moreLabel != null) {
            EText(
                text = moreLabel,
                style = TextStyles.Micro,
                color = t.colors.brandInk,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(t.radii.xs))
                    .clickable(role = Role.Button) { onToggleShelf(shelf.kind) }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}

/** 积累层：2 列瓷白资产卡；当正好 3 本书时自动补齐「3 分钟微复习」形成平衡 2×2 网格。 */
@Composable
internal fun AccumulatePorcelainGrid(
    shelf: ShelfUi,
    onBook: (String) -> Unit,
    onMicroReview: () -> Unit,
) {
    val s = LocalStrings.current
    val lang = s.lang
    val t = LocalTokens.current
    val items = buildList<@Composable (Modifier) -> Unit> {
        shelf.visible.forEach { card ->
            add { mod ->
                val visual = accumulateVisual(card, t.colors)
                PorcelainAssetTile(
                    icon = visual.icon,
                    iconBg = visual.iconBg,
                    iconTint = visual.iconTint,
                    title = card.title[lang],
                    caption = card.caption.orEmpty(),
                    badge = if (card.bookmark) s["studyroom.badge.todo"] else null,
                    badgeTone = BadgeTone.Danger,
                    progress = card.progress,
                    progressColor = visual.accent,
                    onClick = { onBook(card.id) },
                    modifier = mod,
                )
            }
        }
        if (!shelf.expanded && shelf.visible.size == BOOKS_PER_SHELF) {
            add { mod ->
                PorcelainAssetTile(
                    icon = EIcons.Bolt,
                    iconBg = t.colors.goldSoft,
                    iconTint = t.colors.goldDark,
                    title = s["studyroom.quick.micro_title"],
                    caption = s["studyroom.quick.micro_sub"],
                    badge = s["studyroom.quick.micro_tag"],
                    badgeTone = BadgeTone.Gold,
                    progress = null,
                    progressColor = t.colors.goldDark,
                    onClick = onMicroReview,
                    modifier = mod,
                )
            }
        }
    }
    TwoColumnPorcelainGrid(items = items)
}

/** 训练层：与课程广场 / 探索页同源的 Style A 16:9 水粉封面横卡。 */
@Composable
internal fun TrainingStyleAList(
    shelf: ShelfUi,
    onBook: (String) -> Unit,
) {
    val s = LocalStrings.current
    val lang = s.lang
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        shelf.visible.forEach { card ->
            val style = trainingStyle(card, s)
            StyleACoverCard(
                coverTag = style.coverTag,
                title = card.title[lang],
                subtitle = card.caption.orEmpty().ifBlank { style.fallbackSub },
                onClick = { onBook(card.id) },
                coverTone = style.coverTone,
                statusLabel = style.statusLabel,
                statusTone = style.statusTone,
                actionLabel = s["studyroom.training.cta"],
            )
        }
    }
}

/** 资料层：2 列瓷白书脊卡（白底 elevated 卡片 + 左侧 4dp 语义色书脊条）。 */
@Composable
internal fun ReferenceSpineGrid(
    shelf: ShelfUi,
    onBook: (String) -> Unit,
) {
    val s = LocalStrings.current
    val lang = s.lang
    val t = LocalTokens.current
    val items = shelf.visible.map<BookCardUi, @Composable (Modifier) -> Unit> { card ->
        { mod ->
            val visual = referenceVisual(card, t.colors)
            ReferenceSpineCard(
                title = card.title[lang],
                caption = card.caption.orEmpty(),
                visual = visual,
                progress = card.progress,
                onClick = { onBook(card.id) },
                modifier = mod,
            )
        }
    }
    TwoColumnPorcelainGrid(items = items)
}

@Composable
private fun TwoColumnPorcelainGrid(items: List<@Composable (Modifier) -> Unit>) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row[0](Modifier.weight(1f))
                if (row.size > 1) {
                    row[1](Modifier.weight(1f))
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PorcelainAssetTile(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    caption: String,
    badge: String?,
    badgeTone: BadgeTone,
    progress: Float?,
    progressColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    ECard(
        modifier = modifier,
        onClick = onClick,
        raised = true,
        radius = t.radii.xl,
        padding = PaddingValues(12.dp),
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(t.radii.sm))
                        .background(iconBg),
                    contentAlignment = Alignment.Center,
                ) {
                    EIcon(icon, iconTint, size = 17.dp)
                }
                if (badge != null) {
                    StatusBadge(text = badge, tone = badgeTone)
                } else {
                    EIcon(EIcons.ChevR, t.colors.muted, size = 14.dp)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                EText(title, style = TextStyles.Title, color = t.colors.ink, maxLines = 1)
                if (caption.isNotBlank()) {
                    EText(caption, style = TextStyles.Micro, color = t.colors.muted, maxLines = 2)
                }
            }
            if (progress != null) {
                MiniBar(progress = progress, height = 5.dp, color = progressColor)
            }
        }
    }
}

@Composable
private fun ReferenceSpineCard(
    title: String,
    caption: String,
    visual: BookVisual,
    progress: Float?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    ECard(
        modifier = modifier,
        onClick = onClick,
        raised = true,
        radius = t.radii.xl,
        padding = PaddingValues(0.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        color = visual.accent,
                        size = Size(SpineStripWidth.toPx(), size.height),
                    )
                }
                .padding(start = 14.dp, top = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(t.radii.sm))
                        .background(visual.iconBg),
                    contentAlignment = Alignment.Center,
                ) {
                    EIcon(visual.icon, visual.iconTint, size = 16.dp)
                }
                EIcon(EIcons.ChevR, t.colors.muted, size = 14.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                EText(title, style = TextStyles.Title, color = t.colors.ink, maxLines = 1)
                if (caption.isNotBlank()) {
                    EText(caption, style = TextStyles.Micro, color = t.colors.muted, maxLines = 2)
                }
            }
            if (progress != null) {
                MiniBar(progress = progress, height = 4.dp, color = visual.accent)
            }
        }
    }
}

private data class BookVisual(
    val icon: ImageVector,
    val iconBg: Color,
    val iconTint: Color,
    val accent: Color,
)

private data class TrainingCardStyle(
    val coverTag: String,
    val statusLabel: String,
    val statusTone: BadgeTone,
    val coverTone: StyleACoverTone,
    val fallbackSub: String,
)

private fun accumulateVisual(card: BookCardUi, c: Palette): BookVisual = when (card.id) {
    MISTAKES_BOOK_ID -> BookVisual(EIcons.Flag, c.badBg, c.badDark, c.bad)
    WORDS_BOOK_ID -> BookVisual(EIcons.Cards, c.okBg, c.okDark, c.ok)
    FAVORITES_BOOK_ID -> BookVisual(EIcons.Star, c.brandSoft, c.brandInk, c.brand)
    else -> toneVisual(card.tone, EIcons.Book, c)
}

private fun referenceVisual(card: BookCardUi, c: Palette): BookVisual = when (card.id) {
    SYLLABUS_BOOK_ID -> BookVisual(EIcons.Book, c.okBg, c.okDark, c.ok)
    DICTIONARY_BOOK_ID -> BookVisual(EIcons.Search, c.goldSoft, c.goldDark, c.goldDark)
    PINYIN_BOOK_ID -> BookVisual(EIcons.ToneGrid, c.aiSoft, c.ai, c.ai)
    HANZI_BOOK_ID -> BookVisual(EIcons.Pen, c.brandSoft, c.brandInk, c.brand)
    else -> toneVisual(card.tone, EIcons.Book, c)
}

private fun toneVisual(tone: CoverTone, icon: ImageVector, c: Palette): BookVisual = when (tone) {
    CoverTone.Red -> BookVisual(icon, c.brandSoft, c.brandInk, c.brand)
    CoverTone.Green -> BookVisual(icon, c.okBg, c.okDark, c.ok)
    CoverTone.Ochre -> BookVisual(icon, c.goldSoft, c.goldDark, c.goldDark)
    CoverTone.Ink -> BookVisual(icon, c.aiSoft, c.ai, c.ai)
}

private fun trainingStyle(card: BookCardUi, s: Strings): TrainingCardStyle = when (card.id) {
    "papers" -> TrainingCardStyle(
        coverTag = s["studyroom.tag.mock"],
        statusLabel = s["studyroom.badge.exam"],
        statusTone = BadgeTone.Exam,
        coverTone = StyleACoverTone.Exam,
        fallbackSub = s["studyroom.training.sub_mock"],
    )

    "drills" -> TrainingCardStyle(
        coverTag = s["studyroom.tag.drill"],
        statusLabel = s["studyroom.badge.drill"],
        statusTone = BadgeTone.Brand,
        coverTone = StyleACoverTone.Brand,
        fallbackSub = s["studyroom.training.sub_drill"],
    )

    "placement" -> TrainingCardStyle(
        coverTag = s["studyroom.tag.level"],
        statusLabel = s["studyroom.badge.level"],
        statusTone = BadgeTone.Gold,
        coverTone = StyleACoverTone.Warm,
        fallbackSub = s["studyroom.training.sub_level"],
    )

    else -> TrainingCardStyle(
        coverTag = s["studyroom.tag.drill"],
        statusLabel = s["studyroom.badge.drill"],
        statusTone = BadgeTone.Brand,
        coverTone = when (card.tone) {
            CoverTone.Red -> StyleACoverTone.Brand
            CoverTone.Green -> StyleACoverTone.Ok
            CoverTone.Ochre -> StyleACoverTone.Warm
            CoverTone.Ink -> StyleACoverTone.Exam
        },
        fallbackSub = s["studyroom.training.sub_drill"],
    )
}

private val SpineStripWidth = 4.dp
