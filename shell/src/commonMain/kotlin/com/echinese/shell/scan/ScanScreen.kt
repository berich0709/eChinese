package com.echinese.shell.scan

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.tokens.LocalTokens

/** 扫码页的界面状态。处理中 / 错误 / Toast 都由它表达，界面只读。 */
internal data class ScanUiState(
    val input: String = "",
    val busy: Boolean = false,
    val error: Boolean = false,
    /** 平台壳没有扫码能力（P0-3）：提示「暂不支持扫码」，手动输入仍可用。 */
    val unsupported: Boolean = false,
    val messageKey: String? = null,
) {
    /** 输入为空时「加入」禁用；处理中也不允许重复提交。 */
    val canSubmit: Boolean get() = input.isNotBlank() && !busy
}

/**
 * 扫码页（原型 #s-scan）：深色取景框、说明、底部白色手动输入卡。
 *
 * 只读 [state]，所有事件通过回调往上送。取景框四角是静态绘制；扫描线只在完整动效档位
 * 播放，Reduced / Off 时停在顶部（低端机 / 省流量不跑持续动画）。
 */
@Composable
internal fun ScanScreen(
    state: ScanUiState,
    onInput: (String) -> Unit,
    onSubmit: () -> Unit,
    onScanFrame: () -> Unit,
    onBack: () -> Unit,
    onDismissToast: () -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val background = remember(t.colors.ink, t.colors.ink2) {
        Brush.radialGradient(listOf(t.colors.ink2, t.colors.ink))
    }
    Box(Modifier.fillMaxSize().background(background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Spacer(Modifier.height(t.spacing.xxl))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    icon = EIcons.X,
                    contentDescription = strings["scan.close"],
                    onClick = onBack,
                    tint = t.colors.onBrand,
                )
            }
            Spacer(Modifier.height(72.dp))
            ScanFrame(
                motion = LocalMotion.current,
                onClick = onScanFrame,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(28.dp))
            EText(
                text = strings[if (state.unsupported) "scan.unsupported" else "scan.hint"],
                modifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp),
                style = TextStyles.Body,
                color = t.colors.onBrand,
                align = TextAlign.Center,
            )
            Spacer(Modifier.weight(1f))
            ManualCodeCard(
                state = state,
                onInput = onInput,
                onSubmit = onSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = t.spacing.lg)
                    .padding(bottom = t.spacing.xxl),
            )
        }
        Toast(
            message = state.messageKey?.let { strings[it] }.orEmpty(),
            visible = state.messageKey != null,
            onDismiss = onDismissToast,
        )
    }
}

/**
 * 取景框：四个 44dp 的圆角白角 + 中间的扫描线。
 * 动画只在 [MotionLevel.Full] 时跑；Reduced / Off 直接停在顶部 20dp。
 */
@Composable
private fun ScanFrame(
    motion: MotionLevel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val progress = remember { Animatable(0f) }
    LaunchedEffect(motion) {
        if (motion != MotionLevel.Full) {
            progress.snapTo(0f)
            return@LaunchedEffect
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2_000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        )
    }
    Box(
        modifier
            .size(250.dp)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val strokeWidth = 5.dp.toPx()
            val cornerLength = 44.dp.toPx()
            val cornerRadius = 18.dp.toPx()
            val frameColor = t.colors.onBrand
            val style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(topLeftCorner(cornerLength, cornerRadius), frameColor, style = style)
            drawPath(topRightCorner(size.width, cornerLength, cornerRadius), frameColor, style = style)
            drawPath(bottomLeftCorner(size.height, cornerLength, cornerRadius), frameColor, style = style)
            drawPath(bottomRightCorner(size.width, size.height, cornerLength, cornerRadius), frameColor, style = style)

            val startX = 16.dp.toPx()
            val endX = size.width - startX
            val topY = 20.dp.toPx()
            val bottomY = size.height - 20.dp.toPx() - 3.dp.toPx()
            val lineY = topY + (bottomY - topY) * progress.value
            val lineColor = t.colors.brand
            drawLine(
                color = lineColor.copy(alpha = 0.18f),
                start = Offset(startX, lineY),
                end = Offset(endX, lineY),
                strokeWidth = 9.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = lineColor,
                start = Offset(startX, lineY),
                end = Offset(endX, lineY),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

/** 底部白色手动输入卡：标题 + 输入框 + 主按钮；错误时在下方显示一行红字。 */
@Composable
private fun ManualCodeCard(
    state: ScanUiState,
    onInput: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    ECard(
        modifier = modifier,
        borderColor = t.colors.card,
        background = t.colors.card,
        radius = t.radii.xxl,
        padding = PaddingValues(18.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            EText(
                text = strings["scan.manual_title"],
                style = TextStyles.Title,
                color = t.colors.ink,
                maxLines = 1,
            )
            Spacer(Modifier.height(t.spacing.sm))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                ETextField(
                    value = state.input,
                    onValueChange = onInput,
                    placeholder = strings["scan.code_placeholder"],
                    modifier = Modifier.weight(1f),
                    enabled = !state.busy,
                    isError = state.error,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                )
                PrimaryButton(
                    text = if (state.busy) strings["scan.processing"] else strings["scan.join"],
                    onClick = onSubmit,
                    modifier = Modifier.width(120.dp),
                    enabled = state.canSubmit,
                )
            }
            if (state.error) {
                EText(
                    text = strings["scan.invalid"],
                    modifier = Modifier.fillMaxWidth().padding(top = t.spacing.sm, start = 2.dp),
                    style = TextStyles.Small,
                    color = t.colors.bad,
                )
            }
        }
    }
}

private fun topLeftCorner(length: Float, radius: Float): Path = Path().apply {
    moveTo(length, 0f)
    lineTo(radius, 0f)
    quadraticBezierTo(0f, 0f, 0f, radius)
    lineTo(0f, length)
}

private fun topRightCorner(width: Float, length: Float, radius: Float): Path = Path().apply {
    moveTo(width - length, 0f)
    lineTo(width - radius, 0f)
    quadraticBezierTo(width, 0f, width, radius)
    lineTo(width, length)
}

private fun bottomLeftCorner(height: Float, length: Float, radius: Float): Path = Path().apply {
    moveTo(0f, height - length)
    lineTo(0f, height - radius)
    quadraticBezierTo(0f, height, radius, height)
    lineTo(length, height)
}

private fun bottomRightCorner(width: Float, height: Float, length: Float, radius: Float): Path = Path().apply {
    moveTo(width, height - length)
    lineTo(width, height - radius)
    quadraticBezierTo(width, height, width - radius, height)
    lineTo(width - length, height)
}
