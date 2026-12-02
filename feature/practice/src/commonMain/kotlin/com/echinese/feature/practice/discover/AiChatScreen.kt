package com.echinese.feature.practice.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.data.api.NoLookup
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.AiSlot
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Tokens
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiSlots
import com.echinese.core.model.ai.AiScenario
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * AI 对话页（docs/sop/19 第 06 节右图）：顶栏（返回 + 情景名 + HSK）+ 情景角色与目标清单 +
 * 消息气泡（AI 蓝紫底 / 我墨绿浅底，用户句子下显示纠正或「很地道」）+ 底部输入框。
 *
 * 整页只读 [AiChatUiState]；发送与输入变化交给 [AiChatEntry] 的 Model。失败时显示对应提示，不渲染假回复。
 */
@Composable
internal fun AiChatScreen(
    state: AiChatUiState,
    onBack: () -> Unit,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    dictionary: DictionaryRepository = NoLookup,
    onFavorite: suspend (String) -> Unit = {},
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val listState = rememberLazyListState()
    val scenario = state.scenario
    val lookup = rememberLongPressLookup(dictionary, onFavorite)
    // 结束：用户点「结束」，或情景目标全部完成；结束后底部出 AI 小结，输入框收起。
    var userEnded by remember { mutableStateOf(false) }
    val allGoalsDone = scenario != null && scenario.goals.isNotEmpty() && state.completedGoals.size >= scenario.goals.size
    val ended = userEnded || allGoalsDone
    val summaryPayload = remember(scenario?.id, state.completedGoals, state.messages.size, s.lang) {
        buildJsonObject {
            if (scenario != null) {
                put("scenarioId", scenario.id)
                put("title", scenario.title[s.lang])
                put("goals", scenario.goals.size)
                put("done", state.completedGoals.size)
            }
            put("turns", state.messages.count { it.fromUser })
        }
    }
    // 新消息 / 开始接收回复 / 结束小结出现时滚到底部：低端机不做滚动动画。
    LaunchedEffect(state.messages.size, state.sending, state.failure, ended) {
        if (listState.layoutInfo.totalItemsCount > 0) {
            listState.scrollToItem(listState.layoutInfo.totalItemsCount - 1)
        }
    }
    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding()
            .imePadding(),
    ) {
        ChatTopBar(
            state = state,
            onBack = onBack,
            showEnd = scenario != null && !ended,
            onEnd = { userEnded = true },
        )
        if (!state.loaded) return@Column
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(
                start = t.spacing.page,
                end = t.spacing.page,
                top = t.spacing.xs,
                bottom = t.spacing.md,
            ),
            verticalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            state.scenario?.let { scenario ->
                item(key = "scenario") { ScenarioBrief(scenario = scenario, doneGoals = state.completedGoals) }
            }
            if (state.missingScenario) {
                item(key = "missing") { NoticeCard(text = s["discover.chat.missing_scenario"]) }
            }
            if (state.messages.isEmpty() && !state.sending && state.streamingText == null && !state.missingScenario) {
                item(key = "empty") { ChatEmpty() }
            }
            itemsIndexed(
                items = state.messages,
                key = { index, item -> "${item.message.id}@$index" },
            ) { _, item -> MessageBubble(item = item, lookup = lookup) }
            state.streamingText?.let { text ->
                item(key = "streaming") {
                    AiBubble(text = text.ifBlank { s["discover.chat.thinking"] }, lookup = lookup)
                }
            }
            state.failure?.let { failure ->
                item(key = "failure") { FailureCard(failure = failure) }
            }
        }
        if (ended && scenario != null) {
            // 对话结束小结（sop/19 第 08 节 session.complete）：插槽的开关、生成、失败都由宿主决定。
            Box(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
            ) {
                AiSlot(
                    slot = AiSlots.SESSION_COMPLETE,
                    payload = summaryPayload,
                    title = s["discover.chat.summary_title"],
                )
            }
        }
        if (!ended) ChatInputBar(state = state, onDraftChange = onDraftChange, onSend = onSend)
    }
    LongPressLookupPanel(lookup)
    }
}

/** 顶栏：返回箭头 + 标题（情景名 / AI 老师 / 问一个问题）+ HSK 标签。 */
@Composable
private fun ChatTopBar(
    state: AiChatUiState,
    onBack: () -> Unit,
    showEnd: Boolean,
    onEnd: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val title = state.scenario?.title?.get(s.lang)
        ?: s[if (state.ask) "discover.chat.ask_title" else "discover.chat.title"]
    val level = state.scenario?.hskLevel ?: state.level?.let { s.format("discover.level", it) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        IconButton(icon = EIcons.ChevL, contentDescription = s["discover.chat.back"], onClick = onBack)
        EText(
            text = title,
            modifier = Modifier.weight(1f),
            style = TextStyles.H2,
            color = t.colors.ink,
            maxLines = 1,
        )
        if (showEnd) SmallButton(text = s["discover.chat.end"], onClick = onEnd)
        level?.let { label -> Chip(text = label, tone = ChipTone.Grey) }
    }
}

/** 情景对话顶部：AI 扮谁、我扮谁 + 目标清单（完成的打勾）。 */
@Composable
private fun ScenarioBrief(scenario: AiScenario, doneGoals: Set<Int>) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = s.lang
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.md,
        borderColor = t.colors.aiSoft,
        background = t.colors.aiSoft,
        padding = PaddingValues(t.spacing.md),
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            EText(
                text = s.format("discover.scenario.roles", scenario.aiRole[lang], scenario.userRole[lang]),
                style = TextStyles.Small,
                color = t.colors.ink,
                maxLines = 2,
            )
            if (scenario.goals.isNotEmpty()) {
                EText(
                    text = s["discover.chat.goals"],
                    modifier = Modifier.padding(top = t.spacing.xs),
                    style = TextStyles.Micro,
                    color = t.colors.ai,
                    maxLines = 1,
                )
                scenario.goals.forEachIndexed { index, goal ->
                    GoalRow(text = goal[lang], done = index + 1 in doneGoals)
                }
            }
        }
    }
}

@Composable
private fun GoalRow(text: String, done: Boolean) {
    val t = LocalTokens.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        if (done) {
            EIcon(EIcons.Check, t.colors.ok, size = 14.dp)
        } else {
            Box(Modifier.size(14.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(t.colors.line))
            }
        }
        EText(
            text = text,
            modifier = Modifier.weight(1f),
            style = TextStyles.Small,
            color = if (done) t.colors.muted else t.colors.ink,
            maxLines = 2,
        )
    }
}

/** 底部输入框：单行输入 + 「发送」小按钮；发送中禁用输入（由状态控制）。 */
@Composable
private fun ChatInputBar(state: AiChatUiState, onDraftChange: (String) -> Unit, onSend: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxWidth().background(t.colors.card)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(t.colors.line))
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            ETextField(
                value = state.draft,
                onValueChange = onDraftChange,
                placeholder = s["discover.chat.placeholder"],
                modifier = Modifier.weight(1f),
                enabled = !state.sending,
            )
            SmallButton(text = s["discover.chat.send"], onClick = onSend, primary = true)
        }
    }
}
