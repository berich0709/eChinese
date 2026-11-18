package com.echinese.core.data.api

import com.echinese.core.model.learning.LearningEvent

/*
 * 远端接口（只描述客户端要什么，不涉及 HTTP 细节）。真实实现用 Ktor 在后端联调时接入；
 * 本地仓库（DB 实现）依赖这些接口完成「先写本地、联网再同步」。Mock 实现在 mock/MockRemote.kt。
 */

/** 学习事件上报的回执：服务端已接收（含之前已收过的重复 id）的事件 id。 */
data class SyncAck(val acceptedIds: Set<String>)

interface SyncApi {
    /** 批量上报学习事件；按事件 id 幂等（重复上报不会重复计分）。网络失败抛异常，由调用方重试。 */
    suspend fun uploadEvents(events: List<LearningEvent>): SyncAck
}
