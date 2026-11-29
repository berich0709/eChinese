package com.echinese.feature.practice.explore

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.AudioPlayer

/**
 * 探索 Tab（sop/16 §7.3）：词汇（考纲按级别 → 主题组，带进度）/ 拼音 / 汉字。
 *
 * 只依赖 [Repositories] 与平台 [AudioPlayer]（拼音表的点读）；数据由 [ExploreModel] 汇总，
 * 拼音表是子页而不是独立二级页，所以不需要注册 ScreenEntry。
 * 点词 / 点字去现有的词条页 [Route.PointRoute]（笔顺卡在字详情里）。
 */
class ExploreTab(
    private val repos: Repositories,
    private val audio: AudioPlayer,
) : TabEntry {
    override val type = "explore"
    override val labelKey = "explore.tab"

    @Composable
    override fun Icon(selected: Boolean) {
        val colors = LocalTokens.current.colors
        // EIcons.Book 是任务卡指定的图标；没有单独的「探索」图标。
        EIcon(EIcons.Book, if (selected) colors.brand else colors.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val model = remember(repos) { ExploreModel(repos) }
        val state by model.state.collectAsState(ExploreUiState())
        ExploreScreen(
            state = state,
            audio = audio,
            onLevel = model::selectLevel,
            onPage = model::selectPage,
            onTopic = model::selectTopic,
            onBackToGroups = model::backToGroups,
            onPoint = { pointId -> nav.go(Route.PointRoute(pointId)) },
            onGoal = { nav.go(Route.GoalRoute(onboarding = true)) },
        )
    }
}
