package com.echinese.feature.account.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.echinese.core.data.api.PendingAccountDeletion
import com.echinese.core.designsystem.components.button.LineButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.formatDate
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlin.time.Instant

/** 登录页辅助恢复交互回调（REQ-017）。 */
data class AccountRecoveryActions(
    val onOpenResetPassword: () -> Unit = {},
    val onOpenCancelDeletion: () -> Unit = {},
    val onDismissSheet: () -> Unit = {},
    val onResetTokenChange: (String) -> Unit = {},
    val onResetNewPasswordChange: (String) -> Unit = {},
    val onResetConfirmPasswordChange: (String) -> Unit = {},
    val onSubmitResetPassword: () -> Unit = {},
    val onCancelDeletionTokenChange: (String) -> Unit = {},
    val onSubmitCancelDeletion: () -> Unit = {},
    val onConfirmPendingDeletion: () -> Unit = {},
    val onDismissPendingDeletion: () -> Unit = {},
    val onDismissToast: () -> Unit = {},
)

/** 登录页辅助恢复浮层汇总：冷静期恢复登录确认卡、重置密码面板、撤销注销面板与 Toast。 */
@Composable
internal fun AccountRecoveryOverlays(
    state: AccountRecoveryUiState,
    actions: AccountRecoveryActions,
) {
    val s = LocalStrings.current
    state.pendingDeletion?.let { pending ->
        DeletionPendingSheet(
            pending = pending,
            busy = state.busy,
            errorKey = state.errorKey,
            onConfirm = actions.onConfirmPendingDeletion,
            onDismiss = actions.onDismissPendingDeletion,
        )
    }
    when (state.sheet) {
        RecoverySheet.ResetPassword -> ResetPasswordSheet(state = state, actions = actions)
        RecoverySheet.CancelDeletion -> CancelDeletionSheet(state = state, actions = actions)
        null -> Unit
    }
    Toast(
        message = state.toastKey?.let { s[it] }.orEmpty(),
        visible = state.toastKey != null,
        onDismiss = actions.onDismissToast,
    )
}

@Composable
private fun DeletionPendingSheet(
    pending: PendingAccountDeletion,
    busy: Boolean,
    errorKey: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val dueMs = runCatching { Instant.parse(pending.dueAt).toEpochMilliseconds() }.getOrNull()
    val bodyText = if (dueMs != null) {
        s.format("account.recovery.pending.desc_due", s.formatDate(dueMs))
    } else {
        s["account.recovery.pending.desc"]
    }
    BottomSheet(onDismiss = { if (!busy) onDismiss() }) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            EText(s["account.recovery.pending.title"], style = TextStyles.H2, color = t.colors.ink)
            EText(bodyText, style = TextStyles.Body, color = t.colors.ink2)
            errorKey?.let { key ->
                EText(s[key], style = TextStyles.Small, color = t.colors.bad)
            }
            Spacer(Modifier.height(t.spacing.xs))
            PrimaryButton(
                text = if (busy) s["account.recovery.working"] else s["account.recovery.pending.confirm"],
                onClick = onConfirm,
                enabled = !busy,
            )
            LineButton(
                text = s["account.recovery.pending.cancel"],
                onClick = { if (!busy) onDismiss() },
            )
        }
    }
}

@Composable
private fun ResetPasswordSheet(
    state: AccountRecoveryUiState,
    actions: AccountRecoveryActions,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    BottomSheet(onDismiss = actions.onDismissSheet) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            EText(s["account.recovery.reset.title"], style = TextStyles.H2, color = t.colors.ink)
            EText(s["account.recovery.reset.hint"], style = TextStyles.Small, color = t.colors.muted)
            ETextField(
                value = state.resetToken,
                onValueChange = actions.onResetTokenChange,
                placeholder = s["account.recovery.reset.token_placeholder"],
                enabled = !state.busy,
                isError = state.errorKey != null,
            )
            ETextField(
                value = state.resetNewPassword,
                onValueChange = actions.onResetNewPasswordChange,
                placeholder = s["account.recovery.reset.new_password"],
                enabled = !state.busy,
                isError = state.errorKey != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                password = true,
            )
            ETextField(
                value = state.resetConfirmPassword,
                onValueChange = actions.onResetConfirmPasswordChange,
                placeholder = s["account.recovery.reset.confirm_password"],
                enabled = !state.busy,
                isError = state.errorKey != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                password = true,
            )
            state.errorKey?.let { key ->
                EText(s[key], style = TextStyles.Small, color = t.colors.bad)
            }
            Spacer(Modifier.height(t.spacing.xs))
            PrimaryButton(
                text = if (state.busy) s["account.recovery.working"] else s["account.recovery.reset.submit"],
                onClick = actions.onSubmitResetPassword,
                enabled = !state.busy,
            )
        }
    }
}

@Composable
private fun CancelDeletionSheet(
    state: AccountRecoveryUiState,
    actions: AccountRecoveryActions,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    BottomSheet(onDismiss = actions.onDismissSheet) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            EText(s["account.recovery.cancel_del.title"], style = TextStyles.H2, color = t.colors.ink)
            EText(s["account.recovery.cancel_del.hint"], style = TextStyles.Small, color = t.colors.muted)
            ETextField(
                value = state.cancelDeletionToken,
                onValueChange = actions.onCancelDeletionTokenChange,
                placeholder = s["account.recovery.cancel_del.token_placeholder"],
                enabled = !state.busy,
                isError = state.errorKey != null,
            )
            state.errorKey?.let { key ->
                EText(s[key], style = TextStyles.Small, color = t.colors.bad)
            }
            Spacer(Modifier.height(t.spacing.xs))
            PrimaryButton(
                text = if (state.busy) s["account.recovery.working"] else s["account.recovery.cancel_del.submit"],
                onClick = actions.onSubmitCancelDeletion,
                enabled = !state.busy,
            )
        }
    }
}
