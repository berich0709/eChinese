package com.echinese.feature.profile.me

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.formatDate
import com.echinese.core.model.account.Session
import kotlinx.coroutines.CancellationException
import kotlin.time.Instant

/** 注销账号的结果；[Done] 带后端返回的计划删除时间（ISO 8601，可能为空）。 */
internal sealed interface DeleteAccountResult {
    data class Done(val dueAt: String?) : DeleteAccountResult
    data class Failed(val messageKey: String) : DeleteAccountResult
}

/**
 * 退出登录（sop/22）：先尽力调后端 signOut（失败忽略，不阻塞本地登出），再清本地会话。
 * 没有会话时只清本地；调用方负责导航回学习页。
 */
internal suspend fun signOutAccount(authApi: AuthApi, account: AccountRepository) {
    val session = account.session.value
    if (session != null && !session.accessToken.isNullOrBlank()) {
        try {
            authApi.signOut(session)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // 后端登出失败不阻塞本地登出；本地凭证清掉后下次启动不会再续期。
        }
    }
    account.signOut()
}

/**
 * 注销账号（sop/22）：带当前密码调 deleteAccount，成功后立刻清本地会话。
 * 密码为空时客户端先提示，不请求后端；[AuthError] 全部映射成设置页文案键。
 */
internal suspend fun deleteAccountAndSignOut(
    authApi: AuthApi,
    account: AccountRepository,
    currentPassword: String,
): DeleteAccountResult {
    val session = account.session.value ?: return DeleteAccountResult.Failed(ERROR_SESSION_EXPIRED)
    if (currentPassword.isEmpty()) return DeleteAccountResult.Failed(ERROR_PASSWORD_REQUIRED)
    val result = try {
        DeleteAccountResult.Done(authApi.deleteAccount(session, currentPassword))
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: AuthException) {
        DeleteAccountResult.Failed(authErrorKey(failure.error))
    } catch (_: Exception) {
        DeleteAccountResult.Failed(ERROR_GENERIC)
    }
    if (result is DeleteAccountResult.Done) account.signOut()
    return result
}

/** [AuthError] → 设置页账号组文案键。 */
internal fun authErrorKey(error: AuthError): String = when (error) {
    AuthError.WrongCurrentPassword, AuthError.InvalidCredentials -> ERROR_WRONG_PASSWORD
    AuthError.Unauthenticated -> ERROR_SESSION_EXPIRED
    AuthError.Network -> ERROR_NETWORK
    AuthError.TooFrequent -> ERROR_TOO_FREQUENT
    else -> ERROR_GENERIC
}

/**
 * 注销成功后的提示：后端给计划删除时间时按设备时区显示日期；解析不了时用不带日期的兜底文案。
 * 日期格式化统一走 designsystem 的 [formatDate]（与「还有 N 天」同一套日历日规则）。
 */
internal fun deleteDoneText(strings: Strings, dueAt: String?): String {
    val epochMs = dueAt?.let { runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull() }
    return if (epochMs != null) {
        strings.format(DELETE_DONE_WITH_DATE, strings.formatDate(epochMs))
    } else {
        strings[DELETE_DONE]
    }
}

/** 修改昵称的结果（REQ-002）；失败时不改本地会话，由界面弹明确错误 Toast。 */
internal sealed interface UpdateNameResult {
    data object Saved : UpdateNameResult
    data class Failed(val messageKey: String) : UpdateNameResult
}

/**
 * 修改已登录真实账号的显示昵称（REQ-002）：
 * 先调远端 `authApi.updateDisplayName(session, name)`，成功后再调 `account.updateSession(...)` 写入本地
 * （绝不触发全库重载）；失败（离线 / 4xx / 5xx）返回明确错误文案键，不修改本地状态。
 */
internal suspend fun updateAccountDisplayName(
    authApi: AuthApi?,
    account: AccountRepository,
    newName: String,
): UpdateNameResult {
    val trimmed = newName.trim()
    if (trimmed.isEmpty()) return UpdateNameResult.Failed(EDIT_ERROR_EMPTY)
    val current = account.session.value
    if (current == null || current.guest) return UpdateNameResult.Failed(EDIT_ERROR_SESSION_EXPIRED)
    if (authApi == null) {
        account.updateSession(current.copy(displayName = trimmed))
        return UpdateNameResult.Saved
    }
    return try {
        val updated = authApi.updateDisplayName(current, trimmed)
        account.updateSession(updated)
        UpdateNameResult.Saved
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: AuthException) {
        UpdateNameResult.Failed(updateNameErrorKey(failure.error))
    } catch (_: Exception) {
        UpdateNameResult.Failed(EDIT_ERROR_GENERIC)
    }
}

/** [AuthError] → 昵称保存失败的 Toast 文案键（MeV6Strings）。 */
internal fun updateNameErrorKey(error: AuthError): String = when (error) {
    AuthError.Unauthenticated -> EDIT_ERROR_SESSION_EXPIRED
    AuthError.Network -> EDIT_ERROR_NETWORK
    AuthError.TooFrequent -> EDIT_ERROR_TOO_FREQUENT
    else -> EDIT_ERROR_GENERIC
}

private const val DELETE_DONE = "profile.settings.account.delete_done"
private const val DELETE_DONE_WITH_DATE = "profile.settings.account.delete_done_date"

internal const val EDIT_ERROR_EMPTY = "profile.v6.edit.error.empty"
internal const val EDIT_ERROR_SESSION_EXPIRED = "profile.v6.edit.error.session_expired"
internal const val EDIT_ERROR_NETWORK = "profile.v6.edit.error.network"
internal const val EDIT_ERROR_TOO_FREQUENT = "profile.v6.edit.error.too_frequent"
internal const val EDIT_ERROR_GENERIC = "profile.v6.edit.error.generic"

internal const val ERROR_WRONG_PASSWORD = "profile.settings.account.error.wrong_password"
internal const val ERROR_PASSWORD_REQUIRED = "profile.settings.account.error.password_required"
internal const val ERROR_SESSION_EXPIRED = "profile.settings.account.error.session_expired"
internal const val ERROR_NETWORK = "profile.settings.account.error.network"
internal const val ERROR_TOO_FREQUENT = "profile.settings.account.error.too_frequent"
internal const val ERROR_GENERIC = "profile.settings.account.error.generic"
