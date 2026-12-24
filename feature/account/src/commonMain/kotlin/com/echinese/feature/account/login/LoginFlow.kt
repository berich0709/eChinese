package com.echinese.feature.account.login

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.LoginOptions
import com.echinese.core.data.api.PendingAccountDeletion
import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.AuthInput
import com.echinese.core.model.ext.AuthKind
import com.echinese.core.model.ext.AuthProvider
import com.echinese.core.model.ext.AuthResult
import com.echinese.core.model.ext.AuthStep
import com.echinese.feature.account.login.providers.EmailProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 登录页主输入渠道：默认邮箱，服务端开放手机号登录时可切到手机号验证码（REQ-005）。 */
enum class LoginChannel { Email, Phone }

/** 邮箱表单的两种模式：登录 / 注册（注册多一个昵称字段）。 */
enum class LoginMode(
    val labelKey: String,
    val titleKey: String,
    val hintKey: String,
    val submitKey: String,
) {
    SignIn(
        labelKey = "account.email.mode.signin",
        titleKey = "account.form.signin_title",
        hintKey = "account.form.signin_hint",
        submitKey = "account.form.submit_signin",
    ),
    SignUp(
        labelKey = "account.email.mode.signup",
        titleKey = "account.form.signup_title",
        hintKey = "account.form.signup_hint",
        submitKey = "account.form.submit_signup",
    ),
}

/**
 * 登录页的不可变状态。只有表单字段和三种反馈：加载、错误、成功提示（重置邮件已发送）。
 * 界面不感知 [AuthProvider] 的错误枚举，[errorKey] / [noticeKey] 已经是 AccountStrings 的键。
 */
data class LoginUiState(
    val reason: String = "save_progress",
    val channel: LoginChannel = LoginChannel.Email,
    val loginOptions: LoginOptions = LoginOptions(),
    val mode: LoginMode = LoginMode.SignIn,
    val email: String = "",
    val password: String = "",
    val name: String = "",
    val countryCode: String = LoginFlow.DEFAULT_COUNTRY_CODE,
    val phoneLocal: String = "",
    val otpCode: String = "",
    val otpSentTo: String? = null,
    val resendSeconds: Int = 0,
    val otpSendSeq: Int = 0,
    val busyAction: String? = null,
    val errorKey: String? = null,
    val noticeKey: String? = null,
    val done: Boolean = false,
) {
    val busy: Boolean get() = busyAction != null

    /** 标题按 Route.LoginRoute.reason 取；未知 reason 回退到通用标题。 */
    val titleKey: String get() = loginTitleKey(reason)

    val subtitleKey: String get() = "account.login.subtitle"
}

fun loginTitleKey(reason: String): String = when (reason) {
    "save_progress" -> "account.login.title.save_progress"
    "class" -> "account.login.title.class"
    "purchase" -> "account.login.title.purchase"
    "exam" -> "account.login.title.exam"
    LoginFlow.REASON_REGISTER_FIRST -> "account.login.title.register_first"
    else -> "account.login.title.default"
}

/** 登录页纯 Kotlin 状态机：登录/注册成功后先写 [AccountRepository.signIn]，再置 [LoginUiState.done]。 */
class LoginFlow(
    reason: String,
    private val account: AccountRepository,
    providers: List<AuthProvider>,
    private val authApi: AuthApi? = null,
    private val onDeletionPending: (PendingAccountDeletion) -> Unit = {},
) {
    val providers: List<AuthProvider> = providers.filter { it.enabled }
    val emailProvider: EmailProvider? =
        this.providers.firstOrNull { it.type == EmailProvider.TYPE } as? EmailProvider

    private val _state = MutableStateFlow(
        LoginUiState(
            reason = reason,
            mode = if (reason == REASON_REGISTER_FIRST) LoginMode.SignUp else LoginMode.SignIn,
            loginOptions = cachedLoginOptions ?: LoginOptions(),
        ),
    )
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    /** 进入登录页异步拉取服务端开放的登录方式；失败按上次缓存或全 false 降级，不阻断邮箱登录（REQ-005）。 */
    suspend fun loadLoginOptions(): LoginOptions {
        val api = authApi ?: return _state.value.loginOptions
        val fetched = try {
            api.loginOptions()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        val effective = fetched ?: cachedLoginOptions ?: LoginOptions()
        if (fetched != null) cachedLoginOptions = fetched
        _state.update { current ->
            val nextChannel = if (!effective.phone && current.channel == LoginChannel.Phone) {
                LoginChannel.Email
            } else {
                current.channel
            }
            current.copy(loginOptions = effective, channel = nextChannel)
        }
        return effective
    }

    fun setChannel(channel: LoginChannel) {
        if (channel == LoginChannel.Phone && !_state.value.loginOptions.phone) return
        _state.update {
            if (it.channel == channel) it.copy(errorKey = null, noticeKey = null)
            else it.copy(channel = channel, errorKey = null, noticeKey = null)
        }
    }

    fun onCountryCodeChange(value: String) {
        val digits = value.filter { it.isDigit() }.take(MAX_COUNTRY_CODE_DIGITS)
        val formatted = if (digits.isEmpty()) "+" else "+$digits"
        _state.update { it.copy(countryCode = formatted, errorKey = null, noticeKey = null) }
    }

    fun onPhoneLocalChange(value: String) {
        val filtered = value.filter { it.isDigit() || it == ' ' || it == '-' }.take(MAX_PHONE_LOCAL_INPUT)
        _state.update { it.copy(phoneLocal = filtered, errorKey = null) }
    }

    fun onOtpCodeChange(value: String) {
        val filtered = value.filter { it.isDigit() }.take(OTP_LENGTH)
        _state.update { it.copy(otpCode = filtered, errorKey = null) }
    }

    /** 发送手机号验证码：校验 E.164 → 调用后端 → 成功后进入 60s 重发倒计时（REQ-005）。 */
    suspend fun sendPhoneOtp(): Boolean {
        val current = _state.value
        if (current.busy || current.resendSeconds > 0) return false
        val api = authApi ?: return false.also { fail(ERROR_GENERIC) }
        val e164 = normalizeE164(current.countryCode, current.phoneLocal)
        if (e164 == null) {
            fail(ERROR_PHONE_INVALID)
            return false
        }
        _state.value = current.copy(busyAction = PHONE_SEND_ACTION, errorKey = null, noticeKey = null)
        return try {
            api.sendPhoneOtp(e164)
            _state.update {
                it.copy(
                    busyAction = null,
                    otpSentTo = e164,
                    otpCode = "",
                    resendSeconds = RESEND_COOLDOWN_SEC,
                    otpSendSeq = it.otpSendSeq + 1,
                    errorKey = null,
                    noticeKey = NOTICE_OTP_SENT,
                )
            }
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            fail(phoneAuthErrorKey(failure))
            false
        } catch (_: Exception) {
            fail(ERROR_GENERIC)
            false
        }
    }

    /** 校验 6 位验证码并登录；成功后保存 Session 并返回 true（REQ-005）。 */
    suspend fun verifyPhoneOtp(): Boolean {
        val current = _state.value
        if (current.busy) return false
        val api = authApi ?: return false.also { fail(ERROR_GENERIC) }
        val e164 = current.otpSentTo ?: normalizeE164(current.countryCode, current.phoneLocal)
        if (e164 == null) {
            fail(ERROR_PHONE_INVALID)
            return false
        }
        if (current.otpCode.length != OTP_LENGTH) {
            fail(ERROR_OTP_FORMAT)
            return false
        }
        _state.value = current.copy(busyAction = PHONE_VERIFY_ACTION, errorKey = null, noticeKey = null)
        return try {
            val session = api.verifyPhoneOtp(e164, current.otpCode)
            signIn(session)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            failure.pendingDeletion?.let(onDeletionPending)
            fail(phoneAuthErrorKey(failure))
            false
        } catch (_: Exception) {
            fail(ERROR_GENERIC)
            false
        }
    }

    /** 重发验证码 60s 倒计时；由 LoginEntry 在 otpSendSeq 递增后启动。 */
    suspend fun runResendCountdown() {
        while (_state.value.resendSeconds > 0) {
            delay(1_000L)
            _state.update { it.copy(resendSeconds = (it.resendSeconds - 1).coerceAtLeast(0)) }
        }
    }

    fun onEmailChange(value: String) =
        _state.update { it.copy(email = value.trimStart().take(MAX_EMAIL_INPUT), errorKey = null, noticeKey = null) }

    fun onPasswordChange(value: String) =
        _state.update { it.copy(password = value.take(EmailProvider.MAX_PASSWORD_LENGTH), errorKey = null) }

    fun onNameChange(value: String) =
        _state.update { it.copy(name = value.take(MAX_NAME_INPUT), errorKey = null) }

    /** 登录 / 注册切换：清掉上一种模式的密码与反馈，避免把登录密码带到注册表单。 */
    fun setMode(mode: LoginMode) {
        _state.update {
            when (mode) {
                it.mode -> it.copy(errorKey = null, noticeKey = null)
                else -> it.copy(
                    mode = mode,
                    password = "",
                    errorKey = null,
                    noticeKey = null,
                    done = false,
                )
            }
        }
    }

    /** 提交登录 / 注册。返回 true 表示会话已写入，界面可以关闭登录页。 */
    suspend fun submit(): Boolean {
        val current = _state.value
        val provider = emailProvider ?: return false.also { fail(ERROR_GENERIC) }
        if (current.busy) return false
        val input = AuthInput(
            buildMap {
                put(EmailProvider.FIELD_MODE, if (current.mode == LoginMode.SignUp) EmailProvider.MODE_SIGN_UP else EmailProvider.MODE_SIGN_IN)
                put(EmailProvider.FIELD_EMAIL, current.email)
                put(EmailProvider.FIELD_PASSWORD, current.password)
                if (current.mode == LoginMode.SignUp) put(EmailProvider.FIELD_NAME, current.name)
            },
        )
        _state.value = current.copy(busyAction = provider.type, errorKey = null, noticeKey = null)
        val step = runProvider { provider.start(input) }
        val result = when (step) {
            is AuthStep.Failed -> {
                fail(step.messageKey)
                return false
            }

            is AuthStep.NeedInput -> runProvider { provider.complete(input) }
            null -> null
        }
        return applyResult(result)
    }

    /** 忘记密码：成功时显示「重置邮件已发送」，失败时显示对应错误。 */
    suspend fun requestPasswordReset(): Boolean {
        val current = _state.value
        if (current.busy) return false
        val provider = emailProvider
        if (provider == null) {
            fail(ERROR_GENERIC)
            return false
        }
        if (current.mode != LoginMode.SignIn) {
            setMode(LoginMode.SignIn)
        }
        _state.update { it.copy(busyAction = RESET_ACTION, errorKey = null, noticeKey = null) }
        val errorKey = runProvider { provider.requestPasswordReset(current.email) }
        _state.update {
            it.copy(
                busyAction = null,
                errorKey = errorKey,
                noticeKey = if (errorKey == null) NOTICE_RESET_SENT else null,
            )
        }
        return errorKey == null
    }

    /**
     * 外部登录（Google）：没有表单，先 start 打开平台流程；需要继续时再 complete。
     * 本卡注册表里只有 GoogleProvider 一个 External Provider，没配 client id 时它自己不可见。
     */
    suspend fun externalSignIn(provider: AuthProvider): Boolean {
        val current = _state.value
        if (current.busy || provider.kind != AuthKind.External) return false
        _state.value = current.copy(busyAction = provider.type, errorKey = null, noticeKey = null)
        val step = runProvider { provider.start(AuthInput()) }
        when (step) {
            is AuthStep.Failed -> {
                fail(step.messageKey)
                return false
            }

            null -> {
                fail(ERROR_GENERIC)
                return false
            }

            is AuthStep.NeedInput -> Unit
        }
        return applyResult(runProvider { provider.complete(AuthInput()) })
    }

    private suspend fun applyResult(result: AuthResult?): Boolean = when (result) {
        is AuthResult.Success -> signIn(result.session)
        is AuthResult.Failed -> {
            fail(result.messageKey)
            false
        }

        is AuthResult.NeedsAction -> {
            fail(ERROR_GENERIC)
            false
        }

        null -> {
            fail(ERROR_GENERIC)
            false
        }
    }

    private suspend fun signIn(session: Session): Boolean = try {
        account.signIn(session)
        _state.update { it.copy(busyAction = null, errorKey = null, noticeKey = null, done = true) }
        true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        fail(ERROR_GENERIC)
        false
    }

    private fun fail(key: String) {
        _state.update { it.copy(busyAction = null, errorKey = key, noticeKey = null) }
    }

    /** Provider 是外部实现，任何异常都降级为通用错误，不让页面崩溃。 */
    private suspend fun <T> runProvider(block: suspend () -> T): T? = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    companion object {
        const val REASON_REGISTER_FIRST: String = "register_first"
        const val RESET_ACTION: String = "reset"
        const val PHONE_SEND_ACTION: String = "phone_send"
        const val PHONE_VERIFY_ACTION: String = "phone_verify"
        const val NOTICE_RESET_SENT: String = "account.reset.sent"
        const val NOTICE_OTP_SENT: String = "account.phone.otp_sent"
        const val OTP_LENGTH: Int = 6
        const val RESEND_COOLDOWN_SEC: Int = 60
        const val DEFAULT_COUNTRY_CODE: String = "+62"

        /** 上一次成功拉取到的登录方式缓存（离线再次打开登录页时兜底，REQ-005）。 */
        private var cachedLoginOptions: LoginOptions? = null

        internal fun clearOptionsCacheForTest() {
            cachedLoginOptions = null
        }

        private const val MAX_EMAIL_INPUT = 254
        private const val MAX_NAME_INPUT = 40
        private const val MAX_COUNTRY_CODE_DIGITS = 4
        private const val MAX_PHONE_LOCAL_INPUT = 15
        private const val ERROR_GENERIC = "account.error.generic"
        private const val ERROR_PHONE_INVALID = "account.error.phone_invalid"
        private const val ERROR_OTP_FORMAT = "account.error.otp_format"
    }
}
