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
 * 欢迎 / 选界面语言（[Route.WelcomeRoute]）：冷启动默认完全未登录。
 *
 * - 云端真实后端模式（[cloudModeEnabled] = true）：主按钮进入注册优先页（`register_first`），
 *   同时提供「暂不登录，先选学习人群体验 →」直接以未登录态进入 [Route.OnboardingRoute]；
 * - 离线 / 演示模式（[cloudModeEnabled] = false）：保持 `LoginRoute("start")` 与既有演示测试兼容。
 */
class WelcomeEntry(
    private val settings: SettingsRepository,
    private val cloudModeEnabled: Boolean = false,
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
                    val reason = if (cloudModeEnabled) REGISTER_FIRST_REASON else START_REASON
                    nav.go(Route.LoginRoute(reason))
                }
            },
            onExploreGuest = if (cloudModeEnabled) {
                {
                    scope.launch {
                        onboarding.complete()
                        nav.replaceAll("learn", listOf(Route.OnboardingRoute))
                    }
                }
            } else {
                null
            },
        )
    }

    private companion object {
        const val START_REASON = "start"
        const val REGISTER_FIRST_REASON = "register_first"
    }
}
