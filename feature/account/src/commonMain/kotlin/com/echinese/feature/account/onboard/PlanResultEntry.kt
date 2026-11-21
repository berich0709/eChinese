package com.echinese.feature.account.onboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlin.reflect.KClass

/**
 * P04 快速测试结果与计划（[Route.PlanResultRoute]）：读 StudyRepository 的最近一次定级结果。
 *
 * 只依赖 [RepositoriesV2]，数据由 [loadPlanResultState] 一次读完（结果 + 起点课名 + 本周计划）；
 * 主按钮「开始第一课」先切到学习 Tab（[Route.TabRoute]），再打开起点课的课页；
 * 起点课未知（没有结果 / 没有课程）时只回到学习页。
 */
class PlanResultEntry(private val repos: RepositoriesV2) : ScreenEntry {
    override val route: KClass<out Route> = Route.PlanResultRoute::class

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val state by produceState(initialValue = PlanResultUiState(), key1 = repos) {
            value = loadPlanResultState(repos)
        }
        PlanResultScreen(
            state = state,
            onStart = {
                nav.go(Route.TabRoute(LEARN_TAB))
                if (state.hasStartLesson) {
                    nav.go(Route.CourseLessonRoute(state.courseId, state.startLessonId))
                }
            },
        )
    }
}
