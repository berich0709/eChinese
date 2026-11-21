package com.echinese.feature.exam.prep

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlin.reflect.KClass

/**
 * P22 分项练习（[Route.DrillsRoute]）：按听 / 读 / 写分组的题型列表，点题型练一组、每个部分底部练整套。
 *
 * 只依赖 [RepositoriesV2]；数据由 [DrillsModel] 一次读完，本类只订阅状态并把导航交给 [Navigator]。
 * 这一页没有底部 Tab 栏（与原型一致），所以 [fullScreen] 用默认的 true。
 */
class DrillsEntry(private val repos: RepositoriesV2) : ScreenEntry {
    override val route: KClass<out Route> = Route.DrillsRoute::class

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val level = (route as Route.DrillsRoute).level
        val model = remember(repos) { DrillsModel(repos) }
        val state by produceState(initialValue = DrillsUiState(), key1 = model, key2 = level) {
            value = model.load(level)
        }
        DrillsScreen(state, nav)
    }
}
