package com.echinese.feature.account.login.providers

import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.AuthInput
import com.echinese.core.model.ext.AuthKind
import com.echinese.core.model.ext.AuthProvider
import com.echinese.core.model.ext.AuthResult
import com.echinese.core.model.ext.AuthStep

/**
 * 邮箱 + 密码登录（Mock）。邮箱需符合常见格式、密码至少 6 位；任意合法输入都返回成功。
 * start 只做表单校验并返回需要填写的字段；complete 再校验一次并签发 Mock 会话。
 */
object EmailProvider : AuthProvider {
    override val type: String = "email_password"
    override val kind: AuthKind = AuthKind.Password
    override val labelKey: String = "account.provider.email"
    override val icon: String = "mail"

    override suspend fun start(input: AuthInput): AuthStep {
        validate(input)?.let { return AuthStep.Failed(it) }
        return AuthStep.NeedInput(HINT_EMAIL_FORM, listOf(FIELD_EMAIL, FIELD_PASSWORD))
    }

    override suspend fun complete(input: AuthInput): AuthResult {
        validate(input)?.let { return AuthResult.Failed(it) }
        val email = input.fields[FIELD_EMAIL].orEmpty().trim().lowercase()
        return AuthResult.Success(
            Session(
                userId = "u-email-$email",
                displayName = email.substringBefore('@'),
                accessToken = "mock-email-access",
            ),
        )
    }

    /** 返回第一个问题的文案键；没有问题时返回 null。 */
    private fun validate(input: AuthInput): String? {
        val email = input.fields[FIELD_EMAIL].orEmpty().trim()
        if (!EMAIL_PATTERN.matches(email)) return ERROR_EMAIL
        val password = input.fields[FIELD_PASSWORD].orEmpty()
        if (password.length < MIN_PASSWORD_LENGTH) return ERROR_PASSWORD
        return null
    }

    private const val FIELD_EMAIL = "email"
    private const val FIELD_PASSWORD = "password"
    private const val HINT_EMAIL_FORM = "account.form.email_hint"
    private const val ERROR_EMAIL = "account.error.email"
    private const val ERROR_PASSWORD = "account.error.password"
    private const val MIN_PASSWORD_LENGTH = 6

    private val EMAIL_PATTERN = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
}
