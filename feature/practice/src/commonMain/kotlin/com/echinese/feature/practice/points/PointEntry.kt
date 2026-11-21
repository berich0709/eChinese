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
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * P19 词条 / 字 / 语法点详情（[Route.PointRoute]）：拼音、词性、释义、例句、搭配、构成的字、
 * 掌握度、下次复习、所属课、收藏与「已熟悉」。
 *
 * 只依赖 [RepositoriesV2] 与平台 [AudioPlayer]（词与例句的发音）；数据由 [PointDetailModel] 汇总，
 * 本类只订阅状态、处理导航、收藏 / 已熟悉与发音。全屏页（原型 P19 没有底部 Tab 栏）。
 */
class PointEntry(
    private val repos: RepositoriesV2,
    private val clock: Clock,
    private val audio: AudioPlayer,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.PointRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val pointRoute = route as? Route.PointRoute ?: return
        val model = remember(repos, clock, pointRoute.pointId) {
            PointDetailModel(repos, pointRoute.pointId, clock)
        }
        val state by model.state.collectAsState(PointDetailUiState(id = pointRoute.pointId))
        val scope = rememberCoroutineScope()
        PointDetailScreen(
            state = state,
            onBack = { nav.back() },
            onFavorite = { on -> scope.launch { model.setFavorite(on) } },
            onFamiliar = { on -> scope.launch { model.setFamiliar(on) } },
            onPlay = { ref -> audio.play(ref) },
            onPoint = { pointId -> nav.go(Route.PointRoute(pointId)) },
            onLesson = { courseId, lessonId -> nav.go(Route.CourseLessonRoute(courseId, lessonId)) },
        )
    }
}
