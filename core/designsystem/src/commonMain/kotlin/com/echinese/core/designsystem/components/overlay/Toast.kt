package com.echinese.core.designsystem.components.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlinx.coroutines.delay

/**
 * 底部浮出的提示条（原型 .toast）：深色底、白字、14dp 圆角，距屏幕底部 110dp。
 * [visible] 为 true 时显示，并在 [durationMillis]（默认 1.8 秒）后回调 [onDismiss]，
 * 由调用方把 visible 置回 false；重复显示时可通过切换 visible 重新计时。
 *
 * 组件覆盖整屏但整屏不接收点击，不会拦截下面页面的点击。传入 [onClick] 时只有深色提示条
 * 本身可点，右侧多一个小箭头（[EIcons.ChevR]）提示可点；点击后先回调 [onClick] 再 [onDismiss]，
 * 让调用方在跳转后收起提示条。[onClick] 为 null 时提示条不可点，行为与没有这个参数时一致。
 * 文案由调用方从 LocalStrings 取好后传入。
 */
@Composable
fun Toast(
    message: String,
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    durationMillis: Long = OverlayDefaults.ToastDurationMillis,
    onClick: (() -> Unit)? = null,
) {
    if (!visible) return
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnClick by rememberUpdatedState(onClick)
    LaunchedEffect(message, durationMillis) {
        delay(durationMillis)
        currentOnDismiss()
    }
    val t = LocalTokens.current
    val clickable = currentOnClick != null
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .padding(horizontal = t.spacing.xxl)
                .padding(bottom = OverlayDefaults.ToastBottomOffset)
                .fillMaxWidth()
                .clip(RoundedCornerShape(t.radii.md))
                .background(t.colors.ink)
                // 可点区域只加在深色条上：整屏 Box 不接收 pointer input，下面的页面照常可点。
                .then(
                    if (clickable) {
                        Modifier.clickable {
                            currentOnClick?.invoke()
                            currentOnDismiss()
                        }
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = t.spacing.lg, vertical = t.spacing.md),
        ) {
            Box(Modifier.fillMaxWidth()) {
                EText(
                    text = message,
                    // 左右留出与箭头等宽的空位，文字仍在整条提示里居中且不会压到箭头。
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (clickable) Modifier.padding(horizontal = OverlayDefaults.ToastChevronSize) else Modifier,
                        ),
                    style = OverlayBodyStyle,
                    color = t.colors.onBrand,
                    align = TextAlign.Center,
                )
                if (clickable) {
                    EIcon(
                        icon = EIcons.ChevR,
                        tint = t.colors.onBrand,
                        modifier = Modifier.align(Alignment.CenterEnd),
                        size = OverlayDefaults.ToastChevronSize,
                    )
                }
            }
        }
    }
}
