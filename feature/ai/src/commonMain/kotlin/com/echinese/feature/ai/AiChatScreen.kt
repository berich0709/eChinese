package com.echinese.feature.ai

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiQuota
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.ai.AiScenario

/**
 * AI 老师对话页（[com.echinese.core.model.route.Route.AiChatRoute]）：
 * 顶栏（返回 + 老师 / 情景标题）、离线 / 次数提示条、消息列表（新消息自动滚到底）、底部输入栏。
 *
 * 页面只读 [state]，事件通过 [onSend] / [onBack] 向上传；流式拼接与线程存储在 [AiChatModel]。
 */
@Composable
internal fun AiChatScreen(
    state: AiChatUiState,
    onSend: (String) -> Unit,
    onBack: () -> Unit,
    scenario: AiScenario? = null,
    autoFocus: Boolean = false,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val focus = remember { FocusRequester() }
    val enabled = !state.blocked

    LaunchedEffect(autoFocus) {
        if (autoFocus) focus.requestFocus()
    }
    // 新消息 / 开始流式回复时滚到底；不做滚动动画，低端机上没有额外开销。
    LaunchedEffect(state.messages.size, state.sending) {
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

    Column(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        ChatHeader(state.quota, scenario, onBack)
        NoticeBars(state)
        if (state.messages.isEmpty() && !state.sending) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                ChatEmptyState()
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = t.spacing.page,
                    end = t.spacing.page,
                    top = t.spacing.md,
                    bottom = t.spacing.md,
                ),
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                itemsIndexed(state.messages, key = { index, message -> message.id.ifBlank { "msg-$index" } }) { index, message ->
                    ChatMessageRow(
                        message = message,
                        // 用户刚发出的消息淡入上移；老师的流式气泡已经在屏幕上，Done 后换成正式消息不重复播放。
                        animate = index == state.messages.lastIndex && message.role == AiRole.User,
                    )
                }
                if (state.sending) {
                    item(key = "streaming") {
                        StreamingMessageRow(
                            text = state.streamingText,
                            correction = state.pendingCorrection,
                            animate = true,
                        )
                    }
                }
            }
        }
        ChatInputBar(
            value = input,
            onValueChange = { input = it },
            enabled = enabled,
            canSend = state.canSend && input.isNotBlank(),
            focus = focus,
            onSubmit = submit,
        )
    }
}

/** 顶栏：返回、老师头像、标题（情景对话用情景标题）与副标题；有次数上限时显示剩余次数。 */
@Composable
private fun ChatHeader(quota: AiQuota, scenario: AiScenario?, onBack: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = s.lang
    val title = scenario?.title?.get(lang)?.takeIf { it.isNotBlank() } ?: s["ai.title"]
    val subtitle = scenario?.let {
        s.format("ai.scenario.roles", it.userRole[lang], s["ai.teacher.name"], it.aiRole[lang])
    } ?: s["ai.teacher.name"]
    Row(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(EIcons.ChevL, s["ai.chat.back"], onBack)
        TeacherAvatar(36.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            EText(title, style = TextStyles.Title, color = t.colors.ink, maxLines = 1)
            EText(subtitle, style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
        }
        quota.limit?.let { limit ->
            Chip(
                text = s.format("ai.quota_left", (limit - quota.used).coerceAtLeast(0)),
                tone = if (quota.exhausted) ChipTone.Grey else ChipTone.Prem,
            )
        }
    }
}

/** 离线 / 次数用完 / 服务不可用的黄色提示条。 */
@Composable
private fun NoticeBars(state: AiChatUiState) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val offline = !state.online || state.failure == AiFailure.Offline
    val unavailable = state.failure == AiFailure.Unavailable
    if (!offline && !state.quota.exhausted && !unavailable) return
    Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page).padding(top = t.spacing.xs)) {
        if (offline) AiNoticeBar(s["ai.offline"], EIcons.Wifi)
        if (state.quota.exhausted) AiNoticeBar(s["ai.chat.quota"], EIcons.Key)
        if (unavailable) AiNoticeBar(s["ai.chat.unavailable"], EIcons.Bell)
    }
}

/** 底部输入栏：单行输入框 + 圆形发送按钮；离线 / 次数用完时整体变淡并禁用。 */
@Composable
private fun ChatInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    canSend: Boolean,
    focus: FocusRequester,
    onSubmit: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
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
                placeholder = s["ai.input"],
                enabled = enabled,
                modifier = Modifier.weight(1f).focusRequester(focus),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSubmit() }),
            )
            SendButton(enabled = enabled && canSend, onClick = onSubmit)
        }
    }
}

/** 品牌色圆形发送按钮。EIcons 里没有 Send / 向上箭头，先用 ChevR（向右 = 发出）。 */
@Composable
private fun SendButton(enabled: Boolean, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val source = remember { MutableInteractionSource() }
    val container = if (enabled) t.colors.brand else t.colors.lock
    val content = if (enabled) t.colors.onBrand else t.colors.lockInk
    Box(
        modifier = Modifier
            .size(SEND_SIZE)
            .pressable(source, enabled = enabled)
            .clip(CircleShape)
            .background(container, CircleShape)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        EIcon(EIcons.ChevR, content, size = 24.dp, contentDescription = s["ai.chat.send"])
    }
}

private val SEND_SIZE = 48.dp
private const val DISABLED_ALPHA = 0.55f
