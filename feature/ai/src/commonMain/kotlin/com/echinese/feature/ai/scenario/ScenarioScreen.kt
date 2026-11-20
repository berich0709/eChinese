package com.echinese.feature.ai.scenario

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.motion.popIn
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.ai.AiScenario

/**
 * 情景对话页：顶部情景标题与双方角色、目标清单（完成打勾 + pop）、消息列表、
 * 输入栏上方的两条「提示我」建议句；全部目标完成后收起输入栏，显示老师总结与「完成」卡。
 *
 * 页面只读 [state]，事件通过 [onSend] / [onRestart] / [onBack] 向上传；线程与流式拼接在 [ScenarioModel]。
 */
@Composable
internal fun ScenarioScreen(
    state: ScenarioUiState,
    onSend: (String) -> Unit,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    var input by remember(state.scenario.id) { mutableStateOf("") }
    val listState = rememberLazyListState()
    val focus = remember { FocusRequester() }

    // 新消息 / 开始流式回复时滚到底；不做滚动动画，低端机上没有额外开销。
    LaunchedEffect(state.messages.size, state.sending, state.complete) {
        val count = state.messages.size + if (state.sending) 1 else 0
        if (count > 0) listState.scrollToItem(count - 1)
    }

    val submit = {
        val text = input.trim()
        if (text.isNotEmpty() && state.canSend) {
            input = ""
            onSend(text)
        }
    }

    Column(modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        ScenarioHeader(state.scenario, onBack)
        ScenarioGoalPanel(state)
        ScenarioNoticeBars(state)
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = t.spacing.page, vertical = t.spacing.md),
            verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            if (state.messages.isEmpty()) {
                item(key = "scenario-opening") {
                    ScenarioMessageRow(
                        AiMessage(
                            id = "opening-preview",
                            role = AiRole.Assistant,
                            text = state.scenario.opening,
                            atMs = 0,
                        ),
                        animate = false,
                    )
                }
            }
            itemsIndexed(
                state.messages,
                key = { index, message -> message.id.ifBlank { "scenario-msg-$index" } },
            ) { index, message ->
                ScenarioMessageRow(
                    message = message,
                    // 用户刚发出的消息淡入上移；老师的回复 Done 后换成正式消息，不重复播放。
                    animate = index == state.messages.lastIndex,
                )
            }
            if (state.sending) {
                item(key = "scenario-streaming") {
                    ScenarioStreamingRow(
                        text = state.streamingText,
                        correction = state.pendingCorrection,
                    )
                }
            }
        }
        if (state.complete) {
            ScenarioDoneCard(state = state, onRestart = onRestart, onBack = onBack)
        } else {
            if (state.hints.isNotEmpty()) {
                ScenarioHintRow(
                    hints = state.hints,
                    enabled = !state.blocked,
                    onPick = { hint -> input = hint },
                )
            }
            ScenarioInputBar(
                value = input,
                onValueChange = { input = it },
                enabled = !state.blocked,
                canSend = state.canSend && input.isNotBlank(),
                focus = focus,
                onSubmit = submit,
            )
        }
    }
}

/** 顶栏：返回、老师头像、情景标题、「你：顾客 · 林老师：服务员」。 */
@Composable
private fun ScenarioHeader(scenario: AiScenario, onBack: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val lang = strings.lang
    val title = scenario.title[lang].ifBlank { scenario.id }
    val roles = scenarioFormat(
        "scenario.roles",
        scenario.userRole[lang],
        scenarioString("scenario.teacher"),
        scenario.aiRole[lang],
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(EIcons.ChevL, scenarioString("scenario.back"), onBack)
        ScenarioAvatar(36.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            EText(title, style = TextStyles.Title, color = t.colors.ink, maxLines = 1)
            EText(roles, style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
        }
    }
}

/** 目标清单：未完成灰色空心圈，完成绿色勾 + pop；右上角是完成进度。 */
@Composable
private fun ScenarioGoalPanel(state: ScenarioUiState) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    if (state.goalCount == 0) return
    val done = state.completedGoals.size
    ECard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = t.spacing.page).padding(top = t.spacing.xs),
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                EIcon(EIcons.Target, t.colors.brand, size = 16.dp)
                Spacer(Modifier.width(t.spacing.xs))
                EText(
                    scenarioString("scenario.goals"),
                    style = TextStyles.Label,
                    color = t.colors.muted,
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                EText(
                    scenarioFormat("scenario.goals.progress", done, state.goalCount),
                    style = TextStyles.Label,
                    color = if (done >= state.goalCount) t.colors.okDark else t.colors.muted,
                    maxLines = 1,
                )
            }
            state.scenario.goals.forEachIndexed { index, goal ->
                ScenarioGoalRow(
                    text = goal[strings.lang],
                    done = (index + 1) in state.completedGoals,
                    index = index,
                )
            }
        }
    }
}

@Composable
private fun ScenarioGoalRow(text: String, done: Boolean, index: Int) {
    val t = LocalTokens.current
    val shape = CircleShape
    val mark = Modifier.size(18.dp).clip(shape).then(
        if (done) Modifier.background(t.colors.ok, shape) else Modifier.border(2.dp, t.colors.line, shape),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(mark, contentAlignment = Alignment.Center) {
            if (done) {
                EIcon(
                    icon = EIcons.Check,
                    tint = t.colors.onBrand,
                    modifier = Modifier.popIn(visible = true, index = index),
                    size = 12.dp,
                )
            }
        }
        EText(
            text = text,
            modifier = Modifier.weight(1f),
            style = TextStyles.Body,
            color = if (done) t.colors.okDark else t.colors.muted,
        )
    }
}

/** 离线 / 次数用完 / 服务不可用的黄色提示条。 */
@Composable
private fun ScenarioNoticeBars(state: ScenarioUiState) {
    val offline = !state.online || state.failure == AiFailure.Offline
    val unavailable = state.failure == AiFailure.Unavailable
    if (!offline && !state.quota.exhausted && !unavailable) return
    Column(Modifier.fillMaxWidth().padding(horizontal = LocalTokens.current.spacing.page)) {
        if (offline) ScenarioNotice(scenarioString("scenario.offline"), EIcons.Wifi)
        if (state.quota.exhausted) ScenarioNotice(scenarioString("scenario.quota"), EIcons.Key)
        if (unavailable) ScenarioNotice(scenarioString("scenario.unavailable"), EIcons.Bell)
    }
}

@Composable
private fun ScenarioNotice(text: String, icon: ImageVector) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.sm)
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xs).clip(shape)
            .background(t.colors.goldSoft, shape)
            .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EIcon(icon, t.colors.goldDark, size = 14.dp)
        EText(text, style = TextStyles.Small, color = t.colors.goldDark, maxLines = 2)
    }
}

/** 输入栏上方的「提示我」：两条建议句，点击只填入输入框，不直接发送。 */
@Composable
private fun ScenarioHintRow(hints: List<String>, enabled: Boolean, onPick: (String) -> Unit) {
    val t = LocalTokens.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = t.spacing.page).padding(vertical = t.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EIcon(EIcons.Spark, t.colors.brand, size = 16.dp)
        EText(
            scenarioString("scenario.hint"),
            style = TextStyles.Micro,
            color = t.colors.muted,
            maxLines = 1,
        )
        hints.forEach { hint ->
            Chip(
                text = hint,
                tone = if (enabled) ChipTone.Brand else ChipTone.Grey,
                onClick = if (enabled) ({ onPick(hint) }) else null,
            )
        }
    }
}

/** 底部输入栏：单行输入框 + 圆形发送按钮；离线 / 次数用完时整体变淡并禁用。 */
@Composable
private fun ScenarioInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    canSend: Boolean,
    focus: FocusRequester,
    onSubmit: () -> Unit,
) {
    val t = LocalTokens.current
    Column(Modifier.fillMaxWidth().background(t.colors.card)) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(t.colors.line))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = t.spacing.page, vertical = t.spacing.sm)
                .alpha(if (enabled) 1f else DISABLED_ALPHA),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ETextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = scenarioString("scenario.input"),
                enabled = enabled,
                modifier = Modifier.weight(1f).focusRequester(focus),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSubmit() }),
            )
            ScenarioSendButton(enabled = enabled && canSend, onClick = onSubmit)
        }
    }
}

/** 品牌色圆形发送按钮（EIcons 没有发送图标，沿用 AI 对话页的向右箭头）。 */
@Composable
private fun ScenarioSendButton(enabled: Boolean, onClick: () -> Unit) {
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(SEND_SIZE)
            .pressable(source, enabled = enabled)
            .clip(CircleShape)
            .background(if (enabled) t.colors.brand else t.colors.lock, CircleShape)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        EIcon(
            icon = EIcons.ChevR,
            tint = if (enabled) t.colors.onBrand else t.colors.lockInk,
            size = 24.dp,
            contentDescription = scenarioString("scenario.send"),
        )
    }
}

private val SEND_SIZE = 48.dp
private const val DISABLED_ALPHA = 0.55f
