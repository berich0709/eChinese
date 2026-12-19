package com.echinese.feature.profile.me

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 学习目的面板（[Route.PurposeRoute]，XLG-CS-6 ⓪C）：底部面板，学习页的目的标签与「我的」页的目的行共用。
 * 直接复用现有的 [PurposeSheet] 问卷，不另画；保存写回 Goal.purposes 后关闭面板，页面按新目的刷新。
 */
class PurposeEntry(private val repos: Repositories) : ScreenEntry {
    override val route: KClass<out Route> = Route.PurposeRoute::class
    override val sheet: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val goal by repos.study.goal().collectAsState()
        val scope = rememberCoroutineScope()
        PurposeSheet(
            selected = goal?.purposes.orEmpty(),
            onDismiss = { nav.back() },
            onSave = { purposes ->
                scope.launch {
                    savePurposeSelection(repos.study, purposes)
                    nav.back()
                }
            },
        )
    }
}
