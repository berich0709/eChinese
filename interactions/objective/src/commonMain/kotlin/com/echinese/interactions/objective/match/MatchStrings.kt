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
    )
    override val en = mapOf(
        "match.select" to "Select this card",
    )
    override val zh = mapOf(
        "match.select" to "选择这张卡片",
    )
}
