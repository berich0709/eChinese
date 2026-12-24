package com.echinese.feature.profile.security

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.NoopShare
import com.echinese.core.platform.api.ShareService
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/** 账号安全中心入口（[Route.AccountSecurityRoute]，REQ-003 / 004 / 017 / 018）。 */
class AccountSecurityEntry(
    private val account: AccountRepository,
    private val settings: SettingsRepository,
    private val authApi: AuthApi,
    private val share: ShareService = NoopShare,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.AccountSecurityRoute::class

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val model = remember(account, settings, authApi) {
            AccountSecurityModel(
                account = account,
                authApi = authApi,
                localeProvider = { settings.settings.value.uiLang },
            )
        }
        val extModel = remember(account, authApi, share) {
            AccountSecurityExtendedModel(
                account = account,
                authApi = authApi,
                share = share,
            )
        }
        val state by model.state.collectAsState()
        val extState by extModel.state.collectAsState()
        val scope = rememberCoroutineScope()
        LaunchedEffect(model, extModel) {
            launch { model.loadAll() }
            launch { extModel.loadAll() }
        }
        val extActions = remember(extModel, scope) {
            AccountSecurityExtActions(
                onRetryMe = { scope.launch { extModel.loadAccountMe() } },
                onRetryCapabilities = { scope.launch { extModel.loadCapabilities() } },
                onResendVerify = { scope.launch { extModel.resendVerificationEmail() } },
                onToggleVerifyForm = extModel::toggleVerifyForm,
                onVerifyTokenChange = extModel::onVerifyTokenChange,
                onSubmitVerifyEmail = { scope.launch { extModel.submitVerifyEmail() } },
                onToggleEmailForm = extModel::toggleEmailForm,
                onNewEmailChange = extModel::onNewEmailChange,
                onBindPasswordChange = extModel::onBindPasswordChange,
                onSubmitEmailAction = { scope.launch { extModel.submitEmailAction() } },
                onOpenUnbindConfirm = { extModel.setUnbindConfirm(true) },
                onCancelUnbindConfirm = { extModel.setUnbindConfirm(false) },
                onConfirmUnbindPhone = { scope.launch { extModel.confirmUnbindPhone() } },
                onOpenUnlinkSocialConfirm = { provider -> extModel.requestUnlinkSocial(provider) },
                onCancelUnlinkSocialConfirm = { extModel.requestUnlinkSocial(null) },
                onConfirmUnlinkSocial = { provider -> scope.launch { extModel.confirmUnlinkSocial(provider) } },
                onExportData = { scope.launch { extModel.exportPersonalData() } },
                onShareExported = { extModel.shareExportedData() },
                onDismissExtToast = extModel::dismissToast,
            )
        }
        AccountSecurityScreen(
            state = state,
            onBack = { nav.back() },
            onCurrentPasswordChange = model::onCurrentPasswordChange,
            onNewPasswordChange = model::onNewPasswordChange,
            onConfirmPasswordChange = model::onConfirmPasswordChange,
            onSubmitPassword = { scope.launch { model.submitPasswordChange() } },
            onRevokeSession = { id -> scope.launch { model.revokeSession(id) } },
            onRetrySessions = { scope.launch { model.loadSessions() } },
            onRetryHistory = { scope.launch { model.loadHistory() } },
            onAcceptConsents = { scope.launch { model.acceptLatestConsents() } },
            onRetryConsents = { scope.launch { model.loadConsents() } },
            onDismissToast = model::dismissToast,
            extState = extState,
            extActions = extActions,
        )
    }
}
