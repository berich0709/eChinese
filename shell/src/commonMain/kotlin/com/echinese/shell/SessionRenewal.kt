package com.echinese.shell

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import kotlinx.coroutines.CancellationException

/** 启动续期的结果；[Expired] 由 AppGraph 转成「登录已过期」提示。 */
internal enum class SessionRenewalResult {
    /** 后端确认会话有效并延长了过期时间，已写回新会话。 */
    Renewed,

    /** 后端明确说会话失效：本地已登出。 */
    Expired,

    /** 网络 / 服务端暂时不可用：保留本地会话，下次启动再试。 */
    Unchanged,

    /** 没配后端、没有会话、或会话没有凭证：不需要续期。 */
    Skipped,
}

/**
 * App 启动续期（sop/22，REQ-001 改为 Bearer）：只有配了 API、已登录非游客、且会话带凭证时才请求后端。
 *
 * 三种关键分支：
 * - 返回新会话 → 写回 [AccountRepository.updateSession]（不触发全库重载），[SessionRenewalResult.Renewed]；
 * - 返回 null（或服务端明确说未认证）→ 本地登出，[SessionRenewalResult.Expired]；
 * - 网络异常 → 原样保留本地会话，[SessionRenewalResult.Unchanged]（下次启动再续期）。
 */
internal suspend fun renewSession(
    account: AccountRepository,
    authApi: AuthApi,
    config: ApiConfig,
): SessionRenewalResult {
    if (!config.enabled) return SessionRenewalResult.Skipped
    val session = account.session.value ?: return SessionRenewalResult.Skipped
    if (session.guest || session.accessToken.isNullOrBlank()) return SessionRenewalResult.Skipped
    return try {
        val renewed = authApi.currentSession(session)
        if (renewed == null) {
            account.signOut()
            SessionRenewalResult.Expired
        } else {
            account.updateSession(renewed)
            SessionRenewalResult.Renewed
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: AuthException) {
        // 后端明确说未认证：会话确实失效，按过期处理；其它错误（5xx / 超时等）保留本地会话。
        if (failure.error == AuthError.Unauthenticated) {
            account.signOut()
            SessionRenewalResult.Expired
        } else {
            SessionRenewalResult.Unchanged
        }
    } catch (_: Exception) {
        SessionRenewalResult.Unchanged
    }
}
