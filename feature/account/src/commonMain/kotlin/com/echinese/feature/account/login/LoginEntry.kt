package com.echinese.feature.account.login

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.AccountRepository
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.AuthProvider
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 登录页（[Route.LoginRoute]）：全屏二级页，关闭后回到触发它的页面。
 *
 * 页面本身只渲染 [LoginScreen]；Provider 的挂起调用和会话写入都在 [LoginFlow]。
 * 登录成功后 [LoginFlow] 已调 [AccountRepository.signIn]，这里只负责 nav.back()。
 */
class LoginEntry(
    private val account: AccountRepository,
    private val providers: List<AuthProvider>,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.LoginRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val login = route as? Route.LoginRoute ?: return
        val flow = remember(login.reason, providers) {
            LoginFlow(reason = login.reason, account = account, providers = providers)
        }
        val state by flow.state.collectAsState()
        val scope = rememberCoroutineScope()

        LoginScreen(
            state = state,
            providers = flow.providers,
            onClose = { nav.back() },
            onModeChange = flow::setMode,
            onEmailChange = flow::onEmailChange,
            onPasswordChange = flow::onPasswordChange,
            onNameChange = flow::onNameChange,
            onSubmit = { scope.launch { if (flow.submit()) nav.back() } },
            onForgotPassword = { scope.launch { flow.requestPasswordReset() } },
            onExternal = { provider -> scope.launch { if (flow.externalSignIn(provider)) nav.back() } },
        )
    }
}
