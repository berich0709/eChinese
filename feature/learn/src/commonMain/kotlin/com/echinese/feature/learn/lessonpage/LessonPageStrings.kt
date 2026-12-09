package com.echinese.feature.learn.lessonpage

import com.echinese.core.designsystem.i18n.StringTable

/**
 * P08 课页的界面文案（前缀 learn.lessonpage.）。
 * 课名、场景、环节 summary、考点（汉字 / 拼音 / 语法标题）都来自数据，这里只放标题、状态和带参数的数值文案。
 */
object LessonPageStrings : StringTable {
    override val prefix = "learn.lessonpage."
    override val id = mapOf(
        "learn.lessonpage.lesson" to "Pelajaran {0}",
        "learn.lessonpage.back" to "Kembali",
        "learn.lessonpage.learn" to "Yang dipelajari",
        "learn.lessonpage.hanzi" to "Hanzi",
        "learn.lessonpage.grammar" to "Tata bahasa",
        "learn.lessonpage.meta" to "±{0} menit · Dikuasai {1} / {2}",
        "learn.lessonpage.mastery" to "Dikuasai {0} / {1}",
        "learn.lessonpage.start" to "Mulai belajar",
        "learn.lessonpage.continue" to "Lanjut: {0}",
        "learn.lessonpage.replay" to "Ulangi dari awal",
        "learn.lessonpage.done" to "Selesai",
        "learn.lessonpage.in_progress" to "Sedang belajar",
        "learn.lessonpage.items" to "{0} soal",
        "learn.lessonpage.minutes" to "±{0} menit",
        "learn.lessonpage.items_minutes" to "{0} soal · ±{1} menit",
        "learn.lessonpage.no_points" to "Poin pelajaran belum tersedia",
        "learn.lessonpage.missing" to "Pelajaran tidak ditemukan",
        "learn.lessonpage.section.dialogue" to "Teks",
        "learn.lessonpage.section.words" to "Kosakata",
        "learn.lessonpage.section.grammar" to "Tata bahasa",
        "learn.lessonpage.section.practice" to "Latihan",
        "learn.lessonpage.section.quiz" to "Kuis",
        "learn.lessonpage.section.other" to "Bagian",
    )
    override val en = mapOf(
        "learn.lessonpage.lesson" to "Lesson {0}",
        "learn.lessonpage.back" to "Back",
        "learn.lessonpage.learn" to "What you'll learn",
        "learn.lessonpage.hanzi" to "Hanzi",
        "learn.lessonpage.grammar" to "Grammar",
        "learn.lessonpage.meta" to "about {0} min · Mastered {1} / {2}",
        "learn.lessonpage.mastery" to "Mastered {0} / {1}",
        "learn.lessonpage.start" to "Start learning",
        "learn.lessonpage.continue" to "Continue: {0}",
        "learn.lessonpage.replay" to "Start over",
        "learn.lessonpage.done" to "Done",
        "learn.lessonpage.in_progress" to "In progress",
        "learn.lessonpage.items" to "{0} questions",
        "learn.lessonpage.minutes" to "about {0} min",
        "learn.lessonpage.items_minutes" to "{0} questions · about {1} min",
        "learn.lessonpage.no_points" to "Lesson points are not available yet",
        "learn.lessonpage.missing" to "Lesson not found",
        "learn.lessonpage.section.dialogue" to "Dialogue",
        "learn.lessonpage.section.words" to "Vocabulary",
        "learn.lessonpage.section.grammar" to "Grammar",
        "learn.lessonpage.section.practice" to "Practice",
        "learn.lessonpage.section.quiz" to "Quiz",
        "learn.lessonpage.section.other" to "Section",
    )
    override val zh = mapOf(
        "learn.lessonpage.lesson" to "第 {0} 课",
        "learn.lessonpage.back" to "返回",
        "learn.lessonpage.learn" to "本课学什么",
        "learn.lessonpage.hanzi" to "汉字",
        "learn.lessonpage.grammar" to "语法",
        "learn.lessonpage.meta" to "约 {0} 分钟 · 掌握 {1} / {2}",
        "learn.lessonpage.mastery" to "掌握 {0} / {1}",
        "learn.lessonpage.start" to "开始学习",
        "learn.lessonpage.continue" to "继续：{0}",
        "learn.lessonpage.replay" to "从头再上一遍",
        "learn.lessonpage.done" to "完成",
        "learn.lessonpage.in_progress" to "进行中",
        "learn.lessonpage.items" to "{0} 题",
        "learn.lessonpage.minutes" to "约 {0} 分钟",
        "learn.lessonpage.items_minutes" to "{0} 题 · 约 {1} 分钟",
        "learn.lessonpage.no_points" to "本课暂无考点",
        "learn.lessonpage.missing" to "课时未找到",
        "learn.lessonpage.section.dialogue" to "课文",
        "learn.lessonpage.section.words" to "生词",
        "learn.lessonpage.section.grammar" to "语法",
        "learn.lessonpage.section.practice" to "练习",
        "learn.lessonpage.section.quiz" to "小测",
        "learn.lessonpage.section.other" to "环节",
    )
}
