package com.echinese.feature.practice.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiScenario
import com.echinese.core.model.explore.ExploreItem

/**
 * 探索首页（docs/sop/19 第 06 节左图）：页头「探索」+ AI 老师大卡（开始对话）+
 * 三个小工具（AI 课文 / 情景对话 / 问一个问题）+ 内容流（推荐 / 视频 / 阅读 / 文化 / 考试）。
 *
 * 整页只读 [DiscoverUiState]，点击只回调：开始对话 / 问问题 / AI 课文 / 内容卡片由壳层导航，
 * 情景对话先打开底部面板（[ScenarioSheet]），选一条后再导航。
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
) {
    val t = LocalTokens.current
    Box(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            DiscoverTopBar(onSearch = onSearch)
            if (state.loaded) {
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(
                        start = t.spacing.page,
                        end = t.spacing.page,
                        top = t.spacing.xs,
                        bottom = t.spacing.xxl,
                    ),
                    verticalArrangement = Arrangement.spacedBy(t.spacing.md),
                ) {
                    item(key = "hero") { AiHeroCard(onStart = onFreeChat) }
                    item(key = "tools") {
                        ToolRow(onAiText = onAiText, onScenarios = onOpenScenarios, onAsk = onAsk, onDemo = onDemo)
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

/** 页头：原型 .top 的「探索」（22px 特粗宋体）+ 右上搜索（打开书房的词典书）。 */
@Composable
private fun DiscoverTopBar(onSearch: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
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
    }
}

/** AI 老师大卡：AI 蓝紫底、✦ 标记、一句说明与「开始对话」按钮（原型 .ai-hero）。 */
@Composable
private fun AiHeroCard(onStart: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.md,
        borderColor = t.colors.aiSoft,
        background = t.colors.aiSoft,
        padding = PaddingValues(t.spacing.lg),
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EIcon(EIcons.Spark, t.colors.ai, size = 14.dp)
                EText(
                    text = s["discover.ai.kicker"],
                    style = TextStyles.Micro,
                    color = t.colors.ai,
                    maxLines = 1,
                )
            }
            EText(
                text = s["discover.ai.title"],
                style = TextStyles.SerifTitle,
                color = t.colors.ink,
                maxLines = 3,
            )
            EText(
                text = s["discover.ai.sub"],
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 3,
            )
            ECard(
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xs),
                onClick = onStart,
                raised = true,
                radius = t.radii.md,
                borderColor = t.colors.ai,
                background = t.colors.ai,
                padding = PaddingValues(vertical = 11.dp),
            ) {
                EText(
                    text = s["discover.ai.start"],
                    modifier = Modifier.fillMaxWidth(),
                    style = TextStyles.Button,
                    color = t.colors.onBrand,
                    align = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 小工具：AI 课文 / 情景对话 / 问一个问题 + 视频 Demo，等高一排，图标 + 两行以内的名称（原型 .tools / .tool）。 */
@Composable
private fun ToolRow(onAiText: () -> Unit, onScenarios: () -> Unit, onAsk: () -> Unit, onDemo: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        ToolCard(Modifier.weight(1f), EIcons.Pen, s["discover.tool.text"], onAiText)
        ToolCard(Modifier.weight(1f), EIcons.Mic, s["discover.tool.scenario"], onScenarios)
        ToolCard(Modifier.weight(1f), EIcons.Spark, s["discover.tool.ask"], onAsk)
        ToolCard(Modifier.weight(1f), EIcons.Play, s["discover.demo.tool"], onDemo)
    }
}

@Composable
private fun ToolCard(modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val t = LocalTokens.current
    ECard(
        modifier = modifier.fillMaxHeight(),
        onClick = onClick,
        radius = t.radii.sm,
        padding = PaddingValues(horizontal = t.spacing.xs, vertical = t.spacing.md),
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            EIcon(icon, t.colors.ai, size = 20.dp)
            EText(
                text = label,
                style = TextStyles.Small,
                color = t.colors.ink,
                align = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

/** 内容流筛选：选中项墨色加粗、下方 2dp 琥珀金短线（原型 .feed-tabs .on）。 */
@Composable
private fun FeedFilterRow(selected: ExploreFilter, onFilter: (ExploreFilter) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    LazyRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.lg),
    ) {
        items(ExploreFilter.entries, key = { filter -> filter.name }) { filter ->
            val isSelected = filter == selected
            Column(
                Modifier
                    .clickable(role = Role.Button) { onFilter(filter) }
                    .padding(vertical = t.spacing.xs),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(
                    text = s[filter.labelKey],
                    style = TextStyles.Small.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                    color = if (isSelected) t.colors.ink else t.colors.muted,
                    maxLines = 1,
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(if (isSelected) t.colors.gold else t.colors.bg),
                )
            }
        }
    }
}

/** 内容卡片：封面色块（类型 + 分钟）+ 标题 + 作者 · HSK 级别（原型 .card）。 */
@Composable
private fun FeedCard(item: ExploreItem, level: Int, onItem: (String) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = s.lang
    val author = item.author[lang]
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = { onItem(item.id) },
        radius = t.radii.md,
        padding = PaddingValues(0.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(84.dp).background(exploreCoverColor(item.kind, t.colors))) {
                EText(
                    text = exploreCoverLabel(item, s),
                    modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 8.dp),
                    style = TextStyles.Micro,
                    color = t.colors.onCover,
                    maxLines = 1,
                )
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = t.spacing.md, vertical = t.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(
                    text = item.title[lang],
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 3,
                )
                EText(
                    text = if (author.isBlank()) {
                        s.format("discover.level", level)
                    } else {
                        s.format("discover.card.meta", author, level)
                    },
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FeedEmpty() {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(Modifier.fillMaxWidth().padding(t.spacing.xxl), contentAlignment = Alignment.Center) {
        EText(text = s["discover.feed.empty"], style = TextStyles.Body, color = t.colors.muted, align = TextAlign.Center)
    }
}

/** 情景对话面板：标题 + 说明 + 每条情景的标题 / 角色 / 目标数；点一条交给壳层打开对话页。 */
@Composable
private fun ScenarioSheet(state: DiscoverUiState, onClose: () -> Unit, onScenario: (AiScenario) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    BottomSheet(onDismiss = onClose) {
        EText(text = s["discover.scenario.title"], style = TextStyles.H2, color = t.colors.ink, maxLines = 1)
        EText(
            text = s["discover.scenario.sub"],
            modifier = Modifier.padding(top = t.spacing.xs, bottom = t.spacing.md),
            style = TextStyles.Small,
            color = t.colors.muted,
            maxLines = 2,
        )
        when {
            !state.scenariosLoaded -> Unit
            state.scenarios.isEmpty() -> EText(
                text = s["discover.scenario.empty"],
                modifier = Modifier.fillMaxWidth().padding(t.spacing.xl),
                style = TextStyles.Body,
                color = t.colors.muted,
                align = TextAlign.Center,
            )
            else -> {
                // 按 6 大类分组（sop/21 第 03 节）：主目的 work / daily 时对应大类置顶。
                val groups = remember(state.scenarios, state.purpose) {
                    scenarioGroups(state.scenarios, state.purpose)
                }
                groups.forEach { group ->
                    EText(
                        text = s["discover.scenario.group.${group.category}"],
                        modifier = Modifier.fillMaxWidth().padding(top = t.spacing.sm, bottom = t.spacing.xs),
                        style = TextStyles.Label,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                    group.scenarios.forEach { scenario ->
                        ScenarioRow(scenario = scenario, onScenario = onScenario)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScenarioRow(scenario: AiScenario, onScenario: (AiScenario) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = s.lang
    ECard(
        modifier = Modifier.fillMaxWidth().padding(bottom = t.spacing.sm),
        onClick = { onScenario(scenario) },
        radius = t.radii.md,
        padding = PaddingValues(t.spacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                EText(
                    text = scenario.title[lang],
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 2,
                )
                // 角色和目标数同一行：6 个分组的列表在手机上一屏能多看到一组。
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                    EText(
                        text = s.format("discover.scenario.roles", scenario.aiRole[lang], scenario.userRole[lang]),
                        modifier = Modifier.weight(1f),
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                    EText(
                        text = s.format("discover.scenario.goal_count", scenario.goals.size),
                        style = TextStyles.Micro,
                        color = t.colors.ai,
                        maxLines = 1,
                    )
                }
            }
            EIcon(EIcons.ChevR, t.colors.muted, size = 18.dp)
        }
    }
}
