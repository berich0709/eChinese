package com.echinese.shell

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.LearnProgressApi
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.study.LessonProgressMerger
import com.echinese.core.model.learn.LearnEvent
import com.echinese.core.model.learn.LearnEventResult
import com.echinese.core.model.learn.LearnLessonProgress
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertTrue

/** P0-1 ②：LearnReporting.close() 把关闭转发给上报 / 进度共用的接口。 */
class LearnReportingCloseTest {

    @Test
    fun `P0-1 close 转发给进度接口`() = runTest {
        val api = RecordingLearnProgressApi()
        val reporting = LearnReporting(
            db = null,
            apiConfig = ApiConfig(),
            content = MockContentApi(),
            localSlots = emptyMap(),
            remoteSlots = { emptyMap() },
            study = object : LessonProgressMerger {
                override suspend fun mergeCompleted(progress: List<LearnLessonProgress>) = Unit
            },
            owner = { "guest" },
            session = { null },
            clock = FakeClock(),
            scope = backgroundScope,
            progressApi = api,
        )

        reporting.close()

        assertTrue(api.closed, "close 应转发到 LearnProgressApi")
    }
}

private class RecordingLearnProgressApi : LearnProgressApi {
    var closed = false

    override suspend fun sendEvents(events: List<LearnEvent>): LearnEventResult = LearnEventResult()

    override suspend fun progress(courseId: String): List<LearnLessonProgress>? = null

    override fun close() {
        closed = true
    }
}
