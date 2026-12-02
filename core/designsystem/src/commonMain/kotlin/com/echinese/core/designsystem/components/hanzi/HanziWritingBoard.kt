package com.echinese.core.designsystem.components.hanzi

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.syllabus.StrokeShape

/*
 * 汉字书写板（B-7）：一个字的「笔顺 → 描红 → 默写」三步，一屏内用胶囊切换。
 *
 * - 笔顺：复用 [StrokeOrderView]（田字格 + 灰色全字模板 + 逐笔播放）；
 * - 描红：田字格 + 灰色笔画模板，手指 / 鼠标沿模板写，墨色笔迹；
 * - 默写：同样的田字格，不画模板，凭记忆写。
 *
 * 组件只画书写区和切换按钮，不判分、不上报；文案由调用方从 LocalStrings 取好传入。
 * 颜色、圆角、间距全部取 LocalTokens；不做持续动画（播放走 StrokeOrderView 的 MotionLevel 分级）。
 * 笔画数据为空时不画（与字详情的笔顺卡一致）。
 */

/** 书写板的三个步骤。 */
enum class HanziWritingStep { Order, Trace, Write }

/** 书写板的界面文案；调用方先本地化（designsystem 不写死任何字符串）。 */
@Immutable
data class HanziWritingLabels(
    val order: String,
    val trace: String,
    val write: String,
    val play: String,
    val traceHint: String,
    val writeHint: String,
    val clear: String,
)

/** 田字格边长（与 StrokeOrderView 的原型 .tzg 260dp 一致）。 */
private val HanziBoardSize = 260.dp

/** 笔迹采样间距（0–100 坐标）：太密会让低端机每帧重算整条路径。 */
private const val INK_SAMPLE_GAP = 0.8f

/**
 * 三步书写板。入口默认在「笔顺」，点胶囊切到描红 / 默写；[initialStep] 供截图测试直接落到某一步。
 * 保持一屏：笔顺区域与田字格同尺寸，切换时卡片高度基本不变。
 */
@Composable
fun HanziWritingBoard(
    hanzi: String,
    pinyin: String,
    strokes: List<StrokeShape>,
    labels: HanziWritingLabels,
    modifier: Modifier = Modifier,
    initialStep: HanziWritingStep = HanziWritingStep.Order,
) {
    if (strokes.isEmpty()) return
    val t = LocalTokens.current
    var step by remember(hanzi) { mutableStateOf(initialStep) }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        if (pinyin.isNotBlank()) {
            EText(text = pinyin, style = TextStyles.Pinyin, color = t.colors.brandInk, maxLines = 1)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            StepChip(labels.order, step == HanziWritingStep.Order) { step = HanziWritingStep.Order }
            StepChip(labels.trace, step == HanziWritingStep.Trace) { step = HanziWritingStep.Trace }
            StepChip(labels.write, step == HanziWritingStep.Write) { step = HanziWritingStep.Write }
        }
        when (step) {
            HanziWritingStep.Order -> StrokeOrderView(
                strokes = strokes,
                playLabel = labels.play,
                modifier = Modifier.fillMaxWidth(),
            )

            HanziWritingStep.Trace -> {
                HanziInkPad(strokes = strokes, showTemplate = true, clearLabel = labels.clear)
                EText(text = labels.traceHint, style = TextStyles.Small, color = t.colors.muted)
            }

            HanziWritingStep.Write -> {
                HanziInkPad(strokes = strokes, showTemplate = false, clearLabel = labels.clear)
                EText(text = labels.writeHint, style = TextStyles.Small, color = t.colors.muted)
            }
        }
    }
}

/** 步骤胶囊：选中的用品牌色，未选中的灰色；点一下切到那一步。 */
@Composable
private fun StepChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Chip(
        text = text,
        tone = if (selected) ChipTone.Brand else ChipTone.Grey,
        onClick = onClick,
    )
}

/**
 * 描红 / 默写用的田字格：灰色模板（描红）或空白（默写）+ 手写笔迹。
 * 笔迹只存在本组件内，切换步骤或离开页面就清空；「重写」清掉笔迹。
 */
@Composable
private fun HanziInkPad(
    strokes: List<StrokeShape>,
    showTemplate: Boolean,
    clearLabel: String,
) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.xs)
    val renders = remember(strokes) { strokes.map { it.toRenderPath() } }
    var ink by remember(showTemplate) { mutableStateOf<List<List<Offset>>>(emptyList()) }
    var current by remember(showTemplate) { mutableStateOf<List<Offset>>(emptyList()) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        Box(
            Modifier
                .size(HanziBoardSize)
                .clip(shape)
                .background(t.colors.gridPaper, shape)
                .border(3.dp, t.colors.gridBorder, shape)
                .pointerInput(showTemplate) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            current = listOf(offset.toGrid(size.width.toFloat(), size.height.toFloat()))
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val point = change.position.toGrid(size.width.toFloat(), size.height.toFloat())
                            val last = current.lastOrNull()
                            if (last == null || squaredDistance(last, point) >= INK_SAMPLE_GAP * INK_SAMPLE_GAP) {
                                current = current + point
                            }
                        },
                        onDragEnd = {
                            if (current.isNotEmpty()) ink = ink + listOf(current)
                            current = emptyList()
                        },
                        onDragCancel = {
                            if (current.isNotEmpty()) ink = ink + listOf(current)
                            current = emptyList()
                        },
                    )
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                withTransform({ scale(size.width / 100f, size.height / 100f, pivot = Offset.Zero) }) {
                    drawGrid(t.colors.gridLine)
                    if (showTemplate) renders.forEach { render -> drawStroke(render, t.colors.line) }
                    (ink + listOf(current)).forEach { points -> drawInk(points, t.colors.brand) }
                }
            }
        }
        Chip(
            text = clearLabel,
            tone = ChipTone.Grey,
            icon = EIcons.Sync,
            onClick = {
                ink = emptyList()
                current = emptyList()
            },
        )
    }
}

/** 鼠标 / 手指坐标 → 田字格 0–100 坐标。 */
private fun Offset.toGrid(width: Float, height: Float): Offset =
    Offset(
        x = (x / width.coerceAtLeast(1f) * 100f).coerceIn(0f, 100f),
        y = (y / height.coerceAtLeast(1f) * 100f).coerceIn(0f, 100f),
    )

private fun squaredDistance(a: Offset, b: Offset): Float {
    val dx = a.x - b.x
    val dy = a.y - b.y
    return dx * dx + dy * dy
}

/** 墨迹：与描红插件相同的 9 单位笔宽（[strokeStyle]），单点画圆点。 */
private fun DrawScope.drawInk(points: List<Offset>, color: Color) {
    if (points.isEmpty()) return
    if (points.size == 1) {
        drawCircle(color, radius = 4.5f, center = points.first())
        return
    }
    val path = Path().apply {
        moveTo(points.first().x, points.first().y)
        points.drop(1).forEach { point -> lineTo(point.x, point.y) }
    }
    drawPath(path, color, style = strokeStyle())
}
