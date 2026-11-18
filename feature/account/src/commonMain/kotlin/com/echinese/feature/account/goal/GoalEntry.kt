package com.echinese.feature.account.goal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlin.reflect.KClass

/**
 * 目标设置页（[Route.GoalRoute]）：全屏二级页，进入时用仓库里的当前目标初始化草稿。
 *
 * 页面只渲染 [GoalScreen]；日期步进、保存目标的换算都在 [GoalLogic.kt]。点「继续」先
 * repos.account.saveGoal，再按 onboarding 决定是回学习 Tab 还是返回上一页。
 */
class GoalEntry(
    private val repos: Repositories,
    private val clock: Clock,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.GoalRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val goalRoute = route as? Route.GoalRoute ?: return
        val goal by repos.account.goal.collectAsState()
        val zone = remember { TimeZone.currentSystemDefault() }
        // 仓库里的目标变化（首次加载 / 保存后）时重置草稿；用户编辑不改仓库，草稿保持。
        var state by remember(goal) { mutableStateOf(goalUiState(goal, clock.nowMs())) }
        val scope = rememberCoroutineScope()

        GoalScreen(
            state = state,
            onBack = { nav.back() },
            onPurpose = { state = state.withPurpose(it) },
            onLevel = { state = state.withLevel(it) },
            onDailyMinutes = { state = state.withDailyMinutes(it) },
            onPlacement = { nav.go(Route.PlacementRoute) },
            onOpenDateSheet = { state = state.openDateSheet(clock.nowMs(), zone) },
            onCloseDateSheet = { state = state.closeDateSheet() },
            onStepDate = { field, delta -> state = state.stepDate(field, delta) },
            onConfirmDate = { state = state.confirmDate(zone) },
            onClearDate = { state = state.clearDate() },
            onContinue = {
                scope.launch {
                    repos.account.saveGoal(state.toLearningGoal(zone))
                    nav.back()
                    if (goalRoute.onboarding) nav.switchTab("learn")
                }
            },
        )
    }
}
