package com.echinese.interactions.objective.charcompose

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 部首组字插件的界面文案。汉字、拼音、释义来自题目数据；这里只放结构名称和无障碍点击说明。
 * 三种语言的键必须一致，单测用 problems() 校验。
 */
object CharComposeStrings : StringTable {
    override val prefix = "charcompose."
    override val id = mapOf(
        "charcompose.structure.left_right" to "Struktur kiri–kanan",
        "charcompose.structure.top_bottom" to "Struktur atas–bawah",
        "charcompose.structure.enclose" to "Struktur luar–dalam",
        "charcompose.place" to "Tambahkan komponen ke kotak",
        "charcompose.remove" to "Kembalikan komponen ke pilihan",
    )
    override val en = mapOf(
        "charcompose.structure.left_right" to "Left–right structure",
        "charcompose.structure.top_bottom" to "Top–bottom structure",
        "charcompose.structure.enclose" to "Enclosing structure",
        "charcompose.place" to "Add component to the frame",
        "charcompose.remove" to "Remove component from the frame",
    )
    override val zh = mapOf(
        "charcompose.structure.left_right" to "左右结构",
        "charcompose.structure.top_bottom" to "上下结构",
        "charcompose.structure.enclose" to "包围结构",
        "charcompose.place" to "放入字框",
        "charcompose.remove" to "从字框取出",
    )
}
