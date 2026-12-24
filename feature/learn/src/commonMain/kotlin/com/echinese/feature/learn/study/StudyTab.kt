package com.echinese.feature.learn.study

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.LearnerIcons
import com.echinese.core.designsystem.slot.HomeModule
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.platform.api.Clock
import com.echinese.feature.learn.LocalPerfLog
import kotlinx.coroutines.flow.StateFlow

/**
 * 首页 Tab（`type = "learn"`，对应 Web Learner `#/` `HomePage.tsx`）。
 * 保留 `StudyHomeModel` 不删以兼容既有模型单测，界面层 100% 切换至 Web Learner 首页工作台。
 */
class StudyTab(
    private val repos: Repositories,
    private val clock: Clock,
    internal val homeModules: List<HomeModule> = emptyList(),
    internal val config: ConfigRepository? = null,
    private val onlineFlow: StateFlow<Boolean>? = null,
) : TabEntry {
    override val type = "learn"
    override val labelKey = "learn.tab"

    private val model = LearnerHomeModel(repos, clock)

    @Composable
    override fun Icon(selected: Boolean) {
        val colors = LocalTokens.current.colors
        EIcon(LearnerIcons.Home, if (selected) colors.brand else colors.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val state by model.state.collectAsState(initial = model.last)
        val online = onlineFlow?.collectAsState()?.value ?: true
        val perf = LocalPerfLog.current
        val enteredAt = remember { clock.nowMs() }
        val frameMs = remember { clock.nowMs() - enteredAt }
        LaunchedEffect(state.loaded) {
            if (state.loaded) perf.log("learn frame=${frameMs}ms content=${clock.nowMs() - enteredAt}ms")
        }
        LearnerHomeScreen(
            state = state,
            nav = nav,
            online = online,
            homeModules = homeModules,
            config = config,
            onRetry = model::retry,
        )
    }
}
