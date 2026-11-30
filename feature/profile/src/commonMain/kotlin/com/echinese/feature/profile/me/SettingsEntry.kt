package com.echinese.feature.profile.me

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.Links
import com.echinese.feature.profile.signOutAccount
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 设置页（[Route.SettingsRoute]，产品设计 v1，docs/sop/19 第 07 节）。
 *
 * 只依赖唯一容器 [Repositories] 的单个字段（settings / account / config / study / demo）与平台链接；
 * 页面状态由 [SettingsModel] 与仓库 Flow 组合，事件全部走 [SettingsScreen] 的回调。
 * 「离线与存储」跳到 [Route.StorageRoute]：本卡不注册该页面，宿主会显示「暂不支持」（E-1 再做）。
 */
class SettingsEntry(
    private val repos: Repositories,
    private val links: Links,
    /** 壳注入的版本号；没有平台实现时传 0，页面显示 v0（截图 / 预览）。 */
    private val versionCode: Int,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.SettingsRoute::class

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val model = remember(repos.settings) { SettingsModel(repos.settings) }
        val settings by model.state.collectAsState()
        val session by repos.account.session.collectAsState()
        val config by repos.config.config.collectAsState()
        val goal by repos.study.goal().collectAsState()
        val scope = rememberCoroutineScope()
        SettingsScreen(
            state = SettingsUiState(
                settings = settings,
                session = session,
                displayName = session?.displayName.orEmpty(),
                level = goal?.level,
                config = config,
                versionCode = versionCode,
            ),
            nav = nav,
            links = links,
            onChange = { change -> scope.launch { model.apply(change) } },
            onSignOut = { saveProgress ->
                scope.launch {
                    signOutAccount(repos.demo, repos.account, saveProgress)
                    nav.replaceAll(LEARN_TAB)
                }
            },
            onDeleteAccount = {
                // 后端注销接口未就绪：先按任务卡退出登录并提示「已提交注销申请」。
                scope.launch { repos.account.signOut() }
            },
        )
    }
}
