package com.echinese.core.data.settings

import com.echinese.core.data.api.LessonResume
import com.echinese.core.data.api.LessonResumeStore
import com.echinese.core.data.db.EchineseDb

/** 课时断点存在 kv 表：键 resume/<lessonId>，值「步骤下标|统计 JSON」。 */
class DbResumeStore(private val db: EchineseDb) : LessonResumeStore {
    override suspend fun save(lessonId: String, stepIndex: Int, statsJson: String) {
        db.kvQueries.put(key(lessonId), "$stepIndex|$statsJson")
    }

    override suspend fun load(lessonId: String): LessonResume? {
        val raw = db.kvQueries.get(key(lessonId)).executeAsOneOrNull() ?: return null
        val index = raw.substringBefore('|').toIntOrNull() ?: return null
        return LessonResume(lessonId, index, raw.substringAfter('|', ""))
    }

    override suspend fun clear(lessonId: String) {
        db.kvQueries.remove(key(lessonId))
    }

    private fun key(lessonId: String) = "resume/$lessonId"
}
