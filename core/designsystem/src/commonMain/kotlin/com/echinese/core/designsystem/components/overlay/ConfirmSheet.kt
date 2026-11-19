package com.echinese.core.designsystem.components.overlay

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 确认面板（原型 .exit-sheet）：标题、说明、主按钮、可选危险操作按钮。
 * 用于课内退出、交卷确认等需要二次确认的场景；遮罩点击等同取消（[onDismiss]）。
 *
 * 文案全部由调用方从 LocalStrings 取好后传入；危险按钮只在 [dangerText] 与 [onDanger] 都非空时显示，
 * 使用原型里的红色文字按钮，主按钮仍是普通品牌主按钮。
 * 遮罩淡入与面板上滑（以及 [visible] 变 false 后的退场）与 [BottomSheet] 相同。
 */
@Composable
fun ConfirmSheet(
    title: String,
    message: String,
    primaryText: String,
    onPrimary: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dangerText: String? = null,
    onDanger: (() -> Unit)? = null,
    icon: ImageVector? = null,
    visible: Boolean = true,
) {
    val t = LocalTokens.current
    BottomSheet(onDismiss = onDismiss, modifier = modifier, visible = visible) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (icon != null) {
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(t.radii.xl))
                        .background(t.colors.goldSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = rememberVectorPainter(icon),
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        colorFilter = ColorFilter.tint(t.colors.goldDark),
                    )
                }
                Spacer(Modifier.height(t.spacing.md))
            }
            EText(
                text = title,
                style = SheetTitleStyle,
                color = t.colors.ink,
                align = TextAlign.Center,
            )
            Spacer(Modifier.height(t.spacing.xs))
            EText(
                text = message,
                modifier = Modifier.padding(horizontal = t.spacing.xs),
                style = OverlayBodyStyle,
                color = t.colors.muted,
                align = TextAlign.Center,
            )
            Spacer(Modifier.height(t.spacing.xl))
            PrimaryButton(text = primaryText, onClick = onPrimary)
            if (dangerText != null && onDanger != null) {
                Spacer(Modifier.height(t.spacing.xs))
                GhostButton(
                    text = dangerText,
                    onClick = onDanger,
                    modifier = Modifier.fillMaxWidth(),
                    color = t.colors.badDark,
                )
            }
        }
    }
}
