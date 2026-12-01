package com.echinese.core.model.syllabus

import com.echinese.core.model.LocalizedText
import kotlinx.serialization.Serializable

/**
 * 一个 HSK 级别的「扉页」（竞品借鉴 sop/21）：词数、语法点数、能做什么。考纲书书名头、首次使用选目标级别、我的页「相当于 HSK x」共用这一套文字。
 * 词数、语法点数按《国际中文教育中文水平等级标准》（HSK 3.0）各级新增量；[canDo] 是一句能力描述，后端可覆盖。
 */
@Serializable
data class LevelProfile(val level: Int, val words: Int, val grammarPoints: Int, val canDo: LocalizedText)

object LevelProfiles {
    private fun t(id: String, en: String, zh: String) = LocalizedText(mapOf("id" to id, "en" to en, "zh" to zh))

    val DEFAULT: List<LevelProfile> = listOf(
        LevelProfile(1, 500, 48, t("Memperkenalkan diri, menyapa, angka dan waktu.", "Introduce yourself, greet, use numbers and time.", "能自我介绍、打招呼，说数字和时间。")),
        LevelProfile(2, 772, 81, t("Belanja, memesan makanan, bertanya arah.", "Shop, order food, ask for directions.", "能购物、点菜、问路。")),
        LevelProfile(3, 973, 81, t("Urusan sehari-hari: bank, dokter, transportasi.", "Handle daily errands: bank, doctor, transport.", "能办日常事务：银行、看病、出行。")),
        LevelProfile(4, 1000, 76, t("Bercerita pengalaman dan menyampaikan pendapat sederhana.", "Describe experiences and give simple opinions.", "能讲述经历、表达简单看法。")),
        LevelProfile(5, 1071, 71, t("Membaca artikel pendek, berdiskusi topik umum.", "Read short articles and discuss common topics.", "能读短文、讨论常见话题。")),
        LevelProfile(6, 1140, 67, t("Bekerja dan belajar di lingkungan berbahasa Mandarin.", "Work and study in a Chinese-speaking setting.", "能在中文环境里工作和学习。")),
        LevelProfile(7, 5636, 148, t("Tingkat lanjut: akademik dan profesional (HSK 7–9).", "Advanced academic and professional use (HSK 7–9).", "高级：学术与专业场合（HSK 7–9）。")),
    )

    fun of(level: Int): LevelProfile? = DEFAULT.firstOrNull { it.level == minOf(level, 7) }
}
