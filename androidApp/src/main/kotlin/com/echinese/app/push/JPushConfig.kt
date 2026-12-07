package com.echinese.app.push

import com.echinese.app.BuildConfig

/**
 * 极光参数（local.properties / 环境变量的 JPUSH_APPKEY，经 BuildConfig 注入；AppKey 不是密钥）。
 *
 * 与 FCM 的 FirebaseConfig 一样：没配 AppKey 时整套关闭——不 init、不弹通知权限、token() 返回 null，
 * 演示包 / 本机开发不受影响。放在 main（而不是 jpush 变体）是因为它只是统一消息格式与配置的纯逻辑，
 * 这样变体无关的单测（两个变体都有的 src/test）能直接覆盖「未配置 AppKey 时 token 为 null」。
 */
internal data class JPushConfig(val appKey: String) {
    val enabled: Boolean
        get() = appKey.isNotBlank()

    /**
     * [token] 的入口判断：未配置 AppKey 时返回 null，且一次都不访问极光 SDK。
     * [current] 是读 registrationId（或等 onRegister 回调）的实现，只在启用时才调用。
     */
    suspend fun token(current: suspend () -> String?): String? = if (enabled) current() else null

    companion object {
        fun fromBuildConfig(): JPushConfig = JPushConfig(BuildConfig.JPUSH_APPKEY)
    }
}
