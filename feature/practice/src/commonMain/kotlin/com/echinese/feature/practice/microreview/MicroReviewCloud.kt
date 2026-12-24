package com.echinese.feature.practice.microreview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.data.learning.CloudReviewIntervalPreviewDto
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlin.math.roundToInt

/*
 * 3 分钟微复习的云端队列增强组件（REQ-022）：
 * - 4 档 FSRS 策略间隔预览格式化；
 * - 卡片右上角轻量「暂停此卡」开关；
 * - 补强课次提示与评分栏（本地卡 3 档，云端卡 4 档）。
 */

/** 把云端策略间隔预览（scheduledDays）格式化为当前界面语言文案；缺失时回退默认文案键。 */
internal fun formatCloudInterval(
    preview: CloudReviewIntervalPreviewDto?,
    fallbackKey: String,
    strings: Strings,
): String {
    if (preview == null) return strings[fallbackKey]
    val days = preview.scheduledDays
    return when {
        days < 0.5 -> strings["practice.micro.interval.today"]
        days < 1.5 -> strings["practice.micro.interval.tomorrow"]
        else -> strings.format("practice.micro.interval.days", days.roundToInt().coerceAtLeast(2))
    }
}

/** 卡片右上角轻量「暂停此卡」胶囊（仅云端卡片显示）。 */
@Composable
internal fun CloudSuspendPill(
    onSuspend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val shape = RoundedCornerShape(t.radii.pill)
    Box(
        modifier
            .clip(shape)
            .background(t.colors.card, shape)
            .border(1.dp, t.colors.line, shape)
            .clickable(role = Role.Button, onClick = onSuspend)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        EText(
            text = s["practice.micro.suspend"],
            style = TextStyles.Micro,
            color = t.colors.muted,
            maxLines = 1,
        )
    }
}

/** 云端复习卡翻面后的补强课次小条（存在推荐课次时展示）。 */
@Composable
internal fun CloudRemedialHint(card: MicroCard) {
    val order = card.cloudRemedialOrder
    val s = LocalStrings.current
    val title = card.cloudRemedialTitle[s.lang].trim()
    if (order == null && title.isEmpty()) return
    val t = LocalTokens.current
    val text = when {
        order != null && title.isNotEmpty() -> "${s.format("practice.micro.remedial", order)} · $title"
        order != null -> s.format("practice.micro.remedial", order)
        else -> title
    }
    Spacer(Modifier.height(10.dp))
    Box(
        Modifier
            .clip(RoundedCornerShape(t.radii.pill))
            .background(t.colors.brandSoft)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        EText(text = text, style = TextStyles.Micro, color = t.colors.brandInk, maxLines = 1)
    }
}

/** 翻面后的底部评分栏：云端队列卡展示 4 档 FSRS 间隔预览，本地卡沿用原有 3 档评分。 */
@Composable
internal fun MicroReviewRatingBar(
    card: MicroCard,
    onRate: (MicroRating) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val previews = card.cloudPreviews
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MicroRateButton(
            title = s["practice.micro.rate.forgot"],
            sub = formatCloudInterval(previews?.again, "practice.micro.rate.forgot_sub", s),
            bg = t.colors.badBg,
            fg = t.colors.badDark,
            onClick = { onRate(MicroRating.Forgot) },
            modifier = Modifier.weight(1f),
        )
        MicroRateButton(
            title = s["practice.micro.rate.vague"],
            sub = formatCloudInterval(previews?.hard, "practice.micro.rate.vague_sub", s),
            bg = t.colors.goldSoft,
            fg = t.colors.goldDark,
            onClick = { onRate(MicroRating.Vague) },
            modifier = Modifier.weight(1f),
        )
        MicroRateButton(
            title = s["practice.micro.rate.known"],
            sub = formatCloudInterval(previews?.good, "practice.micro.rate.known_sub", s),
            bg = t.colors.okBg,
            fg = t.colors.okDark,
            onClick = { onRate(MicroRating.Known) },
            modifier = Modifier.weight(1f),
        )
        if (previews != null) {
            MicroRateButton(
                title = s["practice.micro.rate.easy"],
                sub = formatCloudInterval(previews.easy, "practice.micro.rate.easy_sub", s),
                bg = t.colors.brandSoft,
                fg = t.colors.brandInk,
                onClick = { onRate(MicroRating.Easy) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MicroRateButton(
    title: String,
    sub: String,
    bg: Color,
    fg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    Column(
        modifier
            .clip(RoundedCornerShape(t.radii.lg))
            .background(bg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        EText(title, style = TextStyles.Title, color = fg, maxLines = 1)
        EText(sub, style = TextStyles.Micro, color = fg.copy(alpha = 0.85f), maxLines = 1)
    }
}
