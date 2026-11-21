package com.echinese.feature.exam.prep

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.Clock
import kotlin.reflect.KClass

/**
 * P21 预计分数详情（[Route.ScoreRoute]）：分项、题型正确率、考纲覆盖、提分建议、近 4 周曲线。
 *
 * 只依赖 [RepositoriesV2]；数据由 [ScoreDetailModel] 汇总，本类只订阅状态并把导航交给 [Navigator]。
 * 原型里这一页没有底部 Tab 栏，所以 [fullScreen] 用默认的 true。
 */
class ScoreEntry(
    private val repos: RepositoriesV2,
    private val clock: Clock,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.ScoreRoute::class

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val model = remember(repos, clock) { ScoreDetailModel(repos, clock) }
        val state by model.state.collectAsState(ScoreDetailUiState())
        ScoreScreen(state, nav)
    }
}
