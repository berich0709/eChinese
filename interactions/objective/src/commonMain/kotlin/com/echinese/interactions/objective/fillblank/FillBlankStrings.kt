package com.echinese.interactions.objective.fillblank

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 选词填空插件的界面文案。可见内容（汉字、拼音、译文）来自题目数据；
 * 这里只放无障碍点击说明。三种语言的键必须一致，单测用 problems() 校验。
 */
object FillBlankStrings : StringTable {
    override val prefix = "fillblank."
    override val id = mapOf(
        "fillblank.select" to "Pilih tempat kosong",
        "fillblank.place" to "Isi ke tempat kosong",
        "fillblank.remove" to "Ambil kata dari tempat kosong",
    )
    override val en = mapOf(
        "fillblank.select" to "Select the blank",
        "fillblank.place" to "Fill the blank",
        "fillblank.remove" to "Take the word back",
    )
    override val zh = mapOf(
        "fillblank.select" to "选择空格",
        "fillblank.place" to "填入空格",
        "fillblank.remove" to "取回这个词",
    )
}
