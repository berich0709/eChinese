package com.echinese.feature.exam.prep

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.data.study.PaperHistory
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlin.reflect.KClass

/**
 * P23 模考 / 分项报告（[Route.PaperReportRoute]）：总分（估算）、分项得分条、和上次比、
 * 薄弱考点（点 → P19）与「把这些加入今天」。
 *
 * 只依赖 [RepositoriesV2] 和本机成绩历史 [PaperHistory]；数据由 [PaperReportModel] 一次读完，
 * 本类只订阅状态并把导航交给 [Navigator]。这一页没有底部 Tab 栏。
 */
class PaperReportEntry(
    private val repos: RepositoriesV2,
    private val history: PaperHistory,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.PaperReportRoute::class

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val paperId = (route as Route.PaperReportRoute).paperId
        val model = remember(repos, history) { PaperReportModel(repos, history) }
        val state by produceState(initialValue = PaperReportUiState(), key1 = model, key2 = paperId) {
            value = model.load(paperId)
        }
        PaperReportScreen(state, nav)
    }
}
