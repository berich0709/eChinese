package com.echinese.core.designsystem.components.overlay

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 覆盖层组件的固定尺寸与时长，数值来自原型 `design/eChinese原型.html`。
 * 颜色、圆角、间距仍从 [com.echinese.core.designsystem.tokens.LocalTokens] 取，这里只放 token 里没有的
 * 组件几何值（把手尺寸、面板最大高度比例、Toast 停留时间）。
 */
object OverlayDefaults {
    /** 原型 .sheet 的 `max-height:88%`。 */
    const val SheetMaxHeightFraction: Float = 0.88f

    /** 原型 .handle 的尺寸。 */
    val HandleWidth: Dp = 42.dp
    val HandleHeight: Dp = 5.dp

    /** 原型 `setTimeout(() => t.remove(), 1800)`：Toast 停留 1.8 秒。 */
    const val ToastDurationMillis: Long = 1_800L

    /** 原型 .toast 距屏幕底部 110dp（浮在 86dp 的 Tab 栏上方）。 */
    val ToastBottomOffset: Dp = 110.dp

    /** 可点 Toast 右侧箭头（EIcons.ChevR）的尺寸，与 14sp 正文同一视觉高度。 */
    val ToastChevronSize: Dp = 18.dp
}

/** 面板最大高度 = 屏幕高度 × [OverlayDefaults.SheetMaxHeightFraction]，独立成纯函数方便单测。 */
internal fun sheetMaxHeight(screenHeight: Dp): Dp = screenHeight * OverlayDefaults.SheetMaxHeightFraction
