package com.echinese.interactions.objective.match

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 配对插件的界面文案。汉字、拼音、释义都来自题目数据；这里只放无障碍点击说明。
 * 三种语言的键必须一致，单测用 problems() 校验。
 */
object MatchStrings : StringTable {
    override val prefix = "match."
    override val id = mapOf(
        "match.select" to "Pilih kartu ini",
        "match.unpair" to "Lepas pasangan kartu ini",
        "match.row.clear" to "Hapus jawaban baris ini",
        "match.example" to "Contoh",
        "match.pool.answers" to "Jawaban",
        "match.pool.clear_answer" to "Hapus jawaban",
    )
    override val en = mapOf(
        "match.select" to "Select this card",
        "match.unpair" to "Unpair this card",
        "match.row.clear" to "Clear this row's answer",
        "match.example" to "Example",
        "match.pool.answers" to "Answers",
        "match.pool.clear_answer" to "Clear answer",
    )
    override val zh = mapOf(
        "match.select" to "选择这张卡片",
        "match.unpair" to "解除这张卡片的配对",
        "match.row.clear" to "清空这一行的答案",
        "match.example" to "例",
        "match.pool.answers" to "回答",
        "match.pool.clear_answer" to "清空答案",
    )
}
