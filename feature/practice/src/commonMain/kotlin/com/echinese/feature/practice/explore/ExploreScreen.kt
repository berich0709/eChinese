package com.echinese.feature.practice.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.feature.practice.explore.pinyin.PinyinChartPage

/**
 * 探索页：页头（级别 ⇄ + 本级掌握进度）+ 三个子页切换 + 当前子页内容。
 *
 * 整页只读 [ExploreUiState]，点击只回调；词 / 字详情通过 [onPoint] 交给壳层导航。
 * 拼音是子页（[PinyinChartPage]），不是独立路由。
 */
@Composable
internal fun ExploreScreen(
    state: ExploreUiState,
    audio: AudioPlayer,
    onLevel: (Int) -> Unit,
    onPage: (ExplorePage) -> Unit,
    onTopic: (String) -> Unit,
    onBackToGroups: () -> Unit,
    onPoint: (String) -> Unit,
    onGoal: () -> Unit,
) {
    val t = LocalTokens.current
    Box(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        when {
            !state.loaded -> Unit
            state.goalMissing -> ExploreGoalGuide(Modifier.align(Alignment.Center), onGoal)
            else -> Column(Modifier.fillMaxSize()) {
                ExploreHeader(state = state, onLevel = onLevel, onPage = onPage)
                // 词列表里系统返回键回到主题组，而不是直接退出 App。
                val selectedGroup = state.selectedGroup
                InterceptBack(enabled = selectedGroup != null, onBack = onBackToGroups)
                when (state.page) {
                    ExplorePage.Words -> if (selectedGroup == null) {
                        WordGroupList(
                            groups = state.wordGroups,
                            onGroup = onTopic,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                    } else {
                        WordList(
                            group = selectedGroup,
                            onBack = onBackToGroups,
                            onPoint = onPoint,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                    }

                    ExplorePage.Pinyin -> PinyinChartPage(
                        audio = audio,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )

                    ExplorePage.Hanzi -> HanziGrid(
                        chars = state.chars,
                        onPoint = onPoint,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** 页头：标题、级别切换（⇄）、三个子页、当前子页的掌握进度。 */
@Composable
private fun ExploreHeader(state: ExploreUiState, onLevel: (Int) -> Unit, onPage: (ExplorePage) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page)) {
        Row(
            Modifier.fillMaxWidth().padding(top = t.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            EText(
                text = s["explore.title"],
                modifier = Modifier.weight(1f),
                style = TextStyles.PageTitle,
                color = t.colors.ink,
                maxLines = 1,
            )
            // ⇄ 用 EIcons.Sync（环形箭头）：图标集没有专门的交换图标，语义最接近。
            Chip(
                text = s.format("explore.level", state.level),
                tone = ChipTone.Prem,
                icon = EIcons.Sync,
                onClick = { onLevel(nextExploreLevel(state.levels, state.level)) },
            )
        }
        ExplorePageSwitch(
            selected = state.page,
            onPage = onPage,
            modifier = Modifier.fillMaxWidth().padding(top = t.spacing.md),
        )
        val progress = state.progress
        if (progress.total > 0) {
            Row(
                Modifier.fillMaxWidth().padding(top = t.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EText(
                    text = s.format("explore.progress", progress.mastered, progress.total),
                    modifier = Modifier.weight(1f),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 1,
                )
                EText(
                    text = s.format("explore.percent", progress.percent),
                    style = TextStyles.Micro,
                    color = t.colors.brandInk,
                    maxLines = 1,
                )
            }
            MiniBar(
                progress = progress.fraction,
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xs),
                color = t.colors.gold,
            )
        }
    }
}

/** 三个子页的分段切换（原型 .seg）：浅轨道 + 选中项的白色胶囊。 */
@Composable
private fun ExplorePageSwitch(selected: ExplorePage, onPage: (ExplorePage) -> Unit, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        modifier
            .clip(RoundedCornerShape(t.radii.md))
            .background(t.colors.line)
            .padding(t.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        ExplorePage.entries.forEach { page ->
            val on = page == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(t.radii.sm))
                    .background(if (on) t.colors.card else t.colors.line)
                    .clickable(role = Role.Tab) { onPage(page) }
                    .padding(vertical = t.spacing.sm),
                contentAlignment = Alignment.Center,
            ) {
                EText(
                    text = s["explore.page.${page.key}"],
                    style = TextStyles.Label,
                    color = if (on) t.colors.ink else t.colors.muted,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 空态：一句话居中（这一级还没有词 / 字）。 */
@Composable
internal fun ExploreEmpty(text: String, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Box(modifier.fillMaxWidth().padding(t.spacing.xxl), contentAlignment = Alignment.Center) {
        EText(
            text = text,
            style = TextStyles.Body,
            color = t.colors.muted,
            align = TextAlign.Center,
        )
    }
}

/** 没有目标：一张引导卡去设定目标（目标级别决定默认展示哪一级）。 */
@Composable
private fun ExploreGoalGuide(modifier: Modifier, onGoal: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = modifier.fillMaxWidth().padding(horizontal = t.spacing.page),
        onClick = onGoal,
        radius = t.radii.card,
        padding = PaddingValues(t.spacing.xxl),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(GuideIconSize).clip(CircleShape).background(t.colors.brandSoft),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(EIcons.Target, t.colors.brand, size = GuideIconSize / 2)
            }
            EText(
                text = s["explore.no_goal.title"],
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.lg),
                style = TextStyles.H1,
                color = t.colors.ink,
                align = TextAlign.Center,
            )
            EText(
                text = s["explore.no_goal.sub"],
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.sm),
                style = TextStyles.Body,
                color = t.colors.muted,
                align = TextAlign.Center,
            )
            PrimaryButton(
                text = s["explore.no_goal.action"],
                onClick = onGoal,
                modifier = Modifier.padding(top = t.spacing.xl),
            )
        }
    }
}

/** 引导卡图标外圈直径。 */
private val GuideIconSize = 72.dp
