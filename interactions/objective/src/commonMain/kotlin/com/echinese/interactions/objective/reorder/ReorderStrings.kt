package com.echinese.interactions.objective.reorder

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 组句插件的界面文案。可见内容（汉字、拼音）来自题目数据；这里只放无障碍点击说明。
 * 三种语言的键必须一致，单测用 problems() 校验。
 */
object ReorderStrings : StringTable {
    override val prefix = "reorder."
    override val id = mapOf(
        "reorder.place" to "Tambahkan ke jawaban",
        "reorder.remove" to "Kembalikan ke pilihan",
    )
    override val en = mapOf(
        "reorder.place" to "Add to answer",
        "reorder.remove" to "Remove from answer",
    )
    override val zh = mapOf(
        "reorder.place" to "放入答案",
        "reorder.remove" to "放回候选词",
    )
}
