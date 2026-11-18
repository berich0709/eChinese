package com.echinese.feature.exam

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
import com.echinese.core.platform.api.Clock

/** 考试 Tab。数据全部来自仓库，页面只读 [ExamUiState]；点击通过 [Navigator] 离开本页。 */
class ExamTab(
    private val repos: Repositories,
    private val clock: Clock,
) : TabEntry {
    override val type = "exam"
    override val labelKey = "exam.tab"

    @Composable
    override fun Icon(selected: Boolean) {
        val colors = LocalTokens.current.colors
        EIcon(EIcons.Exam, if (selected) colors.brand else colors.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val model = remember(repos, clock) { ExamModel(repos, clock) }
        val state by model.state.collectAsState(ExamUiState())
        ExamScreen(state, nav)
    }
}
