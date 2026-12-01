package com.echinese.feature.practice.discover

import com.echinese.core.data.api.AiService
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiCorrection
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.ai.AiScenario
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Goal
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/*
 * AI 对话页（docs/sop/19 第 06 节右图）的状态与发送逻辑。
 *
 * 消息按线程保存在 AiService（free / ask / scenario/<id>），页面打开时读线程，情景对话第一次打开时写入开场白。
 * 发送时先把用户消息写进线程，再流式收集 AiChunk：Delta 拼回复、Correction 记在用户句子下、Failed 显示原因；
 * 成功后把老师回复写回线程。目标清单的 [goal:N] 标记从显示文字里去掉，并按序号打勾。
 */

/** 对话里的一条消息：原始消息 + 显示用的纠正 / 是否说对。[checked] 为 true 时显示绿色「✓ 很地道」。 */
internal data class AiChatMessageUi(
    val message: AiMessage,
    val correction: AiCorrection? = null,
    val checked: Boolean = false,
) {
    val fromUser: Boolean get() = message.role == AiRole.User
}

/** AI 对话页的不可变状态；[loaded] 为 false 时只显示顶栏。 */
internal data class AiChatUiState(
    val loaded: Boolean = false,
    val ask: Boolean = false,
    val scenario: AiScenario? = null,
    val missingScenario: Boolean = false,
    val messages: List<AiChatMessageUi> = emptyList(),
    val draft: String = "",
    val sending: Boolean = false,
    /** 正在流式接收的回复（已经去掉目标标记）；null 表示没有在收。 */
    val streamingText: String? = null,
    val failure: AiFailure? = null,
    val completedGoals: Set<Int> = emptySet(),
    val lang: LangCode = Langs.ID,
    /** 当前目标的 HSK 级别；情景自带 hskLevel 时界面优先显示情景的。 */
    val level: Int? = null,
)

/** 目标标记：[goal:N] 出现在 Mock 情景回复的开头，界面据此给目标清单打勾。 */
private val GOAL_MARKER = Regex("""\[goal:(\d+)]\s*""")

/**
 * 去掉回复里的目标标记，返回显示文字与该句完成的目标序号（纯函数，单测直接调用）。
 * 流式分块把标记切成两半时（开头是 `[goal:` 但还没收到 `]`），先不显示这一小段。
 */
internal fun stripGoalMarkers(raw: String): Pair<String, Set<Int>> {
    val goals = GOAL_MARKER.findAll(raw).mapNotNull { it.groupValues[1].toIntOrNull() }.toSet()
    var text = GOAL_MARKER.replace(raw, "")
    if (text.startsWith("[goal:") && !text.contains(']')) text = ""
    return text.trimStart() to goals
}

/** 把线程消息整理成界面消息：老师回复去目标标记，用户句子挂上纠正 / 绿色对勾。 */
internal data class DecoratedChat(
    val messages: List<AiChatMessageUi>,
    val completedGoals: Set<Int>,
)

internal fun decorateChat(
    messages: List<AiMessage>,
    corrections: Map<String, AiCorrection> = emptyMap(),
): DecoratedChat {
    var goals = emptySet<Int>()
    val decorated = messages.mapIndexed { index, message ->
        if (message.role == AiRole.User) {
            val nextAssistant = messages.getOrNull(index + 1)?.takeIf { it.role == AiRole.Assistant }
            val correction = corrections[message.id] ?: message.correction ?: nextAssistant?.correction
            AiChatMessageUi(
                message = message,
                correction = correction,
                // 有老师回复且没有纠正 = 说对了；失败的请求后面没有回复，不显示绿字。
                checked = correction == null && nextAssistant != null,
            )
        } else {
            val (text, parsed) = stripGoalMarkers(message.text)
            goals = goals + parsed
            AiChatMessageUi(message = message.copy(text = text))
        }
    }
    return DecoratedChat(messages = decorated, completedGoals = goals)
}

/**
 * AI 对话页的 Model：打开时读线程（情景对话补开场白），发送时流式收集并在结束后刷新线程。
 * 取数失败不崩溃：读线程失败按空线程显示，发送失败按 [AiFailure.Unavailable] 提示。
 */
internal class AiChatModel(
    private val ai: AiService,
    private val goal: StateFlow<Goal?>,
    private val settings: StateFlow<UserSettings>,
    private val clock: Clock,
    route: Route.AiChatRoute,
) {
    private val scenarioId = route.scenarioId?.takeIf { it.isNotBlank() }
    private val ask = route.thread == THREAD_ASK
    private val threadId = route.thread.ifBlank {
        scenarioId?.let { scenarioThread(it) } ?: THREAD_FREE
    }

    private val _state = MutableStateFlow(AiChatUiState(ask = ask))
    val state: StateFlow<AiChatUiState> = _state.asStateFlow()

    /** 本轮会话里收到的纠正（线程消息本身没有这个字段时用）；按用户消息 id 关联。 */
    private val corrections = mutableMapOf<String, AiCorrection>()
    private var seq = 0

    /** 打开页面：读设置 / 目标 / 情景，把线程消息整理成界面状态；情景对话线程为空时写入开场白。 */
    suspend fun load() {
        val currentSettings = settings.value
        val currentGoal = goal.value
        var scenario: AiScenario? = null
        if (scenarioId != null) {
            scenario = loadDiscoverOrNull {
                ai.scenarios(currentSettings.currentCourseId.orEmpty())
            }?.firstOrNull { it.id == scenarioId }
        }
        val base = AiChatUiState(
            loaded = true,
            ask = ask,
            scenario = scenario,
            missingScenario = scenarioId != null && scenario == null,
            lang = currentSettings.explainLang,
            level = currentGoal?.level,
        )
        if (scenario != null && scenario.opening.isNotBlank()) {
            val existing = loadDiscoverOrNull { ai.thread(threadId).first() }.orEmpty()
            if (existing.isEmpty()) {
                loadDiscoverOrNull {
                    ai.append(
                        threadId,
                        AiMessage(id = "", role = AiRole.Assistant, text = scenario.opening, atMs = clock.nowMs()),
                    )
                }
            }
        }
        val thread = loadDiscoverOrNull { ai.thread(threadId).first() }.orEmpty()
        val decorated = decorateChat(thread, corrections)
        _state.value = base.copy(
            messages = decorated.messages,
            completedGoals = decorated.completedGoals,
        )
    }

    /** 输入框内容变化（单向数据流：输入也放在不可变状态里）。 */
    fun onDraftChange(text: String) {
        _state.value = _state.value.copy(draft = text)
    }

    /** 发送一条用户消息，流式接收老师回复；结束后把回复写回线程。 */
    suspend fun send() {
        val before = _state.value
        val text = before.draft.trim()
        if (!before.loaded || before.sending || text.isEmpty()) return
        val now = clock.nowMs()
        val userMessage = AiMessage(id = "u-$now-${seq++}", role = AiRole.User, text = text, atMs = now)
        if (loadDiscoverOrNull { ai.append(threadId, userMessage) } == null) {
            _state.value = before.copy(failure = AiFailure.Unavailable, sending = false)
            return
        }
        val history = loadDiscoverOrNull { ai.thread(threadId).first() }
            ?: (before.messages.map { it.message } + userMessage)
        val initial = decorateChat(history, corrections)
        _state.value = before.copy(
            messages = initial.messages,
            completedGoals = initial.completedGoals,
            draft = "",
            sending = true,
            streamingText = "",
            failure = null,
        )
        val raw = StringBuilder()
        var correction: AiCorrection? = null
        var failure: AiFailure? = null
        try {
            ai.reply(history, context()).collect { chunk ->
                when (chunk) {
                    is AiChunk.Delta -> {
                        raw.append(chunk.text)
                        _state.value = _state.value.copy(streamingText = stripGoalMarkers(raw.toString()).first)
                    }
                    is AiChunk.Correction -> {
                        correction = chunk.correction
                        corrections[userMessage.id] = chunk.correction
                        _state.value = _state.value.copy(
                            messages = decorateChat(history, corrections).messages,
                        )
                    }
                    is AiChunk.Failed -> {
                        failure = chunk.reason
                        _state.value = _state.value.copy(
                            failure = chunk.reason,
                            sending = false,
                            streamingText = null,
                        )
                    }
                    AiChunk.Done -> Unit
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            failure = AiFailure.Unavailable
        }
        if (failure == null && raw.isNotEmpty()) {
            loadDiscoverOrNull {
                ai.append(
                    threadId,
                    AiMessage(
                        id = "",
                        role = AiRole.Assistant,
                        text = raw.toString(),
                        atMs = clock.nowMs(),
                        correction = correction,
                    ),
                )
            }
        }
        val thread = loadDiscoverOrNull { ai.thread(threadId).first() } ?: run {
            val reply = if (failure == null && raw.isNotEmpty()) {
                AiMessage(
                    id = "",
                    role = AiRole.Assistant,
                    text = raw.toString(),
                    atMs = clock.nowMs(),
                    correction = correction,
                )
            } else {
                null
            }
            history + listOfNotNull(reply)
        }
        val decorated = decorateChat(thread, corrections)
        _state.value = _state.value.copy(
            messages = decorated.messages,
            completedGoals = decorated.completedGoals,
            sending = false,
            streamingText = null,
            failure = failure ?: _state.value.failure,
        )
    }

    /** 一次请求的上下文：讲解语言、目标级别、当前课程；情景对话带 scenarioId。 */
    private fun context(): AiContext {
        val currentSettings = settings.value
        val currentGoal = goal.value
        return AiContext(
            lang = currentSettings.explainLang,
            hskLevel = currentGoal?.level?.let { "HSK $it" },
            courseId = currentSettings.currentCourseId,
            scenarioId = scenarioId,
        )
    }
}
