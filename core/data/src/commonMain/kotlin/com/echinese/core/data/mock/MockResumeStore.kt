package com.echinese.core.data.mock

import com.echinese.core.data.api.LessonResume
import com.echinese.core.data.api.LessonResumeStore

/** 内存版课时断点（截图测试、没有数据库时）。 */
class MockResumeStore : LessonResumeStore {
    private val saved = mutableMapOf<String, LessonResume>()
    override suspend fun save(lessonId: String, stepIndex: Int, statsJson: String) {
        saved[lessonId] = LessonResume(lessonId, stepIndex, statsJson)
    }
    override suspend fun load(lessonId: String): LessonResume? = saved[lessonId]
    override suspend fun clear(lessonId: String) {
        saved.remove(lessonId)
    }
}
