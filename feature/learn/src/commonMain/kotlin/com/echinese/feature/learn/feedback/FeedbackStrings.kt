package com.echinese.feature.learn.feedback

import com.echinese.core.designsystem.i18n.StringTable

/** Figma R-19 课内一键题目纠错抽屉文案表（前缀 learn.feedback.）。 */
object FeedbackStrings : StringTable {
    override val prefix = "learn.feedback."
    override val id = mapOf(
        "learn.feedback.title" to "Laporkan masalah soal",
        "learn.feedback.subtitle" to "Pilih jenis masalah agar tim konten segera memperbaikinya.",
        "learn.feedback.tag.audio" to "Audio kurang jelas",
        "learn.feedback.tag.pinyin" to "Kesalahan pinyin / hanzi",
        "learn.feedback.tag.translation" to "Terjemahan kurang alami",
        "learn.feedback.tag.answer" to "Kunci jawaban meragukan",
        "learn.feedback.tag.other" to "Lainnya",
        "learn.feedback.note_hint" to "Tambahkan catatan singkat (opsional)",
        "learn.feedback.submit" to "Kirim laporan",
        "learn.feedback.done" to "Terima kasih! Laporanmu sudah kami catat.",
    )
    override val en = mapOf(
        "learn.feedback.title" to "Report question issue",
        "learn.feedback.subtitle" to "Choose what looks wrong so our teaching team can fix it quickly.",
        "learn.feedback.tag.audio" to "Audio unclear",
        "learn.feedback.tag.pinyin" to "Pinyin or character typo",
        "learn.feedback.tag.translation" to "Unnatural translation",
        "learn.feedback.tag.answer" to "Disputed answer",
        "learn.feedback.tag.other" to "Other",
        "learn.feedback.note_hint" to "Add a short note (optional)",
        "learn.feedback.submit" to "Submit report",
        "learn.feedback.done" to "Thanks! Your feedback has been recorded.",
    )
    override val zh = mapOf(
        "learn.feedback.title" to "题目纠错反馈",
        "learn.feedback.subtitle" to "选择问题类型，教研团队会第一时间核对并修正。",
        "learn.feedback.tag.audio" to "音频不清或缺失",
        "learn.feedback.tag.pinyin" to "拼音或汉字有误",
        "learn.feedback.tag.translation" to "翻译不够自然",
        "learn.feedback.tag.answer" to "答案存在争议",
        "learn.feedback.tag.other" to "其他问题",
        "learn.feedback.note_hint" to "补充具体说明（选填）",
        "learn.feedback.submit" to "提交纠错",
        "learn.feedback.done" to "感谢反馈！我们已收到这条纠错记录。",
    )
}
