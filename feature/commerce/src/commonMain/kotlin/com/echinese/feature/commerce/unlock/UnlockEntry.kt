package com.echinese.feature.commerce.unlock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.EntitlementRepository
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 解锁 / 兑换码面板（[Route.UnlockRoute]）：面板式二级页，盖在触发它的页面之上。
 *
 * 兑换成功后权益已经写进 [EntitlementRepository]，先在本面板显示成功提示，再关闭面板；
 * 下层页面订阅 entitlements 后会自行刷新。扫码走统一的 [Route.ScanRoute]，联系机构暂时是空操作。
 */
class UnlockEntry(private val entitlements: EntitlementRepository) : ScreenEntry {
    override val route: KClass<out Route> = Route.UnlockRoute::class
    override val sheet: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val unlock = route as? Route.UnlockRoute ?: return
        val model = remember(unlock.offerIds) { UnlockModel(entitlements, unlock.offerIds) }
        val state by model.state.collectAsState()
        val scope = rememberCoroutineScope()
        LaunchedEffect(model) { model.load() }
        UnlockSheet(
            state = state,
            onCodeChange = model::onCodeChange,
            onActivate = {
                scope.launch {
                    if (model.activate()) {
                        delay(SUCCESS_DISMISS_DELAY_MS)
                        nav.back()
                    }
                }
            },
            onScan = { nav.go(Route.ScanRoute) },
            // TODO: 联系合作机构：等运营提供 WhatsApp / 客服链接后跳转；现在只保留入口，不做网络请求。
            onContact = {},
            onDismiss = { nav.back() },
        )
    }
}

/** 兑换成功提示在面板里停留的时间，随后关闭面板。 */
internal const val SUCCESS_DISMISS_DELAY_MS = 1_200L
