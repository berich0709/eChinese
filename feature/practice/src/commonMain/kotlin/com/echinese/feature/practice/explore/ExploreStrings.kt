package com.echinese.feature.practice.explore

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 探索 Tab（词汇 / 拼音 / 汉字）的界面文案（前缀 explore.）。
 *
 * 词汇、汉字、主题名都是内容（来自考纲与 [com.echinese.core.model.LocalizedText]），不放这里；
 * 这里只放壳层文案：子页名、级别切换、掌握进度、空态与拼音表的分段 / 分组标题。
 */
object ExploreStrings : StringTable {
    override val prefix = "explore."
    override val id = mapOf(
        "explore.tab" to "Jelajahi",
        "explore.title" to "Jelajahi",
        "explore.level" to "HSK {0}",
        "explore.level.switch" to "Ganti level HSK",
        "explore.page.words" to "Kosakata",
        "explore.page.pinyin" to "Pinyin",
        "explore.page.hanzi" to "Hanzi",
        "explore.progress" to "Dikuasai {0} / {1}",
        "explore.percent" to "{0}%",
        "explore.words.other" to "Lainnya",
        "explore.words.back" to "Kembali",
        "explore.words.empty" to "Belum ada kosakata di level ini",
        "explore.hanzi.empty" to "Belum ada hanzi di level ini",
        "explore.pinyin.sub" to "Nada, inisial, final",
        "explore.pinyin.tab.tone" to "Nada",
        "explore.pinyin.tab.initial" to "Inisial",
        "explore.pinyin.tab.final" to "Final",
        "explore.pinyin.group.simple" to "Final sederhana",
        "explore.pinyin.group.compound" to "Final gabungan",
        "explore.pinyin.group.nasal" to "Final nasal",
        "explore.pinyin.tone.label" to "Nada {0}",
        "explore.no_goal.title" to "Tetapkan target dulu",
        "explore.no_goal.sub" to "Level HSK targetmu menentukan kosakata dan hanzi di sini.",
        "explore.no_goal.action" to "Tetapkan target",
    )
    override val en = mapOf(
        "explore.tab" to "Explore",
        "explore.title" to "Explore",
        "explore.level" to "HSK {0}",
        "explore.level.switch" to "Change HSK level",
        "explore.page.words" to "Words",
        "explore.page.pinyin" to "Pinyin",
        "explore.page.hanzi" to "Hanzi",
        "explore.progress" to "Mastered {0} / {1}",
        "explore.percent" to "{0}%",
        "explore.words.other" to "Other",
        "explore.words.back" to "Back",
        "explore.words.empty" to "No vocabulary at this level yet",
        "explore.hanzi.empty" to "No hanzi at this level yet",
        "explore.pinyin.sub" to "Tones, initials, finals",
        "explore.pinyin.tab.tone" to "Tones",
        "explore.pinyin.tab.initial" to "Initials",
        "explore.pinyin.tab.final" to "Finals",
        "explore.pinyin.group.simple" to "Simple finals",
        "explore.pinyin.group.compound" to "Compound finals",
        "explore.pinyin.group.nasal" to "Nasal finals",
        "explore.pinyin.tone.label" to "Tone {0}",
        "explore.no_goal.title" to "Set a goal first",
        "explore.no_goal.sub" to "Your HSK target level decides which vocabulary and hanzi appear here.",
        "explore.no_goal.action" to "Set a goal",
    )
    override val zh = mapOf(
        "explore.tab" to "探索",
        "explore.title" to "探索",
        "explore.level" to "HSK {0}",
        "explore.level.switch" to "切换 HSK 级别",
        "explore.page.words" to "词汇",
        "explore.page.pinyin" to "拼音",
        "explore.page.hanzi" to "汉字",
        "explore.progress" to "已掌握 {0} / {1}",
        "explore.percent" to "{0}%",
        "explore.words.other" to "其他",
        "explore.words.back" to "返回",
        "explore.words.empty" to "这一级还没有词汇",
        "explore.hanzi.empty" to "这一级还没有汉字",
        "explore.pinyin.sub" to "声调、声母、韵母",
        "explore.pinyin.tab.tone" to "声调",
        "explore.pinyin.tab.initial" to "声母",
        "explore.pinyin.tab.final" to "韵母",
        "explore.pinyin.group.simple" to "单韵母",
        "explore.pinyin.group.compound" to "复韵母",
        "explore.pinyin.group.nasal" to "鼻韵母",
        "explore.pinyin.tone.label" to "第 {0} 声",
        "explore.no_goal.title" to "先设定目标",
        "explore.no_goal.sub" to "目标 HSK 级别决定这里显示的词汇和汉字范围。",
        "explore.no_goal.action" to "设定目标",
    )
}
