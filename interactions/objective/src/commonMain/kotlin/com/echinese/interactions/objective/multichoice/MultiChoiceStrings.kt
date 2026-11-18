package com.echinese.interactions.objective.multichoice

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 多选插件的界面文案。选项内容（汉字、拼音）来自题目数据；
 * 这里只放勾选角标的无障碍状态说明。三种语言的键必须一致，单测用 problems() 校验。
 */
object MultiChoiceStrings : StringTable {
    override val prefix = "multichoice."
    override val id = mapOf(
        "multichoice.checked" to "Dipilih",
        "multichoice.unchecked" to "Belum dipilih",
    )
    override val en = mapOf(
        "multichoice.checked" to "Selected",
        "multichoice.unchecked" to "Not selected",
    )
    override val zh = mapOf(
        "multichoice.checked" to "已选择",
        "multichoice.unchecked" to "未选择",
    )
}
