package com.echinese.feature.account.onboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlin.reflect.KClass

/**
 * 定级结果与推荐课程（[Route.PlanResultRoute]）：读 StudyRepository 的最近一次定级结果，
 * 用印章样式给出「相当于 HSK n」、听读写说四条与推荐课程（课程名 + 起点课 + 本周计划）。
 * 「完全零基础」分流没有定级结果：同一路由按目标级别 1 显示拼音表推荐与第一课。
 *
 * 只依赖 [Repositories]，数据由 [loadPlacementResultState] 一次读完。非考级目的的级别表示当前水平，
 * 进页面时把定级结果写回目标（考级目的的级别是用户选的目标，不覆盖；跳过定级时写 1）。
 *
 * 主按钮「开始第一课」用 [Navigator.replaceAll] 清空所有 Tab 的返回栈并回到学习页，有起点课时
 * 同时压入起点课；「换一门课」同样的方式打开课程目录。系统返回键由 [InterceptBack] 拦截：结果页是终态，
 * 返回也用 [Navigator.replaceAll] 回学习首页，不回到说明页、原 Tab 的栈里也不留结果页。
 */
class PlacementResultEntry(private val repos: Repositories) : ScreenEntry {
    private companion object {
        const val PINYIN_BOOK_ID = "pinyin"
    }
    override val route: KClass<out Route> = Route.PlanResultRoute::class

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        var state by remember(repos) { mutableStateOf(PlacementResultUiState()) }
        LaunchedEffect(repos) {
            // 定级结果先写回目标：只改非考级目的的当前级别（考级目的是目标级，由用户在目标页选）。
            // 先写后读：本周计划按新级别重算，推荐卡里的「每周 n 课」才是定级之后的口径。
            val goal = repos.study.goal().value
            val result = loadOrNull { repos.study.lastPlacement() }
            if (goal != null && result != null) {
                val updated = goalAfterPlacement(goal, result)
                if (updated != goal) loadOrNull { repos.study.setGoal(updated) }
            }
            state = loadPlacementResultState(repos)
        }

        InterceptBack { nav.replaceAll(LEARN_TAB, emptyList()) }

        PlacementResultScreen(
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
            onChangeCourse = {
                nav.replaceAll(
                    tab = LEARN_TAB,
                    routes = listOfNotNull(
                        state.courseId.takeIf { it.isNotEmpty() }?.let { Route.CourseRoute(it) },
                    ),
                )
            },
            // 零基础结果页：先去书房的拼音表，返回后还能从结果页开始第一课。
            onOpenPinyin = { nav.go(Route.BookRoute(PINYIN_BOOK_ID)) },
        )
    }
}
