package com.echinese.feature.learn.home

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 学习页底部双卡的界面文案（前缀 learn.home.）。
 * 分钟数和到期数来自数据，这里只放标题与带参数的数值文案。
 */
object HomeStrings : StringTable {
    override val prefix = "learn.home."
    override val id = mapOf(
        "learn.home.daily.title" to "Misi hari ini",
        "learn.home.daily.minutes" to "{0} / {1} menit",
        "learn.home.review.title" to "Ulasan",
        "learn.home.review.due" to "{0} jatuh tempo",
    )
    override val en = mapOf(
        "learn.home.daily.title" to "Today's mission",
        "learn.home.daily.minutes" to "{0} / {1} min",
        "learn.home.review.title" to "Review",
        "learn.home.review.due" to "{0} due",
    )
    override val zh = mapOf(
        "learn.home.daily.title" to "今日任务",
        "learn.home.daily.minutes" to "{0} / {1} 分钟",
        "learn.home.review.title" to "复习",
        "learn.home.review.due" to "{0} 个到期",
    )
}
