package com.echinese.feature.practice.discover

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.CoverHeroCard
import com.echinese.core.designsystem.components.basic.CoverHeroTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.StyleACoverCard
import com.echinese.core.designsystem.components.basic.StyleACoverTone
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiScenario
import com.echinese.core.model.explore.ExploreItem
import com.echinese.core.model.explore.ExploreKind

/**
 * 探索首页（Figma v6 AI 工作室 + 杂志内容流重构版）：
 * 页头「探索」（搜索词典 + 通知铃铛）+ Style A 方案 1 AI 老师 Hero 卡 +
 * 2×2 AI 与视频工具方阵 + 胶囊频道筛选 + Style A 封面杂志内容流。
 */
@Composable
internal fun DiscoverScreen(
    state: DiscoverUiState,
    onFilter: (ExploreFilter) -> Unit,
    onOpenScenarios: () -> Unit,
    onCloseScenarios: () -> Unit,
    onScenario: (AiScenario) -> Unit,
    onFreeChat: () -> Unit,
    onAsk: () -> Unit,
    onAiText: () -> Unit,
    onItem: (String) -> Unit,
    onSearch: () -> Unit = {},
    onDemo: () -> Unit = {},
    onNotifications: () -> Unit = {},
) {
    val t = LocalTokens.current
    Box(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            DiscoverTopBar(onSearch = onSearch, onNotifications = onNotifications)
            if (state.loaded) {
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = t.spacing.page,
                        end = t.spacing.page,
                        top = t.spacing.xs,
                        bottom = t.spacing.xxl,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "hero") { AiHeroCard(onStart = onFreeChat) }
                    item(key = "tools") {
                        ToolGrid(
                            onAiText = onAiText,
                            onScenarios = onOpenScenarios,
                            onAsk = onAsk,
                            onDemo = onDemo,
                        )
                    }
                    item(key = "filters") { FeedFilterRow(selected = state.filter, onFilter = onFilter) }
                    if (state.items.isEmpty()) {
                        item(key = "empty") { FeedEmpty() }
                    } else {
                        items(state.items, key = { item -> item.id }) { item ->
                            FeedCard(item = item, level = state.level, onItem = onItem)
                        }
                    }
                }
            }
        }
        if (state.scenariosVisible) {
            ScenarioSheet(state = state, onClose = onCloseScenarios, onScenario = onScenario)
        }
    }
}

/** 页头：「探索」特粗宋体 + 右上搜索词典与通知铃铛。 */
@Composable
private fun DiscoverTopBar(onSearch: () -> Unit, onNotifications: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        EText(
            text = s["discover.title"],
            modifier = Modifier.weight(1f),
            style = TextStyles.SerifDisplay.copy(fontSize = 22.sp, lineHeight = 28.sp),
            color = t.colors.ink,
            maxLines = 1,
        )
        IconButton(
            icon = EIcons.Search,
            contentDescription = s["ds.search"],
            onClick = onSearch,
        )
        IconButton(
            icon = EIcons.Bell,
            contentDescription = s["discover.notif"],
            onClick = onNotifications,
        )
    }
}

/** AI 老师大卡：采用 Figma v6 方案 1 靛紫水粉封面卡，一键开启沉浸中文对话。 */
@Composable
private fun AiHeroCard(onStart: () -> Unit) {
    val s = LocalStrings.current
    CoverHeroCard(
        badge = s["discover.ai.kicker"],
        title = s["discover.ai.title"],
        subtitle = s["discover.ai.sub"],
        actionLabel = s["discover.ai.start"],
        onAction = onStart,
        tone = CoverHeroTone.Ai,
    )
}

/** 2×2 AI 与视频工具方阵：比旧版四列窄条更舒展，兼顾印尼语单行可读与首屏内容流露出。 */
@Composable
private fun ToolGrid(
    onAiText: () -> Unit,
    onScenarios: () -> Unit,
    onAsk: () -> Unit,
    onDemo: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToolTile(
                icon = EIcons.Pen,
                iconBg = t.colors.brandSoft,
                iconTint = t.colors.brandInk,
                title = s["discover.tool.text"],
                subtitle = s["discover.tool.text_sub"],
                onClick = onAiText,
                modifier = Modifier.weight(1f),
            )
            ToolTile(
                icon = EIcons.Mic,
                iconBg = t.colors.aiSoft,
                iconTint = t.colors.ai,
                title = s["discover.tool.scenario"],
                subtitle = s["discover.tool.scenario_sub"],
                onClick = onScenarios,
                modifier = Modifier.weight(1f),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToolTile(
                icon = EIcons.Spark,
                iconBg = t.colors.goldSoft,
                iconTint = t.colors.goldDark,
                title = s["discover.tool.ask"],
                subtitle = s["discover.tool.ask_sub"],
                onClick = onAsk,
                modifier = Modifier.weight(1f),
            )
            ToolTile(
                icon = EIcons.Play,
                iconBg = t.colors.okBg,
                iconTint = t.colors.okDark,
                title = s["discover.demo.tool"],
                subtitle = s["discover.demo.sub"],
                onClick = onDemo,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ToolTile(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    ECard(
        modifier = modifier,
        onClick = onClick,
        raised = true,
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(t.radii.sm))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(icon, iconTint, size = 16.dp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                EText(
                    text = title,
                    style = TextStyles.Small.copy(fontWeight = FontWeight.Bold),
                    color = t.colors.ink,
                    maxLines = 1,
                )
                EText(subtitle, style = TextStyles.Micro, color = t.colors.muted, maxLines = 1)
            }
        }
    }
}

/** 内容流频道筛选：统一使用 Figma v6 胶囊 Chip。 */
@Composable
private fun FeedFilterRow(selected: ExploreFilter, onFilter: (ExploreFilter) -> Unit) {
    val s = LocalStrings.current
    LazyRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(ExploreFilter.entries, key = { filter -> filter.name }) { filter ->
            Chip(
                text = s[filter.labelKey],
                tone = if (filter == selected) ChipTone.Brand else ChipTone.Grey,
                onClick = { onFilter(filter) },
            )
        }
    }
}

/** 内容流卡片：统一采用 Figma v6 Style A 左侧水粉封面 + 语义徽标 + 标题与作者级别。 */
@Composable
private fun FeedCard(item: ExploreItem, level: Int, onItem: (String) -> Unit) {
    val s = LocalStrings.current
    val lang = s.lang
    val author = item.author[lang]
    val (coverTone, badgeTone) = when (item.kind) {
        ExploreKind.Video -> StyleACoverTone.Exam to BadgeTone.Ai
        ExploreKind.Reading -> StyleACoverTone.Ok to BadgeTone.Ok
        ExploreKind.Culture -> StyleACoverTone.Warm to BadgeTone.Gold
        ExploreKind.ExamNews -> StyleACoverTone.Brand to BadgeTone.Exam
    }
    val coverTag = if (item.minutes > 0) {
        s.format("discover.minutes", item.minutes)
    } else {
        s[exploreKindLabelKey(item.kind)]
    }
    val subtitle = if (author.isBlank()) {
        s.format("discover.level", level)
    } else {
        s.format("discover.card.meta", author, level)
    }
    StyleACoverCard(
        coverTag = coverTag,
        title = item.title[lang],
        subtitle = subtitle,
        coverTone = coverTone,
        statusLabel = s[exploreKindLabelKey(item.kind)],
        statusTone = badgeTone,
        onClick = { onItem(item.id) },
    )
}

@Composable
private fun FeedEmpty() {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(Modifier.fillMaxWidth().padding(t.spacing.xxl), contentAlignment = Alignment.Center) {
        EText(text = s["discover.feed.empty"], style = TextStyles.Body, color = t.colors.muted, align = TextAlign.Center)
    }
}
