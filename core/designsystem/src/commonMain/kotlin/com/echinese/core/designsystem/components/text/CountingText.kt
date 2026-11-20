package com.echinese.core.designsystem.components.text

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * 通用数字滚动文本（M-25）：数字从旧值滚到新值，时长只取 [MotionSpec.count]，组件里不写时长。
 *
 * - 首次组合从 [from]（默认 0）滚到 [value]；之后 [value] 变化时从当前显示值继续滚，不跳回起点；
 * - [formatter] 决定每个中间值怎么显示：千分位用 [formatThousands]，百分比 / 分秒由调用方传入；
 * - [startDelayMillis] 用于同一组数字依次滚动；
 * - MotionLevel.Off（`count.durationMillis == 0`）直接显示终值，不播放滚动。
 */
@Composable
fun CountingText(
    value: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyles.Body,
    color: Color = LocalTokens.current.colors.ink,
    maxLines: Int = 1,
    from: Int = 0,
    startDelayMillis: Int = 0,
    formatter: (Int) -> String = { it.toString() },
) {
    val level = LocalMotion.current
    val motion = remember(level) { MotionSpec.of(level) }
    val spec = motion.count
    val animated = countAnimated(motion)
    // Off 档位首帧就是终态；其它档位从起点滚到终值。
    val progress = remember { Animatable(if (animated) 0f else 1f) }
    var fromValue by remember { mutableIntStateOf(from) }
    var toValue by remember { mutableIntStateOf(value) }

    LaunchedEffect(value, spec) {
        if (toValue != value) {
            if (animated) {
                // 从当前显示值接着滚，避免数字变化时跳回起点。
                fromValue = countValueAt(fromValue, toValue, progress.value)
                progress.snapTo(0f)
            }
            toValue = value
        }
        if (!animated) {
            progress.snapTo(1f)
        } else {
            if (startDelayMillis > 0) delay(startDelayMillis.toLong())
            progress.animateTo(1f, tween(spec.durationMillis, easing = LinearOutSlowInEasing))
        }
    }

    EText(
        text = formatter(countValueAt(fromValue, toValue, progress.value)),
        modifier = modifier,
        style = style,
        color = color,
        maxLines = maxLines,
    )
}

/** 数字滚动是否播放：Off 档位的 count 时长为 0，直接显示终值。 */
internal fun countAnimated(spec: MotionSpec): Boolean = spec.count.durationMillis > 0

/** 把 0..1 的滚动进度映射成 [from]..[to] 之间的整数；越界夹到两端，NaN 回到起点。 */
internal fun countValueAt(from: Int, to: Int, fraction: Float): Int {
    if (fraction.isNaN()) return from
    val progress = fraction.coerceIn(0f, 1f).toDouble()
    return (from + (to.toDouble() - from) * progress).roundToInt()
}

/** 千分位格式化：1234 → "1,234"；[separator] 可换成印尼语的 "." 或中文的不分隔 ""。 */
fun formatThousands(value: Int, separator: String = ","): String {
    if (separator.isEmpty()) return value.toString()
    val absolute = if (value < 0) -value.toLong() else value.toLong()
    val grouped = absolute.toString().reversed().chunked(GROUP_SIZE).joinToString(separator).reversed()
    return if (value < 0) "-$grouped" else grouped
}

private const val GROUP_SIZE = 3
