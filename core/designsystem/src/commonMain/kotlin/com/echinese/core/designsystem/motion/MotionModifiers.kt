package com.echinese.core.designsystem.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlinx.coroutines.delay

/**
 * 按压下沉：配合 `clickable` 的 `interactionSource` 使用，按下时整体下移。
 * 动效规格来自 [MotionSpec.press]；Off 档位下直接落到终态，不播放过渡。
 */
@Composable
fun Modifier.pressSink(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
): Modifier {
    val level = LocalMotion.current
    val spec = remember(level) { MotionSpec.of(level).press }
    val pressed by interactionSource.collectIsPressedAsState()
    val depth by animateDpAsState(
        targetValue = if (pressed && enabled) spec.depth else 0.dp,
        animationSpec = if (spec.animated) tween(spec.durationMillis, easing = LinearOutSlowInEasing) else snap(),
        label = "motion.press",
    )
    return graphicsLayer { translationY = depth.toPx() }
}

/**
 * 星星弹出：`visible` 变为 true 时播放一次，[index] 用于同一组星星依次错峰。
 * Off 档位直接显示终态，不播放缩放和旋转。
 */
@Composable
fun Modifier.popIn(visible: Boolean, index: Int = 0): Modifier {
    val level = LocalMotion.current
    val spec = remember(level) { MotionSpec.of(level).pop }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(visible, spec) {
        when {
            !visible -> progress.snapTo(0f)
            !spec.animated -> progress.snapTo(1f)
            else -> {
                progress.snapTo(0f)
                if (spec.staggerMillis > 0) delay(spec.staggerMillis.toLong() * index.coerceAtLeast(0))
                progress.animateTo(1f, tween(spec.durationMillis, easing = LinearOutSlowInEasing))
            }
        }
    }
    val p = progress.value
    val scale = popScale(p, spec)
    val rotation = if (spec.animated) mix(spec.startRotationDegrees, 0f, p) else 0f
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
        rotationZ = rotation
        alpha = if (visible) 1f else 0f
    }
}

/**
 * 答错抖动：每次 [trigger] 变化（且大于 0）播放一次。
 * Off 档位下 [MotionSpec.shake] 为空，不播放、也不启动协程。
 */
@Composable
fun Modifier.shakeOn(trigger: Int): Modifier {
    val level = LocalMotion.current
    val spec = remember(level) { MotionSpec.of(level).shake }
    val progress = remember { Animatable(0f) }
    if (spec != null) {
        LaunchedEffect(trigger, spec) {
            if (trigger <= 0) {
                progress.snapTo(0f)
            } else {
                progress.snapTo(0f)
                progress.animateTo(1f, tween(spec.durationMillis, easing = LinearEasing))
            }
        }
    }
    val amplitude = spec?.amplitude ?: 0.dp
    return graphicsLayer {
        translationX = shakeOffset(progress.value) * amplitude.toPx()
    }
}

/**
 * 当前节点呼吸：在节点背后画一圈扩散并淡出的圆环，循环播放。
 * Off / Reduced 档位没有 [MotionSpec.pulse]，什么都不画。
 */
@Composable
fun PulseRing(
    modifier: Modifier = Modifier,
    active: Boolean = true,
    color: Color = LocalTokens.current.colors.brand,
    strokeWidth: Dp = LocalTokens.current.spacing.xs,
) {
    val level = LocalMotion.current
    val spec = remember(level) { MotionSpec.of(level).pulse }
    if (!active || spec == null) return

    val progress = remember { Animatable(0f) }
    LaunchedEffect(spec) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(spec.durationMillis, easing = LinearEasing)),
        )
    }
    Canvas(modifier) {
        val p = progress.value
        val scale = mix(spec.startScale, spec.endScale, p)
        val alpha = mix(spec.startAlpha, spec.endAlpha, p).coerceIn(0f, 1f)
        drawCircle(
            color = color.copy(alpha = alpha),
            radius = size.minDimension / 2f * scale,
            style = Stroke(width = strokeWidth.toPx()),
        )
    }
}

/**
 * 反馈浮层上滑：`visible` 变为 true 时从底部滑入并淡入，关闭时滑出。
 * Off 档位直接显示或隐藏，不播放位移和透明度过渡。
 */
@Composable
fun Modifier.slideUpIn(visible: Boolean): Modifier {
    val level = LocalMotion.current
    val spec = remember(level) { MotionSpec.of(level).slideUp }
    val progress = remember { Animatable(if (visible && !spec.animated) 1f else 0f) }
    LaunchedEffect(visible, spec) {
        val target = if (visible) 1f else 0f
        if (spec.animated) {
            progress.animateTo(target, tween(spec.durationMillis, easing = LinearOutSlowInEasing))
        } else {
            progress.snapTo(target)
        }
    }
    var height by remember { mutableIntStateOf(0) }
    return onSizeChanged { height = it.height }
        .graphicsLayer {
            val p = progress.value.coerceIn(0f, 1f)
            translationY = height * spec.fromHeightFraction * (1f - p)
            alpha = p
        }
}

/** 0 → 1 的进度映射成「0.7 处过冲、1.0 回正」的缩放曲线。 */
private fun popScale(progress: Float, spec: PopMotion): Float {
    if (!spec.animated) return 1f
    val p = progress.coerceIn(0f, 1f)
    if (p <= spec.overshootAt) {
        val span = spec.overshootAt.coerceAtLeast(0.0001f)
        return mix(spec.startScale, spec.overshootScale, p / span)
    }
    val span = (1f - spec.overshootAt).coerceAtLeast(0.0001f)
    return mix(spec.overshootScale, 1f, (p - spec.overshootAt) / span)
}

/** 0 → 1 的进度映射成左 → 右 → 回正的抖动位移（-1 → 1 → 0）。 */
private fun shakeOffset(progress: Float): Float = when {
    progress <= 0f || progress >= 1f -> 0f
    progress < 0.25f -> -(progress / 0.25f)
    progress < 0.75f -> -1f + 2f * ((progress - 0.25f) / 0.5f)
    else -> 1f - (progress - 0.75f) / 0.25f
}

private fun mix(start: Float, stop: Float, fraction: Float): Float = start + (stop - start) * fraction
