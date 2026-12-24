package com.echinese.feature.profile.security

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 账号安全中心页面（REQ-003 / 004 / 017 / 018）：
 * 顶栏返回 + 账号绑定与认证概览 + 修改密码 + 登录设备管理 + 最近登录记录 + 条款版本 + 账户身份上下文与个人数据导出。
 */
@Composable
internal fun AccountSecurityScreen(
    state: AccountSecurityUiState,
    onBack: () -> Unit,
    onCurrentPasswordChange: (String) -> Unit,
    onNewPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onSubmitPassword: () -> Unit,
    onRevokeSession: (String) -> Unit,
    onRetrySessions: () -> Unit,
    onRetryHistory: () -> Unit,
    onAcceptConsents: () -> Unit,
    onRetryConsents: () -> Unit,
    onDismissToast: () -> Unit,
    extState: AccountSecurityExtendedUiState = AccountSecurityExtendedUiState(
        meLoading = false,
        capabilitiesLoading = false,
    ),
    extActions: AccountSecurityExtActions = AccountSecurityExtActions(),
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val activeToastKey = extState.toastKey ?: state.toastKey
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(
                start = t.spacing.page,
                end = t.spacing.page,
                top = t.spacing.xs,
                bottom = t.spacing.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            item(key = "security-top") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        icon = EIcons.ChevL,
                        contentDescription = s["profile.security.back"],
                        onClick = onBack,
                    )
                    EText(
                        text = s["profile.security.title"],
                        modifier = Modifier.weight(1f),
                        style = TextStyles.H2,
                        color = t.colors.ink,
                        align = TextAlign.Center,
                        maxLines = 1,
                    )
                    Spacer(Modifier.size(TopBarActionSize))
                }
            }
            item(key = "security-binding") {
                AccountBindingCard(state = extState, actions = extActions)
            }
            if (extState.accountMe?.hasPassword != false) {
                item(key = "security-password") {
                    ChangePasswordCard(
                        state = state,
                        onCurrentChange = onCurrentPasswordChange,
                        onNewChange = onNewPasswordChange,
                        onConfirmChange = onConfirmPasswordChange,
                        onSubmit = onSubmitPassword,
                    )
                }
            }
            item(key = "security-devices") {
                DeviceSessionsCard(
                    state = state,
                    onRevoke = onRevokeSession,
                    onRetry = onRetrySessions,
                )
            }
            item(key = "security-history") {
                LoginHistoryCard(
                    state = state,
                    onRetry = onRetryHistory,
                )
            }
            item(key = "security-consents") {
                ConsentsCard(
                    state = state,
                    onAccept = onAcceptConsents,
                    onRetry = onRetryConsents,
                )
            }
            item(key = "security-capabilities") {
                AccountCapabilitiesCard(
                    state = extState,
                    onRetry = extActions.onRetryCapabilities,
                )
            }
            item(key = "security-export") {
                AccountDataExportCard(
                    state = extState,
                    onExport = extActions.onExportData,
                    onShareAgain = extActions.onShareExported,
                )
            }
        }
        Toast(
            message = activeToastKey?.let { s[it] }.orEmpty(),
            visible = activeToastKey != null,
            onDismiss = {
                onDismissToast()
                extActions.onDismissExtToast()
            },
        )
    }
}

private val TopBarActionSize = 40.dp
