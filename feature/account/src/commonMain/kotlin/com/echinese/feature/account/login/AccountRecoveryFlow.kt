package com.echinese.feature.account.login

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.PendingAccountDeletion
import com.echinese.feature.account.login.providers.EmailProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 登录页的辅助恢复弹窗类型（REQ-017）。 */
enum class RecoverySheet { ResetPassword, CancelDeletion }

/** 登录页辅助恢复流程状态（重置密码 / 注销冷静期恢复登录 / 邮件撤回注销申请）。 */
data class AccountRecoveryUiState(
    val sheet: RecoverySheet? = null,
    val pendingDeletion: PendingAccountDeletion? = null,
    val resetToken: String = "",
    val resetNewPassword: String = "",
    val resetConfirmPassword: String = "",
    val cancelDeletionToken: String = "",
    val busy: Boolean = false,
    val errorKey: String? = null,
    val toastKey: String? = null,
)

/**
 * 登录页辅助恢复流程纯 Kotlin 状态机（独立拆出，避免 `LoginFlow.kt` 超出 400 行）。
 */
class AccountRecoveryFlow(
    private val account: AccountRepository,
    private val authApi: AuthApi?,
) {
    private val _state = MutableStateFlow(AccountRecoveryUiState())
    val state: StateFlow<AccountRecoveryUiState> = _state.asStateFlow()

    fun openResetPassword() {
        _state.update {
            it.copy(
                sheet = RecoverySheet.ResetPassword,
                resetToken = "",
                resetNewPassword = "",
                resetConfirmPassword = "",
                errorKey = null,
            )
        }
    }

    fun openCancelDeletion() {
        _state.update {
            it.copy(
                sheet = RecoverySheet.CancelDeletion,
                cancelDeletionToken = "",
                errorKey = null,
            )
        }
    }

    fun showPendingDeletion(pending: PendingAccountDeletion) {
        _state.update {
            it.copy(
                pendingDeletion = pending,
                sheet = null,
                errorKey = null,
            )
        }
    }

    fun dismissSheet() {
        if (_state.value.busy) return
        _state.update { it.copy(sheet = null, errorKey = null) }
    }

    fun dismissPendingDeletion() {
        if (_state.value.busy) return
        _state.update { it.copy(pendingDeletion = null, errorKey = null) }
    }

    fun dismissToast() {
        _state.update { it.copy(toastKey = null) }
    }

    fun onResetTokenChange(value: String) {
        _state.update { it.copy(resetToken = value.trim().take(MAX_TOKEN_LEN), errorKey = null) }
    }

    fun onResetNewPasswordChange(value: String) {
        _state.update { it.copy(resetNewPassword = value.take(EmailProvider.MAX_PASSWORD_LENGTH), errorKey = null) }
    }

    fun onResetConfirmPasswordChange(value: String) {
        _state.update { it.copy(resetConfirmPassword = value.take(EmailProvider.MAX_PASSWORD_LENGTH), errorKey = null) }
    }

    fun onCancelDeletionTokenChange(value: String) {
        _state.update { it.copy(cancelDeletionToken = value.trim().take(MAX_TOKEN_LEN), errorKey = null) }
    }

    /** 凭邮件重置码与新密码完成重置（POST /v1/auth/reset-password）。 */
    suspend fun submitResetPassword(): Boolean {
        val cur = _state.value
        if (cur.busy) return false
        val token = cur.resetToken.trim()
        val validationError = when {
            token.isEmpty() -> ERR_RESET_TOKEN_REQUIRED
            cur.resetNewPassword.length < EmailProvider.MIN_PASSWORD_LENGTH ||
                cur.resetNewPassword.length > EmailProvider.MAX_PASSWORD_LENGTH -> ERR_RESET_PASSWORD_WEAK
            cur.resetNewPassword != cur.resetConfirmPassword -> ERR_RESET_PASSWORD_MISMATCH
            else -> null
        }
        if (validationError != null) {
            _state.update { it.copy(errorKey = validationError) }
            return false
        }
        val api = authApi ?: return failAndFalse("account.error.unsupported")
        _state.update { it.copy(busy = true, errorKey = null) }
        return try {
            api.resetPassword(token, cur.resetNewPassword)
            _state.update {
                it.copy(
                    busy = false,
                    sheet = null,
                    resetToken = "",
                    resetNewPassword = "",
                    resetConfirmPassword = "",
                    errorKey = null,
                    toastKey = TOAST_RESET_DONE,
                )
            }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            failAndFalse(resetPasswordErrorKey(failure))
        } catch (_: Exception) {
            failAndFalse("account.error.generic")
        }
    }

    /** 冷静期确认恢复登录（POST /v1/auth/account-deletion/cancel-and-sign-in）；成功写 Session 并返回 true。 */
    suspend fun confirmCancelDeletionAndSignIn(): Boolean {
        val cur = _state.value
        val pending = cur.pendingDeletion ?: return false
        if (cur.busy) return false
        val api = authApi ?: return failAndFalse("account.error.unsupported")
        _state.update { it.copy(busy = true, errorKey = null) }
        return try {
            val session = api.cancelDeletionAndSignIn(pending.cancelToken)
            account.signIn(session)
            _state.update { it.copy(busy = false, pendingDeletion = null, errorKey = null) }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            failAndFalse(pendingDeletionErrorKey(failure))
        } catch (_: Exception) {
            failAndFalse("account.error.generic")
        }
    }

    /** 凭注销确认邮件中的 token 撤销注销申请（POST /v1/me/deletion-request/cancel，无需登录）。 */
    suspend fun submitCancelDeletion(): Boolean {
        val cur = _state.value
        if (cur.busy) return false
        val token = cur.cancelDeletionToken.trim()
        if (token.length < MIN_DELETION_TOKEN_LEN) {
            _state.update { it.copy(errorKey = ERR_CANCEL_TOKEN_SHORT) }
            return false
        }
        val api = authApi ?: return failAndFalse("account.error.unsupported")
        _state.update { it.copy(busy = true, errorKey = null) }
        return try {
            api.cancelAccountDeletion(token)
            _state.update {
                it.copy(
                    busy = false,
                    sheet = null,
                    cancelDeletionToken = "",
                    errorKey = null,
                    toastKey = TOAST_CANCEL_DELETION_DONE,
                )
            }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            failAndFalse(cancelDeletionErrorKey(failure))
        } catch (_: Exception) {
            failAndFalse("account.error.generic")
        }
    }

    private fun failAndFalse(key: String): Boolean {
        _state.update { it.copy(busy = false, errorKey = key) }
        return false
    }

    companion object {
        const val TOAST_RESET_DONE = "account.recovery.reset.done"
        const val TOAST_CANCEL_DELETION_DONE = "account.recovery.cancel_del.done"

        const val ERR_RESET_TOKEN_REQUIRED = "account.recovery.reset.err.token_required"
        const val ERR_RESET_TOKEN_INVALID = "account.recovery.reset.err.token_invalid"
        const val ERR_RESET_PASSWORD_WEAK = "account.recovery.reset.err.password_weak"
        const val ERR_RESET_PASSWORD_MISMATCH = "account.recovery.reset.err.password_mismatch"
        const val ERR_PENDING_TOKEN_INVALID = "account.recovery.pending.err.invalid_token"
        const val ERR_CANCEL_TOKEN_SHORT = "account.recovery.cancel_del.err.token_short"
        const val ERR_CANCEL_TOKEN_INVALID = "account.recovery.cancel_del.err.token_invalid"
        const val ERR_CANCEL_NOT_PENDING = "account.recovery.cancel_del.err.not_pending"

        private const val MAX_TOKEN_LEN = 512
        private const val MIN_DELETION_TOKEN_LEN = 16

        internal fun resetPasswordErrorKey(failure: AuthException): String = when (failure.code) {
            "INVALID_TOKEN", "TOKEN_EXPIRED", "USER_NOT_FOUND" -> ERR_RESET_TOKEN_INVALID
            "PASSWORD_TOO_SHORT", "PASSWORD_TOO_LONG" -> ERR_RESET_PASSWORD_WEAK
            else -> when (failure.error) {
                AuthError.WeakPassword -> ERR_RESET_PASSWORD_WEAK
                else -> EmailProvider.authErrorKey(failure.error)
            }
        }

        internal fun pendingDeletionErrorKey(failure: AuthException): String = when (failure.code) {
            "INVALID_CANCEL_TOKEN" -> ERR_PENDING_TOKEN_INVALID
            else -> EmailProvider.authErrorKey(failure.error)
        }

        internal fun cancelDeletionErrorKey(failure: AuthException): String = when (failure.code) {
            "invalid_deletion_token" -> ERR_CANCEL_TOKEN_INVALID
            "deletion_not_pending" -> ERR_CANCEL_NOT_PENDING
            "validation_failed" -> ERR_CANCEL_TOKEN_SHORT
            else -> EmailProvider.authErrorKey(failure.error)
        }
    }
}
