package com.echinese.feature.account.onboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * P04 快速测试结果与计划（[Route.PlanResultRoute]）：读 StudyRepository 的最近一次定级结果。
 *
 * 只依赖 [RepositoriesV2]，数据由 [loadPlanResultState] 一次读完（结果 + 起点课名 + 本周计划）；
 * 主按钮「开始第一课」用 [Navigator.replaceAll] 清空所有 Tab 的返回栈并回到学习页，有起点课时
 * 同时压入起点课；起点课未知（没有结果 / 没有课程）时只回到学习页。
 *
 * 计划到不了及格线时，计划卡里的「改成每天 Y 分钟」写回目标（Y 不超过 60），再重新取
 * lastPlacement / weeklyPlan 刷新整页。系统返回键由 [InterceptBack] 拦截：结果页是终态，
 * 返回也用 [Navigator.replaceAll] 回学习首页，不回到目标页、原 Tab 的栈里也不留结果页（缺陷 B-12 / B-18）。
 */
class PlanResultEntry(private val repos: RepositoriesV2) : ScreenEntry {
    override val route: KClass<out Route> = Route.PlanResultRoute::class

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val scope = rememberCoroutineScope()
        var state by remember(repos) { mutableStateOf(PlanResultUiState()) }
        // 改每天分钟期间防重复提交；保存 / 刷新完成后才允许再次点。
        var changing by remember(repos) { mutableStateOf(false) }
        LaunchedEffect(repos) { state = loadPlanResultState(repos) }

        InterceptBack { nav.replaceAll(LEARN_TAB) }

        PlanResultScreen(
            state = state,
            // 结果页是终态：清空所有 Tab 的返回栈（含「我的」Tab 里本页的位置），一次更新回学习页 / 开起点课。
            onStart = {
                nav.replaceAll(
                    tab = LEARN_TAB,
                    routes = listOfNotNull(
                        if (state.hasStartLesson) {
                            Route.CourseLessonRoute(state.courseId, state.startLessonId)
                        } else {
                            null
                        },
                    ),
                )
            },
            onChangeDailyMinutes = { minutes ->
                if (!changing) {
                    changing = true
                    scope.launch {
                        val target = minutes.coerceIn(1, MAX_PLAN_DAILY_MINUTES)
                        repos.study.goal().value?.let { goal ->
                            // 保存失败也继续刷新：结果页至少显示本机 / 服务端当前最新的计划。
                            loadOrNull { repos.study.setGoal(goal.copy(dailyMinutes = target)) }
                        }
                        state = loadPlanResultState(repos)
                        changing = false
                    }
                }
            },
        )
    }
}
