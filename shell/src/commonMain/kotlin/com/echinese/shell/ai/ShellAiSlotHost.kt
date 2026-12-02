package com.echinese.shell.ai

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.echinese.core.data.api.AiService
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.designsystem.components.ai.AI_SLOT_PAYLOAD_EXPAND
import com.echinese.core.designsystem.components.ai.AiCard
import com.echinese.core.designsystem.components.ai.AiCardState
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.AiSlotHost
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.platform.api.Analytics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * AI 插槽宿主（产品设计 v1，sop/19 第 08 节）：页面只写 `AiSlot(slot, payload)`，取数、开关、
 * 生成、失败和反馈都收在这里。
 *
 * - 显示规则见 [aiSlotPlan]（总开关、插槽开关、未知插槽 / 能力、展开设置）；
 * - 展开设置 false 时先画入口，点入口才请求；true 或 payload 要求展开时直接请求；
 * - 结果用 A-1 的 [AiCard]，底部带「AI 生成 · 有误请反馈」，👍👎 只记本地埋点（Analytics）；
 * - 失败按 Offline / QuotaExceeded / Unavailable 显示三句不同提示；
 * - 不显示时什么也不组合（标准内容照常）。
 *
 * 由 App 用 `LocalAiSlotHost provides` 提供；单测 / 截图测试可以注入自己的控制器与流。
 */
class ShellAiSlotHost(
    private val ai: AiService,
    private val config: ConfigRepository,
    private val settings: SettingsRepository,
    private val analytics: Analytics,
) : AiSlotHost {
    @Composable
    override fun Render(slot: String, payload: JsonObject, title: String?) {
        val currentConfig by config.config.collectAsState()
        val currentSettings by settings.settings.collectAsState()
        val expandRequested = (payload[AI_SLOT_PAYLOAD_EXPAND] as? JsonPrimitive)?.booleanOrNull == true
        val plan = remember(slot, currentConfig.aiSlots, currentSettings.aiEnabled, currentSettings.aiExpanded, expandRequested) {
            aiSlotPlan(
                slot = slot,
                configs = currentConfig.aiSlots,
                aiEnabled = currentSettings.aiEnabled,
                aiExpanded = currentSettings.aiExpanded,
                expandRequested = expandRequested,
            )
        } ?: return
        val s = LocalStrings.current
        // payload 的内容决定插槽的身份：同一道题重组不重置，换题 / 换句才重新请求。
        // 「直接展开」只是控制位，不算内容：已展开时再点「这题不懂」不能重复扣一次次数。
        val payloadKey = payload.filterKeys { it != AI_SLOT_PAYLOAD_EXPAND }.toString()
        var requestedByUser by remember(slot, payloadKey) { mutableStateOf(false) }
        var closed by remember(slot, payloadKey) { mutableStateOf(false) }
        var capability by remember(slot, payloadKey, plan.capability) { mutableStateOf(plan.capability) }
        var result by remember(slot, payloadKey) { mutableStateOf<SlotResultUi>(SlotResultUi.Idle) }
        val shouldRequest = plan.mode == AiSlotMode.Request || requestedByUser
        val explainLang = currentSettings.explainLang
        val courseId = currentSettings.currentCourseId

        // 用户点了「这题不懂」时即使之前关过卡片，也重新显示（已展开的情况下不重复请求）。
        LaunchedEffect(expandRequested) { if (expandRequested) closed = false }

        LaunchedEffect(slot, payloadKey, capability, shouldRequest, closed, explainLang, courseId) {
            if (!shouldRequest || closed) return@LaunchedEffect
            result = SlotResultUi.Loading
            val text = StringBuilder()
            var failure: AiFailure? = null
            val context = AiContext(lang = explainLang, courseId = courseId)
            try {
                ai.slot(slot, capability, context, payload).collect { chunk ->
                    when (chunk) {
                        is AiChunk.Delta -> text.append(chunk.text)
                        is AiChunk.Failed -> failure = chunk.reason
                        AiChunk.Done -> Unit
                        is AiChunk.Correction -> Unit
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failure = AiFailure.Unavailable
            }
            val reason = failure
            result = when {
                reason != null -> SlotResultUi.Failed(reason)
                text.isNotBlank() -> SlotResultUi.Done(text.toString())
                else -> SlotResultUi.Failed(AiFailure.Unavailable)
            }
        }

        if (closed) return
        val cardState = when (val current = result) {
            SlotResultUi.Idle -> AiCardState.Entry(s[aiSlotEntryKey(slot)])
            SlotResultUi.Loading -> AiCardState.Loading
            is SlotResultUi.Done -> AiCardState.Result(
                text = current.text,
                actions = plan.actions.map { it to s[aiActionKey(it)] },
            )
            is SlotResultUi.Failed -> AiCardState.Failed(s[aiFailureKey(current.failure)])
        }
        AiCard(
            title = title?.takeIf { it.isNotBlank() } ?: s[aiSlotTitleKey(slot)],
            state = cardState,
            onEntry = { requestedByUser = true },
            onAction = { action -> capability = action },
            onFeedback = { helpful ->
                analytics.track(
                    "ai.slot.feedback",
                    mapOf("slot" to slot, "capability" to capability, "helpful" to helpful),
                )
            },
            onClose = { closed = true },
            footnote = if (cardState is AiCardState.Result) s["ai.card.disclaimer"] else null,
        )
    }
}

/** 宿主内部的一次生成状态；不暴露给页面（页面只看 AiCard）。 */
private sealed interface SlotResultUi {
    data object Idle : SlotResultUi
    data object Loading : SlotResultUi
    data class Done(val text: String) : SlotResultUi
    data class Failed(val failure: AiFailure) : SlotResultUi
}
