package com.echinese.feature.practice.today

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.platform.api.Clock

/**
 * 练习 Tab 的 v2 首页（P15）：今天的提分清单、复习到期 / 错题、知识库、收藏。
 *
 * 只依赖 [RepositoriesV2]；数据由 [PracticeHomeModel] 汇总，本类只负责订阅和渲染。
 * 本卡先不注册到 Plugins.tabs（V-19 统一切换），由截图测试直接渲染页面。
 */
class PracticeHomeTab(
    private val repos: RepositoriesV2,
    private val clock: Clock,
) : TabEntry {
    override val type = "practice"
    override val labelKey = "practice.tab"

    @Composable
    override fun Icon(selected: Boolean) {
        val colors = LocalTokens.current.colors
        EIcon(EIcons.Practice, if (selected) colors.brand else colors.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val model = remember(repos, clock) { PracticeHomeModel(repos, clock) }
        val state by model.state.collectAsState(PracticeHomeUiState())
        PracticeHomeScreen(state, nav)
    }
}
