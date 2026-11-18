package com.echinese.feature.learn.courses

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 课程切换面板（[Route.CoursePickerRoute]）。[sheet] = true：导航宿主先照常渲染学习 Tab，
 * 再把本页的面板画在上面；点遮罩或选完课程都调 [Navigator.back] 回到学习 Tab。
 */
class CoursePickerEntry(repos: Repositories, clock: Clock) : ScreenEntry {
    override val route: KClass<out Route> = Route.CoursePickerRoute::class
    override val sheet: Boolean = true

    private val model = CoursePickerModel(repos, clock)

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val state by model.state.collectAsState(CoursePickerUiState())
        val scope = rememberCoroutineScope()
        CoursePickerSheet(
            state = state,
            onDismiss = { nav.back() },
            onCourseClick = { row ->
                when (row.status) {
                    CourseRowStatus.Locked -> {
                        nav.back()
                        nav.go(Route.UnlockRoute(row.course.offerIds))
                    }

                    CourseRowStatus.Current -> nav.back()

                    CourseRowStatus.Done, CourseRowStatus.Available -> scope.launch {
                        model.selectCourse(row.course.id)
                        nav.back()
                    }
                }
            },
        )
    }
}
