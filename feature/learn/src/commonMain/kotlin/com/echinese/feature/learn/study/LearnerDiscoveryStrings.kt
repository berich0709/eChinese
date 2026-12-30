package com.echinese.feature.learn.study

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 发现流筛选与供给徽标三语文案表（前缀 `learner.disc.`，保持单文件 ≤ 400 行且前缀唯一）。
 */
object LearnerDiscoveryStrings : StringTable {
    override val prefix = "learner.disc."

    override val id = mapOf(
        "learner.disc.more_title" to "Temukan Kursus & Tryout Lainnya",
        "learner.disc.filter_all" to "Semua",
        "learner.disc.filter_course" to "Kursus",
        "learner.disc.filter_exam" to "Tryout",
        "learner.disc.badge_new" to "✨ Baru",
        "learner.disc.badge_hot" to "🔥 Populer",
        "learner.disc.badge_done" to "✓ Selesai",
        "learner.disc.exam_meta" to "{0} soal · {1} menit",
    )

    override val en = mapOf(
        "learner.disc.more_title" to "Discover More Courses & Mock Exams",
        "learner.disc.filter_all" to "All",
        "learner.disc.filter_course" to "Courses",
        "learner.disc.filter_exam" to "Mock exams",
        "learner.disc.badge_new" to "✨ New",
        "learner.disc.badge_hot" to "🔥 Popular",
        "learner.disc.badge_done" to "✓ Completed",
        "learner.disc.exam_meta" to "{0} questions · {1} min",
    )

    override val zh = mapOf(
        "learner.disc.more_title" to "发现更多好课与模考",
        "learner.disc.filter_all" to "全部",
        "learner.disc.filter_course" to "课程",
        "learner.disc.filter_exam" to "模考",
        "learner.disc.badge_new" to "✨ 新上线",
        "learner.disc.badge_hot" to "🔥 热门",
        "learner.disc.badge_done" to "✓ 已学完",
        "learner.disc.exam_meta" to "{0} 题 · {1} 分钟",
    )
}
