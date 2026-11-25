package com.echinese.feature.learn.lessonpage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.course.PlayIds
import kotlin.reflect.KClass

/**
 * P08 课页（[Route.CourseLessonRoute]）：只依赖 [Repositories]，数据由 [CourseLessonModel] 汇总。
 * 播放走课时页：整课 [PlayIds.lesson]（section = null），单环节 [PlayIds.lesson] + 环节 kind；
 * 新词标签跳词条页 [Route.PointRoute]。
 */
class CourseLessonEntry(private val repos: Repositories) : ScreenEntry {
    override val route: KClass<out Route> = Route.CourseLessonRoute::class

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val r = route as Route.CourseLessonRoute
        val model = remember(repos, r.courseId, r.lessonId) {
            CourseLessonModel(repos, r.courseId, r.lessonId)
        }
        val state by model.state.collectAsState(CourseLessonUiState())
        CourseLessonScreen(
            state = state,
            onBack = { nav.back() },
            onSection = { kind -> nav.go(lessonRoute(r.courseId, r.lessonId, kind)) },
            onPrimary = { nav.go(lessonRoute(r.courseId, r.lessonId, state.action.section)) },
            onPoint = { pointId -> nav.go(Route.PointRoute(pointId)) },
        )
    }
}

/** 课时页路由：nodeId 固定 [PlayIds.NODE]，lessonId 用 repos 播放 id（section 为空 = 整课）。 */
internal fun lessonRoute(courseId: String, lessonId: String, section: String?): Route =
    Route.LessonRoute(courseId, PlayIds.NODE, PlayIds.lesson(lessonId, section))
