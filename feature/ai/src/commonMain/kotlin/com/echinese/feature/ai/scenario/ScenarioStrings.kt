package com.echinese.feature.ai.scenario

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 情景对话的界面文案（prefix `scenario.`）。公开给 shell 注册；未注册时 [scenarioString] 会回退到这张表。
 *
 * 情景标题、双方角色、目标、开场白、AI 回复都是内容，来自 [com.echinese.core.model.ai.AiScenario]
 * 与 [com.echinese.core.data.api.AiService]，不在这里。
 */
object ScenarioStrings : StringTable {
    override val prefix = "scenario."
    override val id = mapOf(
        "scenario.teacher" to "Lin Laoshi",
        "scenario.teacher.initial" to "林",
        "scenario.roles" to "Kamu: {0} · {1}: {2}",
        "scenario.goals" to "Target",
        "scenario.goals.progress" to "{0}/{1}",
        "scenario.hint" to "Petunjuk",
        "scenario.input" to "Katakan dalam bahasa Mandarin…",
        "scenario.send" to "Kirim",
        "scenario.back" to "Kembali",
        "scenario.offline" to "Guru AI butuh internet",
        "scenario.quota" to "Batas pesan AI hari ini habis",
        "scenario.unavailable" to "Guru AI sedang sibuk. Coba lagi nanti.",
        "scenario.typing" to "Sedang menulis…",
        "scenario.correction" to "Koreksi",
        "scenario.done.title" to "Selesai!",
        "scenario.done.sub" to "Semua target tercapai.",
        "scenario.done.summary" to "{0}: {1}",
        "scenario.done.time" to "Waktu",
        "scenario.done.turns" to "Kalimat",
        "scenario.done.corrections" to "Koreksi",
        "scenario.done.again" to "Coba lagi",
        "scenario.done.back" to "Kembali ke Guru AI",
        "scenario.recommended" to "Disarankan",
    )
    override val en = mapOf(
        "scenario.teacher" to "Lin Laoshi",
        "scenario.teacher.initial" to "林",
        "scenario.roles" to "You: {0} · {1}: {2}",
        "scenario.goals" to "Goals",
        "scenario.goals.progress" to "{0}/{1}",
        "scenario.hint" to "Hint",
        "scenario.input" to "Say it in Chinese…",
        "scenario.send" to "Send",
        "scenario.back" to "Back",
        "scenario.offline" to "AI Teacher needs internet",
        "scenario.quota" to "You've used all AI messages for today",
        "scenario.unavailable" to "AI Teacher is busy. Please try again.",
        "scenario.typing" to "Typing…",
        "scenario.correction" to "Correction",
        "scenario.done.title" to "Complete!",
        "scenario.done.sub" to "All goals completed.",
        "scenario.done.summary" to "{0}: {1}",
        "scenario.done.time" to "Time",
        "scenario.done.turns" to "Sentences",
        "scenario.done.corrections" to "Corrections",
        "scenario.done.again" to "Try again",
        "scenario.done.back" to "Back to AI Teacher",
        "scenario.recommended" to "Recommended",
    )
    override val zh = mapOf(
        "scenario.teacher" to "林老师",
        "scenario.teacher.initial" to "林",
        "scenario.roles" to "你：{0} · {1}：{2}",
        "scenario.goals" to "目标",
        "scenario.goals.progress" to "{0}/{1}",
        "scenario.hint" to "提示我",
        "scenario.input" to "用中文说一句…",
        "scenario.send" to "发送",
        "scenario.back" to "返回",
        "scenario.offline" to "AI 老师需要联网",
        "scenario.quota" to "今天的 AI 次数已用完",
        "scenario.unavailable" to "AI 老师暂时忙，请稍后再试。",
        "scenario.typing" to "正在输入…",
        "scenario.correction" to "纠正",
        "scenario.done.title" to "完成",
        "scenario.done.sub" to "所有目标已完成",
        "scenario.done.summary" to "{0}：{1}",
        "scenario.done.time" to "用时",
        "scenario.done.turns" to "说了几句",
        "scenario.done.corrections" to "纠正几处",
        "scenario.done.again" to "再来一次",
        "scenario.done.back" to "回到 AI 老师",
        "scenario.recommended" to "推荐",
    )
}
