package com.echinese.engine.lesson.ui.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.lesson.LessonAi

/**
 * 课时内 AI 讲解面板（AI-04）：老师头像 + 流式讲解 + 两个追问 chip + 输入框。
 * 面板挂在课时页根部，遮罩关闭后反馈条和「继续」保持原样；数据与联网状态来自 [LessonAi]。
 * 面板本身只读 [AiExplainController] 的状态，事件全部交给它。
 */
@Composable
internal fun AiExplainSheet(
    visible: Boolean,
    ai: LessonAi,
    request: AiExplainRequest,
    onDismiss: () -> Unit,
) {
    val s = LocalStrings.current
    val t = LocalTokens.current
    val online by ai.online.collectAsState()
    val scope = rememberCoroutineScope()
    val controller = remember(ai, request.stepId, scope) { AiExplainController(ai.service, scope) }
    LaunchedEffect(visible, request) { if (visible) controller.open(request) }
    val state = controller.state
    val canType = online && !state.busy
    val canSend = canType && state.canSend

    BottomSheet(onDismiss = onDismiss, visible = visible) {
        SheetHeader(onDismiss = onDismiss)
        if (!online) {
            Spacer(Modifier.height(t.spacing.md))
            OfflineNotice(s["lesson.ai.offline_body"])
        }
        Spacer(Modifier.height(t.spacing.lg))
        Conversation(state = state, onRetry = controller::retry)
        Spacer(Modifier.height(t.spacing.lg))
        AiFollowUps(
            example = s[FollowUpExampleKey],
            simple = s[FollowUpSimpleKey],
            enabled = canType,
            onExample = { controller.send(s[FollowUpExampleKey]) },
            onSimple = { controller.send(s[FollowUpSimpleKey]) },
        )
        Spacer(Modifier.height(t.spacing.md))
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            ETextField(
                value = state.input,
                onValueChange = controller::onInputChange,
                placeholder = s["lesson.ai.placeholder"],
                modifier = Modifier.weight(1f),
                enabled = canType,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (canSend) controller.send() }),
            )
            IconButton(
                icon = EIcons.ChevR,
                contentDescription = s["lesson.ai.send"],
                onClick = { if (canSend) controller.send() },
                tint = if (canSend) t.colors.brand else t.colors.muted,
            )
        }
    }
}

@Composable
private fun SheetHeader(onDismiss: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        AiTeacherAvatar(s["lesson.ai.teacher_initial"], 40.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            EText(s["lesson.ai.teacher"], style = TextStyles.H2, maxLines = 1)
            EText(s["lesson.ai.subtitle"], style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
        }
        IconButton(EIcons.X, s["lesson.close"], onClick = onDismiss)
    }
}

@Composable
private fun Conversation(state: AiExplainUiState, onRetry: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
        state.messages.forEach { message -> AiMessageRow(message) }
        if (state.streamingText.isNotBlank()) {
            AiStreamingRow(state.streamingText)
        }
        if (state.busy) {
            if (state.streamingText.isNotBlank()) Spacer(Modifier.height(t.spacing.xs))
            AiTypingRow(s["lesson.ai.thinking"])
        }
        state.failure?.let { failure ->
            AiFailureCard(
                text = s[aiFailureMessageKey(failure)],
                retry = s["lesson.ai.retry"],
                onRetry = onRetry,
            )
        }
    }
}

/** 离线提示条：面板还开着时才可能看到（离线时反馈条上的入口已经置灰）。 */
@Composable
private fun OfflineNotice(text: String) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.md)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(t.colors.goldSoft)
            .border(1.dp, t.colors.gold, shape)
            .padding(horizontal = t.spacing.md, vertical = t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        EIcon(EIcons.Wifi, t.colors.goldDark, size = 18.dp)
        EText(text, modifier = Modifier.weight(1f), style = TextStyles.Small, color = t.colors.goldDark)
    }
}

/** 流式失败：保留已收到的文字，给出可重试的错误卡。 */
@Composable
private fun AiFailureCard(text: String, retry: String, onRetry: () -> Unit) {
    val t = LocalTokens.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.md))
            .background(t.colors.badBg)
            .padding(t.spacing.md),
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        EText(text, style = TextStyles.Body, color = t.colors.badDark)
        SmallButton(text = retry, onClick = onRetry, primary = true)
    }
}
