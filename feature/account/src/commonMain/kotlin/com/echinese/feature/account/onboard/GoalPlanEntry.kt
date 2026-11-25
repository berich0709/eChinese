package com.echinese.feature.account.onboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
 * P02 目标页（[Route.GoalRoute]）：HSK 等级 · 考试日期 · 每天几分钟，进入时用当前目标初始化草稿。
 *
 * 页面只渲染 [GoalPlanScreen]，日期步进与目标换算都在 OnboardLogic.kt。点「继续」先
 * repos.study.setGoal 保存；onboarding 时接着打开快速测试（课时页播放 placement 题组），
 * 否则直接返回上一页（「我的」页修改目标）。
 *
 * 和 v1 的 GoalEntry 的区别：这一版用 repos 考纲描述每级、用 repos 目标与快速测试；注册由 V-19 切换。
 */
class GoalPlanEntry(
    private val repos: Repositories,
    private val clock: Clock,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.GoalRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val goalRoute = route as? Route.GoalRoute ?: return
        val zone = remember { TimeZone.currentSystemDefault() }
        // 进入页面时取一次时钟：日期面板默认「今天」、考试日期的「还有 N 天」都以它为准。
        val nowMs = remember(clock) { clock.nowMs() }
        var state by remember(repos) { mutableStateOf(GoalPlanUiState(nowMs = nowMs)) }
        var saving by remember(repos) { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        LaunchedEffect(repos, nowMs) {
            state = loadGoalPlanState(repos, nowMs, zone)
        }

        GoalPlanScreen(
            state = state,
            onboarding = goalRoute.onboarding,
            enabled = !saving,
            onBack = { nav.back() },
            onLevel = { state = state.withLevel(it) },
            onDailyMinutes = { state = state.withDailyMinutes(it) },
            onPickExamDate = { state = state.withExamDate(it, zone) },
            onOpenDateSheet = { state = state.openDateSheet(nowMs, zone) },
            onCloseDateSheet = { state = state.closeDateSheet() },
            onStepDate = { field, delta -> state = state.stepDate(field, delta) },
            onConfirmDate = { state = state.confirmDate(zone) },
            onClearDate = { state = state.clearDate() },
            onContinue = {
                if (!saving) {
                    saving = true
                    scope.launch {
                        val goal = state.toGoal(repos.study.goal().value, zone)
                        // 保存失败也继续：进入快速测试后仍可在结果页重试（目标在服务端可再写入）。
                        loadOrNull { repos.study.setGoal(goal) }
                        if (goalRoute.onboarding) {
                            val lesson = placementLessonRoute(repos, goal.level)
                            if (lesson != null) nav.go(lesson) else nav.go(Route.TabRoute(LEARN_TAB))
                        } else {
                            nav.back()
                        }
                        saving = false
                    }
                }
            },
        )
    }
}
