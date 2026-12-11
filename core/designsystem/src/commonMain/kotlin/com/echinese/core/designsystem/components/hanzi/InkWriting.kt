package com.echinese.core.designsystem.components.hanzi

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlinx.coroutines.delay

/*
 * 课程加载动画（PF-3）：纸墨风格的田字格，用墨色按笔顺写出「学」。
 *
 * - Full：逐笔描出（一笔 140ms、笔间 40ms），写完停 400ms 后淡出重写，最多 3 遍；
 * - Reduced：整字直接淡入 110ms，不逐笔；
 * - Off：直接显示完整字。
 *
 * 动画用 LaunchedEffect + Animatable 驱动有限次数，不用 infiniteTransition；档位只读 LocalMotion。
 * 颜色全部取 LocalTokens；「网络较慢」提示取 DesignStrings，其余文案由调用方传入。
 */

/** 截图 / 交互测试定位写字动画。 */
internal const val InkWritingTag = "hanzi.ink_writing"

/** 田字格边长（原型 .tzg 为 260dp，加载动画按任务书缩到 72dp）。 */
private val InkGridSize = 72.dp

/** 笔画的坐标空间是 0–100（与描红 / 笔顺卡一致）。 */
private const val InkGridCoordinates = 100f

/** 一笔的宽度（dp）和圆头、圆角。 */
private val InkStrokeWidth = 7.dp

private const val INK_PASSES = 3
private const val INK_STROKE_MILLIS = 140
private const val INK_STROKE_GAP_MILLIS = 40L
private const val INK_HOLD_MILLIS = 400L
private const val INK_REDUCED_FADE_MILLIS = 110
private const val INK_SLOW_HINT_MILLIS = 3_000L

/**
 * 「学」的笔顺（Claude 提供，0–100 坐标，按书写顺序）：
 * 点、点、撇、点、横钩、横撇、弯钩、横。
 */
private val InkHanziStrokes: List<List<Offset>> = listOf(
    listOf(Offset(30f, 12f), Offset(36f, 22f)),
    listOf(Offset(47f, 9f), Offset(51f, 19f)),
    listOf(Offset(70f, 6f), Offset(61f, 20f)),
    listOf(Offset(18f, 30f), Offset(22f, 41f)),
    listOf(Offset(22f, 32f), Offset(80f, 32f), Offset(75f, 42f)),
    listOf(Offset(33f, 48f), Offset(64f, 48f), Offset(51f, 60f)),
    listOf(Offset(51f, 60f), Offset(53f, 90f), Offset(45f, 88f)),
    listOf(Offset(15f, 72f), Offset(85f, 72f)),
)

/** 72dp 上的田字格：外框 + 虚线横竖中线（中线用 colors.line，见任务书 ①）。 */
private fun DrawScope.drawInkGrid(color: Color) {
    val width = 1.dp.toPx() / (size.minDimension / InkGridCoordinates)
    val half = width / 2f
    drawRect(
        color = color,
        topLeft = Offset(half, half),
        size = Size(InkGridCoordinates - width, InkGridCoordinates - width),
        style = Stroke(width = width),
    )
    val dash = PathEffect.dashPathEffect(floatArrayOf(3f, 3f))
    drawLine(color, Offset(InkGridCoordinates / 2f, 0f), Offset(InkGridCoordinates / 2f, InkGridCoordinates), width, pathEffect = dash)
    drawLine(color, Offset(0f, InkGridCoordinates / 2f), Offset(InkGridCoordinates, InkGridCoordinates / 2f), width, pathEffect = dash)
}

/** 一笔的折线路径和总长度（长度用于 PathMeasure 截取进展）。 */
private class InkStrokeGeometry(val path: Path, val length: Float)

private fun inkStrokeGeometry(points: List<Offset>): InkStrokeGeometry {
    val path = Path().apply {
        moveTo(points.first().x, points.first().y)
        points.drop(1).forEach { point -> lineTo(point.x, point.y) }
    }
    val measure = PathMeasure().apply { setPath(path, false) }
    return InkStrokeGeometry(path, measure.length)
}

/**
 * 写字动画的可观察状态。组件内部每换一档动效新建一份；单测按虚拟时间断言
 * 「最多 3 遍」「停在写好的字上」。
 */
internal class InkWritingState {
    internal val alpha = Animatable(0f)
    internal val strokeProgress = Animatable(0f)

    /** 当前是第几遍（0 起）；Reduced / Off 直接是最后一遍。 */
    internal var pass by mutableIntStateOf(0)

    /** 当前这一遍已经完整画完的笔数。 */
    internal var drawn by mutableIntStateOf(0)

    /** 已经写完的遍数（1–3）；动画结束后不再增长。 */
    internal var passesWritten by mutableIntStateOf(0)

    internal suspend fun drive(level: MotionLevel, rewriteFadeMillis: Int) {
        when (level) {
            MotionLevel.Off -> showComplete()
            MotionLevel.Reduced -> {
                pass = INK_PASSES - 1
                drawn = InkHanziStrokes.size
                strokeProgress.snapTo(1f)
                alpha.snapTo(0f)
                alpha.animateTo(1f, tween(INK_REDUCED_FADE_MILLIS, easing = LinearOutSlowInEasing))
                passesWritten = 1
            }

            MotionLevel.Full -> repeat(INK_PASSES) { round ->
                pass = round
                drawn = 0
                strokeProgress.snapTo(0f)
                alpha.snapTo(1f)
                InkHanziStrokes.indices.forEach { index ->
                    strokeProgress.snapTo(0f)
                    strokeProgress.animateTo(1f, tween(INK_STROKE_MILLIS, easing = LinearEasing))
                    drawn = index + 1
                    if (index < InkHanziStrokes.lastIndex) delay(INK_STROKE_GAP_MILLIS)
                }
                delay(INK_HOLD_MILLIS)
                passesWritten = round + 1
                // 最后一遍写完就停在这个字上，不再淡出。
                if (round < INK_PASSES - 1) {
                    alpha.animateTo(0f, tween(rewriteFadeMillis, easing = LinearOutSlowInEasing))
                }
            }
        }
    }

    private suspend fun showComplete() {
        pass = INK_PASSES - 1
        drawn = InkHanziStrokes.size
        strokeProgress.snapTo(1f)
        alpha.snapTo(1f)
        passesWritten = 1
    }
}

/**
 * 课程加载时的毛笔写字动画：72dp 田字格 + 墨色「学」。
 *
 * [caption] 由调用方从 LocalStrings 取好传入（通常为 `ds.loading.preparing`）；显示超过 3 秒后，
 * 组件自动在下方补一行 `ds.loading.slow`。动效走 [LocalMotion]：Full 逐笔写，Reduced 整字淡入，
 * Off 直接显示完整字。
 *
 * [backdrop] 为 true 时在写字和文案下面垫一块不透明底板（卡片色、圆角 radii.lg、四周留白 spacing.lg，
 * 宽度包住内容），用于叠在骨架上的加载态，避免田字格与骨架线条互相透出；单独使用时保持透明。
 */
@Composable
fun InkWritingLoader(
    modifier: Modifier = Modifier,
    caption: String? = null,
    backdrop: Boolean = false,
) {
    val level = LocalMotion.current
    val state = remember(level) { InkWritingState() }
    InkWritingLoader(
        modifier = modifier,
        caption = caption,
        level = level,
        state = state,
        backdrop = backdrop,
    )
}

/** 公共入口的内部重载：测试可以注入 [state]，按虚拟时间观察动画。 */
@Composable
internal fun InkWritingLoader(
    modifier: Modifier,
    caption: String?,
    level: MotionLevel,
    state: InkWritingState,
    backdrop: Boolean = false,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val spec = remember(level) { MotionSpec.of(level) }
    var slowNetwork by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(INK_SLOW_HINT_MILLIS)
        slowNetwork = true
    }
    // 重写之间的淡出没有单独规格，复用「骨架 → 内容」的淡出时长；逐笔时长由任务书 ① 固定。
    LaunchedEffect(state, level, spec) { state.drive(level, spec.overlay.contentFadeMillis) }

    val geometry = remember { InkHanziStrokes.map(::inkStrokeGeometry) }
    val measure = remember { PathMeasure() }
    val segment = remember { Path() }

    val body: @Composable (Modifier) -> Unit = { bodyModifier ->
        Column(
            modifier = bodyModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            Canvas(Modifier.size(InkGridSize).clipToBounds().testTag(InkWritingTag)) {
                val unit = size.minDimension / InkGridCoordinates
                if (unit <= 0f) return@Canvas
                val ink = t.colors.ink.copy(alpha = t.colors.ink.alpha * state.alpha.value)
                val strokeStyle = Stroke(
                    width = InkStrokeWidth.toPx() / unit,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                )
                withTransform({ scale(unit, unit, pivot = Offset.Zero) }) {
                    drawInkGrid(t.colors.line)
                    geometry.forEachIndexed { index, stroke ->
                        when {
                            index < state.drawn -> drawPath(stroke.path, ink, style = strokeStyle)
                            index == state.drawn && state.strokeProgress.value > 0f -> {
                                measure.setPath(stroke.path, false)
                                segment.reset()
                                val end = stroke.length * state.strokeProgress.value.coerceIn(0f, 1f)
                                if (measure.getSegment(0f, end, segment, true)) {
                                    drawPath(segment, ink, style = strokeStyle)
                                }
                            }
                        }
                    }
                }
            }
            if (!caption.isNullOrBlank()) {
                EText(
                    text = caption,
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    align = TextAlign.Center,
                )
            }
            if (slowNetwork) {
                EText(
                    text = strings["ds.loading.slow"],
                    style = TextStyles.Micro,
                    color = t.colors.muted,
                    align = TextAlign.Center,
                )
            }
        }
    }

    if (backdrop) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(t.radii.lg))
                .background(t.colors.card)
                .padding(t.spacing.lg),
        ) {
            body(Modifier)
        }
    } else {
        body(modifier)
    }
}
