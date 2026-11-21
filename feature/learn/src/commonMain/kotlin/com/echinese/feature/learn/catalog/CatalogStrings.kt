package com.echinese.feature.learn.catalog

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 课程目录（P06）与单元指南（P07）的界面文案（前缀 learn.catalog.）。
 * 课程、单元、课、场景、关键句、考点都来自数据；这里只放标题、状态和带参数的数值文案。
 */
object CatalogStrings : StringTable {
    override val prefix = "learn.catalog."
    override val id = mapOf(
        "learn.catalog.title" to "Kursus",
        "learn.catalog.back" to "Kembali",
        "learn.catalog.level" to "HSK {0}",
        "learn.catalog.progress" to "Selesai {0} / {1} pelajaran",
        "learn.catalog.unit_title" to "Unit {0} · {1}",
        "learn.catalog.guide" to "Panduan",
        "learn.catalog.lesson" to "Pelajaran {0}",
        "learn.catalog.mastery" to "Dikuasai {0} / {1}",
        "learn.catalog.status.done" to "Selesai",
        "learn.catalog.status.in_progress" to "Sedang belajar",
        "learn.catalog.segments_hint" to "5 titik per pelajaran = teks / kata baru / tata bahasa / latihan / kuis",
        "learn.catalog.missing" to "Kursus tidak ditemukan",
        "learn.catalog.guide.title" to "Panduan unit",
        "learn.catalog.guide.unit" to "Unit {0}",
        "learn.catalog.guide.topic" to "Topik: {0}",
        "learn.catalog.guide.key_sentences" to "Kalimat kunci",
        "learn.catalog.guide.points" to "Poin unit ini",
        "learn.catalog.guide.words" to "Kosakata {0}",
        "learn.catalog.guide.grammar" to "Tata bahasa {0}",
        "learn.catalog.guide.test_out" to "Sudah bisa? Ikuti tes lompat unit",
        "learn.catalog.guide.empty" to "Panduan unit belum tersedia",
        "learn.catalog.guide.missing" to "Unit tidak ditemukan",
        "learn.catalog.guide.play" to "Putar kalimat kunci",
    )
    override val en = mapOf(
        "learn.catalog.title" to "Course",
        "learn.catalog.back" to "Back",
        "learn.catalog.level" to "HSK {0}",
        "learn.catalog.progress" to "Completed {0} / {1} lessons",
        "learn.catalog.unit_title" to "Unit {0} · {1}",
        "learn.catalog.guide" to "Guide",
        "learn.catalog.lesson" to "Lesson {0}",
        "learn.catalog.mastery" to "Mastered {0} / {1}",
        "learn.catalog.status.done" to "Done",
        "learn.catalog.status.in_progress" to "In progress",
        "learn.catalog.segments_hint" to "5 dots per lesson = text / new words / grammar / practice / quiz",
        "learn.catalog.missing" to "Course not found",
        "learn.catalog.guide.title" to "Unit guide",
        "learn.catalog.guide.unit" to "Unit {0}",
        "learn.catalog.guide.topic" to "Topic: {0}",
        "learn.catalog.guide.key_sentences" to "Key sentences",
        "learn.catalog.guide.points" to "Unit points",
        "learn.catalog.guide.words" to "Words {0}",
        "learn.catalog.guide.grammar" to "Grammar {0}",
        "learn.catalog.guide.test_out" to "Already know it? Take the test-out",
        "learn.catalog.guide.empty" to "No unit guide yet",
        "learn.catalog.guide.missing" to "Unit not found",
        "learn.catalog.guide.play" to "Play key sentence",
    )
    override val zh = mapOf(
        "learn.catalog.title" to "课程",
        "learn.catalog.back" to "返回",
        "learn.catalog.level" to "HSK {0}",
        "learn.catalog.progress" to "完成 {0} / {1} 课",
        "learn.catalog.unit_title" to "第 {0} 单元 · {1}",
        "learn.catalog.guide" to "指南",
        "learn.catalog.lesson" to "第 {0} 课",
        "learn.catalog.mastery" to "掌握 {0} / {1}",
        "learn.catalog.status.done" to "完成",
        "learn.catalog.status.in_progress" to "进行中",
        "learn.catalog.segments_hint" to "每课 5 个点 = 课文 / 生词 / 语法 / 练习 / 小测",
        "learn.catalog.missing" to "课程未找到",
        "learn.catalog.guide.title" to "单元指南",
        "learn.catalog.guide.unit" to "第 {0} 单元",
        "learn.catalog.guide.topic" to "话题：{0}",
        "learn.catalog.guide.key_sentences" to "关键句",
        "learn.catalog.guide.points" to "本单元考点",
        "learn.catalog.guide.words" to "词汇 {0}",
        "learn.catalog.guide.grammar" to "语法 {0}",
        "learn.catalog.guide.test_out" to "已经会了？做跳过测试",
        "learn.catalog.guide.empty" to "本单元暂无指南",
        "learn.catalog.guide.missing" to "单元未找到",
        "learn.catalog.guide.play" to "播放关键句",
    )
}
