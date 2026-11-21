package com.echinese.feature.practice.points

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.v2.PlayIds
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * P18 知识库（[Route.PointsRoute]）：词汇 / 汉字 / 语法 / 收藏的考点列表与筛选。
 *
 * 只依赖 [RepositoriesV2]；数据由 [PointsModel] 汇总，本类只订阅状态、处理导航与「练这些」的播放 id。
 * 练习走课时页（[Route.LessonRoute]，PlayIds.items("points", 题 id)）；原型里这一页保留底部 Tab 栏，
 * 所以 [fullScreen] = false。
 */
class PointsEntry(private val repos: RepositoriesV2) : ScreenEntry {
    override val route: KClass<out Route> = Route.PointsRoute::class
    override val fullScreen: Boolean = false

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val pointsRoute = route as? Route.PointsRoute ?: return
        val model = remember(repos, pointsRoute.level, pointsRoute.kind) {
            PointsModel(repos, pointsRoute.level, pointsRoute.kind)
        }
        val state by model.state.collectAsState(
            PointsUiState(level = pointsRoute.level, kind = normalizeKind(pointsRoute.kind)),
        )
        val scope = rememberCoroutineScope()
        PointsScreen(
            state = state,
            onBack = { nav.back() },
            onKind = model::selectKind,
            onStatus = model::selectStatus,
            onLesson = model::selectLesson,
            onPoint = { pointId -> nav.go(Route.PointRoute(pointId)) },
            onPractice = {
                scope.launch {
                    model.practice()?.let { target ->
                        nav.go(Route.LessonRoute(target.courseId, PlayIds.NODE, target.playId))
                    }
                }
            },
        )
    }
}
