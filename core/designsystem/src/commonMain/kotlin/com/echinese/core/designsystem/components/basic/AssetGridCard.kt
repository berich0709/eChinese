package com.echinese.core.designsystem.components.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * Figma v6「我的」页 2×2 学习资产卡单元（M-B7 / R-16）：
 * 生词本、错题本、双维摸底报告、学习资料等二级资产的清爽入口。
 */
@Composable
fun AssetGridTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: BadgeTone = BadgeTone.Brand,
) {
    val t = LocalTokens.current
    val c = t.colors
    val colors = badgeColors(tone, c)

    ECard(
        modifier = modifier,
        onClick = onClick,
        raised = true,
        padding = PaddingValues(14.dp),
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(t.radii.sm))
                        .background(colors.background),
                    contentAlignment = Alignment.Center,
                ) {
                    EIcon(icon, colors.content, size = 18.dp)
                }
                EIcon(EIcons.ChevR, c.muted, size = 16.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                EText(title, style = TextStyles.Title, color = c.ink, maxLines = 1)
                EText(subtitle, style = TextStyles.Micro, color = c.muted, maxLines = 1)
            }
        }
    }
}
