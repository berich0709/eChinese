package com.echinese.feature.learn.study

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.HomeModule
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.platform.api.Clock

/**
 * 学习 Tab 的课程表（产品设计 v1，sop/19 第 04 节）：课程名 ▾、连续天数、今天这一课、按单元列出课；
 * 底部保留 homeModules（问老师）。复习已归书房，本 Tab 不再注入复习题源。
 *
 * 只依赖 [Repositories]；数据由 [StudyHomeModel] 汇总，本类只负责订阅和渲染。
 */
class StudyTab(
    private val repos: Repositories,
    private val clock: Clock,
    /** 首页底部模块（问老师等）；按 AppConfig.homeModules 的顺序显示。 */
    internal val homeModules: List<HomeModule> = emptyList(),
    internal val config: ConfigRepository? = null,
) : TabEntry {
    override val type = "learn"
    override val labelKey = "learn.tab"

    @Composable
    override fun Icon(selected: Boolean) {
        val colors = LocalTokens.current.colors
        EIcon(EIcons.Learn, if (selected) colors.brand else colors.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val model = remember(repos, clock) { StudyHomeModel(repos, clock) }
        val state by model.state.collectAsState(StudyHomeUiState())
        StudyHomeScreen(state, nav, homeModules, config, onRetry = model::retry)
    }
}
