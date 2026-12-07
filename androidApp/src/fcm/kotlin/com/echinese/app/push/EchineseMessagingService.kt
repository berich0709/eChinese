package com.echinese.app.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * FCM 回调与 App 内订阅者之间的进程级事件总线。
 *
 * Firebase 会自己实例化 [EchineseMessagingService]，拿不到 MainActivity 创建的那个 FcmPushService，
 * 所以两者通过这个进程级通道交接；它不是界面状态（界面状态仍然只在 AppGraph 里），
 * 只承担「Service 收到消息 → 推送服务把消息交给壳」这一段。
 *
 * - [messages] 只保留前台订阅者；App 不在前台时没人收集，消息直接丢弃（前台才转 Toast）；
 * - [tokenChanges] replay = 1：token 可能在壳开始收集之前就由 onNewToken 送达，保留最近一次。
 */
internal object FcmEventBus {
    val messages = MutableSharedFlow<Map<String, String>>(extraBufferCapacity = 8)
    val tokenChanges = MutableSharedFlow<String>(replay = 1, extraBufferCapacity = 1)

    fun publishMessage(data: Map<String, String>) {
        if (data.isNotEmpty()) messages.tryEmit(data)
    }

    fun publishToken(token: String) {
        if (token.isNotBlank()) tokenChanges.tryEmit(token)
    }
}

/**
 * FCM 的 Service（fcm 变体的 AndroidManifest.xml 注册，intent-filter 为 com.google.firebase.MESSAGING_EVENT）。
 *
 * 只处理数据消息（data-only，键值对交给 App 自己转成应用内提示）；通知消息由 FCM 在后台直接展示，
 * 不在本卡范围内。token 轮换通过 [FcmEventBus.tokenChanges] 交给壳重新登记。
 */
class EchineseMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        FcmEventBus.publishMessage(message.data)
    }

    override fun onNewToken(token: String) {
        FcmEventBus.publishToken(token)
    }
}
