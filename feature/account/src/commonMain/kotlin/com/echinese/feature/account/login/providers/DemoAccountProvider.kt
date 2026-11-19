package com.echinese.feature.account.login.providers

import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.AuthInput
import com.echinese.core.model.ext.AuthKind
import com.echinese.core.model.ext.AuthProvider
import com.echinese.core.model.ext.AuthResult
import com.echinese.core.model.ext.AuthStep

/**
 * 演示账号一键登录（后端接入前给演示和测试用）：不需要输入，直接以机构学员身份登录，班级 Tab 可见。
 * 正式版去掉 Plugins.authProviders 里的这一行即可。
 */
object DemoAccountProvider : AuthProvider {
    override val type: String = "demo"
    override val kind: AuthKind = AuthKind.External
    override val labelKey: String = "account.provider.demo"
    override val icon: String = "me"

    const val DEMO_ID = "demo"

    override suspend fun start(input: AuthInput): AuthStep = AuthStep.NeedInput("account.provider.demo", emptyList())

    override suspend fun complete(input: AuthInput): AuthResult = AuthResult.Success(
        Session(userId = "u-$DEMO_ID", displayName = "Rina (demo)", accessToken = "mock-demo", orgIds = listOf("org-jaya")),
    )
}
