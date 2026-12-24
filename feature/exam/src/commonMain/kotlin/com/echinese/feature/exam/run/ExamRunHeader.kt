package com.echinese.feature.exam.run

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * Figma M-E3 考场顶部 3.5dp 皮肤色「考场身份细线」：
 * 配合浅白通透顶栏护住视觉重心，严禁大面积深黑块压顶。
 */
@Composable
internal fun ExamIdentityBar() {
    val t = LocalTokens.current
    Box(Modifier.fillMaxWidth().height(3.5.dp).background(t.colors.brand))
}

/**
 * Figma M-E3 紧凑实心计时胶囊（配琥珀指示点）：
 * 常规态用考场深色（t.colors.exam）托起白字倒计时 + 琥珀点；剩最后一分钟切琥珀警示态。
 */
@Composable
internal fun ExamTimerPill(remainingSec: Int) {
    val t = LocalTokens.current
    val warn = isLastMinute(remainingSec)
    val background = if (warn) t.colors.goldSoft else t.colors.exam
    val content = if (warn) t.colors.goldDark else t.colors.onBrand
    val dotColor = if (warn) t.colors.bad else t.colors.gold
    Row(
        Modifier
            .clip(RoundedCornerShape(t.radii.pill))
            .background(background)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(dotColor))
        EText(formatCountdown(remainingSec), style = TextStyles.Label, color = content, maxLines = 1)
    }
}
