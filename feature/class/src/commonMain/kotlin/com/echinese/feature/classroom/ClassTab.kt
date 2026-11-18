package com.echinese.feature.classroom

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.Navigator
import com.echinese.core.platform.api.Clock

/** 班级 Tab。只对机构学员显示；页面数据来自 [Repositories.classes]。 */
class ClassTab(
    private val repos: Repositories,
    private val clock: Clock,
) : TabEntry {
    override val type = "class"
    override val labelKey = "class.tab"

    override fun visible(session: Session?): Boolean = session?.orgIds?.isNotEmpty() == true

    @Composable
    override fun Icon(selected: Boolean) {
        val colors = LocalTokens.current.colors
        EIcon(EIcons.Class, if (selected) colors.brand else colors.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val model = remember(repos, clock) { ClassModel(repos, clock) }
        val state by model.state.collectAsState(ClassUiState())
        ClassScreen(state, nav)
    }
}
