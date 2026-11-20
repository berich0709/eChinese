package com.echinese.feature.ai

import com.echinese.feature.ai.scenario.rememberRecommendedScenarios
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.AiService
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * AI 老师 Tab：林老师问候、自由问答入口、快捷问题、情景对话、最近对话。
 *
 * Tab 本身不持有对话内容：详情在 [AiChatEntry]（[Route.AiChatRoute]）。快捷问题先写进自由问答线程再跳转，
 * 对话页读到未回复的用户消息会自动流式回复，所以两个页面之间不需要全局状态。
 */
class AiTab(
    private val repos: Repositories,
    private val ai: AiService,
    private val online: StateFlow<Boolean>,
) : TabEntry {
    override val type = "ai"
    override val labelKey = "ai.tab"

    @Composable
    override fun Icon(selected: Boolean) {
        val colors = LocalTokens.current.colors
        // EIcons 没有聊天 / 对话气泡图标，用 Spark（AI 标记）。
        EIcon(EIcons.Spark, if (selected) colors.brand else colors.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val scope = rememberCoroutineScope()
        val model = remember(ai, scope) { AiTabModel(ai, online, scope) }
        val state by model.state.collectAsState()
        val courseId = rememberCurrentCourseId(repos)
        val scenarios = rememberScenarios(ai, courseId)
        LaunchedEffect(scenarios) { model.setScenarios(scenarios) }
        val recommended = rememberRecommendedScenarios(repos, courseId, scenarios)
        AiTabScreen(
            state = state,
            recommended = recommended,
            onOpenChat = { threadId, scenarioId -> nav.go(Route.AiChatRoute(threadId, scenarioId)) },
            onQuickAsk = { question ->
                scope.launch {
                    if (model.ask(question)) nav.go(Route.AiChatRoute(FREE_THREAD))
                }
            },
        )
    }
}
