package com.echinese.feature.ai.scenario

import com.echinese.core.model.Langs
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.ai.AiScenario

/*
 * 情景对话的纯逻辑：解析 AI 回复里的目标进度标记、判断全部目标完成、统计完成卡数字。
 * 标记格式由 AI-01 的 Mock 脚本定义：完成第 N 个目标的那条回复以 `[goal:N] ` 开头。
 * 消息原样保存在线程里（留痕），界面显示时去掉标记。
 */

internal const val SCENARIO_GOAL_MARKER_START = "[goal:"
private val SCENARIO_GOAL_MARKER = Regex("""\[goal:(\d+)\]\s*""")
private const val SCENARIO_HINT_LIMIT = 2

/** 一条回复里的全部目标序号（可能没有）。 */
internal fun goalNumbers(text: String): List<Int> =
    SCENARIO_GOAL_MARKER.findAll(text).mapNotNull { it.groupValues.getOrNull(1)?.toIntOrNull() }.toList()

/**
 * 气泡里显示的文字：去掉目标标记和标记后的空白。
 * 流式回复刚开始、标记还没发全（如 `[go`、`[goa`、`[goal:2`）时先显示空串，避免闪一下协议片段。
 */
internal fun visibleScenarioText(text: String): String {
    if (!text.contains(']')) {
        val partial = text.trimEnd()
        val looksLikeMarker = partial.isNotEmpty() &&
            (SCENARIO_GOAL_MARKER_START.startsWith(partial) || partial.startsWith(SCENARIO_GOAL_MARKER_START))
        if (looksLikeMarker) return ""
    }
    return SCENARIO_GOAL_MARKER.replace(text, "").trim()
}

/** 已完成的目标序号：只看老师的消息，忽略用户自己打出的类似文本；越界序号忽略。 */
internal fun completedScenarioGoals(messages: List<AiMessage>, goalCount: Int): Set<Int> {
    if (goalCount <= 0) return emptySet()
    return messages.asSequence()
        .filter { it.role == AiRole.Assistant }
        .flatMap { goalNumbers(it.text).asSequence() }
        .filter { it in 1..goalCount }
        .toSet()
}

/** 全部目标完成：目标非空，且 1..N 都出现过（重复标记不重复计数）。 */
internal fun isScenarioComplete(messages: List<AiMessage>, goalCount: Int): Boolean =
    goalCount > 0 && completedScenarioGoals(messages, goalCount).size >= goalCount

/** 「说了几句」：用户发出的消息数（开场白是老师说的，不算）。 */
internal fun scenarioUserTurns(messages: List<AiMessage>): Int = messages.count { it.role == AiRole.User }

/** 「纠正几处」：带纠正卡片的老师消息数。 */
internal fun scenarioCorrections(messages: List<AiMessage>): Int = messages.count { it.correction != null }

/**
 * 「用时」：线程里第一条到最后一条消息的时间差（毫秒）。
 * 不依赖当前时间；时间戳由 AiService 在入库时补齐，截图与单测都能给定值。
 */
internal fun scenarioElapsedMs(messages: List<AiMessage>): Long {
    val times = messages.map { it.atMs }.filter { it > 0 }
    if (times.size < 2) return 0
    return (times.max() - times.min()).coerceAtLeast(0)
}

/** 完成卡的时长：分:秒（超过一小时仍按分钟显示）。 */
internal fun formatScenarioDuration(elapsedMs: Long): String {
    val totalSeconds = (elapsedMs.coerceAtLeast(0) / 1_000)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

/**
 * 「提示我」的两句建议：取目标的中文说法（学习者要说的是中文，目标清单则跟随界面语言）。
 * 目标本身就是数据，不在界面里另写一套例句。
 */
internal fun scenarioHints(scenario: AiScenario, limit: Int = SCENARIO_HINT_LIMIT): List<String> =
    scenario.goals.asSequence()
        .map { it[Langs.ZH].trim() }
        .filter { it.isNotEmpty() }
        .take(limit)
        .toList()
