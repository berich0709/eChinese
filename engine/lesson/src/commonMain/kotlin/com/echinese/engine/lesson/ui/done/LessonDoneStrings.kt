package com.echinese.engine.lesson.ui.done

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 课时完成页（产品设计 v1，sop/19 第 04 节）的界面文案。
 *
 * 和 [com.echinese.engine.lesson.LessonStrings] 分开是因为完成页的组件与文案都在 ui/done 下维护；
 * 由 shell 在 LessonStrings 之后注册，同名的旧键（points / signup）以本表为准。
 */
object LessonDoneStrings : StringTable {
    override val prefix = "lesson.done."
    override val id = mapOf(
        "lesson.done.seal" to "完",
        "lesson.done.points" to "Yang kamu pelajari di pelajaran ini",
        "lesson.done.points_more" to "+{0}",
        "lesson.done.grammar_line" to "Tata bahasa: {0}",
        "lesson.done.ai_title" to "Ringkasan AI",
        "lesson.done.ai_entry" to "Buat ringkasan pelajaran ini",
        "lesson.done.meta" to "Waktu {0} menit · akurasi {1}%",
        "lesson.done.meta_time" to "Waktu {0} menit",
        "lesson.done.lesson_title" to "Pelajaran {0} · {1}",
        "lesson.done.next_kicker" to "Pelajaran berikutnya · {0} menit",
        "lesson.done.next_kicker_plain" to "Pelajaran berikutnya",
        "lesson.done.next_continue" to "Pelajaran berikutnya",
        "lesson.done.today_here" to "Berhenti untuk hari ini",
        "lesson.done.signup" to "Simpan progres — daftar gratis",
    )
    override val en = mapOf(
        "lesson.done.seal" to "完",
        "lesson.done.points" to "What you learned in this lesson",
        "lesson.done.points_more" to "+{0}",
        "lesson.done.grammar_line" to "Grammar: {0}",
        "lesson.done.ai_title" to "AI summary",
        "lesson.done.ai_entry" to "Generate this lesson's summary",
        "lesson.done.meta" to "Time {0} min · accuracy {1}%",
        "lesson.done.meta_time" to "Time {0} min",
        "lesson.done.lesson_title" to "Lesson {0} · {1}",
        "lesson.done.next_kicker" to "Next lesson · {0} min",
        "lesson.done.next_kicker_plain" to "Next lesson",
        "lesson.done.next_continue" to "Next lesson",
        "lesson.done.today_here" to "Stop here for today",
        "lesson.done.signup" to "Save progress — sign up free",
    )
    override val zh = mapOf(
        "lesson.done.seal" to "完",
        "lesson.done.points" to "这节课学会了",
        "lesson.done.points_more" to "+{0}",
        "lesson.done.grammar_line" to "语法：{0}",
        "lesson.done.ai_title" to "AI 小结",
        "lesson.done.ai_entry" to "生成本课小结",
        "lesson.done.meta" to "用时 {0} 分钟 · 正确率 {1}%",
        "lesson.done.meta_time" to "用时 {0} 分钟",
        "lesson.done.lesson_title" to "第 {0} 课　{1}",
        "lesson.done.next_kicker" to "下一课 · {0} 分钟",
        "lesson.done.next_kicker_plain" to "下一课",
        "lesson.done.next_continue" to "继续下一课",
        "lesson.done.today_here" to "今天先到这里",
        "lesson.done.signup" to "保存进度 — 免费注册",
    )
}
