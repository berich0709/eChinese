package com.echinese.feature.learn.catalog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlin.reflect.KClass

/**
 * 课程目录页（P06，[Route.CourseRoute]）：顶部级别标题与总进度 + 按单元分组的课列表。
 * 原型里这一页保留底部 Tab 栏，所以 [fullScreen] = false（P07 单元指南是全屏页）。
 * 只依赖 [RepositoriesV2]，数据由 [CatalogModel] 汇总；本类只负责订阅和导航。
 */
class CatalogEntry(private val repos: RepositoriesV2) : ScreenEntry {
    override val route: KClass<out Route> = Route.CourseRoute::class
    override val fullScreen: Boolean = false

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val r = route as Route.CourseRoute
        val model = remember(repos, r.courseId) { CatalogModel(repos, r.courseId) }
        val state by model.state.collectAsState(CatalogUiState())
        CatalogScreen(
            state = state,
            onBack = { nav.back() },
            onLesson = { lessonId -> nav.go(Route.CourseLessonRoute(r.courseId, lessonId)) },
            onGuide = { unitId -> nav.go(Route.UnitRoute(r.courseId, unitId)) },
        )
    }
}
