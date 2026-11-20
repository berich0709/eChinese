package com.echinese.feature.account.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.data.settings.MemoryOnboardingStore
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 欢迎 / 选界面语言（[Route.WelcomeRoute]）：全屏二级页，只在第一次打开 App 时显示。
 *
 * 选语言立即写 settings.uiLang（App 的 ETheme 随之刷新，页面自己也会换成新语言）；
 * 「开始」先写 onboarding/done，再进入登录页；之后启动不再经过这里。
 * 引导状态从 [LocalOnboardingStore] 取，由 App 在根部提供，保证与 App 的启动判断是同一份状态。
 */
class WelcomeEntry(
    private val settings: SettingsRepository,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.WelcomeRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val current by settings.settings.collectAsState()
        val provided = LocalOnboardingStore.current
        val fallback = remember { MemoryOnboardingStore() }
        val onboarding = provided ?: fallback
        val scope = rememberCoroutineScope()

        WelcomeScreen(
            selectedLang = current.uiLang,
            onSelectLang = { lang ->
                if (lang != current.uiLang) {
                    scope.launch { settings.update { it.copy(uiLang = lang) } }
                }
            },
            onStart = {
                scope.launch {
                    onboarding.complete()
                    nav.go(Route.LoginRoute(START_REASON))
                }
            },
        )
    }

    private companion object {
        /** 新手引导进入登录页；登录页标题按未知 reason 回退到通用标题。 */
        const val START_REASON = "start"
    }
}
