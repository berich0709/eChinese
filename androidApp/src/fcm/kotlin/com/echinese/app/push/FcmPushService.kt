package com.echinese.app.push

import android.content.Context
import androidx.activity.ComponentActivity
import com.echinese.app.BuildConfig
import com.echinese.app.platform.ActivityBinding
import com.echinese.core.platform.api.PushService
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Firebase 参数（来自 BuildConfig / local.properties）。不用 google-services 插件：
 * 只有四项都配置了才手动初始化 Firebase，缺一项就整体关闭推送（演示包不受影响）。
 */
internal data class FirebaseConfig(
    val projectId: String,
    val appId: String,
    val apiKey: String,
    val senderId: String,
) {
    val enabled: Boolean
        get() = projectId.isNotBlank() && appId.isNotBlank() && apiKey.isNotBlank() && senderId.isNotBlank()

    companion object {
        fun fromBuildConfig(): FirebaseConfig = FirebaseConfig(
            projectId = BuildConfig.FIREBASE_PROJECT_ID,
            appId = BuildConfig.FIREBASE_APP_ID,
            apiKey = BuildConfig.FIREBASE_API_KEY,
            senderId = BuildConfig.FIREBASE_SENDER_ID,
        )
    }
}

/**
 * 推送的 FCM 实现（印尼正式通道，sop/23；契约：core:platform 的 [PushService]）。
 *
 * - 构造时若 [FirebaseConfig] 四项齐全，就用 [FirebaseApp.initializeApp] 手动初始化；
 *   否则不加载任何 Firebase 能力，[token] 永远返回 null、[requestPermission] 不弹框；
 * - [token] 只在启用时向 FCM 取 token，失败（没有 Play 服务、网络错误、未初始化）返回 null；
 * - [messages] 由 [EchineseMessagingService] 投递的前台数据消息；
 * - [tokenChanges] 是 onNewToken 的变化流，壳用它重新登记 token；
 * - [requestPermission] 在 Android 13+ 用 ActivityResultContracts.RequestPermission 弹系统权限框，
 *   问过一次（含拒绝）就不再问。
 */
class FcmPushService internal constructor(
    private val config: FirebaseConfig,
    private val gateway: FcmGateway,
    private val permission: NotificationPermission,
) : PushService {

    constructor(context: Context, activityBinding: ActivityBinding<ComponentActivity>) :
        this(context, FirebaseConfig.fromBuildConfig(), activityBinding)

    private constructor(
        context: Context,
        config: FirebaseConfig,
        activityBinding: ActivityBinding<ComponentActivity>,
    ) : this(
        config = config,
        gateway = fcmGateway(context.applicationContext, config),
        permission = notificationPermission(activityBinding, config.enabled),
    )

    /** 推送通道（sop/23）：登记设备时一起上报，后端按它选发送适配器。 */
    override val provider: String = PROVIDER

    /** FCM onNewToken：同一 token 可能重复回调，登记方自己做去重。 */
    override val tokenChanges: Flow<String> = FcmEventBus.tokenChanges

    override val messages: Flow<Map<String, String>> = FcmEventBus.messages

    override suspend fun token(): String? {
        if (!config.enabled) return null
        return try {
            gateway.token()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            null
        }
    }

    override suspend fun requestPermission(): Boolean =
        if (config.enabled) permission.request() else false

    private companion object {
        const val PROVIDER = "fcm"
    }
}

/** 取 token 的通道：生产用 Firebase，单测注入假实现（参数为空时一次都不会被调用）。 */
internal fun interface FcmGateway {
    suspend fun token(): String?
}

private object DisabledFcmGateway : FcmGateway {
    override suspend fun token(): String? = null
}

private fun fcmGateway(context: Context, config: FirebaseConfig): FcmGateway =
    if (config.enabled) FirebaseFcmGateway(context.applicationContext, config) else DisabledFcmGateway

/** 手动初始化 Firebase（没有 google-services 插件）；初始化失败时不崩溃，token() 会返回 null。 */
private class FirebaseFcmGateway(context: Context, config: FirebaseConfig) : FcmGateway {
    init {
        runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(
                    context,
                    FirebaseOptions.Builder()
                        .setProjectId(config.projectId)
                        .setApplicationId(config.appId)
                        .setApiKey(config.apiKey)
                        .setGcmSenderId(config.senderId)
                        .build(),
                )
            }
        }
    }

    override suspend fun token(): String? = FirebaseMessaging.getInstance().token.awaitResult()
}

/** Firebase Task → 挂起函数（androidApp 没有 kotlinx-coroutines-play-services 依赖）。 */
private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        if (task.isSuccessful) {
            continuation.resume(task.result)
        } else {
            continuation.resumeWithException(task.exception ?: IllegalStateException("Firebase task failed"))
        }
    }
}
