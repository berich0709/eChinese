package com.echinese.engine.lesson

import com.echinese.core.model.content.Lesson
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/**
 * 从断点续播：只取 [fromIndex] 及之后的步骤，课时 id、标题等不变。
 * 宿主拿到返回值后照常新建 [LessonSession]，播放器不需要知道这是半节课。
 * [fromIndex] 小于等于 0 时原样返回；超过最后一步时返回空步骤（宿主应先清掉无效断点）。
 */
fun resumeLesson(lesson: Lesson, fromIndex: Int): Lesson {
    if (fromIndex <= 0) return lesson
    return lesson.copy(steps = lesson.steps.drop(fromIndex))
}

/**
 * 断点里保存的已答统计。退出时把当前会话的统计合进去；下次完成整课时再合回 [LessonState]，
 * 这样完成页的正确率 / XP 包含断点之前答过的题。
 *
 * 只保存跨平台可序列化的基础类型，不存插件的临时作答；解析失败时按全零处理，不崩溃。
 */
data class LessonResumeStats(
    val answered: Int = 0,
    val correct: Int = 0,
    val xp: Int = 0,
) {
    /** 把断点统计加到本次会话的状态上（完成页用）。 */
    fun merge(state: LessonState): LessonState = state.copy(
        answered = answered + state.answered,
        correct = correct + state.correct,
        xp = xp + state.xp,
    )

    /** 退出时保存的统计：断点里已有的 + 本次会话的。 */
    fun plus(state: LessonState): LessonResumeStats = LessonResumeStats(
        answered = answered + state.answered,
        correct = correct + state.correct,
        xp = xp + state.xp,
    )

    fun toJson(): String = buildJsonObject {
        put("answered", answered)
        put("correct", correct)
        put("xp", xp)
    }.toString()

    companion object {
        val Empty = LessonResumeStats()

        /** 宽容解析：坏的 JSON、缺字段、负数都降级为 0，不阻塞续播。 */
        fun fromJson(raw: String): LessonResumeStats {
            val obj = try {
                Json.parseToJsonElement(raw) as? JsonObject
            } catch (_: Exception) {
                null
            } ?: return Empty
            fun value(key: String): Int =
                (obj[key] as? JsonPrimitive)?.intOrNull?.coerceAtLeast(0) ?: 0
            return LessonResumeStats(
                answered = value("answered"),
                correct = value("correct"),
                xp = value("xp"),
            )
        }
    }
}
