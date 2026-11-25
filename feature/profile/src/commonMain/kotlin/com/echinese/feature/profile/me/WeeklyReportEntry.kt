package com.echinese.feature.profile.me

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.ShareService
import kotlin.reflect.KClass

/**
 * P25 周报（[Route.WeeklyReportRoute]）：4:5 分享卡 + 底部「分享给家长（WhatsApp）」。
 *
 * 只依赖 [RepositoriesV2] 的周报与 v1 的账号昵称；分享优先发图片，平台不支持时退回文字，
 * 都失败由页面复制链接并 Toast。原型里这一页没有底部 Tab 栏，所以 [fullScreen] 用默认的 true。
 */
class WeeklyReportEntry(
    private val repos: RepositoriesV2,
    private val account: AccountRepository,
    private val share: ShareService,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.WeeklyReportRoute::class

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val week = (route as? Route.WeeklyReportRoute)?.week ?: return
        val model = remember(repos, account, week) { WeeklyReportModel(repos, account, week) }
        val state by model.state.collectAsState(WeeklyReportUiState())
        WeeklyReportScreen(state, nav, share)
    }
}
