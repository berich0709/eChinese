package com.echinese.engine.lesson.ui.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole

/** 林老师的圆形头像：品牌色底 + 白色「林」字（AI-02 定的临时形象，插画后续替换）。 */
@Composable
internal fun AiTeacherAvatar(initial: String, size: Dp) {
    val t = LocalTokens.current
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(t.colors.brand),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = initial,
            style = if (size >= 36.dp) TextStyles.Title else TextStyles.Small,
            color = t.colors.onBrand,
            align = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/** 一条已经完成的对话：老师在左（头像 + 浅底气泡），用户在右（品牌浅底气泡）。 */
@Composable
internal fun AiMessageRow(message: AiMessage) {
    val t = LocalTokens.current
    if (message.role == AiRole.User) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            AiBubble(message.text, teacher = false, modifier = Modifier.fillMaxWidth(0.85f))
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            AiTeacherAvatar(LocalStrings.current["lesson.ai.teacher_initial"], 28.dp)
            Spacer(Modifier.width(t.spacing.sm))
            AiBubble(message.text, teacher = true, modifier = Modifier.weight(1f, fill = false))
        }
    }
}

/** 正在流式接收的这一条：和已完成的消息同一个气泡，随 Delta 增长。 */
@Composable
internal fun AiStreamingRow(text: String) {
    val t = LocalTokens.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        AiTeacherAvatar(LocalStrings.current["lesson.ai.teacher_initial"], 28.dp)
        Spacer(Modifier.width(t.spacing.sm))
        AiBubble(text, teacher = true, modifier = Modifier.weight(1f, fill = false))
    }
}

/** 请求已发出、还没有第一个字时的「正在输入」提示（静态文字，不做循环动画）。 */
@Composable
internal fun AiTypingRow(text: String) {
    val t = LocalTokens.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AiTeacherAvatar(LocalStrings.current["lesson.ai.teacher_initial"], 28.dp)
        Spacer(Modifier.width(t.spacing.sm))
        EText(text, style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
    }
}

/** 两个追问 chip：再举个例子 / 用更简单的话说。 */
@Composable
internal fun AiFollowUps(
    example: String,
    simple: String,
    enabled: Boolean,
    onExample: () -> Unit,
    onSimple: () -> Unit,
) {
    val t = LocalTokens.current
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Chip(
            text = example,
            tone = ChipTone.Brand,
            onClick = if (enabled) onExample else null,
        )
        Chip(
            text = simple,
            tone = ChipTone.Brand,
            onClick = if (enabled) onSimple else null,
        )
    }
}

/** 气泡内容：空行分段，段内保留换行；老师白卡、用户品牌浅底，与 AI Tab 的对话页一致。 */
@Composable
private fun AiBubble(text: String, teacher: Boolean, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val paragraphs = remember(text) { aiParagraphs(text) }
    ECard(
        modifier = modifier,
        background = if (teacher) t.colors.card else t.colors.brandSoft,
        borderColor = if (teacher) t.colors.line else t.colors.brandSoft,
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.sm),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            paragraphs.forEach { paragraph ->
                EText(
                    text = paragraph,
                    style = TextStyles.Body,
                    color = if (teacher) t.colors.ink else t.colors.brandInk,
                )
            }
        }
    }
}
