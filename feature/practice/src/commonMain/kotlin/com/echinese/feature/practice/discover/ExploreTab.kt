package com.echinese.feature.practice.discover

import androidx.compose.runtime.Composable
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
import com.echinese.core.model.ai.AiScenario
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.feature.practice.studyroom.DICTIONARY_BOOK_ID
import kotlinx.coroutines.launch

/**
 * 探索 Tab（产品设计 v1，docs/sop/19 第 06 节；type = explore）：AI 老师入口 + 三个小工具 + 内容流。
 *
 * 只依赖 [Repositories] 的单个字段（study.goal / settings / explore）与 [AiService]；
 * 数据由 [DiscoverModel] 汇总，本类只订阅状态、处理导航：
 * - 开始对话 → [Route.AiChatRoute]（thread = free），问一个问题 → thread = ask；
 * - 情景对话 → 底部面板，点一条进 thread = scenario/<id>，并带上 scenarioId；
 * - AI 课文 → [Route.AiTextRoute]（页面在 C-2，本卡只导航）；内容卡片 → [Route.ExploreItemRoute]。
 *
 * 图标用 [EIcons.Compass]（原型 #i-explore）；页头右上搜索打开书房的词典书。
 */
class ExploreTab(
    private val repos: Repositories,
    private val ai: AiService,
) : TabEntry {
    override val type = "explore"
    override val labelKey = "discover.tab"

    @Composable
    override fun Icon(selected: Boolean) {
        val colors = LocalTokens.current.colors
        EIcon(EIcons.Compass, if (selected) colors.brand else colors.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val model = remember(repos, ai) {
            DiscoverModel(repos.study.goal(), repos.settings.settings, repos.explore, ai)
        }
        val state by model.state.collectAsState(DiscoverUiState())
        val scope = rememberCoroutineScope()
        DiscoverScreen(
            state = state,
            onFilter = model::selectFilter,
            onOpenScenarios = { scope.launch { model.openScenarios() } },
            onCloseScenarios = model::closeScenarios,
            onScenario = { scenario -> openScenario(scenario, nav, model) },
            onFreeChat = { nav.go(Route.AiChatRoute(thread = THREAD_FREE)) },
            onAsk = { nav.go(Route.AiChatRoute(thread = THREAD_ASK)) },
            onAiText = { nav.go(Route.AiTextRoute()) },
            onDemo = { nav.go(Route.VideoDemoRoute) },
            onItem = { itemId -> nav.go(Route.ExploreItemRoute(itemId)) },
            onSearch = { nav.go(Route.BookRoute(DICTIONARY_BOOK_ID)) },
            onNotifications = { nav.go(Route.NotificationsRoute) },
        )
    }

    private fun openScenario(scenario: AiScenario, nav: Navigator, model: DiscoverModel) {
        model.closeScenarios()
        nav.go(Route.AiChatRoute(thread = scenarioThread(scenario.id), scenarioId = scenario.id))
    }
}

/** AiService 的线程约定（core/data api/AiService.kt）：free / ask / scenario/<id>。 */
internal const val THREAD_FREE = "free"
internal const val THREAD_ASK = "ask"
internal const val SCENARIO_THREAD_PREFIX = "scenario/"

/** 情景对话的线程 id：scenario/<scenarioId>。 */
internal fun scenarioThread(scenarioId: String): String = SCENARIO_THREAD_PREFIX + scenarioId
