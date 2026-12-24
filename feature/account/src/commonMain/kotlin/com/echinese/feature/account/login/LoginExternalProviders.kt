package com.echinese.feature.account.login

import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.LoginOptions
import com.echinese.core.data.mock.MockAuthApi
import com.echinese.core.model.ext.AuthKind
import com.echinese.core.model.ext.AuthProvider
import com.echinese.feature.account.login.providers.GoogleProvider

/**
 * 外部第三方登录入口动态过滤（REQ-025）：
 * - 已接真实后端（[enforceServerOptions] = true）时，Google / 微信 / Apple 按钮同时受 `GET /v1/login-options` 控制；
 * - Demo / 无后端（[enforceServerOptions] = false）保持原有行为，仅按本机 [AuthProvider.enabled] 展示。
 */
internal fun visibleExternalProviders(
    providers: List<AuthProvider>,
    options: LoginOptions,
    enforceServerOptions: Boolean,
): List<AuthProvider> = providers.filter { provider ->
    if (!provider.enabled || provider.kind != AuthKind.External) return@filter false
    if (!enforceServerOptions) return@filter true
    when (provider.type.lowercase()) {
        GoogleProvider.TYPE -> options.google
        PROVIDER_WECHAT -> options.wechat
        PROVIDER_APPLE -> options.apple
        else -> true
    }
}

/** 仅当接了真实后端 AuthApi 时启用服务端 login-options 门控；Demo / 无后端保持原样。 */
internal fun shouldEnforceServerLoginOptions(authApi: AuthApi?): Boolean =
    authApi != null && authApi !is MockAuthApi

private const val PROVIDER_WECHAT = "wechat"
private const val PROVIDER_APPLE = "apple"
