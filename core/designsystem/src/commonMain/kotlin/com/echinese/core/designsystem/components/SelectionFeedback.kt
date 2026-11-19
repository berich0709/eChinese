package com.echinese.core.designsystem.components

import com.echinese.core.designsystem.motion.SelectMotion

/**
 * 选中轻弹的缩放曲线：进度 0 → 1 时先放大到 [SelectMotion.popScale]、再回到 1，两端都是 1。
 * Reduced / Off 档位的 [SelectMotion.popScale] 为 1，直接停在终态。
 *
 * 选项卡片、筛选胶囊等所有「选中后弹一下」的组件共用这条曲线，时长取 [SelectMotion.popMillis]。
 */
fun selectPopScale(progress: Float, motion: SelectMotion): Float {
    val fraction = progress.coerceIn(0f, 1f)
    if (fraction.isNaN() || fraction <= 0f || fraction >= 1f) return 1f
    val peak = motion.popScale - 1f
    if (peak == 0f) return 1f
    return if (fraction <= 0.5f) {
        1f + peak * (fraction / 0.5f)
    } else {
        1f + peak * ((1f - fraction) / 0.5f)
    }
}
