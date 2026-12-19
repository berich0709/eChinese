package com.echinese.feature.exam.run

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/** 倒计时胶囊（练习 / 正式模式共用）：剩最后一分钟变琥珀金（计时警示）。 */
@Composable
internal fun ExamTimerPill(remainingSec: Int) {
    val t = LocalTokens.current
    val warn = isLastMinute(remainingSec)
    val background = if (warn) t.colors.goldSoft else t.colors.examSoft
    val content = if (warn) t.colors.goldDark else t.colors.exam2
    Row(
        Modifier
            .clip(RoundedCornerShape(t.radii.sm))
            .background(background)
            .padding(horizontal = t.spacing.md, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EIcon(EIcons.Clock, content, size = 18.dp)
        EText(formatCountdown(remainingSec), style = TextStyles.Title, color = content, maxLines = 1)
    }
}
