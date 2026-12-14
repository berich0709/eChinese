package com.echinese.app.push

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import com.echinese.app.platform.ActivityBinding
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * 通知权限（Android 13+ 的 POST_NOTIFICATIONS）：FCM 与极光两个推送实现共用。
 *
 * 平台实现用 Activity 的结果回调；没配推送参数（[enabled] = false）时用 [DisabledNotificationPermission]，
 * 不注册 launcher、不弹框。13 以下视为已授予。
 */
internal interface NotificationPermission {
    suspend fun request(): Boolean
}

internal object DisabledNotificationPermission : NotificationPermission {
    override suspend fun request(): Boolean = false
}

/**
 * 只有 Activity 才能弹系统权限框（P0-1）：推送服务在 Application 里创建，权限实现通过
 * [ActivityBinding] 取当前 Activity；没有绑定 Activity 时不弹框。
 */
internal fun notificationPermission(
    binding: ActivityBinding<ComponentActivity>,
    enabled: Boolean,
): NotificationPermission {
    if (!enabled) return DisabledNotificationPermission
    return BoundNotificationPermission(binding)
}

/** 进程级推送：Activity 绑定时注册 launcher，解绑时丢弃（不持有已销毁的 Activity）。 */
private class BoundNotificationPermission(
    private val binding: ActivityBinding<ComponentActivity>,
) : NotificationPermission {
    private var current: AndroidNotificationPermission? = null

    init {
        binding.onBind { activity -> current = AndroidNotificationPermission(activity) }
        binding.onUnbind { activity -> if (current?.activity === activity) current = null }
    }

    override suspend fun request(): Boolean {
        val permission = current ?: return false
        if (binding.current !== permission.activity) return false
        return permission.request()
    }
}

/**
 * 必须在 Activity STARTED 之前创建（[ActivityBinding] 的 onBind 回调里创建），否则注册 launcher 会崩。
 * 问过一次（含拒绝）就不再问：首页每次进入都会调用一次 requestPermission。
 */
private class AndroidNotificationPermission(val activity: ComponentActivity) : NotificationPermission {
    private val preferences = activity.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private var pending: CancellableContinuation<Boolean>? = null

    private val launcher: ActivityResultLauncher<String> =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val continuation = pending
            pending = null
            continuation?.resume(granted)
        }

    override suspend fun request(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        val granted = activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) return true
        // 拒绝过（或已经问过一次）就不再弹：首页每次进入都会调用一次 requestPermission。
        if (preferences.getBoolean(KEY_ASKED, false)) return false
        return suspendCancellableCoroutine { continuation ->
            pending?.resume(false)
            pending = continuation
            continuation.invokeOnCancellation {
                if (pending === continuation) pending = null
            }
            preferences.edit().putBoolean(KEY_ASKED, true).apply()
            val launched = runCatching {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }.isSuccess
            if (!launched) {
                pending = null
                continuation.resume(false)
            }
        }
    }

    private companion object {
        const val PREFERENCES = "push"
        const val KEY_ASKED = "notification_permission_asked"
    }
}
