package com.echinese.feature.learn.study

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
 * 学习 Tab 的 v2 首页（P05）：目标条、预计分数、今天、继续学习、本单元。
 *
 * 只依赖 [RepositoriesV2]；数据由 [StudyHomeModel] 汇总，本类只负责订阅和渲染。
 * 本卡先不注册到 Plugins.tabs（V-19 统一替换），由截图测试直接渲染 [Root]。
 */
class StudyTab(
    private val repos: RepositoriesV2,
    private val clock: Clock,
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
        StudyHomeScreen(state, nav)
    }
}
