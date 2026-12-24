package com.echinese.feature.profile.security

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.ConsentStatus
import com.echinese.core.data.api.DeviceSession
import com.echinese.core.data.api.LoginEvent
import com.echinese.core.model.account.Session
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 账号安全中心页面状态（REQ-003 / 004）：改密码、登录设备、登录记录、条款同意状态。 */
internal data class AccountSecurityUiState(
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmPassword: String = "",
    val passwordBusy: Boolean = false,
    val passwordErrorKey: String? = null,
    val sessionsLoading: Boolean = true,
    val sessions: List<DeviceSession> = emptyList(),
    val sessionsErrorKey: String? = null,
    val revokingSessionId: String? = null,
    val historyLoading: Boolean = true,
    val history: List<LoginEvent> = emptyList(),
    val historyErrorKey: String? = null,
    val consentsLoading: Boolean = true,
    val consents: ConsentStatus? = null,
    val consentsErrorKey: String? = null,
    val acceptingConsents: Boolean = false,
    val toastKey: String? = null,
)

/**
 * 账号安全中心纯 Kotlin 状态机（不依赖 Compose，方便单测直接覆盖全部接口与错误分支）。
 */
internal class AccountSecurityModel(
    private val account: AccountRepository,
    private val authApi: AuthApi,
    private val localeProvider: () -> String,
) {
    private val _state = MutableStateFlow(AccountSecurityUiState())
    val state: StateFlow<AccountSecurityUiState> = _state.asStateFlow()

    fun onCurrentPasswordChange(value: String) {
        _state.update { it.copy(currentPassword = value.take(MAX_PASSWORD_LENGTH), passwordErrorKey = null) }
    }

    fun onNewPasswordChange(value: String) {
        _state.update { it.copy(newPassword = value.take(MAX_PASSWORD_LENGTH), passwordErrorKey = null) }
    }

    fun onConfirmPasswordChange(value: String) {
        _state.update { it.copy(confirmPassword = value.take(MAX_PASSWORD_LENGTH), passwordErrorKey = null) }
    }

    fun dismissToast() {
        _state.update { it.copy(toastKey = null) }
    }

    /** 并发加载设备列表、登录记录与条款同意状态；单块失败不影响其余板块。 */
    suspend fun loadAll() = coroutineScope {
        launch { loadSessions() }
        launch { loadHistory() }
        launch { loadConsents() }
    }

    suspend fun loadSessions() {
        val session = activeSession()
        if (session == null) {
            _state.update { it.copy(sessionsLoading = false, sessionsErrorKey = ERR_SESSION_EXPIRED) }
            return
        }
        _state.update { it.copy(sessionsLoading = true, sessionsErrorKey = null) }
        try {
            val list = authApi.listSessions(session)
            _state.update { it.copy(sessionsLoading = false, sessions = list, sessionsErrorKey = null) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            _state.update {
                it.copy(sessionsLoading = false, sessionsErrorKey = sessionsErrorKey(failure))
            }
        } catch (_: Exception) {
            _state.update { it.copy(sessionsLoading = false, sessionsErrorKey = ERR_GENERIC) }
        }
    }

    suspend fun loadHistory() {
        val session = activeSession()
        if (session == null) {
            _state.update { it.copy(historyLoading = false, historyErrorKey = ERR_SESSION_EXPIRED) }
            return
        }
        _state.update { it.copy(historyLoading = true, historyErrorKey = null) }
        try {
            val events = authApi.loginHistory(session, HISTORY_LIMIT)
            _state.update { it.copy(historyLoading = false, history = events, historyErrorKey = null) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            _state.update {
                it.copy(historyLoading = false, historyErrorKey = commonErrorKey(failure.error))
            }
        } catch (_: Exception) {
            _state.update { it.copy(historyLoading = false, historyErrorKey = ERR_GENERIC) }
        }
    }

    suspend fun loadConsents() {
        val session = activeSession()
        if (session == null) {
            _state.update { it.copy(consentsLoading = false, consentsErrorKey = ERR_SESSION_EXPIRED) }
            return
        }
        _state.update { it.copy(consentsLoading = true, consentsErrorKey = null) }
        try {
            val status = authApi.consents(session)
            _state.update { it.copy(consentsLoading = false, consents = status, consentsErrorKey = null) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            _state.update {
                it.copy(consentsLoading = false, consentsErrorKey = commonErrorKey(failure.error))
            }
        } catch (_: Exception) {
            _state.update { it.copy(consentsLoading = false, consentsErrorKey = ERR_GENERIC) }
        }
    }

    /** 修改密码：前端先做基础长度与一致性校验，成功后清空输入并刷新设备列表。 */
    suspend fun submitPasswordChange(): Boolean {
        val cur = _state.value
        if (cur.passwordBusy) return false
        val validationError = validatePasswordInput(cur.currentPassword, cur.newPassword, cur.confirmPassword)
        if (validationError != null) {
            _state.update { it.copy(passwordErrorKey = validationError) }
            return false
        }
        val session = activeSession()
        if (session == null) {
            _state.update { it.copy(passwordErrorKey = ERR_SESSION_EXPIRED) }
            return false
        }
        _state.update { it.copy(passwordBusy = true, passwordErrorKey = null) }
        return try {
            authApi.changePassword(session, cur.currentPassword, cur.newPassword)
            _state.update {
                it.copy(
                    currentPassword = "",
                    newPassword = "",
                    confirmPassword = "",
                    passwordBusy = false,
                    passwordErrorKey = null,
                    toastKey = PASSWORD_DONE,
                )
            }
            // 后端改密成功后会撤销其他设备会话，顺手刷新设备列表。
            loadSessions()
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            _state.update {
                it.copy(passwordBusy = false, passwordErrorKey = passwordErrorKey(failure))
            }
            false
        } catch (_: Exception) {
            _state.update { it.copy(passwordBusy = false, passwordErrorKey = ERR_GENERIC) }
            false
        }
    }

    /** 下线指定设备并刷新列表。 */
    suspend fun revokeSession(sessionId: String): Boolean {
        if (_state.value.revokingSessionId != null) return false
        val session = activeSession()
        if (session == null) {
            _state.update { it.copy(toastKey = ERR_SESSION_EXPIRED) }
            return false
        }
        _state.update { it.copy(revokingSessionId = sessionId) }
        return try {
            authApi.revokeSession(session, sessionId)
            _state.update { it.copy(revokingSessionId = null, toastKey = DEVICE_REVOKED) }
            loadSessions()
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            val key = if (failure.code == CODE_SESSION_NOT_FOUND) {
                ERR_DEVICE_NOT_FOUND
            } else {
                commonErrorKey(failure.error)
            }
            _state.update { it.copy(revokingSessionId = null, toastKey = key) }
            if (failure.code == CODE_SESSION_NOT_FOUND) loadSessions()
            false
        } catch (_: Exception) {
            _state.update { it.copy(revokingSessionId = null, toastKey = ERR_GENERIC) }
            false
        }
    }

    /** 同意当前全部条款与隐私版本（用于安全页底部版本状态卡）。 */
    suspend fun acceptLatestConsents(): Boolean {
        val current = _state.value.consents?.current.orEmpty()
        if (_state.value.acceptingConsents || current.isEmpty()) return false
        val session = activeSession()
        if (session == null) {
            _state.update { it.copy(toastKey = ERR_SESSION_EXPIRED) }
            return false
        }
        _state.update { it.copy(acceptingConsents = true) }
        return try {
            val updated = authApi.acceptConsents(session, current, localeProvider())
            _state.update {
                it.copy(
                    acceptingConsents = false,
                    consents = updated,
                    consentsErrorKey = null,
                    toastKey = CONSENT_AGREED_TOAST,
                )
            }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            val key = if (failure.code == CODE_CONSENT_MISMATCH) {
                ERR_CONSENT_MISMATCH
            } else {
                commonErrorKey(failure.error)
            }
            _state.update { it.copy(acceptingConsents = false, toastKey = key) }
            if (failure.code == CODE_CONSENT_MISMATCH) loadConsents()
            false
        } catch (_: Exception) {
            _state.update { it.copy(acceptingConsents = false, toastKey = ERR_GENERIC) }
            false
        }
    }

    private fun activeSession(): Session? =
        account.session.value?.takeIf { !it.guest }

    companion object {
        const val MIN_PASSWORD_LENGTH = 12
        const val MAX_PASSWORD_LENGTH = 128
        const val HISTORY_LIMIT = 20

        const val CODE_FORBIDDEN = "forbidden"
        const val CODE_VALIDATION_FAILED = "validation_failed"
        const val CODE_SESSION_NOT_FOUND = "session_not_found"
        const val CODE_CONSENT_MISMATCH = "consent_version_mismatch"

        const val PASSWORD_DONE = "profile.security.password.done"
        const val DEVICE_REVOKED = "profile.security.devices.revoked"
        const val CONSENT_AGREED_TOAST = "profile.security.consents.agreed_toast"

        const val ERR_CURRENT_REQUIRED = "profile.security.password.err.current_required"
        const val ERR_WEAK_PASSWORD = "profile.security.password.err.weak"
        const val ERR_PASSWORD_MISMATCH = "profile.security.password.err.mismatch"
        const val ERR_WRONG_CURRENT = "profile.security.password.err.wrong_current"
        const val ERR_NOT_FRESH = "profile.security.devices.err.not_fresh"
        const val ERR_DEVICE_NOT_FOUND = "profile.security.devices.err.not_found"
        const val ERR_CONSENT_MISMATCH = "profile.security.consents.err.mismatch"
        const val ERR_SESSION_EXPIRED = "profile.security.err.session_expired"
        const val ERR_NETWORK = "profile.security.err.network"
        const val ERR_TOO_FREQUENT = "profile.security.err.too_frequent"
        const val ERR_GENERIC = "profile.security.err.generic"

        internal fun validatePasswordInput(current: String, next: String, confirm: String): String? = when {
            current.isEmpty() -> ERR_CURRENT_REQUIRED
            next.length < MIN_PASSWORD_LENGTH || next.length > MAX_PASSWORD_LENGTH -> ERR_WEAK_PASSWORD
            next != confirm -> ERR_PASSWORD_MISMATCH
            else -> null
        }

        internal fun passwordErrorKey(failure: AuthException): String = when {
            failure.error == AuthError.WrongCurrentPassword ||
                failure.error == AuthError.InvalidCredentials -> ERR_WRONG_CURRENT
            failure.error == AuthError.WeakPassword ||
                failure.code == CODE_VALIDATION_FAILED -> ERR_WEAK_PASSWORD
            else -> commonErrorKey(failure.error)
        }

        internal fun sessionsErrorKey(failure: AuthException): String = when {
            failure.code == CODE_FORBIDDEN -> ERR_NOT_FRESH
            else -> commonErrorKey(failure.error)
        }

        internal fun commonErrorKey(error: AuthError): String = when (error) {
            AuthError.Unauthenticated -> ERR_SESSION_EXPIRED
            AuthError.Network -> ERR_NETWORK
            AuthError.TooFrequent -> ERR_TOO_FREQUENT
            else -> ERR_GENERIC
        }
    }
}
