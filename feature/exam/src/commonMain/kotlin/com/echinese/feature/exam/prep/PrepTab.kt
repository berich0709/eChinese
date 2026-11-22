package com.echinese.feature.exam.prep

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
 * 备考 Tab（P20）：预计分数、分项练习、考纲覆盖、模考、最快提分。
 *
 * 只依赖 [RepositoriesV2]；数据由 [PrepModel] 汇总，本类只负责订阅和渲染。
 * 本卡先不注册到 Plugins.tabs（V-19 统一切换），由截图测试直接渲染 [Root]。
 */
class PrepTab(
    private val repos: RepositoriesV2,
    private val clock: Clock,
) : TabEntry {
    override val type = "exam"
    override val labelKey = "exam.prep.tab"

    @Composable
    override fun Icon(selected: Boolean) {
        val colors = LocalTokens.current.colors
        EIcon(EIcons.Exam, if (selected) colors.brand else colors.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val model = remember(repos, clock) { PrepModel(repos, clock) }
        val state by model.state.collectAsState(PrepHomeUiState())
        PrepHomeScreen(state, nav)
    }
}
