package com.echinese.core.data.learn

import com.echinese.core.data.api.LearnContentApi
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.model.learn.LearnCatalogCourse
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertTrue

/** P0-1 ②：LearnCourseContent.close() 把关闭转发给远端 LearnContentApi。 */
class LearnCourseContentCloseTest {

    @Test
    fun `P0-1 close 转发给远端内容接口`() {
        val remote = RecordingLearnContentApi()
        val content = LearnCourseContent(remote = remote, fallback = MockContentApi())

        content.close()

        assertTrue(remote.closed, "close 应转发到远端 LearnContentApi")
    }
}

private class RecordingLearnContentApi : LearnContentApi {
    var closed = false

    override suspend fun catalog(subject: String): List<LearnCatalogCourse> = emptyList()

    override suspend fun catalogCourse(courseId: String): LearnCatalogCourse? = null

    override suspend fun manifest(packId: String, contentVersion: String): JsonObject = JsonObject(emptyMap())

    override suspend fun entry(packId: String, contentVersion: String): JsonObject = JsonObject(emptyMap())

    override suspend fun knowledge(packId: String, contentVersion: String): JsonObject? = null

    override fun mediaUrl(packId: String, contentVersion: String, assetId: String): String = ""

    override fun close() {
        closed = true
    }
}
