package com.echinese.feature.learn.study

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.study.ReviewItemSource
import com.echinese.core.designsystem.slot.HomeModule
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.platform.api.Clock

/**
 * 学习 Tab 的 repos 首页（P05）：级别 · 单元头（⇄ 切换课程 + 分数小入口）、继续学习、今天、本单元课列表。
 *
 * 只依赖 [Repositories]；数据由 [StudyHomeModel] 汇总，本类只负责订阅和渲染。
 * 本卡先不注册到 Plugins.tabs（V-19 统一替换），由截图测试直接渲染 [Root]。
 */
class StudyTab(
    private val repos: Repositories,
    private val clock: Clock,
    /** 复习题来源（到期 / 错题）：首页单元课列表末尾的「复习 n 题」节点按它计数。 */
    private val reviewItems: ReviewItemSource,
    /** 首页底部模块（问老师等，需求池 18）；按 AppConfig.homeModules 的顺序显示，渲染由 Y-05 实现。 */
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
        val model = remember(repos, clock, reviewItems) {
            StudyHomeModel(repos, clock, reviewItems = reviewItems)
        }
        val state by model.state.collectAsState(StudyHomeUiState())
        StudyHomeScreen(state, nav, homeModules, config)
    }
}
