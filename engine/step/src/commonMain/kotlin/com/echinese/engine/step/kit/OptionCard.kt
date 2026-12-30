package com.echinese.engine.step.kit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.selectPopScale
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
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

/** 同题存在长句选项（>6 字）时设为 true，让该题所有选项统一使用长句排版字号，避免大小字混排。 */
val LocalForceLongOptions = staticCompositionLocalOf { false }

/**
 * 选项卡片（原型 .opt）：白底描边 + 4dp 厚度；选中 / 对 / 错改变描边和底色，不改变尺寸。考试风格没有厚度。
 *
 * 动效来自当前 [MotionSpec]：
 * - 按下：整卡下沉 + 缩放（[pressable]）；
 * - 选中 / 判分：边框与底色按 [com.echinese.core.designsystem.motion.SelectMotion.colorMillis] 过渡；
 *   进入选中 / 对 / 错时按 [com.echinese.core.designsystem.motion.SelectMotion.popMillis] 做一次
 *   1 → popScale → 1 的轻弹。MotionLevel.Off 时全部直接到终态。
 */
@Composable
fun OptionCard(
    visual: OptionVisual,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onClickLabel: String? = null,
    content: @Composable () -> Unit,
) {
    val t = LocalTokens.current
    val level = LocalMotion.current
    val motion = remember(level) { MotionSpec.of(level) }
    val select = motion.select
    val exam = LocalOptionStyle.current == OptionStyle.Exam
    val (border, bg) = if (exam) examOptionColors(visual, t.colors) else optionColors(visual, t.colors)
    val animatedBorder by animateColorAsState(border, tween(select.colorMillis), label = "option.border")
    val animatedBg by animateColorAsState(bg, tween(select.colorMillis), label = "option.background")
    val radius = if (exam) t.radii.lg else t.radii.xl
    val shape = RoundedCornerShape(radius)
    val enabled = visual == OptionVisual.Normal || visual == OptionVisual.Selected
    val source = remember { MutableInteractionSource() }
    // 点选反馈（体感规范第 3 节：点选项 / 点词块 → Tap + tap）；开关与平台实现由 App 根部提供。
    val cues = LocalFeedbackCues.current

    // 只在「变成选中 / 对 / 错」时弹一下；首次组合（例如直接展示判分结果）不弹，截图与终端状态一致。
    val pop = remember { Animatable(1f) }
    var previousVisual by remember { mutableStateOf(visual) }
    LaunchedEffect(visual, select) {
        val changed = previousVisual != visual
        previousVisual = visual
        if (changed && select.popMillis > 0 && visual.isHighlighted()) {
            pop.snapTo(0f)
            pop.animateTo(1f, tween(select.popMillis, easing = LinearOutSlowInEasing))
        } else if (pop.value != 1f) {
            pop.snapTo(1f)
        }
    }

    val depth = if (exam) Modifier else Modifier
        .padding(bottom = 4.dp)
        .drawBehind {
            drawRoundRect(
                color = animatedBorder,
                topLeft = Offset(0f, 4.dp.toPx()),
                size = size,
                cornerRadius = CornerRadius(radius.toPx()),
            )
        }
    Box(
        modifier
            .pressable(source, enabled = enabled)
            .graphicsLayer {
                val scale = selectPopScale(pop.value, select)
                scaleX = scale
                scaleY = scale
            }
            .then(depth)
            .clip(shape)
            .background(animatedBg, shape)
            .border(if (exam) 1.5.dp else 2.dp, animatedBorder, shape)
            .clickable(
                interactionSource = source,
                indication = null,
                enabled = enabled,
                onClickLabel = onClickLabel,
                onClick = {
                    cues.tap()
                    onClick()
                },
            ),
    ) { content() }
}

/** 选中、答对、答错都算「高亮」终态，进入时播放一次轻弹。 */
private fun OptionVisual.isHighlighted(): Boolean =
    this == OptionVisual.Selected || this == OptionVisual.Right || this == OptionVisual.Wrong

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
