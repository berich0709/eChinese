package com.echinese.engine.lesson.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.motion.PopMotion

/** 连对达到几次才显示标签（和原型 / 多邻国一样，3 连对起）。 */
internal const val ComboLabelThreshold = 3

/**
 * 连对标签的显示规则：连对 ≥ [ComboLabelThreshold] 时显示。
 * 答错时 LessonSession 把连对清零，标签随之消失。
 */
internal fun comboLabelVisible(combo: Int): Boolean = combo >= ComboLabelThreshold

/**
 * 进度条上方的连对标签（原型 #s-l-choice 顶部的「N 连对」，金色）。
 * 出现时按 [MotionSpec.pop] 弹一下；连对掉到 3 以下时只淡出、不缩小。Off 档位直接显示 / 隐藏。
 * 标签不占点击区域，尺寸固定的占位由调用方负责，出现和消失都不会让题目区跳动。
 */
@Composable
internal fun ComboLabel(combo: Int, modifier: Modifier = Modifier) {
    val visible = comboLabelVisible(combo)
    val level = LocalMotion.current
    val pop = remember(level) { MotionSpec.of(level).pop }
    val progress = remember { Animatable(if (visible && !pop.animated) 1f else 0f) }
    LaunchedEffect(visible, pop) {
        if (!pop.animated) {
            progress.snapTo(if (visible) 1f else 0f)
        } else if (visible) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(pop.durationMillis, easing = LinearOutSlowInEasing))
        } else {
            progress.animateTo(0f, tween(pop.durationMillis, easing = LinearOutSlowInEasing))
        }
    }
    // Off 档位直接用终态，不经过一帧过渡。
    val revealed = if (pop.animated) progress.value else if (visible) 1f else 0f
    // 已经淡出且仍然隐藏：不画，也不留在语义树里。
    if (!visible && revealed <= 0f) return
    // 只在出现时做 1 → 过冲 → 1 的弹出；消失时保持原尺寸淡出。
    val scale = if (pop.animated && visible) popScale(revealed, pop) else 1f
    Box(modifier.graphicsLayer { scaleX = scale; scaleY = scale; alpha = revealed }) {
        Chip(LocalStrings.current.format("lesson.combo", combo), tone = ChipTone.Prem)
    }
}

/** 0 → 1 的进度映射成「overshootAt 处过冲、1.0 回正」的缩放曲线（与 designsystem 的 pop 一致）。 */
private fun popScale(progress: Float, spec: PopMotion): Float {
    val p = progress.coerceIn(0f, 1f)
    if (p <= spec.overshootAt) {
        val span = spec.overshootAt.coerceAtLeast(0.0001f)
        return mix(spec.startScale, spec.overshootScale, p / span)
    }
    val span = (1f - spec.overshootAt).coerceAtLeast(0.0001f)
    return mix(spec.overshootScale, 1f, (p - spec.overshootAt) / span)
}

private fun mix(start: Float, stop: Float, fraction: Float): Float = start + (stop - start) * fraction
