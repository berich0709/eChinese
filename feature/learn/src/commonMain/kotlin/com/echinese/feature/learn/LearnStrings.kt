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
    )
    override val en = mapOf(
        "learn.tab" to "Learn",
        "learn.lock.prerequisite" to "Finish the previous lesson first",
        "learn.lock.not_yet" to "Not open yet, check back on schedule",
        "learn.lock.unknown" to "Not available yet",
        "learn.layout.unsupported" to "This course layout needs a newer app version",
        "learn.empty" to "No courses yet",
    )
    override val zh = mapOf(
        "learn.tab" to "学习",
        "learn.lock.prerequisite" to "先完成前面的课",
        "learn.lock.not_yet" to "还没到开放时间",
        "learn.lock.unknown" to "暂时无法打开",
        "learn.layout.unsupported" to "这门课的展示方式需要更新版本的 App",
        "learn.empty" to "还没有课程",
    )
}
