package com.echinese.core.designsystem.components.hanzi

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.syllabus.StrokeShape
import kotlinx.coroutines.delay

/** 截图 / 交互测试定位田字格与播放按钮。 */
internal const val StrokeOrderCanvasTag = "hanzi.stroke_order.canvas"
internal const val StrokeOrderPlayTag = "hanzi.stroke_order.play"

/** 每一笔的上色间隔（550ms，按笔画依次叠加；Off 档位不逐笔，直接显示全部）。 */
private const val StrokeStepMillis = 550L

/** 田字格边长（原型 .tzg 260dp）。 */
private val StrokeOrderGridSize = 260.dp

/**
 * 静态笔顺播放（P19 字详情的笔顺卡）：田字格 + 灰色全字模板，点「播放」后按书写顺序逐笔上色。
 *
 * - 几何与画法照搬描红插件（0–100 坐标、SVG path 优先、median 折线兜底），但不含手势和墨迹，
 *   因此 designsystem 不需要依赖 interactions；
 * - 动效走 [LocalMotion] + [MotionSpec]：[MotionLevel.Off] 时点播放直接显示全部笔画，
 *   Full / Reduced 每 550ms 叠一笔；
 * - 颜色、圆角、间距全部取 [LocalTokens]；按钮文案由调用方从 LocalStrings 取好传入。
 * [strokes] 为空（没有笔顺数据）时什么都不画。
 */
@Composable
fun StrokeOrderView(
    strokes: List<StrokeShape>,
    playLabel: String,
    modifier: Modifier = Modifier,
) {
    if (strokes.isEmpty()) return
    val t = LocalTokens.current
    val motion = LocalMotion.current
    val spec = remember(motion) { MotionSpec.of(motion) }
    val renders = remember(strokes) { strokes.map { it.toRenderPath() } }
    var shown by remember(strokes) { mutableIntStateOf(0) }
    var playTick by remember(strokes) { mutableIntStateOf(0) }

    // 播放一次：Off 档位不逐笔动画，直接到终态；其余档位每 550ms 上一笔。
    LaunchedEffect(playTick, spec, renders) {
        if (playTick == 0) return@LaunchedEffect
        shown = 0
        if (spec.level == MotionLevel.Off) {
            shown = renders.size
            return@LaunchedEffect
        }
        renders.indices.forEach { index ->
            delay(StrokeStepMillis)
            shown = index + 1
        }
    }

    val shape = RoundedCornerShape(t.radii.xs)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        Box(
            Modifier
                .size(StrokeOrderGridSize)
                .clip(shape)
                .background(t.colors.gridPaper, shape)
                .border(3.dp, t.colors.gridBorder, shape)
                .testTag(StrokeOrderCanvasTag),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                withTransform({ scale(size.width / 100f, size.height / 100f, pivot = Offset.Zero) }) {
                    drawGrid(t.colors.gridLine)
                    // 灰色全字模板：所有笔画先铺一层；播放到的笔画再叠品牌色。
                    renders.forEach { drawStroke(it, t.colors.line) }
                    renders.take(shown).forEach { drawStroke(it, t.colors.brand) }
                }
            }
        }
        Chip(
            text = playLabel,
            modifier = Modifier.testTag(StrokeOrderPlayTag),
            tone = ChipTone.Brand,
            icon = EIcons.Sync,
            onClick = { playTick++ },
        )
    }
}
