package com.echinese.core.designsystem.components.basic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens

private val NextCardBorderWidth = 1.5.dp
private val NextCardPaddingHorizontal = 12.dp
private val NextCardPaddingVertical = 10.dp

/**
 * 「下一步」卡（原型 .next）：金色虚线框，里面三行——眉标（金色 11sp）、宋体标题、灰色说明。
 * 课完成页用它承接「下一课」，文字由后端下发，可随时改；组件本身不带按钮，点哪里由页面决定。
 */
@Composable
fun NextCard(kicker: String, title: String, subtitle: String, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.sm)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .drawBehind {
                drawRoundRect(
                    color = c.gold,
                    cornerRadius = CornerRadius(t.radii.sm.toPx()),
                    style = Stroke(
                        width = NextCardBorderWidth.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(DASH_LENGTH.toPx(), DASH_GAP.toPx()),
                        ),
                    ),
                )
            }
            .padding(horizontal = NextCardPaddingHorizontal, vertical = NextCardPaddingVertical),
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        EText(kicker, style = TextStyles.Micro, color = c.gold, maxLines = 1)
        EText(title, style = TextStyles.SerifSmall, color = c.ink, maxLines = 2)
        EText(subtitle, style = TextStyles.Small, color = c.muted, maxLines = 2)
    }
}

private val DASH_LENGTH = 5.dp
private val DASH_GAP = 4.dp
