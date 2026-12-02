package com.echinese.feature.practice.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Tokens
import com.echinese.core.model.ai.AiCorrection
import com.echinese.core.model.ai.AiFailure

/*
 * AI 对话的消息气泡、纠正、失败提示与空态（从 AiChatScreen.kt 拆出，单文件保持 400 行以内）。
 * 只负责画，状态与事件都在 AiChatScreen / AiChatModel。
 */

/** 一条消息：AI 靠左蓝紫底，我靠右墨绿浅底；我的句子下面挂纠正 / 绿色「很地道」。 */
@Composable
internal fun MessageBubble(item: AiChatMessageUi, lookup: LongPressLookupState) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (item.fromUser) Arrangement.End else Arrangement.Start,
    ) {
        if (!item.fromUser) {
            AiBubble(message = item, lookup = lookup)
        } else {
            UserBubble(item = item)
        }
    }
}

@Composable
internal fun AiBubble(message: AiChatMessageUi, lookup: LongPressLookupState) {
    AiBubble(text = message.message.text, lookup = lookup)
}

@Composable
internal fun AiBubble(text: String, lookup: LongPressLookupState) {
    val t = LocalTokens.current
    Column(
        Modifier
            .fillMaxWidth(BUBBLE_WIDTH_FRACTION)
            .clip(bubbleShape(fromUser = false, tokens = t))
            .background(t.colors.aiSoft)
            .padding(horizontal = 11.dp, vertical = 8.dp),
    ) {
        LookupText(
            text = text,
            lookup = lookup,
            style = TextStyles.SerifSmall,
            color = t.colors.ink,
        )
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
internal fun FailureCard(failure: AiFailure) {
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
internal fun NoticeCard(text: String) {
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
internal fun ChatEmpty() {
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
