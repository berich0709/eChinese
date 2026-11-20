package com.echinese.feature.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.slideUpIn
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiCorrection
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole

/*
 * 对话气泡：老师在左（白卡 + 小头像），用户在右（品牌浅色）；纠正单独一张黄色卡，
 * 显示「原句 → 改正」+ 说明。新消息用 designsystem 的 slideUpIn（淡入上移，跟随 MotionLevel）。
 */

private val AvatarSize = 30.dp
private val AvatarGap = 8.dp
private val BubbleMaxWidth = 296.dp
private val BubblePadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
private val GroupGap = 6.dp

/** 一句话消息（含老师消息上方的纠正卡）。[animate] 只给最新一条，避免滚动回来时重播动画。 */
@Composable
internal fun ChatMessageRow(message: AiMessage, animate: Boolean) {
    val t = LocalTokens.current
    val user = message.role == AiRole.User
    val modifier = (if (animate) Modifier.slideUpIn(visible = true) else Modifier).fillMaxWidth()
    Row(
        modifier = modifier,
        horizontalArrangement = if (user) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!user) {
            TeacherAvatar(AvatarSize)
            Spacer(Modifier.width(AvatarGap))
        }
        Column(
            modifier = Modifier.widthIn(max = BubbleMaxWidth),
            horizontalAlignment = if (user) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(GroupGap),
        ) {
            message.correction?.let { CorrectionBubble(it) }
            ChatBubble(
                text = visibleReplyText(message.text),
                container = if (user) t.colors.brandSoft else t.colors.card,
                border = if (user) t.colors.brandSoft else t.colors.line,
                content = if (user) t.colors.brandInk else t.colors.ink,
            )
        }
    }
}

/** 流式回复中的临时气泡：已到达的文字 + 三点「正在输入」；若有纠正先显示纠正卡。 */
@Composable
internal fun StreamingMessageRow(text: String, correction: AiCorrection?, animate: Boolean) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val modifier = (if (animate) Modifier.slideUpIn(visible = true) else Modifier).fillMaxWidth()
    Row(modifier = modifier, horizontalArrangement = Arrangement.Start, verticalAlignment = Alignment.Top) {
        TeacherAvatar(AvatarSize)
        Spacer(Modifier.width(AvatarGap))
        Column(
            modifier = Modifier.widthIn(max = BubbleMaxWidth),
            verticalArrangement = Arrangement.spacedBy(GroupGap),
        ) {
            correction?.let { CorrectionBubble(it) }
            ECard(
                background = t.colors.card,
                borderColor = t.colors.line,
                radius = t.radii.xl,
                padding = BubblePadding,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(GroupGap)) {
                    if (text.isNotEmpty()) {
                        EText(visibleReplyText(text), style = TextStyles.Body, color = t.colors.ink)
                    }
                    TypingIndicator(label = if (text.isEmpty()) s["ai.chat.typing"] else null)
                }
            }
        }
    }
}

/** 普通气泡。 */
@Composable
private fun ChatBubble(text: String, container: Color, border: Color, content: Color) {
    val t = LocalTokens.current
    ECard(
        background = container,
        borderColor = border,
        radius = t.radii.xl,
        padding = BubblePadding,
    ) {
        EText(text, style = TextStyles.Body, color = content)
    }
}

/** 纠正卡（原型反馈条的浅黄底）：标题 + 原句 → 改正 + 说明。 */
@Composable
private fun CorrectionBubble(correction: AiCorrection) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        background = t.colors.goldSoft,
        borderColor = t.colors.gold,
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = 10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(GroupGap)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EIcon(EIcons.Pen, t.colors.goldDark, size = 14.dp)
                EText(s["ai.chat.correction"], style = TextStyles.Label, color = t.colors.goldDark, maxLines = 1)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EText(
                    text = correction.original,
                    modifier = Modifier.weight(1f),
                    style = TextStyles.Small.copy(textDecoration = TextDecoration.LineThrough),
                    color = t.colors.muted,
                )
                EText(ARROW, style = TextStyles.Small, color = t.colors.goldDark)
                EText(
                    text = correction.corrected,
                    modifier = Modifier.weight(1f),
                    style = TextStyles.Small,
                    color = t.colors.ink,
                )
            }
            correction.note?.takeIf { it.isNotBlank() }?.let { note ->
                EText(note, style = TextStyles.Small, color = t.colors.muted)
            }
        }
    }
}

/** 三个点 + 可选「正在输入」文案；不播放循环动画（低端机 / 省流量也不会有持续动画）。 */
@Composable
private fun TypingIndicator(label: String?) {
    val t = LocalTokens.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(DOT_COUNT) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(t.colors.muted))
        }
        if (label != null) {
            Spacer(Modifier.width(t.spacing.xs))
            EText(label, style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
        }
    }
}

/** 还没有消息时的空态：老师头像 + 问候 + 一句提示。 */
@Composable
internal fun ChatEmptyState() {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = t.spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        TeacherAvatar(64.dp)
        EText(s["ai.greeting"], style = TextStyles.Title, color = t.colors.ink, align = TextAlign.Center)
        EText(s["ai.chat.empty"], style = TextStyles.Small, color = t.colors.muted, align = TextAlign.Center)
    }
}

/** 纠正里的「原句 → 改正」箭头是排版符号，不是可翻译的界面文案。 */
private const val ARROW = "→"
private const val DOT_COUNT = 3

/**
 * 情景对话的回复以 `[goal:N]` 标记开头（AI-01 的脚本进度，AI-03 用它勾选目标）。
 * 消息原样保存，界面显示时去掉标记：目标清单由 AI-03 负责，这里只保证气泡里不出现协议标记。
 * 流式期间标记还没发全时先显示空串，避免闪一下 `[goa`。
 */
internal fun visibleReplyText(text: String): String {
    if (text.startsWith(GOAL_MARKER_START) && !text.contains(']')) return ""
    return GOAL_MARKER.replace(text, "")
}

private const val GOAL_MARKER_START = "[goal:"
private val GOAL_MARKER = Regex("""\[goal:\d+\]\s*""")
