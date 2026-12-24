package com.echinese.feature.exam.books

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 书房训练层两本书（题型专项、模考）的界面文案（前缀 exam.books.）。
 * 题型的名称、试卷名、分数都是数据；这里只放书名头、封面说明、行说明和底部按钮。
 * 与 `PrepStrings` 共用的题型 / 分项文案仍从那边取（同一模块的两张表在 shell 一起注册）。
 */
object BooksStrings : StringTable {
    override val prefix = "exam.books."
    override val id = mapOf(
        "exam.books.back" to "Pustaka",
        "exam.books.practice" to "Latihan · {0}",
        "exam.books.drills.cover_title" to "Tipe soal",
        "exam.books.drills.caption" to "HSK {0} · {1} tipe soal",
        "exam.books.drills.empty" to "Belum ada soal untuk dilatih",
        "exam.books.papers.cover_title" to "Ujian",
        "exam.books.papers.caption" to "{0} set · tertinggi {1}",
        "exam.books.papers.caption_empty" to "{0} set · belum pernah",
        "exam.books.papers.score" to "Perkiraan {0} / {1}",
        "exam.books.papers.score_empty" to "Skor perkiraan",
        "exam.books.papers.row_last" to "Terakhir {0} poin · {1} menit",
        "exam.books.papers.empty" to "Belum ada simulasi",
        "exam.books.online.section" to "Ujian resmi",
        "exam.books.online.badge" to "Ujian resmi",
        "exam.books.online.resume" to "Lanjutkan",
        "exam.books.online.start" to "Mulai",
        "exam.books.online.score" to "Terakhir {0} / {1}",
        "exam.books.online.grading" to "Sedang dinilai",
        "exam.books.online.report" to "Laporan",
        "exam.books.online.login_to_start" to "Masuk untuk ujian",
        "exam.books.online.meta_questions" to "{0} soal",
        "exam.books.online.meta_minutes" to "{0} menit",
        "exam.books.online.meta_pass_line" to "Lulus {0}",
    )
    override val en = mapOf(
        "exam.books.back" to "Library",
        "exam.books.practice" to "Practise · {0}",
        "exam.books.drills.cover_title" to "Question types",
        "exam.books.drills.caption" to "HSK {0} · {1} question types",
        "exam.books.drills.empty" to "No questions to practise yet",
        "exam.books.papers.cover_title" to "Mock exams",
        "exam.books.papers.caption" to "{0} mock tests · best {1}",
        "exam.books.papers.caption_empty" to "{0} mock tests · not taken",
        "exam.books.papers.score" to "Estimated {0} / {1}",
        "exam.books.papers.score_empty" to "Estimated score",
        "exam.books.papers.row_last" to "Last {0} · {1} min",
        "exam.books.papers.empty" to "No mock tests yet",
        "exam.books.online.section" to "Official exams",
        "exam.books.online.badge" to "Official exam",
        "exam.books.online.resume" to "Continue",
        "exam.books.online.start" to "Start",
        "exam.books.online.score" to "Last {0} / {1}",
        "exam.books.online.grading" to "Grading",
        "exam.books.online.report" to "Report",
        "exam.books.online.login_to_start" to "Log in to start",
        "exam.books.online.meta_questions" to "{0} Qs",
        "exam.books.online.meta_minutes" to "{0} min",
        "exam.books.online.meta_pass_line" to "Pass {0}",
    )
    override val zh = mapOf(
        "exam.books.back" to "书房",
        "exam.books.practice" to "练这些 · {0}",
        "exam.books.drills.cover_title" to "题型专项",
        "exam.books.drills.caption" to "HSK {0} · {1} 个题型",
        "exam.books.drills.empty" to "还没有可练的题",
        "exam.books.papers.cover_title" to "模考",
        "exam.books.papers.caption" to "{0} 套 · 最高 {1}",
        "exam.books.papers.caption_empty" to "{0} 套 · 还没考过",
        "exam.books.papers.score" to "预计 {0} / {1}",
        "exam.books.papers.score_empty" to "预计分数",
        "exam.books.papers.row_last" to "上次 {0} 分 · {1} 分钟",
        "exam.books.papers.empty" to "还没有模考卷",
        "exam.books.online.section" to "正式考试",
        "exam.books.online.badge" to "正式考试",
        "exam.books.online.resume" to "继续作答",
        "exam.books.online.start" to "开始考试",
        "exam.books.online.score" to "上次 {0} / {1}",
        "exam.books.online.grading" to "判分中",
        "exam.books.online.report" to "成绩报告",
        "exam.books.online.login_to_start" to "登录开考",
        "exam.books.online.meta_questions" to "{0} 题",
        "exam.books.online.meta_minutes" to "{0} 分钟",
        "exam.books.online.meta_pass_line" to "及格线 {0}",
    )
}
