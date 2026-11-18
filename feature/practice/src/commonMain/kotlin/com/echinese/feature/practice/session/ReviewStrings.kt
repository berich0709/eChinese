package com.echinese.feature.practice.session

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 复习 / 错题 / 生词 / 专项练习页的界面文案（前缀 practice.review.）。
 *
 * 完成页的副标题按题目来源（[reviewSubtitleKey]）取；空态页只有一句标题和一个返回按钮。
 * 课时播放器与完成页自己的文案在 engine:lesson 的 LessonStrings 里，这里只放本页新增的文案。
 */
object ReviewStrings : StringTable {
    override val prefix = "practice.review."
    override val id = mapOf(
        "practice.review.empty.title" to "Belum ada yang perlu diulas",
        "practice.review.empty.back" to "Kembali",
        "practice.review.subtitle.due" to "Ulasan hari ini",
        "practice.review.subtitle.wrong" to "Buku kesalahan",
        "practice.review.subtitle.words" to "Kosakata saya",
        "practice.review.subtitle.tone" to "Nada",
        "practice.review.subtitle.listening" to "Mendengar",
        "practice.review.subtitle.reading" to "Membaca",
        "practice.review.subtitle.hanzi" to "Hanzi",
    )
    override val en = mapOf(
        "practice.review.empty.title" to "Nothing to review yet",
        "practice.review.empty.back" to "Back",
        "practice.review.subtitle.due" to "Today's review",
        "practice.review.subtitle.wrong" to "Mistakes",
        "practice.review.subtitle.words" to "My words",
        "practice.review.subtitle.tone" to "Tones",
        "practice.review.subtitle.listening" to "Listening",
        "practice.review.subtitle.reading" to "Reading",
        "practice.review.subtitle.hanzi" to "Hanzi",
    )
    override val zh = mapOf(
        "practice.review.empty.title" to "暂时没有要复习的内容",
        "practice.review.empty.back" to "返回",
        "practice.review.subtitle.due" to "今日复习",
        "practice.review.subtitle.wrong" to "错题本",
        "practice.review.subtitle.words" to "生词本",
        "practice.review.subtitle.tone" to "声调",
        "practice.review.subtitle.listening" to "听力",
        "practice.review.subtitle.reading" to "阅读",
        "practice.review.subtitle.hanzi" to "汉字",
    )
}

/**
 * 来源 → 完成页副标题文案键。来源由练习 Tab 传入（due / wrong / words / tone / listening / reading / hanzi）；
 * 未知来源按「今日复习」显示，避免把内部字符串画到界面上。
 */
internal fun reviewSubtitleKey(source: String): String = when (source) {
    "wrong" -> "practice.review.subtitle.wrong"
    "words" -> "practice.review.subtitle.words"
    "tone" -> "practice.review.subtitle.tone"
    "listening" -> "practice.review.subtitle.listening"
    "reading" -> "practice.review.subtitle.reading"
    "hanzi" -> "practice.review.subtitle.hanzi"
    else -> "practice.review.subtitle.due"
}
