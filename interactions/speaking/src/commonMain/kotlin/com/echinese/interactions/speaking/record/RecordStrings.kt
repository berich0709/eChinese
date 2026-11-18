package com.echinese.interactions.speaking.record

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 跟读插件的界面文案。汉字、拼音、译文都来自题目数据；这里只放按钮、状态和评分说明。
 * 三种语言的键必须一致，单测用 problems() 校验。
 */
object RecordStrings : StringTable {
    override val prefix = "speaking.record."
    override val id = mapOf(
        "speaking.record.listen" to "Dengar contoh",
        "speaking.record.slow" to "0.6×",
        "speaking.record.tap" to "Ketuk untuk merekam",
        "speaking.record.recording" to "Merekam… ketuk untuk berhenti",
        "speaking.record.rerecord" to "Ketuk untuk merekam ulang",
        "speaking.record.mic_start" to "Mulai merekam",
        "speaking.record.mic_stop" to "Berhenti merekam",
        "speaking.record.permission" to "Izin mikrofon diperlukan untuk merekam.",
        "speaking.record.start_failed" to "Tidak bisa memulai perekaman. Coba lagi.",
        "speaking.record.pending" to "AI sedang menilai…",
        "speaking.record.score" to "{0} poin",
        "speaking.record.score_label" to "Skor pelafalan",
        "speaking.record.grade.excellent" to "Luar biasa",
        "speaking.record.grade.good" to "Bagus",
        "speaking.record.grade.practice" to "Coba lagi",
        "speaking.record.issue.tone" to "Nada",
        "speaking.record.issue.initial" to "Inisial",
        "speaking.record.issue.final" to "Final",
        "speaking.record.issue.fluency" to "Kelancaran",
    )
    override val en = mapOf(
        "speaking.record.listen" to "Listen to example",
        "speaking.record.slow" to "0.6×",
        "speaking.record.tap" to "Tap to record",
        "speaking.record.recording" to "Recording… tap to stop",
        "speaking.record.rerecord" to "Tap to record again",
        "speaking.record.mic_start" to "Start recording",
        "speaking.record.mic_stop" to "Stop recording",
        "speaking.record.permission" to "Microphone permission is needed to record.",
        "speaking.record.start_failed" to "Couldn't start recording. Try again.",
        "speaking.record.pending" to "AI is scoring…",
        "speaking.record.score" to "{0} points",
        "speaking.record.score_label" to "Pronunciation score",
        "speaking.record.grade.excellent" to "Excellent",
        "speaking.record.grade.good" to "Good",
        "speaking.record.grade.practice" to "Keep practicing",
        "speaking.record.issue.tone" to "Tone",
        "speaking.record.issue.initial" to "Initial",
        "speaking.record.issue.final" to "Final",
        "speaking.record.issue.fluency" to "Fluency",
    )
    override val zh = mapOf(
        "speaking.record.listen" to "听示范",
        "speaking.record.slow" to "0.6×",
        "speaking.record.tap" to "点击开始录音",
        "speaking.record.recording" to "录音中… 点击停止",
        "speaking.record.rerecord" to "点击重新录音",
        "speaking.record.mic_start" to "开始录音",
        "speaking.record.mic_stop" to "停止录音",
        "speaking.record.permission" to "需要麦克风权限才能录音。",
        "speaking.record.start_failed" to "无法开始录音，请重试。",
        "speaking.record.pending" to "AI 正在评分…",
        "speaking.record.score" to "{0} 分",
        "speaking.record.score_label" to "发音得分",
        "speaking.record.grade.excellent" to "很棒",
        "speaking.record.grade.good" to "不错",
        "speaking.record.grade.practice" to "再练练",
        "speaking.record.issue.tone" to "声调",
        "speaking.record.issue.initial" to "声母",
        "speaking.record.issue.final" to "韵母",
        "speaking.record.issue.fluency" to "流利度",
    )
}
