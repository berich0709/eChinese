package com.echinese.feature.account.login.providers

import com.echinese.core.data.api.AuthApi
import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.AuthInput
import com.echinese.core.model.ext.AuthKind
import com.echinese.core.model.ext.AuthProvider
import com.echinese.core.model.ext.AuthResult
import com.echinese.core.model.ext.AuthStep
import com.echinese.core.platform.api.SocialSignIn

/**
 * Google 登录（需求池 15）。平台能力在 [social]（Android 用 Credential Manager），
 * idToken 换会话走 [auth]；本类只关心自己的授权和会话，判分、导航、持久化都由 LoginFlow 负责。
 *
 * [start] 先打开平台授权并立刻用 idToken 换会话（与 [com.echinese.feature.account.login.LoginFlow.externalSignIn]
 * 的调用顺序一致：start 成功后紧接着 complete）；[complete] 把 start 拿到的会话交回。
 * 用户取消时 start 返回 [AuthStep.Failed]，complete 不再发网络请求。
 */
class GoogleProvider(
    private val social: SocialSignIn,
    private val auth: AuthApi,
) : AuthProvider {
    override val type: String = TYPE
    override val kind: AuthKind = AuthKind.External
    override val labelKey: String = LABEL_KEY
    /** EIcons 里没有 Google 图标：用通用地球图标，接入图标后再换。 */
    override val icon: String = ICON

    /** 没配 GOOGLE_WEB_CLIENT_ID / 设备不支持时 false，登录页据此不显示按钮。 */
    override val enabled: Boolean get() = social.available(TYPE)

    /** start 换到的会话，complete 原样交回；每次 start 覆盖，complete 消费后清空。 */
    private var exchanged: Session? = null

    override suspend fun start(input: AuthInput): AuthStep {
        val credential = social.signIn(TYPE) ?: return AuthStep.Failed(ERROR_CANCELLED)
        exchanged = auth.exchangeExternal(TYPE, credential.idToken)
        return AuthStep.NeedInput(LABEL_KEY, emptyList())
    }

    override suspend fun complete(input: AuthInput): AuthResult {
        val session = exchanged ?: return AuthResult.Failed(ERROR_CANCELLED)
        exchanged = null
        return AuthResult.Success(session)
    }

    companion object {
        const val TYPE = "google"
        const val LABEL_KEY = "account.provider.google"
        const val ERROR_CANCELLED = "account.error.cancelled"
        private const val ICON = "globe"
    }
}
