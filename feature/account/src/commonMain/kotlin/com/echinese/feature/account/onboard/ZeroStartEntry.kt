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
 * 「完全零基础」结果页（[Route.ZeroStartRoute]，B-8 / Z-2）：不显示定级分数条，按 HSK 1 推荐
 * 拼音表和第一课。零基础分流在目标页保存后直接进本页，不再借用定级结果页，也不再用
 * 「没有定级结果且 level = 1」推断。
 *
 * 进入时读一次目标 / 课程（[loadZeroStartState]）；主按钮用 [Navigator.replaceAll] 清空所有 Tab 的
 * 返回栈回学习页，有起点课时同时压入起点课；「翻一翻拼音表」打开书房的拼音书。系统返回键与定级结果页
 * 一致：结果页是终态，返回回学习首页。
 */
class ZeroStartEntry(private val repos: Repositories) : ScreenEntry {
    private companion object {
        const val PINYIN_BOOK_ID = "pinyin"
    }

    override val route: KClass<out Route> = Route.ZeroStartRoute::class

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        var state by remember(repos) { mutableStateOf(PlacementResultUiState()) }
        LaunchedEffect(repos) { state = loadZeroStartState(repos) }

        InterceptBack { nav.replaceAll(LEARN_TAB, emptyList()) }

        PlacementResultScreen(
            state = state,
            onStart = {
                nav.replaceAll(
                    tab = LEARN_TAB,
                    routes = if (state.hasStartLesson) {
                        listOf(Route.CourseLessonRoute(state.courseId, state.startLessonId))
                    } else {
                        emptyList()
                    },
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
            onOpenPinyin = { nav.go(Route.BookRoute(PINYIN_BOOK_ID)) },
        )
    }
}
