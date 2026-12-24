package com.echinese.feature.account.login

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.AuthApi
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.AuthProvider
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 注册 / 登录页（[Route.LoginRoute]）：
 * - 冷启动 `reason == "register_first"` 时默认选中「注册」表单；
 * - 注册成功（`POST /v1/auth/sign-up/email`）后自动流转进入四人群场景引导页（[Route.OnboardingRoute]）；
 * - 支持底部「暂不登录，先选学习人群体验 →」保持未登录态直接进入人群选择与 3 分钟双维摸底测试。
 */
class LoginEntry(
    private val account: AccountRepository,
    private val providers: List<AuthProvider>,
    private val authApi: AuthApi? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.LoginRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val login = route as? Route.LoginRoute ?: return
        val recovery = remember(account, authApi) {
            AccountRecoveryFlow(account = account, authApi = authApi)
        }
        val flow = remember(login.reason, providers, authApi, recovery) {
            LoginFlow(
                reason = login.reason,
                account = account,
                providers = providers,
                authApi = authApi,
                onDeletionPending = recovery::showPendingDeletion,
            )
        }
        val state by flow.state.collectAsState()
        val recoveryState by recovery.state.collectAsState()
        val scope = rememberCoroutineScope()

        LaunchedEffect(flow) {
            flow.loadLoginOptions()
        }
        LaunchedEffect(state.otpSendSeq) {
            if (state.otpSendSeq > 0) flow.runResendCountdown()
        }

        val recoveryActions = remember(recovery, scope, nav) {
            AccountRecoveryActions(
                onOpenResetPassword = recovery::openResetPassword,
                onOpenCancelDeletion = recovery::openCancelDeletion,
                onDismissSheet = recovery::dismissSheet,
                onResetTokenChange = recovery::onResetTokenChange,
                onResetNewPasswordChange = recovery::onResetNewPasswordChange,
                onResetConfirmPasswordChange = recovery::onResetConfirmPasswordChange,
                onSubmitResetPassword = { scope.launch { recovery.submitResetPassword() } },
                onCancelDeletionTokenChange = recovery::onCancelDeletionTokenChange,
                onSubmitCancelDeletion = { scope.launch { recovery.submitCancelDeletion() } },
                onConfirmPendingDeletion = {
                    scope.launch { if (recovery.confirmCancelDeletionAndSignIn()) nav.back() }
                },
                onDismissPendingDeletion = recovery::dismissPendingDeletion,
                onDismissToast = recovery::dismissToast,
            )
        }

        val showGuestOnboarding = login.reason == LoginFlow.REASON_REGISTER_FIRST || login.reason == "start"

        LoginScreen(
            state = state,
            providers = flow.providers,
            onClose = { nav.back() },
            onModeChange = flow::setMode,
            onEmailChange = flow::onEmailChange,
            onPasswordChange = flow::onPasswordChange,
            onNameChange = flow::onNameChange,
            onSubmit = {
                val submittingMode = state.mode
                scope.launch {
                    if (flow.submit()) {
                        if (submittingMode == LoginMode.SignUp) {
                            nav.replaceAll("learn", listOf(Route.OnboardingRoute))
                        } else if (login.reason == LoginFlow.REASON_REGISTER_FIRST) {
                            nav.replaceAll("learn", emptyList())
                        } else {
                            nav.back()
                        }
                    }
                }
            },
            onForgotPassword = { scope.launch { flow.requestPasswordReset() } },
            onExternal = { provider -> scope.launch { if (flow.externalSignIn(provider)) nav.back() } },
            onChannelChange = flow::setChannel,
            onCountryCodeChange = flow::onCountryCodeChange,
            onPhoneLocalChange = flow::onPhoneLocalChange,
            onOtpCodeChange = flow::onOtpCodeChange,
            onSendOtp = { scope.launch { flow.sendPhoneOtp() } },
            onVerifyOtp = { scope.launch { if (flow.verifyPhoneOtp()) nav.back() } },
            recoveryState = recoveryState,
            recoveryActions = recoveryActions,
            enforceLoginOptions = shouldEnforceServerLoginOptions(authApi),
            onGuestOnboarding = if (showGuestOnboarding) {
                { nav.replaceAll("learn", listOf(Route.OnboardingRoute)) }
            } else {
                null
            },
        )
    }
}
