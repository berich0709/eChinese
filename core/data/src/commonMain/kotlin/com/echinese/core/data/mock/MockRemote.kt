package com.echinese.core.data.mock

import com.echinese.core.data.api.ContentApi
import com.echinese.core.data.api.SyncAck
import com.echinese.core.data.api.SyncApi
import com.echinese.core.model.content.Course
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.NodeTree
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.learning.LearningEvent
import kotlinx.coroutines.flow.first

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


/** Mock 内容接口：数据来自 Mock 内容仓库；[version] 模拟服务端当前版本，[failNext] 模拟网络失败。 */
class MockContentApi(
    private val courseSource: MockCourseRepository = MockCourseRepository(),
    private val paperSource: MockPaperRepository = MockPaperRepository(),
) : ContentApi {
    var version = 1
    var failNext = 0
    var calls = 0
        private set

    private fun hit() {
        calls++
        if (failNext > 0) {
            failNext--
            error("mock network down")
        }
    }

    override suspend fun courses(subjectId: String): List<Course> {
        hit()
        return courseSource.courses(subjectId).first()
    }

    override suspend fun tree(courseId: String, knownVersion: Int?): NodeTree? {
        hit()
        return if (knownVersion == version) null else courseSource.tree(courseId).first().copy(version = version)
    }

    override suspend fun lesson(lessonId: String, knownVersion: Int?): Lesson? {
        hit()
        return if (knownVersion == version) null else courseSource.lesson(lessonId).copy(version = version)
    }

    override suspend fun paper(paperId: String, knownVersion: Int?): Paper? {
        hit()
        return if (knownVersion == version) null else paperSource.paper(paperId).copy(version = version)
    }
}
