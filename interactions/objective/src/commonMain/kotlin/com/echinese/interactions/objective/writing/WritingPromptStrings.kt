package com.echinese.interactions.objective.writing

import com.echinese.core.designsystem.i18n.StringTable

object WritingPromptStrings : StringTable {
    override val prefix = "writing."
    override val id = mapOf(
        "writing.placeholder_essay" to "Tulis paragraf bahasa Mandarin Anda di sini…",
        "writing.placeholder_sentence" to "Tulis kalimat bahasa Mandarin Anda di sini…",
        "writing.count_char" to "{0} aksara",
        "writing.count_word" to "{0} kata",
        "writing.range_between" to "Disarankan {0}–{1}",
        "writing.range_min" to "Minimal {0}",
        "writing.range_max" to "Maksimal {0}",
        "writing.gap_below" to "Kurang {0} lagi",
        "writing.gap_above" to "Melebihi {0}",
        "writing.your_answer" to "Jawaban Anda",
        "writing.rubric_title" to "Kriteria penilaian",
        "writing.rubric_pts" to "{0} poin",
        "writing.reference_title" to "Contoh jawaban referensi",
    )
    override val en = mapOf(
        "writing.placeholder_essay" to "Write your Chinese paragraph here…",
        "writing.placeholder_sentence" to "Write your Chinese sentence here…",
        "writing.count_char" to "{0} chars",
        "writing.count_word" to "{0} words",
        "writing.range_between" to "Suggested {0}–{1}",
        "writing.range_min" to "At least {0}",
        "writing.range_max" to "Up to {0}",
        "writing.gap_below" to "{0} more recommended",
        "writing.gap_above" to "{0} over suggested max",
        "writing.your_answer" to "Your response",
        "writing.rubric_title" to "Scoring rubric",
        "writing.rubric_pts" to "{0} pts",
        "writing.reference_title" to "Reference answer",
    )
    override val zh = mapOf(
        "writing.placeholder_essay" to "请在此输入你的中文短文作答…",
        "writing.placeholder_sentence" to "请在此输入你的中文句子作答…",
        "writing.count_char" to "已写 {0} 字",
        "writing.count_word" to "已写 {0} 词",
        "writing.range_between" to "建议 {0}–{1}",
        "writing.range_min" to "不少于 {0}",
        "writing.range_max" to "不超过 {0}",
        "writing.gap_below" to "距建议下限还差 {0}",
        "writing.gap_above" to "超出建议上限 {0}",
        "writing.your_answer" to "你的作答",
        "writing.rubric_title" to "评分维度与自评参考",
        "writing.rubric_pts" to "{0} 分",
        "writing.reference_title" to "参考范文",
    )
}
