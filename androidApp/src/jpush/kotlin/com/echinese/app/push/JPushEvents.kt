package com.echinese.app.push

import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * 极光回调与 App 内订阅者之间的进程级事件总线（与 FCM 的 FcmEventBus 同一职责）。
 *
 * 极光会自己实例化 [EchineseJPushMessageReceiver]，拿不到 MainActivity 创建的那个 JPushService，
 * 所以两者通过这个进程级通道交接。它不是界面状态（界面状态仍然只在 AppGraph 里），
 * 只承担「接收器收到消息 / 注册成功 → 推送服务把消息交给壳」这一段。
 *
 * - [messages] 只保留前台订阅者；App 不在前台时没人收集，消息直接丢弃（前台才转 Toast）；
 * - [tokenChanges] replay = 1：registrationId 可能在壳开始收集之前就由 onRegister 送达，保留最近一次。
 */
internal object JPushEvents {
    val messages = MutableSharedFlow<Map<String, String>>(extraBufferCapacity = 8)
    val tokenChanges = MutableSharedFlow<String>(replay = 1, extraBufferCapacity = 1)

    fun publishMessage(data: Map<String, String>) {
        if (data.isNotEmpty()) messages.tryEmit(data)
    }

    fun publishToken(registrationId: String) {
        if (registrationId.isNotBlank()) tokenChanges.tryEmit(registrationId)
    }
}
