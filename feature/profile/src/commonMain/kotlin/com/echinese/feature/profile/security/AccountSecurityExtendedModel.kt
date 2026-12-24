package com.echinese.feature.profile.security

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import com.echinese.core.platform.api.NoopShare
import com.echinese.core.platform.api.ShareService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject

/**
 * 账号安全中心扩展纯 Kotlin 状态机（不依赖 Compose，方便单测直接验证 REQ-017 / 018 / 025 全部流转与错误映射）。
 */
internal class AccountSecurityExtendedModel(
    private val account: AccountRepository,
    private val authApi: AuthApi,
    private val share: ShareService = NoopShare,
) {
    private val _state = MutableStateFlow(AccountSecurityExtendedUiState())
    val state: StateFlow<AccountSecurityExtendedUiState> = _state.asStateFlow()

    suspend fun loadAll() = coroutineScope {
        launch { loadAccountMe() }
        launch { loadCapabilities() }
    }

    suspend fun loadAccountMe() {
        val session = activeSession()
        if (session == null) {
            _state.update { it.copy(meLoading = false, meErrorKey = AccountSecurityModel.ERR_SESSION_EXPIRED) }
            return
        }
        _state.update { it.copy(meLoading = true, meErrorKey = null) }
        try {
            val me = authApi.fetchMe(session)
            val merged = session.copy(
                displayName = me.displayName.ifBlank { session.displayName },
                email = me.email ?: session.email,
                avatarUrl = me.avatarUrl,
                emailVerified = me.emailVerified,
                phoneNumber = me.phoneNumber,
                hasPassword = me.hasPassword,
                linkedProviders = me.linkedProviders,
                expiresAtMs = me.sessionExpiresAtMs ?: session.expiresAtMs,
            )
            if (merged != session) account.updateSession(merged)
            _state.update { it.copy(meLoading = false, accountMe = me, meErrorKey = null) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            _state.update {
                it.copy(meLoading = false, meErrorKey = AccountSecurityModel.commonErrorKey(failure.error))
            }
        } catch (_: Exception) {
            _state.update { it.copy(meLoading = false, meErrorKey = AccountSecurityModel.ERR_GENERIC) }
        }
    }

    suspend fun loadCapabilities() {
        val session = activeSession()
        if (session == null) {
            _state.update { it.copy(capabilitiesLoading = false, capabilitiesErrorKey = AccountSecurityModel.ERR_SESSION_EXPIRED) }
            return
        }
        _state.update { it.copy(capabilitiesLoading = true, capabilitiesErrorKey = null) }
        try {
            val caps = authApi.capabilities(session)
            _state.update { it.copy(capabilitiesLoading = false, capabilities = caps, capabilitiesErrorKey = null) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            _state.update {
                it.copy(capabilitiesLoading = false, capabilitiesErrorKey = AccountSecurityModel.commonErrorKey(failure.error))
            }
        } catch (_: Exception) {
            _state.update { it.copy(capabilitiesLoading = false, capabilitiesErrorKey = AccountSecurityModel.ERR_GENERIC) }
        }
    }

    fun toggleVerifyForm() {
        _state.update {
            it.copy(verifyFormOpen = !it.verifyFormOpen, verifyToken = "", bindingErrorKey = null)
        }
    }

    fun onVerifyTokenChange(value: String) {
        _state.update { it.copy(verifyToken = value.trim().take(MAX_TOKEN_LEN), bindingErrorKey = null) }
    }

    fun toggleEmailForm() {
        _state.update {
            it.copy(
                emailFormOpen = !it.emailFormOpen,
                newEmail = "",
                bindPassword = "",
                bindingErrorKey = null,
            )
        }
    }

    fun onNewEmailChange(value: String) {
        _state.update { it.copy(newEmail = value.trimStart().take(MAX_EMAIL_LEN), bindingErrorKey = null) }
    }

    fun onBindPasswordChange(value: String) {
        _state.update { it.copy(bindPassword = value.take(AccountSecurityModel.MAX_PASSWORD_LENGTH), bindingErrorKey = null) }
    }

    fun setUnbindConfirm(open: Boolean) {
        _state.update { it.copy(unbindConfirmOpen = open, bindingErrorKey = null) }
    }

    fun requestUnlinkSocial(provider: String?) {
        _state.update { it.copy(unlinkProviderConfirm = provider?.trim()?.lowercase()?.takeIf { p -> p.isNotEmpty() }, bindingErrorKey = null) }
    }

    fun dismissToast() {
        _state.update { it.copy(toastKey = null) }
    }

    suspend fun resendVerificationEmail(): Boolean {
        val email = _state.value.accountMe?.email ?: activeSession()?.email
        if (_state.value.resendBusy || email.isNullOrBlank()) return false
        _state.update { it.copy(resendBusy = true, bindingErrorKey = null) }
        return try {
            authApi.sendVerificationEmail(email)
            _state.update { it.copy(resendBusy = false, toastKey = TOAST_VERIFY_SENT) }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            _state.update { it.copy(resendBusy = false, bindingErrorKey = bindingErrorKey(failure)) }
            false
        } catch (_: Exception) {
            _state.update { it.copy(resendBusy = false, bindingErrorKey = AccountSecurityModel.ERR_GENERIC) }
            false
        }
    }

    suspend fun submitVerifyEmail(): Boolean {
        val token = _state.value.verifyToken.trim()
        if (_state.value.verifyBusy) return false
        if (token.isEmpty()) {
            _state.update { it.copy(bindingErrorKey = ERR_TOKEN_REQUIRED) }
            return false
        }
        _state.update { it.copy(verifyBusy = true, bindingErrorKey = null) }
        return try {
            authApi.verifyEmail(token)
            _state.update {
                it.copy(verifyBusy = false, verifyFormOpen = false, verifyToken = "", toastKey = TOAST_VERIFY_DONE)
            }
            loadAccountMe()
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            _state.update { it.copy(verifyBusy = false, bindingErrorKey = bindingErrorKey(failure)) }
            false
        } catch (_: Exception) {
            _state.update { it.copy(verifyBusy = false, bindingErrorKey = AccountSecurityModel.ERR_GENERIC) }
            false
        }
    }

    /** 已有真实邮箱时调换绑 `/v1/me/email-change`；手机占位邮箱账号调绑定设密 `/v1/me/email-binding`。 */
    suspend fun submitEmailAction(): Boolean {
        val cur = _state.value
        if (cur.emailBusy) return false
        val session = activeSession()
        if (session == null) {
            _state.update { it.copy(bindingErrorKey = AccountSecurityModel.ERR_SESSION_EXPIRED) }
            return false
        }
        val nextEmail = cur.newEmail.trim()
        if (!EMAIL_REGEX.matches(nextEmail)) {
            _state.update { it.copy(bindingErrorKey = ERR_EMAIL_INVALID) }
            return false
        }
        val hasRealEmail = !(cur.accountMe?.email ?: session.email).isNullOrBlank()
        if (!hasRealEmail && (cur.bindPassword.length < AccountSecurityModel.MIN_PASSWORD_LENGTH ||
                cur.bindPassword.length > AccountSecurityModel.MAX_PASSWORD_LENGTH)
        ) {
            _state.update { it.copy(bindingErrorKey = ERR_PASSWORD_WEAK) }
            return false
        }
        _state.update { it.copy(emailBusy = true, bindingErrorKey = null) }
        return try {
            if (hasRealEmail) {
                authApi.requestEmailChange(session, nextEmail)
            } else {
                authApi.bindEmail(session, nextEmail, cur.bindPassword)
            }
            _state.update {
                it.copy(
                    emailBusy = false,
                    emailFormOpen = false,
                    newEmail = "",
                    bindPassword = "",
                    toastKey = if (hasRealEmail) TOAST_EMAIL_CHANGE_SENT else TOAST_EMAIL_BIND_SENT,
                )
            }
            if (!hasRealEmail) loadAccountMe()
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            _state.update { it.copy(emailBusy = false, bindingErrorKey = bindingErrorKey(failure)) }
            false
        } catch (_: Exception) {
            _state.update { it.copy(emailBusy = false, bindingErrorKey = AccountSecurityModel.ERR_GENERIC) }
            false
        }
    }

    suspend fun confirmUnbindPhone(): Boolean {
        if (_state.value.unbindBusy) return false
        val session = activeSession()
        if (session == null) {
            _state.update { it.copy(bindingErrorKey = AccountSecurityModel.ERR_SESSION_EXPIRED) }
            return false
        }
        _state.update { it.copy(unbindBusy = true, bindingErrorKey = null) }
        return try {
            authApi.unbindPhoneNumber(session)
            _state.update {
                it.copy(unbindBusy = false, unbindConfirmOpen = false, toastKey = TOAST_UNBIND_DONE)
            }
            loadAccountMe()
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            _state.update {
                it.copy(unbindBusy = false, unbindConfirmOpen = false, bindingErrorKey = bindingErrorKey(failure))
            }
            false
        } catch (_: Exception) {
            _state.update {
                it.copy(unbindBusy = false, unbindConfirmOpen = false, bindingErrorKey = AccountSecurityModel.ERR_GENERIC)
            }
            false
        }
    }

    /** 解绑指定第三方登录方式（DELETE /v1/me/social-accounts/{provider}，REQ-025）。 */
    suspend fun confirmUnlinkSocial(provider: String): Boolean {
        val clean = provider.trim().lowercase()
        if (clean.isEmpty() || _state.value.unlinkProviderBusy != null) return false
        val session = activeSession()
        if (session == null) {
            _state.update { it.copy(bindingErrorKey = AccountSecurityModel.ERR_SESSION_EXPIRED) }
            return false
        }
        _state.update { it.copy(unlinkProviderBusy = clean, bindingErrorKey = null) }
        return try {
            authApi.unlinkSocialAccount(session, clean)
            _state.update {
                it.copy(
                    unlinkProviderBusy = null,
                    unlinkProviderConfirm = null,
                    toastKey = TOAST_SOCIAL_UNLINK_DONE,
                )
            }
            loadAccountMe()
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            _state.update {
                it.copy(
                    unlinkProviderBusy = null,
                    unlinkProviderConfirm = null,
                    bindingErrorKey = bindingErrorKey(failure),
                )
            }
            false
        } catch (_: Exception) {
            _state.update {
                it.copy(
                    unlinkProviderBusy = null,
                    unlinkProviderConfirm = null,
                    bindingErrorKey = AccountSecurityModel.ERR_GENERIC,
                )
            }
            false
        }
    }

    /** 导出个人数据 JSON 并调用系统分享（REQ-018）。 */
    suspend fun exportPersonalData(): Boolean {
        if (_state.value.exporting) return false
        val session = activeSession()
        if (session == null) {
            _state.update { it.copy(toastKey = AccountSecurityModel.ERR_SESSION_EXPIRED) }
            return false
        }
        _state.update { it.copy(exporting = true) }
        return try {
            val rawJson = authApi.exportMyData(session)
            val moduleCount = countExportModules(rawJson)
            val byteCount = rawJson.encodeToByteArray().size
            val shared = share.shareText(rawJson)
            _state.update {
                it.copy(
                    exporting = false,
                    exportedJson = rawJson,
                    exportedModuleCount = moduleCount,
                    exportedBytes = byteCount,
                    toastKey = if (shared) TOAST_EXPORT_SHARED else TOAST_EXPORT_UNAVAILABLE,
                )
            }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            _state.update {
                it.copy(exporting = false, toastKey = AccountSecurityModel.commonErrorKey(failure.error))
            }
            false
        } catch (_: Exception) {
            _state.update { it.copy(exporting = false, toastKey = AccountSecurityModel.ERR_GENERIC) }
            false
        }
    }

    fun shareExportedData(): Boolean {
        val raw = _state.value.exportedJson ?: return false
        val shared = share.shareText(raw)
        _state.update { it.copy(toastKey = if (shared) TOAST_EXPORT_SHARED else TOAST_EXPORT_UNAVAILABLE) }
        return shared
    }

    private fun activeSession(): Session? = account.session.value?.takeIf { !it.guest }

    companion object {
        const val TOAST_VERIFY_SENT = "profile.sec.binding.resend_sent"
        const val TOAST_VERIFY_DONE = "profile.sec.binding.verify_done"
        const val TOAST_EMAIL_CHANGE_SENT = "profile.sec.binding.change_email_sent"
        const val TOAST_EMAIL_BIND_SENT = "profile.sec.binding.bind_email_sent"
        const val TOAST_UNBIND_DONE = "profile.sec.binding.unbind_done"
        const val TOAST_SOCIAL_UNLINK_DONE = "profile.sec.binding.social_unlink_done"
        const val TOAST_EXPORT_SHARED = "profile.sec.export.shared"
        const val TOAST_EXPORT_UNAVAILABLE = "profile.sec.export.share_unavailable"

        const val ERR_EMAIL_INVALID = "profile.sec.binding.err.email_invalid"
        const val ERR_EMAIL_UNCHANGED = "profile.sec.binding.err.email_unchanged"
        const val ERR_EMAIL_ALREADY_BOUND = "profile.sec.binding.err.email_already_bound"
        const val ERR_PASSWORD_WEAK = "profile.sec.binding.err.password_weak"
        const val ERR_TOKEN_REQUIRED = "profile.sec.binding.err.token_required"
        const val ERR_TOKEN_INVALID = "profile.sec.binding.err.token_invalid"
        const val ERR_TOKEN_EXPIRED = "profile.sec.binding.err.token_expired"
        const val ERR_LAST_LOGIN_METHOD = "profile.sec.binding.err.last_login_method"

        private const val MAX_EMAIL_LEN = 254
        private const val MAX_TOKEN_LEN = 512
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

        internal fun bindingErrorKey(failure: AuthException): String = when (failure.code) {
            "email_unchanged" -> ERR_EMAIL_UNCHANGED
            "email_already_bound" -> ERR_EMAIL_ALREADY_BOUND
            "last_login_method" -> ERR_LAST_LOGIN_METHOD
            "TOKEN_EXPIRED" -> ERR_TOKEN_EXPIRED
            "INVALID_TOKEN", "USER_NOT_FOUND", "INVALID_USER" -> ERR_TOKEN_INVALID
            else -> when (failure.error) {
                AuthError.InvalidEmail -> ERR_EMAIL_INVALID
                AuthError.WeakPassword -> ERR_PASSWORD_WEAK
                else -> AccountSecurityModel.commonErrorKey(failure.error)
            }
        }

        internal fun countExportModules(rawJson: String): Int {
            val root = runCatching { EJson.parseToJsonElement(rawJson) }.getOrNull() as? JsonObject ?: return 0
            val modules = root["modules"] as? JsonObject ?: return 0
            return modules.size
        }
    }
}
