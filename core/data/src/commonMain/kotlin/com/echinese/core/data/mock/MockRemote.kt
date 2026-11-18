package com.echinese.core.data.mock

import com.echinese.core.data.api.SyncAck
import com.echinese.core.data.api.SyncApi
import com.echinese.core.model.learning.LearningEvent

/** Mock 上报：记录收到的事件（按 id 去重），[failNext] 次数内模拟网络失败。 */
class MockSyncApi : SyncApi {
    val received = linkedMapOf<String, LearningEvent>()
    var failNext = 0
    var calls = 0
        private set

    override suspend fun uploadEvents(events: List<LearningEvent>): SyncAck {
        calls++
        if (failNext > 0) {
            failNext--
            error("mock network down")
        }
        events.forEach { received.getOrPut(it.id) { it } }
        return SyncAck(events.map { it.id }.toSet())
    }
}
