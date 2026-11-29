package com.echinese.feature.account.onboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlin.reflect.KClass

/**
 * 首次使用 / 修改目标的两步页（[Route.GoalRoute]）：先问学习目的，再设 HSK 等级 · 考试日期 · 每天几分钟。
 * 第一步只改草稿；第二步「继续」时把目的一起写进 Goal（老用户改目标时不改已有目的）。
 * 进入时用当前目标初始化草稿；目标里已有目的（老用户）直接从第二步开始，不强制补问卷。
 *
 * 页面只渲染 [GoalPlanScreen]，日期步进与目标换算都在 OnboardLogic.kt，问卷规则在 PurposeLogic.kt。
 * 点「继续」先 repos.study.setGoal 保存；onboarding 时接着打开快速测试（课时页播放 placement 题组），
 * 否则直接返回上一页（「我的」页修改目标）。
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
        val startGoal = remember(repos) { repos.study.goal().value }
        val startsAtPurpose = remember(startGoal) { initialOnboardStep(startGoal) == OnboardStep.Purpose }
        var step by remember(repos) { mutableStateOf(initialOnboardStep(startGoal)) }
        var purpose by remember(repos) { mutableStateOf(purposeUiState(startGoal)) }
        var state by remember(repos) { mutableStateOf(GoalPlanUiState(nowMs = nowMs)) }
        var saving by remember(repos) { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        LaunchedEffect(repos, nowMs) {
            state = loadGoalPlanState(repos, nowMs, zone)
        }

        // 系统返回键也按两步走：从问卷进来的第二步先回到问卷，再退出页面。
        InterceptBack(enabled = step == OnboardStep.Goal && startsAtPurpose) {
            step = OnboardStep.Purpose
        }

        GoalPlanScreen(
            state = state,
            onboarding = goalRoute.onboarding,
            enabled = !saving,
            step = step,
            purpose = purpose,
            onBack = {
                // 从问卷进来的第二步：返回回到问卷；老用户直接改目标：返回上一页。
                if (step == OnboardStep.Goal && startsAtPurpose) {
                    step = OnboardStep.Purpose
                } else {
                    nav.back()
                }
            },
            onPurpose = { selected -> purpose = purpose.toggle(selected) },
            onPurposeContinue = {
                if (!saving && purpose.canContinue) {
                    saving = true
                    scope.launch {
                        // 老用户已有目标：先保存目的，再进入第二步；新用户在第二步一起保存。
                        repos.study.goal().value?.let { existing ->
                            loadOrNull { repos.study.setGoal(existing.copy(purposes = purpose.selected)) }
                        }
                        step = OnboardStep.Goal
                        saving = false
                    }
                }
            },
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
                        val existing = repos.study.goal().value
                        // 草稿为空时保留已有目的（服务端可能下发了客户端不认识的值，不能顺手清掉）。
                        val purposes = purpose.selected.ifEmpty { existing?.purposes.orEmpty() }
                        val goal = state.toGoal(existing, zone).copy(purposes = purposes)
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
