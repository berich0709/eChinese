package com.echinese.engine.lesson.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.LinearBar
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.step.api.StepPhase
import kotlinx.coroutines.delay

/**
 * 续播课已经完成的步骤数。恢复后的课只包含剩余步骤，会话的 index / total 从 0 开始，
 * 进度条要加上这个偏移才能显示整节课里的真实位置。宿主在播放恢复课时提供，其余情况为 0。
 */
val LocalLessonProgressOffset = staticCompositionLocalOf { 0 }

/**
 * 进度条值：已完成的步骤（含断点前的）除以整节课的总步数。
 * 会话带 [LessonState.progressBefore] 时以它为准（续播、错题重做「总数 + N」都走这里）；
 * 否则用旧的 [resumeFrom] 偏移。两者都为 0 时与 [LessonState.progress] 完全一致。
 */
internal fun lessonProgress(state: LessonState, resumeFrom: Int): Float {
    val before = if (state.progressBefore > 0) state.progressBefore else resumeFrom
    val total = state.total + before
    if (total <= 0) return 1f
    val done = before + state.index + if (state.phase == StepPhase.Answering) 0 else 1
    return (done.toFloat() / total).coerceIn(0f, 1f)
}

/** 进度条末端高光的厚度：与 designsystem LinearBar 内部的 3dp 白色条纹一致。 */
private val HighlightHeight = 3.dp

/** 高光扫过时可见的长度（从末端向里滑入）。 */
private val HighlightWidth = 20.dp

/**
 * 课时进度条（原型 .lbar）：宽度按 [MotionSpec.count] 过渡到新值；
 * 每次前进后在末端扫过一次白色高光（时长取 [MotionSpec.count] 的 highlightMillis），只播一次、不循环。
 * 数值全部来自 [MotionSpec]，MotionLevel.Off 时宽度直接到终态、没有高光。
 */
@Composable
internal fun LessonProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val level = LocalMotion.current
    val count = remember(level) { MotionSpec.of(level).count }
    val fraction = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = fraction,
        animationSpec = if (count.durationMillis > 0) {
            tween(count.durationMillis, easing = LinearOutSlowInEasing)
        } else {
            snap()
        },
        label = "lesson.progress.width",
    )
    // 进度条画出来的宽度：Off 档位（时长 0）直接用目标值，不经过一帧过渡。
    val width = if (count.durationMillis > 0) animated else fraction

    // 高光：进度前进时从末端向里扫一次。lastTarget 记录上一次的目标值，首次组合不播放。
    val highlight = remember { Animatable(0f) }
    var lastTarget by remember { mutableFloatStateOf(fraction) }
    LaunchedEffect(fraction, count) {
        val previous = lastTarget
        lastTarget = fraction
        highlight.snapTo(0f)
        if (count.highlightMillis <= 0 || fraction <= previous) return@LaunchedEffect
        // 先让宽度长到新值（count.durationMillis），再在末端扫一次高光。
        delay(count.durationMillis.toLong())
        highlight.animateTo(1f, tween(count.highlightMillis, easing = LinearEasing))
    }

    Box(modifier) {
        LinearBar(width, Modifier.fillMaxWidth())
        val sweep = highlight.value
        if (count.highlightMillis > 0 && sweep > 0f && sweep < 1f) {
            // 只覆盖到当前进度的宽度：高光始终在进度条末端，不会画到未完成的轨道上。
            Box(Modifier.matchParentSize()) {
                Box(
                    Modifier
                        .fillMaxWidth(width)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(t.radii.pill)),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(
                        Modifier
                            .width(HighlightWidth)
                            .height(HighlightHeight)
                            .clip(RoundedCornerShape(t.radii.pill))
                            .background(t.colors.onBrand)
                            .graphicsLayer {
                                alpha = 1f - sweep
                                translationX = -HighlightWidth.toPx() * (1f - sweep)
                            },
                    )
                }
            }
        }
    }
}
