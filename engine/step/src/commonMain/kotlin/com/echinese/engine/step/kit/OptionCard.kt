package com.echinese.engine.step.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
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

/**
 * 选项卡片的视觉风格：学习用游戏化的 3D 卡片（Game）；考试页用严肃的平面卡片（Exam，原型 .exam .opt：细边框、
 * 选中为考试深蓝）。由页面通过 [LocalOptionStyle] 提供，插件不用区分。
 */
enum class OptionStyle { Game, Exam }

val LocalOptionStyle = staticCompositionLocalOf { OptionStyle.Game }

/** 选项卡片（原型 .opt）：白底描边 + 4dp 厚度；选中 / 对 / 错改变描边和底色，不改变尺寸。考试风格没有厚度。 */
@Composable
fun OptionCard(visual: OptionVisual, modifier: Modifier = Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    val t = LocalTokens.current
    val exam = LocalOptionStyle.current == OptionStyle.Exam
    val (border, bg) = if (exam) examOptionColors(visual, t.colors) else optionColors(visual, t.colors)
    val radius = if (exam) t.radii.lg else t.radii.xl
    val shape = RoundedCornerShape(radius)
    val depth = if (exam) Modifier else Modifier
        .padding(bottom = 4.dp)
        .drawBehind { drawRoundRect(border, topLeft = Offset(0f, 4.dp.toPx()), size = size, cornerRadius = CornerRadius(radius.toPx())) }
    Box(
        modifier
            .then(depth)
            .clip(shape)
            .background(bg, shape)
            .border(if (exam) 1.5.dp else 2.dp, border, shape)
            .clickable(enabled = visual == OptionVisual.Normal || visual == OptionVisual.Selected, onClick = onClick),
    ) { content() }
}

/** 考试风格的颜色：选中用考试深蓝；交卷后的对错仍用 ok / bad。 */
fun examOptionColors(visual: OptionVisual, c: Palette): Pair<Color, Color> = when (visual) {
    OptionVisual.Selected -> c.exam to c.examSoft
    else -> optionColors(visual, c)
}

fun optionColors(visual: OptionVisual, c: Palette): Pair<Color, Color> = when (visual) {
    OptionVisual.Normal, OptionVisual.Disabled -> c.line to c.card
    OptionVisual.Selected -> c.brand to c.brandSoft
    OptionVisual.Right -> c.ok to c.okBg
    OptionVisual.Wrong -> c.bad to c.badBg
}
