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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Tokens
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiScenario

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
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val listState = rememberLazyListState()
    // 新消息 / 开始接收回复时滚到底部：低端机不做滚动动画。
    LaunchedEffect(state.messages.size, state.sending, state.failure) {
        if (listState.layoutInfo.totalItemsCount > 0) {
            listState.scrollToItem(listState.layoutInfo.totalItemsCount - 1)
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding()
            .imePadding(),
    ) {
        ChatTopBar(state = state, onBack = onBack)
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
            ) { _, item -> MessageBubble(item = item) }
            state.streamingText?.let { text ->
                item(key = "streaming") {
                    AiBubble(text = text.ifBlank { s["discover.chat.thinking"] })
                }
            }
            state.failure?.let { failure ->
                item(key = "failure") { FailureCard(failure = failure) }
            }
        }
        ChatInputBar(state = state, onDraftChange = onDraftChange, onSend = onSend)
    }
}

/** 顶栏：返回箭头 + 标题（情景名 / AI 老师 / 问一个问题）+ HSK 标签。 */
@Composable
private fun ChatTopBar(state: AiChatUiState, onBack: () -> Unit) {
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

/** 一条消息：AI 靠左蓝紫底，我靠右墨绿浅底；我的句子下面挂纠正 / 绿色「很地道」。 */
@Composable
private fun MessageBubble(item: AiChatMessageUi) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (item.fromUser) Arrangement.End else Arrangement.Start,
    ) {
        if (!item.fromUser) {
            AiBubble(message = item)
        } else {
            UserBubble(item = item)
        }
    }
}

@Composable
private fun AiBubble(message: AiChatMessageUi) {
    AiBubble(text = message.message.text)
}

@Composable
private fun AiBubble(text: String) {
    val t = LocalTokens.current
    Column(
        Modifier
            .fillMaxWidth(BUBBLE_WIDTH_FRACTION)
            .clip(bubbleShape(fromUser = false, tokens = t))
            .background(t.colors.aiSoft)
            .padding(horizontal = 11.dp, vertical = 8.dp),
    ) {
        EText(text = text, style = TextStyles.SerifSmall, color = t.colors.ink, maxLines = 12)
    }
}

@Composable
private fun UserBubble(item: AiChatMessageUi) {
    val t = LocalTokens.current
    Column(
        Modifier
            .fillMaxWidth(BUBBLE_WIDTH_FRACTION)
            .clip(bubbleShape(fromUser = true, tokens = t))
            .background(t.colors.brandSoft)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        EText(text = item.message.text, style = TextStyles.Body, color = t.colors.ink, maxLines = 12)
        if (item.correction != null) {
            CorrectionNote(item.correction.corrected, item.correction.note)
        } else if (item.checked) {
            BubbleDivider()
            EText(text = LocalStrings.current["discover.chat.good"], style = TextStyles.Small, color = t.colors.ok, maxLines = 1)
        }
    }
}

/** 纠正：朱红「✎ 改：…」+ 一句说明（说明来自 AiCorrection.note，是内容）。 */
@Composable
private fun CorrectionNote(corrected: String, note: String?) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    BubbleDivider()
    EText(
        text = s.format("discover.chat.correction", corrected),
        style = TextStyles.Small,
        color = t.colors.bad,
        maxLines = 3,
    )
    if (!note.isNullOrBlank()) {
        EText(text = note, style = TextStyles.Micro, color = t.colors.muted, maxLines = 3)
    }
}

@Composable
private fun BubbleDivider() {
    val t = LocalTokens.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .drawBehind {
                drawLine(
                    color = t.colors.line,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                )
            },
    )
}

/** 失败提示：离线 / 次数用完 / 服务不可用，三句话分别来自文案表。 */
@Composable
private fun FailureCard(failure: AiFailure) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.md,
        borderColor = t.colors.bad,
        background = t.colors.badBg,
        padding = PaddingValues(t.spacing.md),
    ) {
        EText(
            text = s[failureKey(failure)],
            style = TextStyles.Body,
            color = t.colors.bad,
            maxLines = 3,
        )
    }
}

@Composable
private fun NoticeCard(text: String) {
    val t = LocalTokens.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.md,
        borderColor = t.colors.line,
        background = t.colors.card,
        padding = PaddingValues(t.spacing.md),
    ) {
        EText(text = text, style = TextStyles.Body, color = t.colors.muted, maxLines = 3)
    }
}

@Composable
private fun ChatEmpty() {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(
        Modifier.fillMaxWidth().padding(t.spacing.xxl),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = s["discover.chat.empty"],
            style = TextStyles.Body,
            color = t.colors.muted,
            align = TextAlign.Center,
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

/** 失败原因 → 文案键。 */
private fun failureKey(failure: AiFailure): String = when (failure) {
    AiFailure.Offline -> "discover.chat.failure.offline"
    AiFailure.QuotaExceeded -> "discover.chat.failure.quota"
    AiFailure.Unavailable -> "discover.chat.failure.unavailable"
}

/** 气泡形状：AI 左上角小圆角、我的右上角小圆角（原型 4px，token 取 xs）。 */
private fun bubbleShape(fromUser: Boolean, tokens: Tokens): RoundedCornerShape =
    if (fromUser) {
        RoundedCornerShape(
            topStart = tokens.radii.md,
            topEnd = tokens.radii.xs,
            bottomStart = tokens.radii.md,
            bottomEnd = tokens.radii.md,
        )
    } else {
        RoundedCornerShape(
            topStart = tokens.radii.xs,
            topEnd = tokens.radii.md,
            bottomStart = tokens.radii.md,
            bottomEnd = tokens.radii.md,
        )
    }

private const val BUBBLE_WIDTH_FRACTION = 0.82f
