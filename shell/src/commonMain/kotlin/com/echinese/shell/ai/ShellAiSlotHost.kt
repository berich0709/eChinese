package com.echinese.shell.ai

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.echinese.core.data.ai.CloudAiQuotaSnapshotDto
import com.echinese.core.data.ai.CloudLearningAiApi
import com.echinese.core.data.api.AiService
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.designsystem.components.ai.AI_SLOT_PAYLOAD_EXPAND
import com.echinese.core.designsystem.components.ai.AiCard
import com.echinese.core.designsystem.components.ai.AiCardState
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.AiSlotHost
import com.echinese.core.model.account.Session
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.platform.api.Analytics
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * AI 插槽宿主（产品设计 v1，sop/19 第 08 节；REQ-024 升级支持真实 C 端错题追问）：
 * 页面只写 `AiSlot(slot, payload)`，取数、开关、生成、失败和反馈都收在这里。
 *
 * - 显示规则见 [aiSlotPlan]（总开关、插槽开关、未知插槽 / 能力、展开设置）；
 * - 展开设置 false 时先画入口，点入口才请求；true 或 payload 要求展开时直接请求；
 * - 当 `step.after_answer` / `notebook.item` 携带有效后端题元数据且已登录，且注入了 [cloudLearningAi] 时，
 *   优先调用真实 `POST /v1/learning/ai/question-explain` 并在脚注展示剩余配额；
 *   404 / 未登录 / 本地 Mock 题无缝回退既有 [AiService]；
 * - 结果用 A-1 的 [AiCard]，底部带「AI 生成 · 有误请反馈」，👍👎 只记本地埋点（Analytics）；
 * - 失败按 Offline / QuotaExceeded / Unavailable 显示三句不同提示；
 * - 不显示时什么也不组合（标准内容照常）。
 */
class ShellAiSlotHost(
    private val ai: AiService,
    private val config: ConfigRepository,
    private val settings: SettingsRepository,
    private val analytics: Analytics,
    private val availabilityCache: AiAvailabilityCache? = null,
    private val cloudLearningAi: CloudLearningAiApi? = null,
    private val sessionProvider: () -> Session? = { null },
) : AiSlotHost {
    @Composable
    override fun Render(slot: String, payload: JsonObject, title: String?) {
        val currentConfig by config.config.collectAsState()
        val currentSettings by settings.settings.collectAsState()
        val remoteAvailability = availabilityCache?.snapshot?.collectAsState()?.value ?: emptyMap()
        LaunchedEffect(availabilityCache, currentConfig.aiSlots, currentSettings.aiEnabled, slot) {
            if (availabilityCache == null || !currentSettings.aiEnabled) return@LaunchedEffect
            val targets = buildList {
                currentConfig.aiSlots.filter { it.enabled }.forEach { add(it.slot) }
                add(slot)
            }
            availabilityCache.refreshIfStale(targets)
        }
        val expandRequested = (payload[AI_SLOT_PAYLOAD_EXPAND] as? JsonPrimitive)?.booleanOrNull == true
        val plan = remember(
            slot,
            currentConfig.aiSlots,
            currentSettings.aiEnabled,
            currentSettings.aiExpanded,
            expandRequested,
            remoteAvailability,
        ) {
            aiSlotPlan(
                slot = slot,
                configs = currentConfig.aiSlots,
                aiEnabled = currentSettings.aiEnabled,
                aiExpanded = currentSettings.aiExpanded,
                expandRequested = expandRequested,
                remoteAvailability = remoteAvailability,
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
        val courseId = currentSettings.currentCourseId.orEmpty()

        // 用户点了「这题不懂」时即使之前关过卡片，也重新显示（已展开的情况下不重复请求）。
        LaunchedEffect(expandRequested) { if (expandRequested) closed = false }

        LaunchedEffect(slot, payloadKey, capability, shouldRequest, closed, explainLang, courseId) {
            if (!shouldRequest || closed) return@LaunchedEffect
            result = SlotResultUi.Loading
            result = resolveAiSlotContent(
                slot = slot,
                capability = capability,
                payload = payload,
                explainLang = explainLang,
                courseId = courseId,
                strings = s,
                localAi = ai,
                cloudLearningAi = cloudLearningAi,
                session = sessionProvider(),
            )
        }

        if (closed) return
        val cardState = when (val current = result) {
            SlotResultUi.Idle -> AiCardState.Entry(s[aiSlotEntryKey(slot)])
            SlotResultUi.Loading -> AiCardState.Loading
            is SlotResultUi.Done -> AiCardState.Result(
                text = current.text,
                actions = (current.actionsOverride ?: plan.actions).map { it to s[aiActionKey(it)] },
            )
            is SlotResultUi.Failed -> AiCardState.Failed(s[aiFailureKey(current.failure)])
        }
        val footnote = when (val current = result) {
            is SlotResultUi.Done -> {
                val quota = current.quota
                if (quota != null && quota.dailyLimit > 0) {
                    s.format(
                        "ai.card.quota_footnote",
                        s["ai.card.disclaimer"],
                        quota.remaining,
                        quota.dailyLimit,
                    )
                } else {
                    s["ai.card.disclaimer"]
                }
            }
            else -> null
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
            footnote = footnote,
        )
    }
}

/** 宿主内部的一次生成状态；不暴露给页面（页面只看 AiCard）。 */
internal sealed interface SlotResultUi {
    data object Idle : SlotResultUi
    data object Loading : SlotResultUi
    data class Done(
        val text: String,
        val quota: CloudAiQuotaSnapshotDto? = null,
        val actionsOverride: List<String>? = null,
    ) : SlotResultUi

    data class Failed(val failure: AiFailure) : SlotResultUi
}
