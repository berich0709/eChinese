package com.echinese.engine.lesson.ui

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.step.api.StepHost

/**
 * 反馈浮层的出现 / 收起（[MotionSpec.slideUp]）：答完题从底部滑入。
 * 换题时 phase 先回到 Answering，浮层据此开始收起；收起动画期间继续画上一次的反馈内容，
 * 滑出屏幕后才释放，新题同时开始换入（「反馈条先收起」）。Off 档位直接显示 / 隐藏。
 */
@Composable
internal fun LessonFeedbackOverlay(
    state: LessonState,
    visible: Boolean,
    host: StepHost,
    onAskAi: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val level = LocalMotion.current
    val motion = remember(level) { MotionSpec.of(level).slideUp }
    // 收起动画期间目标状态已经是下一题：记住最后一次要显示的内容，直到滑出屏幕。
    var shown by remember { mutableStateOf<LessonState?>(null) }
    if (visible) shown = state
    val animated by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (motion.animated) {
            tween(motion.durationMillis, easing = LinearOutSlowInEasing)
        } else {
            snap()
        },
        label = "lesson.feedback.slide",
    )
    // Off 档位直接用终态：不显示时当帧就收起，不残留一帧。
    val progress = if (motion.animated) animated else if (visible) 1f else 0f
    val content = shown
    if (content != null && (visible || progress > 0f)) {
        Box(
            modifier.graphicsLayer {
                translationY = size.height * motion.fromHeightFraction * (1f - progress)
                alpha = progress
            },
        ) {
            FeedbackPanel(state = content, host = host, xpGain = content.xpGain, onAskAi = onAskAi)
        }
    }
}
