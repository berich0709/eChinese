package com.echinese.feature.ai

import com.echinese.feature.ai.scenario.ScenarioRecommendedBadge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.SectionTitle
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.ai.AiQuota
import com.echinese.core.model.ai.AiScenario

/**
 * AI 老师 Tab（原型无单独页面，参考学习 / 我的 Tab 的卡片节奏）：
 * 林老师问候卡、自由问答入口、4 个快捷问题、情景对话横向卡片、最近对话。
 * 整页一个 LazyColumn，情景对话是其中的 LazyRow；只读 [AiTabUiState]。
 */
@Composable
internal fun AiTabScreen(
    state: AiTabUiState,
    /** 学完对应单元后推荐的情景（显示「推荐」角标）。 */
    recommended: Set<String> = emptySet(),
    onOpenChat: (threadId: String, scenarioId: String?) -> Unit,
    onQuickAsk: (String) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = s.lang
    val canAsk = state.canAsk

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding(),
        contentPadding = PaddingValues(bottom = t.spacing.xxl),
    ) {
        item(key = "ai-greeting") {
            Column(Modifier.padding(horizontal = t.spacing.page).padding(top = t.spacing.xs)) {
                if (!state.online) AiNoticeBar(s["ai.offline"], EIcons.Wifi)
                if (state.quota.exhausted) AiNoticeBar(s["ai.chat.quota"], EIcons.Key)
                GreetingCard(state.quota)
            }
        }
        item(key = "ai-input") {
            Column(Modifier.padding(horizontal = t.spacing.page).padding(top = t.spacing.md)) {
                InputEntry(canAsk = canAsk, onClick = { onOpenChat(FREE_THREAD, null) })
            }
        }
        item(key = "ai-quick") {
            QuickQuestions(canAsk = canAsk, onQuickAsk = onQuickAsk)
        }
        if (state.scenarios.isNotEmpty()) {
            item(key = "ai-scenarios-title") {
                Box(Modifier.padding(horizontal = t.spacing.page)) {
                    SectionTitle(s["ai.section.scenarios"])
                }
            }
            item(key = "ai-scenarios") {
                ScenarioRow(
                    scenarios = state.scenarios,
                    recommended = recommended,
                    lang = lang,
                    onOpen = { scenario -> onOpenChat(scenarioThread(scenario.id), scenario.id) },
                )
            }
        }
        item(key = "ai-recent-title") {
            Box(Modifier.padding(horizontal = t.spacing.page)) {
                SectionTitle(s["ai.section.recent"])
            }
        }
        if (state.recent.isEmpty()) {
            item(key = "ai-recent-empty") {
                RecentEmpty()
            }
        } else {
            itemsIndexed(state.recent, key = { _, chat -> "recent-${chat.threadId}" }) { _, chat ->
                RecentRow(
                    chat = chat,
                    lang = lang,
                    onClick = { onOpenChat(chat.threadId, chat.scenarioId) },
                )
            }
        }
    }
}

/** 问候卡：头像 + 按界面语言的问候 + 一句引导；有 AI 次数上限时显示剩余次数。 */
@Composable
private fun GreetingCard(quota: AiQuota) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        background = t.colors.brandSoft,
        borderColor = t.colors.brandSoft,
        radius = t.radii.card,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
    ) {
        Column {
            Row(
                horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TeacherAvatar(54.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                    EText(s["ai.greeting"], style = TextStyles.Title, color = t.colors.ink)
                    EText(s["ai.greeting.sub"], style = TextStyles.Small, color = t.colors.muted)
                }
            }
            quota.limit?.let { limit ->
                Chip(
                    text = s.format("ai.quota_left", (limit - quota.used).coerceAtLeast(0)),
                    modifier = Modifier.padding(top = t.spacing.md),
                    tone = if (quota.exhausted) ChipTone.Grey else ChipTone.Prem,
                )
            }
        }
    }
}

/** 大输入框入口：不是真的输入，点击进入自由问答对话页（页面里自动聚焦输入框）。 */
@Composable
private fun InputEntry(canAsk: Boolean, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth().alpha(if (canAsk) 1f else DISABLED_ALPHA),
        onClick = if (canAsk) onClick else null,
        raised = true,
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EIcon(EIcons.Spark, t.colors.brand, size = 22.dp)
            EText(
                text = s["ai.input"],
                modifier = Modifier.weight(1f),
                style = TextStyles.Body,
                color = t.colors.muted,
                maxLines = 1,
            )
            EIcon(EIcons.ChevR, t.colors.muted, size = 20.dp)
        }
    }
}

/** 4 个快捷问题：点击直接把问题发给林老师（先写进线程，对话页自动开始流式回复）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickQuestions(canAsk: Boolean, onQuickAsk: (String) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val questions = listOf(
        s["ai.quick.meaning"],
        s["ai.quick.sentence"],
        s["ai.quick.correction"],
        s["ai.quick.exam"],
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = t.spacing.page).padding(top = t.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        questions.forEach { question ->
            ECard(
                modifier = Modifier.alpha(if (canAsk) 1f else DISABLED_ALPHA),
                onClick = if (canAsk) ({ onQuickAsk(question) }) else null,
                background = t.colors.brandSoft,
                borderColor = t.colors.brandSoft,
                radius = t.radii.pill,
                padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.sm),
            ) {
                EText(question, style = TextStyles.Small, color = t.colors.brandInk)
            }
        }
    }
}

/** 「情景对话」横向卡片：标题、双方角色、目标数量、HSK 等级。 */
@Composable
private fun ScenarioRow(
    scenarios: List<AiScenario>,
    recommended: Set<String>,
    lang: LangCode,
    onOpen: (AiScenario) -> Unit,
) {
    val t = LocalTokens.current
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = t.spacing.page),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        items(scenarios, key = { it.id }) { scenario ->
            ScenarioCard(scenario = scenario, recommended = scenario.id in recommended, lang = lang, onClick = { onOpen(scenario) })
        }
    }
}

@Composable
private fun ScenarioCard(scenario: AiScenario, recommended: Boolean, lang: LangCode, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.width(SCENARIO_CARD_WIDTH),
        onClick = onClick,
        raised = true,
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            if (recommended) ScenarioRecommendedBadge()
            Row(
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TeacherAvatar(32.dp)
                EText(
                    text = scenario.title[lang],
                    modifier = Modifier.weight(1f),
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                scenario.hskLevel?.takeIf { it.isNotBlank() }?.let { level ->
                    Chip(level, tone = ChipTone.Brand)
                }
            }
            EText(
                text = s.format(
                    "ai.scenario.roles",
                    scenario.userRole[lang],
                    s["ai.teacher.name"],
                    scenario.aiRole[lang],
                ),
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 2,
            )
            EText(
                text = s.format("ai.scenario.goals", scenario.goals.size),
                style = TextStyles.Label,
                color = t.colors.brandInk,
                maxLines = 1,
            )
        }
    }
}

/** 最近对话的一行：标题（情景标题或「自由问答」）、最后一句预览、条数。 */
@Composable
private fun RecentRow(chat: RecentChat, lang: LangCode, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val title = chat.scenarioTitle?.get(lang)?.takeIf { it.isNotBlank() } ?: s["ai.recent.free"]
    ECard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = t.spacing.page).padding(bottom = t.spacing.sm),
        onClick = onClick,
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(t.colors.brandSoft),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(EIcons.Spark, t.colors.brandInk, size = 18.dp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                EText(title, style = TextStyles.Title, color = t.colors.ink, maxLines = 1)
                EText(visibleReplyText(chat.preview), style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                EText(
                    text = s.format("ai.recent.messages", chat.messageCount),
                    style = TextStyles.Micro,
                    color = t.colors.muted,
                    maxLines = 1,
                )
                EIcon(EIcons.ChevR, t.colors.muted, size = 18.dp)
            }
        }
    }
}

/** 没有最近对话时的空态卡。 */
@Composable
private fun RecentEmpty() {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = t.spacing.page),
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EIcon(EIcons.Clock, t.colors.muted, size = 20.dp)
            EText(
                text = s["ai.recent.empty"],
                modifier = Modifier.weight(1f),
                style = TextStyles.Small,
                color = t.colors.muted,
            )
        }
    }
}

private val SCENARIO_CARD_WIDTH = 248.dp
private const val DISABLED_ALPHA = 0.55f
