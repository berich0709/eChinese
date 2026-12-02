package com.echinese.feature.learn.catalog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.AudioPlayer
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 单元要点页（[Route.UnitRoute]，原 P07 单元指南）：关键句可点读、本单元生词 / 语法与跳过测试入口。
 * 普通全屏二级页；关键句点读直接用宿主注入的 [AudioPlayer]，不经过课时播放器。
 * 考点的收藏星标写回 repos.study（书房「收藏」同一份数据）。
 */
class UnitGuideEntry(
    private val repos: Repositories,
    private val audio: AudioPlayer,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.UnitRoute::class

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val r = route as Route.UnitRoute
        val model = remember(repos, r.courseId, r.unitId) { UnitGuideModel(repos, r.courseId, r.unitId) }
        val state by model.state.collectAsState(UnitGuideUiState())
        val scope = rememberCoroutineScope()
        UnitGuideScreen(
            state = state,
            onBack = { nav.back() },
            onPlay = { ref -> audio.play(ref) },
            onPoint = { pointId -> nav.go(Route.PointRoute(pointId)) },
            onTestOut = { paperId -> nav.go(Route.PaperRoute(paperId)) },
            onToggleFavorite = { pointId, on -> scope.launch { model.setFavorite(pointId, on) } },
        )
    }
}
