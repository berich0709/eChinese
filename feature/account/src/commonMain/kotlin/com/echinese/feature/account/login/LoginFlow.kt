package com.echinese.feature.account.login

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.AuthInput
import com.echinese.core.model.ext.AuthKind
import com.echinese.core.model.ext.AuthProvider
import com.echinese.core.model.ext.AuthResult
import com.echinese.core.model.ext.AuthStep
import com.echinese.feature.account.login.providers.EmailProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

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
    val mode: LoginMode = LoginMode.SignIn,
    val email: String = "",
    val password: String = "",
    val name: String = "",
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

/** reason → 标题文案键：save_progress / class / purchase 各自一句，其余用通用标题。 */
fun loginTitleKey(reason: String): String = when (reason) {
    "save_progress" -> "account.login.title.save_progress"
    "class" -> "account.login.title.class"
    "purchase" -> "account.login.title.purchase"
    else -> "account.login.title.default"
}

/**
 * 登录页的纯 Kotlin 状态机（不依赖 Compose）。
 *
 * 单向数据流：界面把输入和点击事件送进来，状态通过 [state] 暴露；网络调用只在 Provider 里发生。
 * 登录 / 注册成功后先写 [AccountRepository.signIn]，再置 [LoginUiState.done]；导航（nav.back）由 [LoginEntry] 负责。
 * 「忘记密码」只在登录模式显示：调用当前邮箱 Provider 的 requestPasswordReset，成功时置 [LoginUiState.noticeKey]。
 */
class LoginFlow(
    reason: String,
    private val account: AccountRepository,
    providers: List<AuthProvider>,
) {
    /** 本设备可用的登录方式：enabled=false（没配 Google client id、平台不支持）的不进入列表。 */
    val providers: List<AuthProvider> = providers.filter { it.enabled }

    /** 登录页的主表单：邮箱 Provider；没有时页面只显示其他登录方式。 */
    val emailProvider: EmailProvider? =
        this.providers.firstOrNull { it.type == EmailProvider.TYPE } as? EmailProvider

    private val _state = MutableStateFlow(LoginUiState(reason = reason))
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun onEmailChange(value: String) {
        _state.update { it.copy(email = value.trimStart().take(MAX_EMAIL_INPUT), errorKey = null, noticeKey = null) }
    }

    fun onPasswordChange(value: String) {
        _state.update { it.copy(password = value.take(EmailProvider.MAX_PASSWORD_LENGTH), errorKey = null) }
    }

    fun onNameChange(value: String) {
        _state.update { it.copy(name = value.take(MAX_NAME_INPUT), errorKey = null) }
    }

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
        const val RESET_ACTION: String = "reset"
        const val NOTICE_RESET_SENT: String = "account.reset.sent"

        private const val MAX_EMAIL_INPUT = 254
        private const val MAX_NAME_INPUT = 40
        private const val ERROR_GENERIC = "account.error.generic"
    }
}
