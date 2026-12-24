package com.echinese.core.designsystem.components.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Palette

/** Figma DS · 02 `Badge` 六大语义变体。 */
enum class BadgeTone { Brand, Gold, Danger, Exam, Ai, Neutral, Ok }

internal data class BadgeColors(val background: Color, val content: Color)

internal fun badgeColors(tone: BadgeTone, colors: Palette): BadgeColors = when (tone) {
    BadgeTone.Brand -> BadgeColors(colors.brandSoft, colors.brandInk)
    BadgeTone.Gold -> BadgeColors(colors.goldSoft, colors.goldDark)
    BadgeTone.Danger -> BadgeColors(colors.badBg, colors.badDark)
    BadgeTone.Exam -> BadgeColors(colors.examSoft, colors.exam)
    BadgeTone.Ai -> BadgeColors(colors.aiSoft, colors.ai)
    BadgeTone.Neutral -> BadgeColors(colors.line, colors.muted)
    BadgeTone.Ok -> BadgeColors(colors.okBg, colors.okDark)
}

/**
 * 语义徽章（Figma DS · 02 Badge）：圆角胶囊，11sp 加粗，完全消费皮肤语义 Token。
 */
@Composable
fun StatusBadge(
    text: String,
    tone: BadgeTone = BadgeTone.Brand,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val t = LocalTokens.current
    val style = badgeColors(tone, t.colors)
    val shape = RoundedCornerShape(t.radii.pill)
    Row(
        modifier
            .clip(shape)
            .background(style.background, shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            EIcon(icon, style.content, size = 12.dp)
        }
        EText(text = text, style = TextStyles.Micro, color = style.content, maxLines = 1)
    }
}
