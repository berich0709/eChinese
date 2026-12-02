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
 * 首次使用 / 修改目标的三步页（[Route.GoalRoute]）：先问学习目的，再设目标
 * （只有主目的是考级时问 HSK 级别和考试日期，职场 / 日常生活只问每天分钟），最后进入定级测试说明页。
 *
 * 第一步只改草稿；目标步「继续」时把目的一起写进 Goal。进入时用当前目标初始化草稿；
 * 目标里已有目的（老用户改目标）直接从第二步开始，不强制补问卷。
 *
 * 页面只渲染 [GoalPlanScreen]，日期步进与目标换算都在 OnboardLogic.kt，问卷规则在 PurposeLogic.kt。
 * 点「继续」先 repos.study.setGoal 保存；onboarding 时接着打开定级测试说明页（[Route.QuickCheckRoute]），
 * 否则直接返回上一页（「我的」页修改目标 / 老用户补问目的）。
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
        // 首次使用（进入页面时还没有目的）才问「完全零基础吗」；老用户补目的 / 改目标不重复问。
        val firstUse = remember(startGoal) { startGoal?.purposes.orEmpty().isEmpty() }
        var step by remember(repos) { mutableStateOf(initialOnboardStep(startGoal)) }
        var purpose by remember(repos) { mutableStateOf(purposeUiState(startGoal)) }
        var state by remember(repos) { mutableStateOf(GoalPlanUiState(nowMs = nowMs)) }
        var saving by remember(repos) { mutableStateOf(false) }
        var zeroBasis by remember(repos) { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        LaunchedEffect(repos, nowMs) {
            state = loadGoalPlanState(repos, nowMs, zone)
        }

        // 系统返回键也按步骤走：零基础 → 问卷；首次使用的目标页 → 零基础；老用户直接退出。
        val backStep = when {
            step == OnboardStep.Zero -> OnboardStep.Purpose
            step == OnboardStep.Goal && firstUse -> OnboardStep.Zero
            step == OnboardStep.Goal && startsAtPurpose -> OnboardStep.Purpose
            else -> null
        }
        InterceptBack(enabled = backStep != null) {
            backStep?.let { step = it }
        }

        GoalPlanScreen(
            state = state,
            onboarding = goalRoute.onboarding,
            enabled = !saving,
            step = step,
            purpose = purpose,
            onBack = {
                // 零基础 / 首次使用的目标页按步骤后退；老用户直接改目标：返回上一页。
                if (backStep != null) {
                    step = backStep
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
                        step = stepAfterPurpose(startGoal)
                        saving = false
                    }
                }
            },
            // 老用户补问目的可跳过：不写目标，直接回学习页（只问一次由 App 的 PurposeAskedStore 记录）。
            onPurposeSkip = if (!goalRoute.onboarding && startsAtPurpose) {
                { if (!saving) nav.back() }
            } else {
                null
            },
            onZeroBasis = {
                if (!saving) {
                    zeroBasis = true
                    step = OnboardStep.Goal
                }
            },
            onSomeBasics = {
                if (!saving) {
                    zeroBasis = false
                    step = OnboardStep.Goal
                }
            },
            zeroBasis = zeroBasis,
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
                        val goal = state.toGoal(existing, zone, purposes, zeroBasis)
                        // 保存失败也继续：定级结果与推荐课程在结果页仍可重试写回目标。
                        loadOrNull { repos.study.setGoal(goal) }
                        when {
                            // 零基础跳过定级，直接进独立的结果页（推荐先看拼音表再上第一课）。
                            zeroBasis -> nav.go(Route.ZeroStartRoute)
                            goalRoute.onboarding -> nav.go(Route.QuickCheckRoute())
                            else -> nav.back()
                        }
                        saving = false
                    }
                }
            },
        )
    }
}
