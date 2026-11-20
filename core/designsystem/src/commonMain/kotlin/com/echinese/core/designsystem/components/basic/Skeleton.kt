package com.echinese.core.designsystem.components.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 骨架占位块：浅灰圆角矩形，静态不闪烁——不做 shimmer 动画（低端机约束，见 docs/体感规范.md）。
 *
 * 尺寸和间距由调用方通过 [modifier] 给（骨架的布局每个页面不同）。颜色、圆角默认从 [LocalTokens] 取；
 * 深色背景（例如考试深蓝头部）上可以传 [color]。
 */
@Composable
fun SkeletonBlock(
    modifier: Modifier = Modifier,
    color: Color = LocalTokens.current.colors.line,
    radius: Dp = LocalTokens.current.radii.xs,
) {
    Box(modifier.clip(RoundedCornerShape(radius)).background(color))
}
