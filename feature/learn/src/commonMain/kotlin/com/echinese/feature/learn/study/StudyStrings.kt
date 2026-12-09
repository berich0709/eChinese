package com.echinese.feature.learn.study

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 学习 Tab 课程表（产品设计 v1，sop/19 第 04 节）的界面文案（前缀 learn.study.）。
 * 课程名、单元名、课名、场景与日期格式来自数据 / core:designsystem；这里只放标题、状态和带参数的数值文案。
 */
object StudyStrings : StringTable {
    override val prefix = "learn.study."
    override val id = mapOf(
        "learn.study.goal.level" to "HSK {0}",
        "learn.study.goal.streak" to "Berturut-turut {0} hari",
        "learn.study.header.switch" to "Ganti kursus",
        "learn.study.today.kicker" to "Pelajaran hari ini · {0} menit",
        "learn.study.today.lesson" to "Pelajaran {0} · {1}",
        "learn.study.today.continue" to "Lanjut belajar",
        "learn.study.unit.title" to "Unit {0} · {1}",
        "learn.study.unit.guide" to "Poin kunci",
        "learn.study.unit.number" to "Sudah belajar {0} / {1} pelajaran",
        "learn.study.unit.meta" to "{0} · {1}",
        "learn.study.unit.test_closed" to "Ujian unit belum dibuka",
        "learn.study.unit.progress" to "Sudah sampai bagian {0}",
        "learn.study.unit.not_started" to "Belum dimulai",
        "learn.study.unit.done_on" to "{0} selesai",
        "learn.study.unit.done" to "Selesai",
        "learn.study.unit.minutes" to "{0} menit",
        "learn.study.unit.in_progress" to "Sedang berjalan",
        "learn.study.unit.locked" to "Belum terbuka",
        "learn.study.no_goal.title" to "Tetapkan target, mulai naikkan skor",
        "learn.study.no_goal.subtitle" to "Beri tahu tanggal ujianmu, 10 menit sehari sudah cukup.",
        "learn.study.no_goal.action" to "Tetapkan target",
        "learn.study.no_course" to "Kursus {0} sedang disiapkan",
        "learn.study.load_failed" to "Kursus gagal dimuat. Periksa jaringan lalu coba lagi.",
        "learn.study.retry" to "Coba lagi",
    )
    override val en = mapOf(
        "learn.study.goal.level" to "HSK {0}",
        "learn.study.goal.streak" to "{0}-day streak",
        "learn.study.header.switch" to "Switch course",
        "learn.study.today.kicker" to "Today's lesson · {0} min",
        "learn.study.today.lesson" to "Lesson {0} · {1}",
        "learn.study.today.continue" to "Continue learning",
        "learn.study.unit.title" to "Unit {0} · {1}",
        "learn.study.unit.guide" to "Key points",
        "learn.study.unit.number" to "Learned {0} / {1} lessons",
        "learn.study.unit.meta" to "{0} · {1}",
        "learn.study.unit.test_closed" to "Unit test not open yet",
        "learn.study.unit.progress" to "Learned up to part {0}",
        "learn.study.unit.not_started" to "Not started yet",
        "learn.study.unit.done_on" to "Finished {0}",
        "learn.study.unit.done" to "Finished",
        "learn.study.unit.minutes" to "{0} min",
        "learn.study.unit.in_progress" to "In progress",
        "learn.study.unit.locked" to "Locked",
        "learn.study.no_goal.title" to "Set a goal, start raising your score",
        "learn.study.no_goal.subtitle" to "Tell us your exam date; 10 minutes a day is enough.",
        "learn.study.no_goal.action" to "Set a goal",
        "learn.study.no_course" to "The {0} course is in the works",
        "learn.study.load_failed" to "Couldn't load the course. Check your connection and try again.",
        "learn.study.retry" to "Try again",
    )
    override val zh = mapOf(
        "learn.study.goal.level" to "HSK {0}",
        "learn.study.goal.streak" to "连续 {0} 天",
        "learn.study.header.switch" to "切换课程",
        "learn.study.today.kicker" to "今天这一课 · {0} 分钟",
        "learn.study.today.lesson" to "第 {0} 课　{1}",
        "learn.study.today.continue" to "继续上课",
        "learn.study.unit.title" to "第 {0} 单元 · {1}",
        "learn.study.unit.guide" to "要点",
        "learn.study.unit.number" to "已学 {0} / {1} 课",
        "learn.study.unit.meta" to "{0} · {1}",
        "learn.study.unit.test_closed" to "单元测验未开放",
        "learn.study.unit.progress" to "学到第 {0} 个环节",
        "learn.study.unit.not_started" to "还没开始",
        "learn.study.unit.done_on" to "{0} 学完",
        "learn.study.unit.done" to "已学完",
        "learn.study.unit.minutes" to "{0} 分钟",
        "learn.study.unit.in_progress" to "进行中",
        "learn.study.unit.locked" to "还未解锁",
        "learn.study.no_goal.title" to "设定目标，开始提分",
        "learn.study.no_goal.subtitle" to "告诉我们你的考试日期，每天 10 分钟就够。",
        "learn.study.no_goal.action" to "设定目标",
        "learn.study.no_course" to "{0} 课程正在制作中",
        "learn.study.load_failed" to "课程加载失败，检查网络后重试",
        "learn.study.retry" to "重试",
    )
}
