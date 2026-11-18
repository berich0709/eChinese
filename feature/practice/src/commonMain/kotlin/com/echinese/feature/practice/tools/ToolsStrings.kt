package com.echinese.feature.practice.tools

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 练习 Tab「工具」分组与拼音表页的界面文案（前缀 practice.tools.）。
 * 拼音字母、声母韵母本身是教学数据，在 PinyinData；这里只放界面文案。
 */
object ToolsStrings : StringTable {
    override val prefix = "practice.tools."
    override val id = mapOf(
        "practice.tools.section" to "Alat",
        "practice.tools.pinyin" to "Tabel pinyin",
        "practice.tools.pinyin.sub" to "Nada, inisial, final",
        "practice.tools.placement" to "Tes penempatan",
        "practice.tools.placement.sub" to "5–20 menit",
        "practice.tools.back" to "Kembali",
        "practice.tools.tab.tone" to "Nada",
        "practice.tools.tab.initial" to "Inisial",
        "practice.tools.tab.final" to "Final",
        "practice.tools.group.simple" to "Final sederhana",
        "practice.tools.group.compound" to "Final gabungan",
        "practice.tools.group.nasal" to "Final nasal",
        "practice.tools.tone.label" to "Nada {0}",
    )
    override val en = mapOf(
        "practice.tools.section" to "Tools",
        "practice.tools.pinyin" to "Pinyin chart",
        "practice.tools.pinyin.sub" to "Tones, initials, finals",
        "practice.tools.placement" to "Placement test",
        "practice.tools.placement.sub" to "5–20 min",
        "practice.tools.back" to "Back",
        "practice.tools.tab.tone" to "Tones",
        "practice.tools.tab.initial" to "Initials",
        "practice.tools.tab.final" to "Finals",
        "practice.tools.group.simple" to "Simple finals",
        "practice.tools.group.compound" to "Compound finals",
        "practice.tools.group.nasal" to "Nasal finals",
        "practice.tools.tone.label" to "Tone {0}",
    )
    override val zh = mapOf(
        "practice.tools.section" to "工具",
        "practice.tools.pinyin" to "拼音表",
        "practice.tools.pinyin.sub" to "声调、声母、韵母",
        "practice.tools.placement" to "定级测试",
        "practice.tools.placement.sub" to "5–20 分钟",
        "practice.tools.back" to "返回",
        "practice.tools.tab.tone" to "声调",
        "practice.tools.tab.initial" to "声母",
        "practice.tools.tab.final" to "韵母",
        "practice.tools.group.simple" to "单韵母",
        "practice.tools.group.compound" to "复韵母",
        "practice.tools.group.nasal" to "鼻韵母",
        "practice.tools.tone.label" to "第 {0} 声",
    )
}
