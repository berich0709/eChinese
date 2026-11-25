package com.echinese.feature.account.login

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
 * 页面本身只渲染 [LoginScreen]；Provider 的挂起调用、倒计时和会话写入都在 [LoginFlow]。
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

        // 进入验证码步骤（或点了重新发送）后启动 60 秒倒计时；离开步骤时协程随 key 变化取消。
        LaunchedEffect(state.stage, state.codeGeneration) {
            if (state.stage == LoginStage.Code) flow.runResendCountdown(state.codeGeneration)
        }

        LoginScreen(
            state = state,
            providers = providers,
            onClose = { nav.back() },
            onPhoneChange = flow::onPhoneChange,
            onSendCode = { provider -> scope.launch { flow.sendCode(provider) } },
            onCodeChange = flow::onCodeChange,
            onVerifyCode = { scope.launch { if (flow.verifyCode()) nav.back() } },
            onResend = { scope.launch { flow.resend() } },
            onOpenPassword = flow::openPassword,
            onIdentifierChange = flow::onIdentifierChange,
            onPasswordChange = flow::onPasswordChange,
            onSubmitPassword = { scope.launch { if (flow.submitPassword()) nav.back() } },
            onExternal = { provider -> scope.launch { if (flow.externalSignIn(provider)) nav.back() } },
            onBack = flow::backToOptions,
        )
    }
}
