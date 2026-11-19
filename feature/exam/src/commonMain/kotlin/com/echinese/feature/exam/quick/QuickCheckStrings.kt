package com.echinese.feature.exam.quick

import com.echinese.core.designsystem.i18n.StringTable

/** 快速水平测试文案（前缀 exam.quick.），在 shell/Plugins.kt 注册。 */
object QuickCheckStrings : StringTable {
    override val prefix = "exam.quick."
    override val id = mapOf(
        "exam.quick.intro_tag" to "CEK CEPAT",
        "exam.quick.intro_title" to "Kenali levelmu dengan {0} soal",
        "exam.quick.intro_body" to "Soal singkat dari tes penempatan. Tanpa batas waktu, jawab sebisamu.",
        "exam.quick.intro_meta" to "{0} soal · sekitar {1} menit",
        "exam.quick.start" to "Mulai tes",
        "exam.quick.skip" to "Lewati, mulai dari pelajaran pertama",
        "exam.quick.loading" to "Menyiapkan soal…",
        "exam.quick.calculating" to "Menghitung hasil…",
        "exam.quick.error" to "Soal tidak bisa dimuat.",
        "exam.quick.close" to "Tutup",
        "exam.quick.result_tag" to "HASIL",
        "exam.quick.result_title" to "Levelmu sekitar {0}",
        "exam.quick.result_unit" to "Kami sarankan mulai dari Unit {0}. Materi sebelumnya ditandai selesai.",
        "exam.quick.result_first" to "Kami sarankan mulai dari pelajaran pertama.",
        "exam.quick.begin" to "Mulai belajar",
    )
    override val en = mapOf(
        "exam.quick.intro_tag" to "QUICK CHECK",
        "exam.quick.intro_title" to "Find your level with {0} questions",
        "exam.quick.intro_body" to "Short questions from the placement test. No time limit, just do your best.",
        "exam.quick.intro_meta" to "{0} questions · about {1} min",
        "exam.quick.start" to "Start test",
        "exam.quick.skip" to "Skip, start from the first lesson",
        "exam.quick.loading" to "Preparing questions…",
        "exam.quick.calculating" to "Calculating your result…",
        "exam.quick.error" to "Questions could not be loaded.",
        "exam.quick.close" to "Close",
        "exam.quick.result_tag" to "RESULT",
        "exam.quick.result_title" to "Your level is about {0}",
        "exam.quick.result_unit" to "We suggest starting from Unit {0}. Earlier material is marked as completed.",
        "exam.quick.result_first" to "We suggest starting from the first lesson.",
        "exam.quick.begin" to "Start learning",
    )
    override val zh = mapOf(
        "exam.quick.intro_tag" to "快速测试",
        "exam.quick.intro_title" to "先做 {0} 道题，了解你的水平",
        "exam.quick.intro_body" to "从定级卷里抽的几道题，不限时，按自己的水平作答即可。",
        "exam.quick.intro_meta" to "{0} 道题 · 约 {1} 分钟",
        "exam.quick.start" to "开始测试",
        "exam.quick.skip" to "跳过，从第一课开始",
        "exam.quick.loading" to "正在准备题目…",
        "exam.quick.calculating" to "正在计算结果…",
        "exam.quick.error" to "题目加载失败",
        "exam.quick.close" to "关闭",
        "exam.quick.result_tag" to "结果",
        "exam.quick.result_title" to "你的水平大约是 {0}",
        "exam.quick.result_unit" to "建议从第 {0} 单元开始，前面的内容会标记为已完成",
        "exam.quick.result_first" to "建议从第一课开始",
        "exam.quick.begin" to "开始学习",
    )
}
