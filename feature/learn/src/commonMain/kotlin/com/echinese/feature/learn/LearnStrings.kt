package com.echinese.feature.learn

import com.echinese.core.designsystem.i18n.StringTable

/** 学习板块文案（前缀 learn.）。 */
object LearnStrings : StringTable {
    override val prefix = "learn."
    override val id = mapOf(
        "learn.tab" to "Belajar",
        "learn.lock.prerequisite" to "Selesaikan pelajaran sebelumnya dulu",
        "learn.lock.not_yet" to "Belum dibuka, tunggu jadwalnya",
        "learn.lock.unknown" to "Belum bisa dibuka",
        "learn.layout.unsupported" to "Tampilan kursus ini butuh versi aplikasi yang lebih baru",
        "learn.empty" to "Belum ada kursus",
        "learn.lesson.today_done.title" to "Tugas hari ini selesai",
        "learn.lesson.today_done.summary" to "Hari ini {0} menit · {1} poin dikuasai",
        "learn.lesson.today_done.streak" to "{0} hari berturut-turut",
        "learn.lesson.today_done.score_label" to "Skor perkiraan (estimasi)",
        "learn.lesson.today_done.score" to "{0} → {1}",
        "learn.lesson.today_done.score_gain" to "+{0}",
        "learn.lesson.today_done.points" to "Poin yang dikuasai",
        "learn.lesson.today_done.continue" to "Oke",
    )
    override val en = mapOf(
        "learn.tab" to "Learn",
        "learn.lock.prerequisite" to "Finish the previous lesson first",
        "learn.lock.not_yet" to "Not open yet, check back on schedule",
        "learn.lock.unknown" to "Not available yet",
        "learn.layout.unsupported" to "This course layout needs a newer app version",
        "learn.empty" to "No courses yet",
        "learn.lesson.today_done.title" to "Today's tasks are done",
        "learn.lesson.today_done.summary" to "{0} min today · {1} points mastered",
        "learn.lesson.today_done.streak" to "{0}-day streak",
        "learn.lesson.today_done.score_label" to "Estimated score (estimate)",
        "learn.lesson.today_done.score" to "{0} → {1}",
        "learn.lesson.today_done.score_gain" to "+{0}",
        "learn.lesson.today_done.points" to "Points mastered",
        "learn.lesson.today_done.continue" to "OK",
    )
    override val zh = mapOf(
        "learn.tab" to "学习",
        "learn.lock.prerequisite" to "先完成前面的课",
        "learn.lock.not_yet" to "还没到开放时间",
        "learn.lock.unknown" to "暂时无法打开",
        "learn.layout.unsupported" to "这门课的展示方式需要更新版本的 App",
        "learn.empty" to "还没有课程",
        "learn.lesson.today_done.title" to "今天的任务完成了",
        "learn.lesson.today_done.summary" to "今天 {0} 分钟 · 学会 {1} 个考点",
        "learn.lesson.today_done.streak" to "连续 {0} 天",
        "learn.lesson.today_done.score_label" to "预计分数（估算）",
        "learn.lesson.today_done.score" to "{0} → {1}",
        "learn.lesson.today_done.score_gain" to "+{0}",
        "learn.lesson.today_done.points" to "学会的考点",
        "learn.lesson.today_done.continue" to "好的",
    )
}
