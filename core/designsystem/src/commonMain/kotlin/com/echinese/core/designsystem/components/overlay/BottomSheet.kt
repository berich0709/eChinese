package com.echinese.core.designsystem.components.overlay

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 通用底部面板（原型 .dim + .sheet）：全屏遮罩、26dp 顶部圆角、拖动把手。
 * 点遮罩调用 [onDismiss]；点面板内部不会穿透到遮罩。[visible] 为 false 时不进入组合。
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
    if (!visible) return
    val t = LocalTokens.current
    val shape = RoundedCornerShape(topStart = t.radii.sheet, topEnd = t.radii.sheet)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val maxSheetHeight = sheetMaxHeight(maxHeight)
        // 遮罩：只有它响应「点空白关闭」，面板自身用 blockSheetTaps 挡住，避免点面板也关闭。
        Box(
            Modifier
                .fillMaxSize()
                .background(t.colors.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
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
