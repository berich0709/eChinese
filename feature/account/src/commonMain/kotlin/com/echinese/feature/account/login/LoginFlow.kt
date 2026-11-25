package com.echinese.feature.account.login

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.AuthInput
import com.echinese.core.model.ext.AuthKind
import com.echinese.core.model.ext.AuthProvider
import com.echinese.core.model.ext.AuthResult
import com.echinese.core.model.ext.AuthStep
import com.echinese.feature.account.login.providers.normalizeIndonesianPhone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 登录页当前显示的步骤：手机号 / 验证码 / 邮箱或机构账号表单。 */
enum class LoginStage { Phone, Code, Password }

/** 密码表单的两种字段组合；表单标题和占位文案都从 AccountStrings 取。 */
enum class LoginForm(val titleKey: String, val identifierPlaceholderKey: String) {
    Email("account.form.email_title", "account.form.email_placeholder"),
    Org("account.form.org_title", "account.form.org_placeholder"),
}

/**
 * 登录页的不可变状态。界面只渲染它；[busyAction] 记录正在进行的动作（Provider type / verify / resend），
 * 让对应按钮显示加载文案并禁用，其余按钮保持可见但不响应。
 */
data class LoginUiState(
    val reason: String = "save_progress",
    val stage: LoginStage = LoginStage.Phone,
    val form: LoginForm? = null,
    val phone: String = "",
    val code: String = "",
    val identifier: String = "",
    val password: String = "",
    val activeProviderType: String? = null,
    val codeSentTo: String? = null,
    val codeHintKey: String? = null,
    val codeGeneration: Int = 0,
    val resendSec: Int = 0,
    val busyAction: String? = null,
    val errorKey: String? = null,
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
 * 单向数据流：界面把输入和点击事件送进来，状态通过 [state] 暴露；Provider 的挂起调用只在这里发生。
 * 登录成功时先写 [AccountRepository.signIn]，再置 [LoginUiState.done]；导航（nav.back）由 [LoginEntry] 负责。
 *
 * 验证码倒计时用协程 delay 驱动：界面在进入验证码步骤后启动 [runResendCountdown]，
 * 每次重新发送把 [LoginUiState.codeGeneration] + 1，界面据此重启倒计时。
 */
class LoginFlow(
    reason: String,
    private val account: AccountRepository,
    providers: List<AuthProvider>,
) {
    /**
     * 本设备可用的登录方式：enabled=false（没配 Google client id、平台不支持）的直接不进入列表，
     * 页面不显示，[activeProvider] 也查不到。
     */
    val providers: List<AuthProvider> = providers.filter { it.enabled }

    private val _state = MutableStateFlow(LoginUiState(reason = reason))
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    val activeProvider: AuthProvider?
        get() = _state.value.activeProviderType?.let { type -> providers.firstOrNull { it.type == type } }

    fun onPhoneChange(value: String) {
        _state.update {
            it.copy(
                phone = value.filter { ch -> ch.isDigit() || ch == ' ' || ch == '-' }.take(MAX_PHONE_INPUT),
                errorKey = null,
            )
        }
    }

    fun onCodeChange(value: String) {
        _state.update {
            it.copy(code = value.filter { ch -> ch.isDigit() }.take(CODE_LENGTH), errorKey = null)
        }
    }

    fun onIdentifierChange(value: String) {
        _state.update { it.copy(identifier = value, errorKey = null) }
    }

    fun onPasswordChange(value: String) {
        _state.update { it.copy(password = value, errorKey = null) }
    }

    /** 手机号步骤点 WhatsApp / 短信：校验并发送验证码，成功后切到验证码输入。 */
    suspend fun sendCode(provider: AuthProvider): Boolean {
        val current = _state.value
        if (current.busy || provider.kind != AuthKind.Otp) return false
        _state.value = current.copy(busyAction = provider.type, errorKey = null)
        val step = runProvider { provider.start(AuthInput(mapOf(FIELD_PHONE to current.phone))) }
        return when (step) {
            is AuthStep.NeedInput -> {
                val normalized = normalizeIndonesianPhone(current.phone)
                _state.update {
                    it.copy(
                        stage = LoginStage.Code,
                        form = null,
                        activeProviderType = provider.type,
                        code = "",
                        codeHintKey = step.hintKey,
                        codeSentTo = "+62 $normalized",
                        codeGeneration = it.codeGeneration + 1,
                        resendSec = RESEND_SECONDS,
                        busyAction = null,
                        errorKey = null,
                    )
                }
                true
            }

            is AuthStep.Failed -> {
                fail(step.messageKey)
                false
            }

            null -> {
                fail(ERROR_GENERIC)
                false
            }
        }
    }

    /** 验证码步骤点「验证」：6 位且 Mock 验证码正确时写入会话。 */
    suspend fun verifyCode(): Boolean {
        val current = _state.value
        val provider = activeProvider ?: return false
        if (current.busy) return false
        if (!isCompleteCode(current.code)) {
            _state.update { it.copy(errorKey = ERROR_CODE) }
            return false
        }
        _state.value = current.copy(busyAction = VERIFY_ACTION, errorKey = null)
        val result = runProvider {
            provider.complete(AuthInput(mapOf(FIELD_PHONE to current.phone, FIELD_CODE to current.code)))
        }
        return applyResult(result)
    }

    /** 倒计时结束后点「重新发送」；倒计时中返回 false，不发第二次验证码。 */
    suspend fun resend(): Boolean {
        val current = _state.value
        val provider = activeProvider ?: return false
        if (current.busy || current.stage != LoginStage.Code || current.resendSec > 0) return false
        _state.value = current.copy(busyAction = RESEND_ACTION, errorKey = null)
        val step = runProvider { provider.start(AuthInput(mapOf(FIELD_PHONE to current.phone))) }
        return when (step) {
            is AuthStep.NeedInput -> {
                _state.update {
                    it.copy(
                        code = "",
                        codeHintKey = step.hintKey,
                        codeGeneration = it.codeGeneration + 1,
                        resendSec = RESEND_SECONDS,
                        busyAction = null,
                        errorKey = null,
                    )
                }
                true
            }

            is AuthStep.Failed -> {
                fail(step.messageKey)
                false
            }

            null -> {
                fail(ERROR_GENERIC)
                false
            }
        }
    }

    /** 点邮箱 / 机构账号：同页展开对应表单。 */
    fun openPassword(provider: AuthProvider) {
        val current = _state.value
        if (current.busy || provider.kind != AuthKind.Password) return
        val form = if (provider.type == ORG_ACCOUNT_TYPE) LoginForm.Org else LoginForm.Email
        _state.value = current.copy(
            stage = LoginStage.Password,
            form = form,
            activeProviderType = provider.type,
            identifier = "",
            password = "",
            code = "",
            codeSentTo = null,
            codeHintKey = null,
            resendSec = 0,
            busyAction = null,
            errorKey = null,
        )
    }

    /** 邮箱 / 机构账号表单提交：字段校验与会话签发都在 Provider 里。 */
    suspend fun submitPassword(): Boolean {
        val current = _state.value
        val provider = activeProvider ?: return false
        val form = current.form ?: return false
        if (current.busy) return false
        val fields = when (form) {
            LoginForm.Email -> mapOf(FIELD_EMAIL to current.identifier, FIELD_PASSWORD to current.password)
            LoginForm.Org -> mapOf(FIELD_ACCOUNT to current.identifier, FIELD_PASSWORD to current.password)
        }
        _state.value = current.copy(busyAction = provider.type, errorKey = null)
        val result = runProvider { provider.complete(AuthInput(fields)) }
        return applyResult(result)
    }

    /**
     * 外部登录（Google 等，由 A-04 注册）：没有表单，先 start 打开平台流程；需要继续时再 complete。
     * 本卡注册表里没有 External Provider，所以界面上不会出现该按钮。
     */
    suspend fun externalSignIn(provider: AuthProvider): Boolean {
        val current = _state.value
        if (current.busy || provider.kind != AuthKind.External) return false
        _state.value = current.copy(busyAction = provider.type, errorKey = null)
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

    /** 从验证码 / 表单返回手机号步骤；保留已输入手机号，清掉验证码与错误。 */
    fun backToOptions() {
        val current = _state.value
        if (current.busy) return
        _state.value = current.copy(
            stage = LoginStage.Phone,
            form = null,
            activeProviderType = null,
            identifier = "",
            password = "",
            code = "",
            codeSentTo = null,
            codeHintKey = null,
            resendSec = 0,
            errorKey = null,
            done = false,
        )
    }

    /**
     * 验证码倒计时：每次 [codeGeneration] 变化由界面重新启动。
     * 倒计时结束（resendSec = 0）后界面显示可点的「重新发送」。
     */
    suspend fun runResendCountdown(generation: Int) {
        if (!isCurrentCodeGeneration(generation)) return
        if (_state.value.resendSec != RESEND_SECONDS) {
            _state.update { if (it.codeGeneration == generation) it.copy(resendSec = RESEND_SECONDS) else it }
        }
        var remaining = RESEND_SECONDS
        while (remaining > 0) {
            delay(COUNTDOWN_TICK_MS)
            if (!isCurrentCodeGeneration(generation)) return
            remaining -= 1
            _state.update { if (it.codeGeneration == generation) it.copy(resendSec = remaining) else it }
        }
    }

    private fun isCurrentCodeGeneration(generation: Int): Boolean {
        val current = _state.value
        return current.stage == LoginStage.Code && current.codeGeneration == generation
    }

    private fun isCompleteCode(code: String): Boolean = code.length == CODE_LENGTH

    private suspend fun applyResult(result: AuthResult?): Boolean = when (result) {
        is AuthResult.Success -> signIn(result.session)
        is AuthResult.Failed -> {
            fail(result.messageKey)
            false
        }

        is AuthResult.NeedsAction -> {
            fail(ERROR_NEEDS_ACTION)
            false
        }

        null -> {
            fail(ERROR_GENERIC)
            false
        }
    }

    private suspend fun signIn(session: Session): Boolean = try {
        account.signIn(session)
        _state.update { it.copy(busyAction = null, errorKey = null, done = true) }
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        fail(ERROR_GENERIC)
        false
    }

    private fun fail(key: String) {
        _state.update { it.copy(busyAction = null, errorKey = key) }
    }

    /** Provider 是外部实现，任何异常都降级为通用错误，不让页面崩溃。 */
    private suspend fun <T> runProvider(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    companion object {
        const val RESEND_SECONDS: Int = 60
        const val CODE_LENGTH: Int = 6
        const val VERIFY_ACTION: String = "verify"
        const val RESEND_ACTION: String = "resend"

        private const val COUNTDOWN_TICK_MS = 1_000L
        private const val MAX_PHONE_INPUT = 18

        private const val FIELD_PHONE = "phone"
        private const val FIELD_CODE = "code"
        private const val FIELD_EMAIL = "email"
        private const val FIELD_ACCOUNT = "account"
        private const val FIELD_PASSWORD = "password"

        private const val ORG_ACCOUNT_TYPE = "org_account"
        private const val ERROR_CODE = "account.error.code"
        private const val ERROR_GENERIC = "account.error.generic"
        private const val ERROR_NEEDS_ACTION = "account.error.needs_action"
    }
}
