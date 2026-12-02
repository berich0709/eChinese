package com.echinese.feature.account.login.providers

import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.AuthInput
import com.echinese.core.model.ext.AuthKind
import com.echinese.core.model.ext.AuthProvider
import com.echinese.core.model.ext.AuthResult
import com.echinese.core.model.ext.AuthStep
import kotlinx.coroutines.CancellationException

/**
 * 邮箱 + 密码登录 / 注册（sop/22，后端 better-auth）。
 *
 * 一个 Provider 两种模式：登录（email + password）与注册（昵称 + email + password）；模式放在
 * [AuthInput.fields] 的 [FIELD_MODE] 里，界面只切换自己的一行字段，不改 Provider 接口。
 *
 * 密码规则与后端一致：注册 12–128 位；登录只要求非空（老账号的密码由后端判定，客户端不替它拒绝）。
 * 服务端错误按 [AuthError] 映射成 account.error.* 文案键；网络异常也在这里统一成文案键，界面只显示文案。
 * 「忘记密码」不是 AuthProvider 契约的一部分（登录页不需要表单步骤切换），由本类的
 * [requestPasswordReset] 提供；成功时返回 null，失败时返回文案键。
 */
class EmailProvider(private val authApi: AuthApi) : AuthProvider {
    override val type: String = TYPE
    override val kind: AuthKind = AuthKind.Password
    override val labelKey: String = "account.provider.email"
    override val icon: String = "mail"

    override suspend fun start(input: AuthInput): AuthStep {
        validate(input)?.let { return AuthStep.Failed(it) }
        return AuthStep.NeedInput(hintKey(input), fieldsFor(input))
    }

    override suspend fun complete(input: AuthInput): AuthResult {
        validate(input)?.let { return AuthResult.Failed(it) }
        val email = input.fields[FIELD_EMAIL].orEmpty().trim()
        val password = input.fields[FIELD_PASSWORD].orEmpty()
        return try {
            val session: Session = if (modeOf(input) == MODE_SIGN_UP) {
                authApi.signUpEmail(email, password, input.fields[FIELD_NAME].orEmpty().trim())
            } else {
                authApi.signInEmail(email, password)
            }
            AuthResult.Success(session)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            AuthResult.Failed(authErrorKey(failure.error))
        } catch (_: Exception) {
            AuthResult.Failed(ERROR_SERVER)
        }
    }

    /**
     * 忘记密码：请后端给 [email] 发重置邮件。成功返回 null，失败返回 account.error.* 文案键。
     * 后端确定会校验邮箱格式，客户端先做一次同样的基础校验，省一次网络往返。
     */
    suspend fun requestPasswordReset(email: String): String? {
        val trimmed = email.trim()
        if (!EMAIL_PATTERN.matches(trimmed)) return ERROR_EMAIL
        return try {
            authApi.requestPasswordReset(trimmed)
            null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            authErrorKey(failure.error)
        } catch (_: Exception) {
            ERROR_SERVER
        }
    }

    /** 返回第一个问题的文案键；没有问题时返回 null。 */
    private fun validate(input: AuthInput): String? {
        val email = input.fields[FIELD_EMAIL].orEmpty().trim()
        if (!EMAIL_PATTERN.matches(email)) return ERROR_EMAIL
        val password = input.fields[FIELD_PASSWORD].orEmpty()
        if (modeOf(input) == MODE_SIGN_UP) {
            if (input.fields[FIELD_NAME].orEmpty().trim().isEmpty()) return ERROR_NAME
            if (password.length < MIN_PASSWORD_LENGTH || password.length > MAX_PASSWORD_LENGTH) {
                return ERROR_PASSWORD
            }
        } else if (password.isEmpty()) {
            return ERROR_PASSWORD_REQUIRED
        }
        return null
    }

    private fun modeOf(input: AuthInput): String =
        input.fields[FIELD_MODE]?.takeIf { it == MODE_SIGN_UP } ?: MODE_SIGN_IN

    private fun hintKey(input: AuthInput): String =
        if (modeOf(input) == MODE_SIGN_UP) HINT_SIGN_UP else HINT_SIGN_IN

    private fun fieldsFor(input: AuthInput): List<String> =
        if (modeOf(input) == MODE_SIGN_UP) {
            listOf(FIELD_NAME, FIELD_EMAIL, FIELD_PASSWORD)
        } else {
            listOf(FIELD_EMAIL, FIELD_PASSWORD)
        }

    companion object {
        const val TYPE = "email_password"
        const val MODE_SIGN_IN = "signin"
        const val MODE_SIGN_UP = "signup"

        const val FIELD_MODE = "mode"
        const val FIELD_NAME = "name"
        const val FIELD_EMAIL = "email"
        const val FIELD_PASSWORD = "password"

        /** 与后端 better-auth 的密码长度限制一致（12–128）。 */
        const val MIN_PASSWORD_LENGTH = 12
        const val MAX_PASSWORD_LENGTH = 128

        const val ERROR_EMAIL = "account.error.email"
        const val ERROR_PASSWORD = "account.error.password"
        const val ERROR_PASSWORD_REQUIRED = "account.error.password_required"
        const val ERROR_NAME = "account.error.name"
        const val ERROR_SERVER = "account.error.server"

        private const val HINT_SIGN_IN = "account.form.signin_hint"
        private const val HINT_SIGN_UP = "account.form.signup_hint"

        private val EMAIL_PATTERN = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

        /** [AuthError] → account.error.* 文案键；界面不感知错误枚举。 */
        fun authErrorKey(error: AuthError): String = when (error) {
            AuthError.InvalidCredentials -> "account.error.invalid_credentials"
            AuthError.EmailTaken -> "account.error.email_taken"
            AuthError.WeakPassword -> "account.error.weak_password"
            AuthError.InvalidEmail -> "account.error.invalid_email"
            AuthError.WrongCurrentPassword -> "account.error.wrong_password"
            AuthError.Unauthenticated -> "account.error.session_expired"
            AuthError.TooFrequent -> "account.error.too_frequent"
            AuthError.Network -> "account.error.network"
            AuthError.Unsupported -> "account.error.unsupported"
            AuthError.Server -> "account.error.server"
        }
    }
}
