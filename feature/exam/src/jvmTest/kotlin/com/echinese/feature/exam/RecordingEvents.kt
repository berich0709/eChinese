package com.echinese.feature.exam

import com.echinese.core.data.api.LearningEvents
import com.echinese.core.model.learning.LearningEvent

/** 截图测试用的事件出口：考试引擎作答 / 交卷时记录事件，这里只接住，不落库。 */
internal class RecordingEvents : LearningEvents {
    val events = mutableListOf<LearningEvent>()

    override suspend fun record(event: LearningEvent) {
        events += event
    }
}
