package com.echinese.engine.step.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Palette
import com.echinese.engine.step.api.OptionVisual

/*
 * 插件共用的界面件（kit）：多个题型插件都要用、又不属于设计系统通用组件的东西放这里，
 * 避免插件子包之间互相引用。
 */

/** 选项卡片（原型 .opt）：白底描边 + 4dp 厚度；选中 / 对 / 错改变描边和底色，不改变尺寸。 */
@Composable
fun OptionCard(visual: OptionVisual, modifier: Modifier = Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    val t = LocalTokens.current
    val (border, bg) = optionColors(visual, t.colors)
    val radius = t.radii.xl
    val shape = RoundedCornerShape(radius)
    Box(
        modifier
            .padding(bottom = 4.dp)
            .drawBehind { drawRoundRect(border, topLeft = Offset(0f, 4.dp.toPx()), size = size, cornerRadius = CornerRadius(radius.toPx())) }
            .clip(shape)
            .background(bg, shape)
            .border(2.dp, border, shape)
            .clickable(enabled = visual == OptionVisual.Normal || visual == OptionVisual.Selected, onClick = onClick),
    ) { content() }
}

fun optionColors(visual: OptionVisual, c: Palette): Pair<Color, Color> = when (visual) {
    OptionVisual.Normal, OptionVisual.Disabled -> c.line to c.card
    OptionVisual.Selected -> c.brand to c.brandSoft
    OptionVisual.Right -> c.ok to c.okBg
    OptionVisual.Wrong -> c.bad to c.badBg
}
