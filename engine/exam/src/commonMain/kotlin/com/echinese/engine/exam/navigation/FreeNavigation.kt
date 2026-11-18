package com.echinese.engine.exam.navigation

import com.echinese.core.model.ext.NavigationPolicy
import com.echinese.core.model.ext.Position

/**
 * 自由翻页：任意题都可以跳，不按分部交卷、材料音频次数取题组配置。
 * forward_only / section_locked 由 K-02 追加，不在本卡实现。
 */
object FreeNavigation : NavigationPolicy {
    override val type = "free"

    override fun canGo(from: Position, to: Position, submittedSections: Set<Int>): Boolean = true
}
