package com.echinese.shell.nav

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.echinese.core.designsystem.motion.OverlayMotion
import com.echinese.core.designsystem.slot.LocalBackInterceptors
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/**
 * 底部面板层：把 [ScreenEntry.sheet] 页面画在上一页之上。
 *
 * 遮罩随内容整体淡入（[OverlayMotion.scrimMillis]），面板页面上滑（[OverlayMotion.sheetMillis]）；
 * 关闭时反向播放完再释放旧内容。遮罩和点击关闭由面板页自己的 designsystem BottomSheet 负责
 * （见 [ScreenEntry.sheet] 的契约），这里只负责过渡和保留关闭动画期间的内容。
 */
@Composable
internal fun NavSheetOverlay(
    sheet: Route?,
    screens: List<ScreenEntry>,
    nav: Navigator,
    state: NavState,
    motion: OverlayMotion,
) {
    val targetEntry = sheet?.let { route -> screens.firstOrNull { it.route.isInstance(route) } }
    // 关闭动画期间目标已经是 null：记住最后打开的面板，继续绘制到动画结束。
    var shownEntry by remember { mutableStateOf<ScreenEntry?>(null) }
    var shownRoute by remember { mutableStateOf<Route?>(null) }
    if (sheet != null && targetEntry != null) {
        shownEntry = targetEntry
        shownRoute = sheet
    }
    val entry = shownEntry
    val route = shownRoute
    val open = sheet != null && targetEntry != null
    val sheetProgress by animateFloatAsState(
        targetValue = if (open) 1f else 0f,
        animationSpec = tween(motion.sheetMillis, easing = LinearOutSlowInEasing),
        label = "nav.sheet.slide",
    )
    val scrimAlpha by animateFloatAsState(
        targetValue = if (open) 1f else 0f,
        animationSpec = tween(motion.scrimMillis, easing = LinearOutSlowInEasing),
        label = "nav.sheet.scrim",
    )
    if (entry != null && route != null && (open || sheetProgress > 0f)) {
        // 面板页的返回拦截器绑定到面板自己（它就是当前显示的页面，见 NavState.backOrExit）。
        val back = remember(state, state.currentTab, route) {
            PageBackInterceptors(state, BackPage(state.currentTab, route))
        }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    clip = true
                    translationY = size.height * (1f - sheetProgress)
                    alpha = scrimAlpha
                },
        ) {
            CompositionLocalProvider(LocalBackInterceptors provides back) {
                entry.Content(route, nav)
            }
        }
    }
}
