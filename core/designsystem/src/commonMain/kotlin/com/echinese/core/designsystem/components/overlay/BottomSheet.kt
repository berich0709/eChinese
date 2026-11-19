package com.echinese.core.designsystem.components.overlay

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * 通用底部面板（原型 .dim + .sheet）：全屏遮罩、26dp 顶部圆角、拖动把手。
 * 点遮罩调用 [onDismiss]；点面板内部不会穿透到遮罩。
 *
 * 出现时按 [MotionSpec.overlay] 播放：遮罩在 `scrimMillis` 内淡入、面板在 `sheetMillis` 内从屏幕底部上滑；
 * [visible] 变 false 时先反向播放退场动画，播完才移出组合（调用方不需要额外处理）。
 * MotionLevel.Off 时两者都是 0，直接显示终态。
 *
 * 面板最大高度是屏幕的 88%，[content] 超出时在面板内垂直滚动。标题、列表等内容由调用方提供
 * （文案来自 LocalStrings，组件本身不写死任何字符串）。
 */
@Composable
fun BottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val level = LocalMotion.current
    val overlay = remember(level) { MotionSpec.of(level).overlay }
    // 关闭时保留组合直到退场动画播完，避免调用方切换 visible 时面板瞬间消失。
    var kept by remember { mutableStateOf(visible) }
    if (!visible && !kept) return

    val scrim = remember { Animatable(if (overlay.scrimMillis > 0) 0f else 1f) }
    val sheet = remember { Animatable(if (overlay.sheetMillis > 0) 0f else 1f) }
    LaunchedEffect(visible, overlay) {
        if (visible) {
            kept = true
            coroutineScope {
                launch { scrim.animateToTarget(1f, overlay.scrimMillis) }
                launch { sheet.animateToTarget(1f, overlay.sheetMillis) }
            }
        } else {
            coroutineScope {
                launch { scrim.animateToTarget(0f, overlay.scrimMillis) }
                launch { sheet.animateToTarget(0f, overlay.sheetMillis) }
            }
            kept = false
        }
    }

    val t = LocalTokens.current
    val shape = RoundedCornerShape(topStart = t.radii.sheet, topEnd = t.radii.sheet)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val maxSheetHeight = sheetMaxHeight(maxHeight)
        // 上滑距离取面板自身高度：面板顶边从屏幕底边滑入。首帧还没量到高度时先用屏幕高度兜底（同样在屏幕外）。
        var sheetHeight by remember { mutableIntStateOf(0) }
        // 遮罩：只有它响应「点空白关闭」，面板自身用 blockSheetTaps 挡住，避免点面板也关闭。
        // 退场时遮罩已不可点，alpha 由 overlay.scrimMillis 控制。
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrim.value.coerceIn(0f, 1f) }
                .background(t.colors.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = visible,
                    onClick = onDismiss,
                ),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .onSizeChanged { sheetHeight = it.height }
                .graphicsLayer {
                    // 体感规范：Full 上滑；Reduced 只淡入不位移；Off 时 sheet 一开始就是 1
                    if (level == MotionLevel.Full) {
                        val travel = if (sheetHeight > 0) sheetHeight.toFloat() else maxHeight.toPx()
                        translationY = travel * (1f - sheet.value)
                    } else {
                        alpha = sheet.value
                    }
                }
                .clip(shape)
                .background(t.colors.card)
                .blockSheetTaps()
                .padding(
                    top = t.spacing.md,
                    start = t.spacing.page,
                    end = t.spacing.page,
                    bottom = t.spacing.xxl,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .width(OverlayDefaults.HandleWidth)
                    .height(OverlayDefaults.HandleHeight)
                    .clip(RoundedCornerShape(OverlayDefaults.HandleHeight / 2))
                    .background(t.colors.line),
            )
            Spacer(Modifier.height(t.spacing.lg))
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                content = content,
            )
        }
    }
}

/** 面板 / 遮罩的动画：时长取自 [com.echinese.core.designsystem.motion.OverlayMotion]，0 时直接到目标。 */
private suspend fun Animatable<Float, AnimationVector1D>.animateToTarget(target: Float, durationMillis: Int) {
    when {
        value == target -> Unit
        durationMillis <= 0 -> snapTo(target)
        else -> animateTo(target, tween(durationMillis, easing = LinearOutSlowInEasing))
    }
}

/**
 * 在面板表面放一个常驻的 pointer input 节点：命中测试会停在面板上，不会落到后面的遮罩，
 * 因此点标题、按钮之间的空白处不会误触「关闭」。子节点（滚动、按钮）仍然优先收到事件。
 */
private fun Modifier.blockSheetTaps(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent()
        }
    }
}
