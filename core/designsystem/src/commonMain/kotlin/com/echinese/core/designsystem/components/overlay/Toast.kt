package com.echinese.core.designsystem.components.overlay

import androidx.compose.foundation.background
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
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlinx.coroutines.delay

/**
 * 底部浮出的提示条（原型 .toast）：深色底、白字、14dp 圆角，距屏幕底部 110dp。
 * [visible] 为 true 时显示，并在 [durationMillis]（默认 1.8 秒）后回调 [onDismiss]，
 * 由调用方把 visible 置回 false；重复显示时可通过切换 visible 重新计时。
 *
 * 组件覆盖整屏但没有任何 pointer input，不会拦截下面的点击。文案由调用方从 LocalStrings 取好后传入。
 */
@Composable
fun Toast(
    message: String,
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    durationMillis: Long = OverlayDefaults.ToastDurationMillis,
) {
    if (!visible) return
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(message, durationMillis) {
        delay(durationMillis)
        currentOnDismiss()
    }
    val t = LocalTokens.current
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .padding(horizontal = t.spacing.xxl)
                .padding(bottom = OverlayDefaults.ToastBottomOffset)
                .fillMaxWidth()
                .clip(RoundedCornerShape(t.radii.md))
                .background(t.colors.ink)
                .padding(horizontal = t.spacing.lg, vertical = t.spacing.md),
        ) {
            EText(
                text = message,
                modifier = Modifier.fillMaxWidth(),
                style = OverlayBodyStyle,
                color = t.colors.onBrand,
                align = TextAlign.Center,
            )
        }
    }
}
