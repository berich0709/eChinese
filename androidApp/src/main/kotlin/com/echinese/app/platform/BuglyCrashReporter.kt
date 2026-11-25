package com.echinese.app.platform

import com.echinese.core.platform.api.CrashReporter
import com.tencent.bugly.crashreport.CrashReport

/**
 * 崩溃上报（Z-11）：本地记录照旧写，再按需上报腾讯 Bugly。
 *
 * - [enabled] 由 `BuildConfig.BUGLY_APP_ID` 是否为空决定：为 false 时一次都不调用 Bugly，
 *   只保留 [AndroidCrashReporter] 的本地崩溃记录（本机开发、演示包）；
 * - Bugly 的静态调用包在 [BuglyGateway] 后面，单测注入假实现，不加载第三方 SDK；
 * - 隐私：上下文里键名含 phone / code / token 的项不上报；键名只保留 ASCII 字母数字并截断到 50；
 * - breadcrumb 用 `last_step` 键写入（不用 setUserSceneTag），消息截断到 200；
 * - 未登录（userId 为 null 或空串）时写 `guest`。
 */
class BuglyCrashReporter internal constructor(
    private val local: CrashReporter,
    private val enabled: Boolean,
    private val bugly: BuglyGateway,
) : CrashReporter {

    constructor(local: AndroidCrashReporter, enabled: Boolean) : this(
        local = local,
        enabled = enabled,
        bugly = SystemBuglyGateway,
    )

    override fun record(t: Throwable, context: Map<String, String>) {
        local.record(t, context)
        if (!enabled) return
        context.forEach { (rawKey, value) ->
            val key = buglyKey(rawKey) ?: return@forEach
            bugly.putUserData(key, value)
        }
        bugly.postCaughtException(t)
    }

    override fun breadcrumb(message: String) {
        local.breadcrumb(message)
        if (!enabled) return
        bugly.putUserData(LAST_STEP_KEY, message.take(MAX_STEP_LENGTH))
    }

    override fun setUser(id: String?) {
        local.setUser(id)
        if (!enabled) return
        bugly.setUserId(id?.takeIf { it.isNotBlank() } ?: GUEST_USER_ID)
    }

    private companion object {
        const val LAST_STEP_KEY = "last_step"
        const val GUEST_USER_ID = "guest"
        const val MAX_STEP_LENGTH = 200
    }
}

/**
 * Bugly 自定义 Map 的键：只保留 ASCII 字母数字并截断到 50；
 * 键名含 phone / code / token 时视为敏感信息，返回 null 表示不上报。
 */
private fun buglyKey(key: String): String? {
    val alphanumeric = key.filter { it.isAsciiLetterOrDigit() }
    val normalized = alphanumeric.lowercase()
    if (SENSITIVE_KEY_PARTS.any { normalized.contains(it) }) return null
    return alphanumeric.take(MAX_KEY_LENGTH).ifEmpty { null }
}

private fun Char.isAsciiLetterOrDigit(): Boolean =
    this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

private val SENSITIVE_KEY_PARTS = listOf("phone", "code", "token")

private const val MAX_KEY_LENGTH = 50

/** Bugly 上报函数接口：生产用 [SystemBuglyGateway]，单测注入假实现。 */
internal interface BuglyGateway {
    fun putUserData(key: String, value: String)
    fun postCaughtException(t: Throwable)
    fun setUserId(id: String)
}

/**
 * 生产实现：`BUGLY_APP_ID` 非空时 [EchineseApp] 已在 Application.onCreate 里初始化过，
 * 这里直接调 Bugly 静态方法。
 */
private object SystemBuglyGateway : BuglyGateway {
    override fun putUserData(key: String, value: String) {
        // setUserId / postCatchedException 不要求 Context；putUserData 需要初始化时传入的 Context。
        val context = CrashReport.getContext() ?: return
        CrashReport.putUserData(context, key, value)
    }

    override fun postCaughtException(t: Throwable) {
        CrashReport.postCatchedException(t)
    }

    override fun setUserId(id: String) {
        CrashReport.setUserId(id)
    }
}
