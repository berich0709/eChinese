package com.echinese.engine.lesson

import com.echinese.core.data.api.LearningEvents
import com.echinese.core.model.learning.LearningEvent

/** 测试内的事件出口：课时引擎在跳过 / 作答 / 完成 / 申诉时记录事件，单测断言用。 */
internal class RecordingEvents : LearningEvents {
    val events = mutableListOf<LearningEvent>()

    override suspend fun record(event: LearningEvent) {
        events += event
    }
}
