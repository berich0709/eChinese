package com.echinese.feature.learn.speak

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 口语 Tab（AI 陪练 + 按话题分组的情景对话）的界面文案（前缀 speak.）。
 *
 * 话题名、课名、场景说明都是内容（来自考纲与 [com.echinese.core.model.LocalizedText]），不放这里；
 * 这里只放壳层文案：AI 卡、级别切换、分组的时长、跟读标签与空态。
 */
object SpeakStrings : StringTable {
    override val prefix = "speak."
    override val id = mapOf(
        "speak.tab" to "Bicara",
        "speak.title" to "Bicara",
        "speak.subtitle" to "Latih dialog pendek dari pelajaran, lalu tirukan.",
        "speak.level" to "HSK {0}",
        "speak.level.switch" to "Ganti level HSK",
        "speak.ai.title" to "Tutor AI",
        "speak.ai.sub" to "Ngobrol bebas dengan AI kapan saja.",
        "speak.ai.free" to "Ngobrol bebas",
        "speak.ai.scenario" to "Dialog situasi",
        "speak.ai.soon" to "Segera hadir",
        "speak.scenarios" to "Dialog situasi",
        "speak.topic.minutes" to "{0} mnt",
        "speak.row.shadow" to "Tirukan",
        "speak.empty" to "Belum ada dialog di level ini",
        "speak.no_goal.title" to "Tetapkan target dulu",
        "speak.no_goal.sub" to "Level HSK targetmu menentukan dialog yang muncul di sini.",
        "speak.no_goal.action" to "Tetapkan target",
    )
    override val en = mapOf(
        "speak.tab" to "Speak",
        "speak.title" to "Speak",
        "speak.subtitle" to "Practise short dialogues from your lessons, then shadow them.",
        "speak.level" to "HSK {0}",
        "speak.level.switch" to "Change HSK level",
        "speak.ai.title" to "AI Tutor",
        "speak.ai.sub" to "Talk freely with AI anytime.",
        "speak.ai.free" to "Free talk",
        "speak.ai.scenario" to "Scenario talk",
        "speak.ai.soon" to "Coming soon",
        "speak.scenarios" to "Scenario dialogues",
        "speak.topic.minutes" to "{0} min",
        "speak.row.shadow" to "Shadow",
        "speak.empty" to "No dialogues at this level yet",
        "speak.no_goal.title" to "Set a goal first",
        "speak.no_goal.sub" to "Your HSK target level decides which dialogues appear here.",
        "speak.no_goal.action" to "Set a goal",
    )
    override val zh = mapOf(
        "speak.tab" to "口语",
        "speak.title" to "口语",
        "speak.subtitle" to "跟读课文里的短对话，练情景表达。",
        "speak.level" to "HSK {0}",
        "speak.level.switch" to "切换 HSK 级别",
        "speak.ai.title" to "AI 陪练",
        "speak.ai.sub" to "随时和 AI 自由对话。",
        "speak.ai.free" to "自由对话",
        "speak.ai.scenario" to "情景对话",
        "speak.ai.soon" to "即将上线",
        "speak.scenarios" to "情景对话",
        "speak.topic.minutes" to "{0} 分钟",
        "speak.row.shadow" to "跟读",
        "speak.empty" to "这一级还没有情景对话",
        "speak.no_goal.title" to "先设定目标",
        "speak.no_goal.sub" to "目标 HSK 级别决定这里显示的情景对话。",
        "speak.no_goal.action" to "设定目标",
    )
}
