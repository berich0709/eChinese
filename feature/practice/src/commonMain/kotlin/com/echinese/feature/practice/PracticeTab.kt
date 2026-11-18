package com.echinese.feature.practice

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

/**
 * 练习 Tab。数量来自仓库：今日复习队列、错题本、生词本；本板块只显示和跳转，
 * 复习页本身由 X-04 提供，页面注册在 shell 的 Plugins.kt。
 */
class PracticeTab(private val repos: Repositories) : TabEntry {
    override val type = "practice"
    override val labelKey = "practice.tab"

    @Composable
    override fun Icon(selected: Boolean) {
        val colors = LocalTokens.current.colors
        EIcon(EIcons.Practice, if (selected) colors.brand else colors.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val model = remember(repos) { PracticeModel(repos) }
        val state by model.state.collectAsState(PracticeUiState())
        PracticeScreen(state, nav)
    }
}
