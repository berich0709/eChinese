package com.echinese.core.designsystem.components.seal

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.components.text.resolveFontFamily
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.theme.LocalSerifFont
import com.echinese.core.designsystem.theme.LocalUiFont
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Palette
import com.echinese.core.designsystem.tokens.SealStyle

/** 印章外形：方形（课成、定级）或圆形（通过 / 未通过）。 */
enum class SealShape { Square, Round }

/** 印章语义：通过 / 完成用 [Pass]，未通过用 [Fail]；两者都不能用红色表示通过。 */
enum class SealTone { Pass, Fail }

/**
 * 印章语义色：Pass 取皮肤 `seal`（绿 = 完成 / 通过），Fail 取皮肤 `sealFail`（朱砂 = 未通过）。
 * 独立成纯函数，单测直接断言 tone → 颜色。
 */
internal fun sealColor(tone: SealTone, colors: Palette): Color = when (tone) {
    SealTone.Pass -> colors.seal
    SealTone.Fail -> colors.sealFail
}

private val SealBaseSize = 64.dp
private const val SealRotation = -6f
private const val TextAreaFractionSquare = 0.72f
private const val TextAreaFractionRound = 0.70f
private const val TextHeightFraction = 0.70f
private const val MinFontSp = 6f
private const val FontStepSp = 1f
private const val LineHeightFactor = 1.12f
private const val ShortTextChars = 5
private const val ShortNoSpaceChars = 8
private const val MultiLineLimit = 2

/** 印章文字可用边长比例：方形给四角回纹留位，圆形避开边缘；纯函数方便截图与单测预期。 */
internal fun sealTextAreaFraction(shape: SealShape): Float = when (shape) {
    SealShape.Square -> TextAreaFractionSquare
    SealShape.Round -> TextAreaFractionRound
}

/**
 * 印章文字最多占几行：短文案（「课成」「未通过」「HSK 3」等）保持一行，
 * 长文案 / 带空格的英文（LESSON DONE）才折两行，避免圆章里出现单字孤行。
 */
internal fun sealMaxLines(text: String): Int {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return 1
    if (trimmed.length <= ShortTextChars) return 1
    val hasWhitespace = trimmed.any { it.isWhitespace() }
    return if (!hasWhitespace && trimmed.length <= ShortNoSpaceChars) 1 else MultiLineLimit
}

/**
 * 印章（规范第 5、6、8 节）：按 [shape] 画方形 / 圆形，按 [tone] 取通过绿 / 未通过朱砂，
 * 按皮肤的 `sealStyle` 画两种静态矢量样式（业务组件不写皮肤分支）：
 * - [SealStyle.JadeGold]：立体底边 + 金色描边 + 四角回纹；
 * - [SealStyle.CarvedInk]：微残边刀刻 + 宣纸底纹与洒金。
 *
 * 规范里的 Lottie、粒子、扫光这次不做；[LocalMotion] 非 Off 时只有一次 200ms 落章缩放（见 `MotionSpec.seal`）。
 * [text] 由调用方传入已经本地化的界面文案（课成 / LESSON DONE、通过、未通过），组件本身不写死文案；
 * 文字按可用区域自动缩放（最多两行），确保印尼语等更长文案不被截断。整体旋转 -6° 保持印章感。
 */
@Composable
fun Seal(
    text: String,
    shape: SealShape = SealShape.Square,
    tone: SealTone = SealTone.Pass,
    size: Dp = SealBaseSize,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val c = t.colors
    val motion = LocalMotion.current
    val sealMotion = remember(motion) { MotionSpec.of(motion).seal }
    val scale = remember { Animatable(if (sealMotion.animated) sealMotion.startScale else 1f) }
    val sheen = remember { Animatable(-0.5f) }
    LaunchedEffect(sealMotion) {
        if (sealMotion.animated && sealMotion.durationMillis > 0) {
            scale.snapTo(sealMotion.startScale)
            sheen.snapTo(-0.4f)
            scale.animateTo(1f, tween(sealMotion.durationMillis, easing = FastOutSlowInEasing))
            sheen.animateTo(1.45f, tween(420, easing = FastOutSlowInEasing))
        } else {
            scale.snapTo(1f)
            sheen.snapTo(-0.5f)
        }
    }

    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val uiFont = LocalUiFont.current
    val serifFont = LocalSerifFont.current
    val fontFamily = remember(uiFont, serifFont) { resolveFontFamily(FontFamily.Serif, uiFont, serifFont) }
    val lipHeight = size * sealLipFraction(t.sealStyle)
    val faceHeight = size - lipHeight
    val maxLines = remember(text) { sealMaxLines(text) }
    val textStyle = remember(text, size, shape, t.sealStyle, measurer, fontFamily, density, maxLines) {
        val widthPx = with(density) { (size * sealTextAreaFraction(shape)).roundToPx() }
        val heightPx = with(density) { (faceHeight * TextHeightFraction).roundToPx() }
        val maxFont = TextStyles.HanziM.fontSize * (size.value / SealBaseSize.value).coerceAtLeast(0.1f)
        fitSealTextStyle(measurer, text, fontFamily, widthPx, heightPx, maxFont, maxLines)
    }
    val horizontalPadding = size * (1f - sealTextAreaFraction(shape)) / 2f
    val verticalPadding = faceHeight * (1f - TextHeightFraction) / 2f

    Box(
        modifier
            .size(size)
            .graphicsLayer {
                rotationZ = SealRotation
                scaleX = scale.value
                scaleY = scale.value
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val activeSheen = if (sealMotion.animated && sheen.value in -0.35f..1.35f) sheen.value else null
            drawSeal(tokens = t, tone = tone, shape = shape, sheenProgress = activeSheen)
        }
        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = lipHeight)
                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            contentAlignment = Alignment.Center,
        ) {
            EText(
                text = text,
                style = textStyle,
                color = c.onBrand,
                align = TextAlign.Center,
                maxLines = maxLines,
            )
        }
    }
}

/** 在可用宽高内找最大的字号（最多两行），返回可直接给 EText 的样式；找不到时退回最小字号。 */
private fun fitSealTextStyle(
    measurer: TextMeasurer,
    text: String,
    fontFamily: FontFamily?,
    maxWidthPx: Int,
    maxHeightPx: Int,
    maxFont: TextUnit,
    maxLines: Int,
): TextStyle {
    val maxSp = maxFont.value.coerceAtLeast(MinFontSp)
    var fontSp = maxSp
    while (fontSp >= MinFontSp) {
        val style = sealTextStyle(fontSp, fontFamily)
        val layout = measurer.measure(
            text = text,
            style = style,
            overflow = TextOverflow.Clip,
            softWrap = true,
            maxLines = maxLines,
            constraints = Constraints(maxWidth = maxWidthPx.coerceAtLeast(1)),
        )
        if (!layout.hasVisualOverflow && layout.size.height <= maxHeightPx) return style
        fontSp -= FontStepSp
    }
    return sealTextStyle(MinFontSp, fontFamily)
}

private fun sealTextStyle(fontSizeSp: Float, fontFamily: FontFamily?): TextStyle = TextStyle(
    fontFamily = fontFamily ?: FontFamily.Serif,
    fontWeight = FontWeight.Black,
    fontSize = fontSizeSp.sp,
    lineHeight = (fontSizeSp * LineHeightFactor).sp,
    textAlign = TextAlign.Center,
)
