package com.echinese.core.data.ai

import com.echinese.core.model.LangCode
import com.echinese.core.model.ai.AiAction
import com.echinese.core.model.ai.AiAdvice
import com.echinese.core.model.learning.ProgressSnapshot
import com.echinese.core.model.route.Route

/**
 * 学习页「AI 今日建议」：按今日分钟 / 目标、到期复习数给一句话 + 1–2 个动作。
 * 纯本地规则，离线也返回；不消耗 AI 次数。
 */
internal fun adviceFor(snapshot: ProgressSnapshot, lang: LangCode): AiAdvice {
    val l = lang.asAiLang()
    val goal = snapshot.dailyGoalMinutes.coerceAtLeast(1)
    val scenario = ScenarioScripts.byId(if (snapshot.completion >= 0.5f) "u2" else "u1") ?: ScenarioScripts.u1
    val id = scenario.scenario.id

    val learn = AiAction(localized("Lanjut belajar", "Continue learning", "继续学习"), Route.TabRoute("learn"))
    val review = AiAction(localized("Ulangi sekarang", "Review now", "去复习"), Route.ReviewRoute("due"))
    val roleplay = AiAction(
        localized("Percakapan", "Role-play", "情景对话"),
        Route.AiChatRoute(thread = "scenario/$id", scenarioId = id),
    )

    return when {
        snapshot.reviewDue > 0 -> AiAdvice(
            text = when (l) {
                AiLang.Id ->
                    "Ada ${snapshot.reviewDue} kata jatuh tempo hari ini. Ulas 5 menit dulu, lalu lanjut satu pelajaran."
                AiLang.En ->
                    "You have ${snapshot.reviewDue} words due today. Review for 5 minutes, then continue one lesson."
                AiLang.Zh ->
                    "今天有 ${snapshot.reviewDue} 个词到期。先复习 5 分钟，再继续一课。"
            },
            actions = listOf(review, learn),
        )
        snapshot.minutesToday >= goal -> AiAdvice(
            text = when (l) {
                AiLang.Id -> "Target hari ini selesai! Pakai kosakata baru dalam percakapan singkat, ya."
                AiLang.En -> "Today's goal is done! Use your new words in a short role-play."
                AiLang.Zh -> "今天的目标完成了！去情景对话里用一用新词吧。"
            },
            actions = listOf(roleplay, learn),
        )
        snapshot.minutesToday <= 0 -> AiAdvice(
            text = when (l) {
                AiLang.Id -> "Hari ini belum mulai. Satu pelajaran singkat dulu, yuk!"
                AiLang.En -> "You haven't started today. Let's do one short lesson first!"
                AiLang.Zh -> "今天还没开始。先学一课短的，开始吧！"
            },
            actions = listOf(learn, roleplay),
        )
        else -> AiAdvice(
            text = when (l) {
                AiLang.Id ->
                    "Sudah ${snapshot.minutesToday} dari $goal menit. Lanjut ${goal - snapshot.minutesToday} menit lagi untuk mencapai target."
                AiLang.En ->
                    "You've done ${snapshot.minutesToday} of $goal minutes. ${goal - snapshot.minutesToday} more minutes to reach today's goal."
                AiLang.Zh ->
                    "今天已经学了 ${snapshot.minutesToday} 分钟，还差 ${goal - snapshot.minutesToday} 分钟完成目标。"
            },
            actions = listOf(learn, roleplay),
        )
    }
}
