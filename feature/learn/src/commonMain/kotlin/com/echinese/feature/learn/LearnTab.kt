package com.echinese.feature.learn

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.CourseLayout
import com.echinese.core.designsystem.slot.HomeModule
import com.echinese.core.designsystem.slot.NodePlugin
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Registry
import com.echinese.core.model.ext.Navigator

/**
 * 学习 Tab。课程布局、节点、首页模块都是插件，由 shell 的 Plugins.kt 注册后传进来；
 * 本板块只认接口，新增节点类型或布局不改这里。
 */
class LearnTab(
    private val repos: Repositories,
    layouts: List<CourseLayout>,
    nodes: List<NodePlugin>,
    homeModules: List<HomeModule>,
) : TabEntry {
    override val type = "learn"
    override val labelKey = "learn.tab"

    private val layouts = Registry(layouts)
    private val nodes = Registry(nodes)
    private val homeModules = Registry(homeModules)

    @Composable
    override fun Icon(selected: Boolean) {
        val c = LocalTokens.current.colors
        EIcon(EIcons.Learn, if (selected) c.brand else c.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val model = remember { LearnModel(repos) }
        val state by model.state.collectAsState(LearnUiState())
        LearnScreen(state, layouts, nodes, homeModules, nav)
    }
}
