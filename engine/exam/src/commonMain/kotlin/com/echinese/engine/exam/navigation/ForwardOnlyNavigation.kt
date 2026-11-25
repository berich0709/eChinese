package com.echinese.engine.exam.navigation

import com.echinese.core.model.play.Group
import com.echinese.core.model.ext.NavigationPolicy
import com.echinese.core.model.ext.Position

/**
 * 只能往后翻：同分部、跨分部都不能回到之前的题（已交卷的分部同样回不去）。
 * 不按分部交卷；材料音频默认只播一次，题组配置可以覆盖。
 */
object ForwardOnlyNavigation : NavigationPolicy {
    override val type = "forward_only"

    override fun canGo(from: Position, to: Position, submittedSections: Set<Int>): Boolean =
        compareValuesBy(to, from, { it.section }, { it.group }, { it.item }) >= 0

    override fun audioPlays(group: Group): Int? = group.audioPlays ?: 1
}
