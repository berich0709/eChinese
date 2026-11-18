package com.echinese.feature.practice

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 练习板块文案（前缀 practice.）。
 *
 * `.zh` 结尾的四个键是专项卡片上的中文小字（原型 .zhdup）：中文界面下与标题重复，界面上不显示，
 * 所以三种语言都填同一份中文，由界面按当前 UI 语言决定是否展示。水印「复」同理。
 */
object PracticeStrings : StringTable {
    override val prefix = "practice."
    override val id = mapOf(
        "practice.tab" to "Latihan",
        "practice.title" to "Latihan",
        "practice.review.title" to "Ulasan hari ini",
        "practice.review.meta" to "{0} item jatuh tempo · ±{1} menit",
        "practice.review.start" to "Mulai ulasan",
        "practice.review.watermark" to "复",
        "practice.wrong.title" to "Buku kesalahan",
        "practice.words.title" to "Kosakata saya",
        "practice.items" to "item",
        "practice.section.skills" to "Latihan khusus",
        "practice.tone" to "Nada",
        "practice.listening" to "Mendengar",
        "practice.reading" to "Membaca",
        "practice.hanzi" to "Hanzi",
        "practice.tone.zh" to "声调",
        "practice.listening.zh" to "听力",
        "practice.reading.zh" to "阅读",
        "practice.hanzi.zh" to "汉字",
    )
    override val en = mapOf(
        "practice.tab" to "Practice",
        "practice.title" to "Practice",
        "practice.review.title" to "Today's review",
        "practice.review.meta" to "{0} items due · ~{1} min",
        "practice.review.start" to "Start review",
        "practice.review.watermark" to "复",
        "practice.wrong.title" to "Mistakes",
        "practice.words.title" to "My words",
        "practice.items" to "items",
        "practice.section.skills" to "Skill practice",
        "practice.tone" to "Tones",
        "practice.listening" to "Listening",
        "practice.reading" to "Reading",
        "practice.hanzi" to "Hanzi",
        "practice.tone.zh" to "声调",
        "practice.listening.zh" to "听力",
        "practice.reading.zh" to "阅读",
        "practice.hanzi.zh" to "汉字",
    )
    override val zh = mapOf(
        "practice.tab" to "练习",
        "practice.title" to "练习",
        "practice.review.title" to "今日复习",
        "practice.review.meta" to "{0} 项到期 · 约 {1} 分钟",
        "practice.review.start" to "开始复习",
        "practice.review.watermark" to "复",
        "practice.wrong.title" to "错题本",
        "practice.words.title" to "生词本",
        "practice.items" to "项",
        "practice.section.skills" to "专项练习",
        "practice.tone" to "声调",
        "practice.listening" to "听力",
        "practice.reading" to "阅读",
        "practice.hanzi" to "汉字",
        "practice.tone.zh" to "声调",
        "practice.listening.zh" to "听力",
        "practice.reading.zh" to "阅读",
        "practice.hanzi.zh" to "汉字",
    )
}
