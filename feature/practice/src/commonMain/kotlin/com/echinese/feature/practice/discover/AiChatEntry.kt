package com.echinese.feature.practice.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.AiService
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * AI 老师对话页（[Route.AiChatRoute]，docs/sop/19 第 06 节右图）。
 *
 * 按 route 的 thread / scenarioId 打开对应线程：free（探索首页「开始对话」）、ask（「问一个问题」）、
 * scenario/<id>（情景对话，顶部显示角色与目标清单）。只依赖 [Repositories] 的 goal / settings 与 [AiService]；
 * 状态由 [AiChatModel] 汇总，本类只订阅、处理返回与发送。全屏页，不显示底部 Tab 栏。
 */
class AiChatEntry(
    private val ai: AiService,
    private val repos: Repositories,
    private val clock: Clock,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.AiChatRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val chatRoute = route as? Route.AiChatRoute ?: return
        val model = remember(chatRoute, ai, repos, clock) {
            AiChatModel(ai, repos.study.goal(), repos.settings.settings, clock, chatRoute)
        }
        val state by model.state.collectAsState()
        val scope = rememberCoroutineScope()
        LaunchedEffect(model) { model.load() }
        AiChatScreen(
            state = state,
            onBack = { nav.back() },
            onDraftChange = model::onDraftChange,
            onSend = { scope.launch { model.send() } },
            dictionary = repos.lookup,
            onFavorite = { pointId -> repos.study.setFavorite(pointId, true) },
        )
    }
}
