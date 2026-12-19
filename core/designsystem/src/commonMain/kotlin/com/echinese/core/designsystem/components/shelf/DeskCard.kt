package com.echinese.core.designsystem.components.shelf

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

private val DeskPadding = 14.dp
private val DeskGap = 6.dp
private val RailWidth = 4.dp
private val DeskActionHorizontal = 16.dp
private val DeskActionVertical = 7.dp
private val AiMarkerSize = 12.dp
private val AiMarkerGap = 4.dp

/** 书桌右边距里的小号主按钮（原型 .desk .btn：品牌色实底、13sp 加粗、7×16dp 内边距）。 */
private val DeskActionStyle = TextStyles.Small.copy(fontWeight = FontWeight.Bold)

/** 书桌上的 AI 推荐理由（原型 .ai-chip：12sp、AI 蓝紫、可点）。 */
private val DeskAiHintStyle = TextStyles.Small

/**
 * 书房顶部的书桌卡（原型 .desk）：只推荐一件事。
 * 结构：11sp 品牌色眉标 → 宋体标题 → 灰色说明 → 左「✦ 为什么推荐这个」（可点，[onAiHint]）右「开始」（[onAction]）。
 * 底色 brandSoft、左侧 4dp 琥珀金竖条、14dp 内边距；AI 关闭时 [aiHint] 传 null，右侧只留按钮。
 *
 * 说明：书桌按钮是原型 .btn 的小号实底按钮，designsystem 里现有的按钮（PrimaryButton 52dp、
 * SmallButton 描边、ExamButton 扁平）都不是这个尺寸，所以在组件内部按 token 画了一个最小实底按钮。
 */
@Composable
fun DeskCard(
    kicker: String,
    title: String,
    reason: String,
    aiHint: String?,
    actionLabel: String,
    onAction: () -> Unit,
    onAiHint: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.md)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.brandSoft, shape)
            .drawBehind { drawRect(c.gold, size = Size(RailWidth.toPx(), size.height)) }
            .padding(DeskPadding),
        verticalArrangement = Arrangement.spacedBy(DeskGap),
    ) {
        EText(kicker, style = TextStyles.Micro, color = c.brand, maxLines = 1)
        EText(title, style = TextStyles.SerifTitle, color = c.ink, maxLines = 2)
        EText(reason, style = TextStyles.Small, color = c.muted, maxLines = 2)
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            if (aiHint != null) {
                AiHint(aiHint, onAiHint, Modifier.weight(1f))
            } else {
                Spacer(Modifier.weight(1f))
            }
            DeskAction(actionLabel, onAction)
        }
    }
}

/** 「✦ 为什么推荐这个」：AI 蓝紫、带 ✦ 标记；没有回调时是纯说明文字。 */
@Composable
private fun AiHint(text: String, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val c = LocalTokens.current.colors
    val source = remember { MutableInteractionSource() }
    Row(
        modifier
            .pressable(source, enabled = onClick != null)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = source,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AiMarkerGap),
    ) {
        EIcon(EIcons.Spark, c.ai, size = AiMarkerSize)
        EText(text, style = DeskAiHintStyle, color = c.ai, maxLines = 2)
    }
}

/** 小号实底按钮：品牌色底、onBrand 字，按下下沉 + 缩放。 */
@Composable
private fun DeskAction(text: String, onClick: () -> Unit) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.sm)
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .pressable(source)
            .clip(shape)
            .background(t.colors.brand, shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = DeskActionHorizontal, vertical = DeskActionVertical),
    ) {
        EText(text, style = DeskActionStyle, color = t.colors.onBrand, maxLines = 1)
    }
}
