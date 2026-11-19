package com.echinese.core.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec

/**
 * 按压时整体下沉的位移：进度 0（松手）到 1（完全按下）之间线性过渡。
 * 目标值只来自 [MotionSpec.press]，不在这里另写数值。
 */
internal fun pressDepth(spec: MotionSpec, progress: Float): Dp =
    spec.press.depth * progress.coerceIn(0f, 1f)

/** 按压时的整体缩放：1 → [MotionSpec.pressScale]（Reduced / Off 档位为 1，不缩放）。 */
internal fun pressScale(spec: MotionSpec, progress: Float): Float =
    1f + (spec.pressScale - 1f) * progress.coerceIn(0f, 1f)

/**
 * 按压过渡时长：按下即时（0ms）；松手按 [MotionSpec.press] 的 durationMillis 回弹，
 * Off 档位松手也直接回位（0ms）。
 */
internal fun pressMillis(spec: MotionSpec, pressed: Boolean): Int = when {
    pressed -> 0
    spec.press.animated -> spec.press.durationMillis
    else -> 0
}

/**
 * 可点元素统一的按压反馈：下沉 [pressDepth] + 缩放 [pressScale]，按下即时到位，松手按
 * [pressMillis] 回弹。与 `clickable` 共用同一个 [interactionSource]：
 *
 * ```
 * val source = remember { MutableInteractionSource() }
 * Row(modifier.pressable(source).clickable(interactionSource = source, indication = null) { … })
 * ```
 *
 * 只改 `graphicsLayer` 的位移 / 缩放，不参与布局；MotionLevel.Off 时直接到按下的终态，
 * 不播放过渡。修饰符放在背景 / 描边之前，让整块组件一起下沉缩放。
 */
@Composable
fun Modifier.pressable(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
): Modifier {
    val level = LocalMotion.current
    val spec = remember(level) { MotionSpec.of(level) }
    val pressed by interactionSource.collectIsPressedAsState()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(pressed, enabled, spec) {
        if (pressed && enabled) {
            // 按下即时：直接到按下的终态。
            if (progress.value != 1f) progress.snapTo(1f)
        } else {
            val millis = pressMillis(spec, pressed = false)
            when {
                progress.value == 0f -> Unit
                millis <= 0 -> progress.snapTo(0f)
                else -> progress.animateTo(0f, tween(millis, easing = LinearOutSlowInEasing))
            }
        }
    }
    return graphicsLayer {
        val value = progress.value
        translationY = pressDepth(spec, value).toPx()
        val scale = pressScale(spec, value)
        scaleX = scale
        scaleY = scale
    }
}
