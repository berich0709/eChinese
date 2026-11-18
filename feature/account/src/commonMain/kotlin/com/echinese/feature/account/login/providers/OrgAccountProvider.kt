package com.echinese.feature.account.login.providers

import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.AuthInput
import com.echinese.core.model.ext.AuthKind
import com.echinese.core.model.ext.AuthProvider
import com.echinese.core.model.ext.AuthResult
import com.echinese.core.model.ext.AuthStep

/**
 * 机构账号登录（Mock）：账号 + 密码。演示账号 [MOCK_ACCOUNT] / [MOCK_PASSWORD]，成功后会话带机构 [MOCK_ORG_ID]。
 * 真实实现由机构服务校验；客户端只按 AuthProvider 契约调用。
 */
object OrgAccountProvider : AuthProvider {
    override val type: String = "org_account"
    override val kind: AuthKind = AuthKind.Password
    override val labelKey: String = "account.provider.org"
    override val icon: String = "building"

    override suspend fun start(input: AuthInput): AuthStep {
        validate(input)?.let { return AuthStep.Failed(it) }
        return AuthStep.NeedInput(HINT_ORG_FORM, listOf(FIELD_ACCOUNT, FIELD_PASSWORD))
    }

    override suspend fun complete(input: AuthInput): AuthResult {
        validate(input)?.let { return AuthResult.Failed(it) }
        val account = input.fields[FIELD_ACCOUNT].orEmpty().trim()
        val password = input.fields[FIELD_PASSWORD].orEmpty()
        if (account != MOCK_ACCOUNT || password != MOCK_PASSWORD) return AuthResult.Failed(ERROR_ORG)
        return AuthResult.Success(
            Session(
                userId = "u-$account",
                displayName = account,
                accessToken = "mock-org-access",
                orgIds = listOf(MOCK_ORG_ID),
            ),
        )
    }

    /** 返回第一个问题的文案键；没有问题时返回 null。 */
    private fun validate(input: AuthInput): String? {
        if (input.fields[FIELD_ACCOUNT].orEmpty().isBlank()) return ERROR_ORG
        if (input.fields[FIELD_PASSWORD].orEmpty().length < MIN_PASSWORD_LENGTH) return ERROR_PASSWORD
        return null
    }

    const val MOCK_ACCOUNT = "jaya001"
    const val MOCK_PASSWORD = "123456"
    const val MOCK_ORG_ID = "org-jaya"

    private const val FIELD_ACCOUNT = "account"
    private const val FIELD_PASSWORD = "password"
    private const val HINT_ORG_FORM = "account.form.org_hint"
    private const val ERROR_ORG = "account.error.org"
    private const val ERROR_PASSWORD = "account.error.password"
    private const val MIN_PASSWORD_LENGTH = 6
}
