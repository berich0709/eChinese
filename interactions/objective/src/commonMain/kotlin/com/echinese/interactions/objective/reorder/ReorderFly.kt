package com.echinese.interactions.objective.reorder

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.engine.step.api.StepHost

/** 一次从候选池飞入答案线的记录：起点是点击时候选池词块在根坐标里的位置。 */
internal data class ReorderPendingFly(val tokenId: String, val from: Offset)

/**
 * 组句飞入动画的现场状态（只属于当前这道题的组合，不是全局单例）：
 * - [poolPositions] 记候选池每个词块的根坐标，点击时取起点；
 * - [pending] 是刚点进答案线、等待落位测出后进行飞入的那个词块。
 */
internal class ReorderFlyTracker {
    val poolPositions: MutableMap<String, Offset> = mutableMapOf()

    var pending: ReorderPendingFly? by mutableStateOf(null)
        private set

    /** 动效关闭（MotionSpec Off）时不做飞入，直接落到答案线。 */
    fun start(tokenId: String, from: Offset?, spec: MotionSpec) {
        if (spec.stepSwap.durationMillis <= 0 || from == null) return
        pending = ReorderPendingFly(tokenId, from)
    }

    fun finish(tokenId: String) {
        if (pending?.tokenId == tokenId) pending = null
    }

    fun cancel() {
        pending = null
    }
}

/**
 * 答案线上的一个词块：若它是刚点进来的，就按现有动效分级 [MotionSpec.stepSwap] 做飞入。
 * - Full：从候选池原位位移到答案槽（时长取 [MotionSpec.stepSwap]）；
 * - Reduced：不位移，只做一次短促淡入；
 * - Off：不进入 pending，直接显示终态。
 *
 * 位置测量放在外层 Box（不受位移影响），位移只作用在内层词块上，避免目标坐标每帧变化。
 */
@Composable
internal fun FlyInAnswerToken(
    token: ReorderToken,
    enabled: Boolean,
    clickLabel: String,
    mark: ReorderMark,
    host: StepHost,
    tracker: ReorderFlyTracker,
    spec: MotionSpec,
    onClick: () -> Unit,
) {
    val pending = tracker.pending?.takeIf { it.tokenId == token.id }
    var destination by remember(token.id) { mutableStateOf<Offset?>(null) }
    val progress = remember(token.id) { Animatable(if (pending == null) 1f else 0f) }

    LaunchedEffect(pending?.from, destination, spec) {
        val from = pending?.from
        val to = destination
        if (from == null || to == null) return@LaunchedEffect
        progress.snapTo(0f)
        if (spec.stepSwap.durationMillis > 0) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(spec.stepSwap.durationMillis, easing = LinearOutSlowInEasing),
            )
        } else {
            progress.snapTo(1f)
        }
        tracker.finish(token.id)
    }

    Box(Modifier.onGloballyPositioned { destination = it.positionInRoot() }) {
        ReorderTokenChip(
            token = token,
            enabled = enabled,
            clickLabel = clickLabel,
            mark = mark,
            host = host,
            modifier = if (pending == null) {
                Modifier
            } else {
                Modifier.graphicsLayer {
                    val from = pending.from
                    val to = destination
                    if (to == null) {
                        alpha = 0f
                    } else if (spec.level == MotionLevel.Full) {
                        val delta = from - to
                        val remaining = 1f - progress.value.coerceIn(0f, 1f)
                        translationX = delta.x * remaining
                        translationY = delta.y * remaining
                    } else {
                        // Reduced：保留短促的状态过渡，不做位移。
                        alpha = progress.value.coerceIn(0f, 1f)
                    }
                }
            },
            onClick = {
                tracker.cancel()
                onClick()
            },
        )
    }
}
