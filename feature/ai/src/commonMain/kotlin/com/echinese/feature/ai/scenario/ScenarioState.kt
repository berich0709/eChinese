package com.echinese.feature.ai.scenario

import com.echinese.core.model.ai.AiCorrection
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiQuota
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.ai.AiScenario

/**
 * 情景对话页的不可变界面状态。
 *
 * 目标进度、完成卡数字都从 [messages] 推导（标记在老师回复里），不另存一份，避免线程恢复后状态不一致。
 * 页面只读这个 state，事件通过回调向上传。
 */
internal data class ScenarioUiState(
    val scenario: AiScenario,
    val messages: List<AiMessage> = emptyList(),
    /** 正在流式到达的老师回复（Done 后清空并入库为 [messages] 的最后一条）。 */
    val streamingText: String = "",
    /** 流式期间收到的纠正；入库时附在老师消息上。 */
    val pendingCorrection: AiCorrection? = null,
    val sending: Boolean = false,
    val online: Boolean = true,
    val quota: AiQuota = AiQuota(),
    /** 最近一次失败（离线 / 次数 / 服务不可用），用于顶部提示条。 */
    val failure: AiFailure? = null,
) {
    val goalCount: Int get() = scenario.goals.size

    val completedGoals: Set<Int> get() = completedScenarioGoals(messages, goalCount)

    /** 全部目标完成：显示完成卡，输入栏收起。 */
    val complete: Boolean get() = isScenarioComplete(messages, goalCount)

    val userTurns: Int get() = scenarioUserTurns(messages)

    val correctionCount: Int get() = scenarioCorrections(messages)

    val elapsedMs: Long get() = scenarioElapsedMs(messages)

    /** 完成卡的「老师总结」：老师最后一条回复（去掉目标标记）。 */
    val lastTeacherText: String
        get() = messages.lastOrNull { it.role == AiRole.Assistant }
            ?.let { visibleScenarioText(it.text) }
            .orEmpty()

    val hints: List<String> get() = scenarioHints(scenario)

    /** 离线或次数用完：输入框禁用、不可发送。 */
    val blocked: Boolean get() = !online || quota.exhausted

    /** 可以发新消息：开场白已写入、没完成、没离线、次数没用完、也不在流式回复中。 */
    val canSend: Boolean get() = !blocked && !sending && !complete && messages.isNotEmpty()
}
