package com.echinese.feature.learn.courses

import com.echinese.core.designsystem.i18n.StringTable

/** 课程切换面板的界面文案（前缀 learn.course.）。课程标题、单元数、课时数来自数据。 */
object CourseStrings : StringTable {
    override val prefix = "learn.course."
    override val id = mapOf(
        "learn.course.title" to "Pilih kursus",
        "learn.course.main" to "Kursus utama",
        "learn.course.special" to "Kursus khusus",
        "learn.course.done" to "Selesai · {0}%",
        "learn.course.current" to "Sedang dipelajari · {0}%",
        "learn.course.stats" to "{0} unit · {1} pelajaran",
        "learn.course.premium" to "Premium",
    )
    override val en = mapOf(
        "learn.course.title" to "Choose course",
        "learn.course.main" to "Main courses",
        "learn.course.special" to "Special courses",
        "learn.course.done" to "Completed · {0}%",
        "learn.course.current" to "In progress · {0}%",
        "learn.course.stats" to "{0} units · {1} lessons",
        "learn.course.premium" to "Premium",
    )
    override val zh = mapOf(
        "learn.course.title" to "选择课程",
        "learn.course.main" to "主线课程",
        "learn.course.special" to "专项课程",
        "learn.course.done" to "已完成 · {0}%",
        "learn.course.current" to "正在学习 · {0}%",
        "learn.course.stats" to "{0} 单元 · {1} 课",
        "learn.course.premium" to "Premium",
    )
}
