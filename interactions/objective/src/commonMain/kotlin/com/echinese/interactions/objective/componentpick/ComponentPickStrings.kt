package com.echinese.interactions.objective.componentpick

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 部件课的界面文案。部件、字、拼音、释义都来自题目数据；这里只放字格的无障碍选中状态。
 * 三种语言的键必须一致，单测用 problems() 校验。
 */
object ComponentPickStrings : StringTable {
    override val prefix = "componentpick."
    override val id = mapOf(
        "componentpick.selected" to "Dipilih",
        "componentpick.unselected" to "Belum dipilih",
    )
    override val en = mapOf(
        "componentpick.selected" to "Selected",
        "componentpick.unselected" to "Not selected",
    )
    override val zh = mapOf(
        "componentpick.selected" to "已选择",
        "componentpick.unselected" to "未选择",
    )
}
