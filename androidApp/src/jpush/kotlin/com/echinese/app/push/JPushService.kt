package com.echinese.app.push

import android.content.Context
import androidx.activity.ComponentActivity
import cn.jpush.android.api.JPushInterface
import com.echinese.app.platform.ActivityBinding
import com.echinese.core.platform.api.PushService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 推送的极光实现（sop/23，国内测试通道；契约：core:platform 的 [PushService]）。
 *
 * - 没配 JPUSH_APPKEY 时与 FCM 没参数时一样整体关闭：不 init、不弹通知权限、[token] 返回 null；
 * - [token] 取 [JPushInterface.getRegistrationID]；还没注册（首次启动 / 刚装）时等 onRegister 回调，
 *   最长 [REGISTRATION_TIMEOUT_MS] 后返回 null（之后 tokenChanges 仍会把注册 id 交给壳重新登记）；
 * - [messages] 是 [EchineseJPushMessageReceiver] 投递的自定义消息 / 通知 extras（前台转 Toast）；
 * - [tokenChanges] 在注册成功 / registrationId 变化时发出；
 * - [requestPermission] 在 Android 13+ 弹 POST_NOTIFICATIONS（与 FCM 共用一个实现）。
 */
class JPushService internal constructor(
    private val context: Context,
    private val config: JPushConfig,
    private val permission: NotificationPermission,
    private val registrationId: () -> String?,
) : PushService {

    constructor(context: Context, activityBinding: ActivityBinding<ComponentActivity>) :
        this(context, JPushConfig.fromBuildConfig(), activityBinding)

    private constructor(
        context: Context,
        config: JPushConfig,
        activityBinding: ActivityBinding<ComponentActivity>,
    ) : this(
        context = context.applicationContext,
        config = config,
        permission = notificationPermission(activityBinding, config.enabled),
        registrationId = { JPushInterface.getRegistrationID(context.applicationContext) },
    )

    init {
        // 合规初始化（见 JPushBootstrap）：只在配置了 AppKey 时调用。
        if (config.enabled) JPushBootstrap.start(context)
    }

    /** 推送通道（sop/23）：登记设备时一起上报，后端按它选发送适配器。 */
    override val provider: String = PROVIDER

    override val tokenChanges: Flow<String> = JPushEvents.tokenChanges

    override val messages: Flow<Map<String, String>> = JPushEvents.messages

    override suspend fun token(): String? = config.token {
        try {
            val current = registrationId()
            if (!current.isNullOrBlank()) {
                // PU-2 ③：调试包拿到 registrationId 时打一行（release 不打印），便于定向推送。
                logPush("jpush registrationId=$current")
                current
            } else {
                // 极光在另一条线程回调 onRegister：等它通过 JPushEvents 送回来。
                // 超时返回 null，不卡住壳的 token 登记协程。
                withTimeoutOrNull(REGISTRATION_TIMEOUT_MS) {
                    JPushEvents.tokenChanges.first { it.isNotBlank() }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            null
        }
    }

    override suspend fun requestPermission(): Boolean =
        if (config.enabled) permission.request() else false

    private companion object {
        const val PROVIDER = "jpush"
        const val REGISTRATION_TIMEOUT_MS = 10_000L
    }
}
