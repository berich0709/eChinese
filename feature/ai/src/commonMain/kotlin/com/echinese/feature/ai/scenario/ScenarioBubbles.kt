package com.echinese.feature.ai.scenario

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.slideUpIn
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiCorrection
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole

/*
 * 情景对话的气泡：老师在左（白卡 + 头像）、用户在右（品牌浅色）；纠正单独一张浅黄卡。
 * 新消息用 designsystem 的 slideUpIn（淡入上移，跟随 MotionLevel），不自己写动画。
 */

private val AvatarSize = 30.dp
private val AvatarGap = 8.dp
private val BubbleMaxWidth = 290.dp
private val BubblePadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
private val GroupGap = 6.dp

/** 老师头像：品牌色圆形 + 白色「林」字（插画落地前的临时方案，与 AI 老师 Tab 一致）。 */
@Composable
internal fun ScenarioAvatar(size: Dp) {
    val t = LocalTokens.current
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(t.colors.brand),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = scenarioString("scenario.teacher.initial"),
            style = TextStyles.Small.copy(fontWeight = FontWeight.ExtraBold),
            color = t.colors.onBrand,
            maxLines = 1,
        )
    }
}

/** 一条消息。[animate] 只给最新一条，避免滚动回来时重播动画。 */
@Composable
internal fun ScenarioMessageRow(message: AiMessage, animate: Boolean) {
    val t = LocalTokens.current
    val user = message.role == AiRole.User
    val text = visibleScenarioText(message.text)
    val modifier = (if (animate) Modifier.slideUpIn(visible = true) else Modifier).fillMaxWidth()
    Row(
        modifier = modifier,
        horizontalArrangement = if (user) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!user) {
            ScenarioAvatar(AvatarSize)
            Spacer(Modifier.width(AvatarGap))
        }
        Column(
            modifier = Modifier.widthIn(max = BubbleMaxWidth),
            horizontalAlignment = if (user) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(GroupGap),
        ) {
            message.correction?.let { ScenarioCorrectionCard(it) }
            if (text.isNotEmpty()) {
                ScenarioBubble(
                    text = text,
                    container = if (user) t.colors.brandSoft else t.colors.card,
                    border = if (user) t.colors.brandSoft else t.colors.line,
                    content = if (user) t.colors.brandInk else t.colors.ink,
                )
            }
        }
    }
}

/** 流式回复中的临时气泡：已到达的文字 + 三点「正在输入」；有纠正时先显示纠正卡。 */
@Composable
internal fun ScenarioStreamingRow(text: String, correction: AiCorrection?) {
    val t = LocalTokens.current
    Row(
        modifier = Modifier.fillMaxWidth().slideUpIn(visible = true),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        ScenarioAvatar(AvatarSize)
        Spacer(Modifier.width(AvatarGap))
        Column(
            modifier = Modifier.widthIn(max = BubbleMaxWidth),
            verticalArrangement = Arrangement.spacedBy(GroupGap),
        ) {
            correction?.let { ScenarioCorrectionCard(it) }
            ECard(
                background = t.colors.card,
                borderColor = t.colors.line,
                radius = t.radii.xl,
                padding = BubblePadding,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(GroupGap)) {
                    if (text.isNotEmpty()) {
                        EText(visibleScenarioText(text), style = TextStyles.Body, color = t.colors.ink)
                    }
                    ScenarioTypingIndicator(label = if (text.isEmpty()) scenarioString("scenario.typing") else null)
                }
            }
        }
    }
}

/** 普通气泡。 */
@Composable
private fun ScenarioBubble(text: String, container: Color, border: Color, content: Color) {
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

/** 纠正卡：标题 + 原句 → 改正 + 说明。 */
@Composable
private fun ScenarioCorrectionCard(correction: AiCorrection) {
    val t = LocalTokens.current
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
                EText(
                    scenarioString("scenario.correction"),
                    style = TextStyles.Label,
                    color = t.colors.goldDark,
                    maxLines = 1,
                )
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
                EText(CORRECTION_ARROW, style = TextStyles.Small, color = t.colors.goldDark)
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

/** 三个点 + 可选「正在输入」文案；不做循环动画（低端机 / 省流量没有持续动画）。 */
@Composable
private fun ScenarioTypingIndicator(label: String?) {
    val t = LocalTokens.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(TYPING_DOT_COUNT) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(t.colors.muted))
        }
        if (label != null) {
            Spacer(Modifier.width(t.spacing.xs))
            EText(label, style = TextStyles.Small, color = t.colors.muted, maxLines = 1)
        }
    }
}

/** 纠正里的「原句 → 改正」箭头是排版符号，不是可翻译的界面文案。 */
private const val CORRECTION_ARROW = "→"
private const val TYPING_DOT_COUNT = 3
