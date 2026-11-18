package com.echinese.engine.exam.navigation

import com.echinese.core.model.exam.Group
import com.echinese.core.model.ext.NavigationPolicy
import com.echinese.core.model.ext.Position

/**
 * 分部锁定（HSK 模考）：分部内自由翻；不能进入还没开放的后续分部（必须先交本分部）；
 * 已交分部不能回去。按分部交卷；材料音频默认只播一次，题组配置可以覆盖。
 */
object SectionLockedNavigation : NavigationPolicy {
    override val type = "section_locked"

    override val sectionSubmit = true

    override fun canGo(from: Position, to: Position, submittedSections: Set<Int>): Boolean {
        if (to.section in submittedSections) return false
        return to.section == from.section
    }

    override fun audioPlays(group: Group): Int? = group.audioPlays ?: 1
}
