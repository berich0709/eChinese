package com.echinese.feature.practice.discover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlin.reflect.KClass

/**
 * 探索内容详情（[Route.ExploreItemRoute]）：阅读 / 文化 / 考试资讯显示书名头式标题、作者 · 分钟与正文；
 * 视频显示封面占位与「联网后观看」（播放器以后接）。schedulable 的条目显示置灰的「加入课程表」。
 *
 * 全屏页，不显示底部 Tab 栏；数据由 [ExploreItemModel] 从 [Repositories.explore] 取。
 */
class ExploreItemEntry(private val repos: Repositories) : ScreenEntry {
    override val route: KClass<out Route> = Route.ExploreItemRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val itemRoute = route as? Route.ExploreItemRoute ?: return
        val model = remember(repos) { ExploreItemModel(repos.explore) }
        val state by produceState(initialValue = ExploreItemUiState(), itemRoute.itemId, model) {
            value = model.load(itemRoute.itemId)
        }
        ExploreItemScreen(
            state = state,
            onBack = { nav.back() },
            dictionary = repos.lookup,
            onFavorite = { pointId -> repos.study.setFavorite(pointId, true) },
        )
    }
}
