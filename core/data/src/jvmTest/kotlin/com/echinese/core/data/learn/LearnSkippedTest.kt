package com.echinese.core.data.learn

import com.echinese.core.data.api.LearnContentApi
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.study.ContentPlayRepository
import com.echinese.core.data.study.FakeCourses
import com.echinese.core.data.study.PLAY_DATE
import com.echinese.core.data.study.testSyllabus
import com.echinese.core.data.study.todayStudy
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.learn.LearnCatalogCourse
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.platform.fake.RecordingAnalytics
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * FX-5：认不出的后端组件 / 字段结构不再静默丢弃。
 *
 * 夹具 xlg-fx5-entry.json 按后端 specs 的样例构造：新匹配（candidates + rows，version 仍是 1）
 * 取自 packages/edu/specs/src/specs/match.test.ts，cloze 新版（bank / mode=bank / example）取自 cloze.ts，
 * 旧版 match（left / right / pairs）取自 resources/learn-v5 的真实预发样例；另外放入未注册类型、
 * 版本过高与缺必需字段的组件，以及一节全部步骤都被跳过的课。
 * CC-1 之后新版匹配（candidates + rows）可以播放；只有缺正确候选的新配对仍按缺字段跳过。
 */
class LearnSkippedTest {

    private val fixture = EJson.decodeFromString(
        CourseDocument.serializer(),
        LearnSamples.text("xlg-fx5-entry.json"),
    )

    @Test
    fun 未知组件_过高版本_新旧match与新版cloze都给出跳过原因() {
        val conversion = fixture.convertLesson(
            lessonId = LESSON_MIXED,
            version = learnVersionInt(LearnSamples.VERSION),
            mediaUrl = { "https://cdn.test/media/$it" },
            knowledge = emptyMap(),
            uiLang = { Langs.ZH },
        ) ?: error("lesson $LESSON_MIXED not found")

        assertEquals(
            listOf(
                LearnSkippedComponent("ci_fx5c1x000000", "drag-drop", LearnSkipReason.UnknownType),
                LearnSkippedComponent("ci_fx5c1v200000", "choice", LearnSkipReason.UnsupportedVersion),
                LearnSkippedComponent("ci_fx5c1cbank00", "cloze", LearnSkipReason.UnknownStructure),
                LearnSkippedComponent("ci_fx5q2a000000", "image", LearnSkipReason.MissingField),
            ),
            conversion.skipped,
        )
        // 旧版 match 与 CC-1 新版 match（candidates + rows）都能播放；其余的坏组件不影响同环节其它步骤。
        assertEquals(
            listOf("cd_fx5c10000000", "ci_fx5c1mnew000", "q_fx5q10000000"),
            conversion.lesson.sections.single().items.map { it.id },
        )
        assertEquals(
            listOf("explain_card", "match", "match"),
            conversion.lesson.sections.single().items.map { it.type },
        )
        assertEquals("rows", conversion.lesson.sections.single().items[1].payload.string("layout"))
    }

    @Test
    fun 全部步骤被跳过的课转成空步骤课时走RB3空态() = runTest {
        val conversion = fixture.convertLesson(
            lessonId = LESSON_EMPTY,
            version = learnVersionInt(LearnSamples.VERSION),
            mediaUrl = { "https://cdn.test/media/$it" },
            knowledge = emptyMap(),
            uiLang = { Langs.ZH },
        ) ?: error("lesson $LESSON_EMPTY not found")

        assertTrue(conversion.lesson.sections.flatMap { it.items }.isEmpty())
        assertEquals(
            listOf(LearnSkippedComponent("ci_fx5q3a000000", "match", LearnSkipReason.MissingField)),
            conversion.skipped,
        )
        // RB-3：课时宿主只看到 0 步的 Lesson，显示「本课暂无可学内容」空态，不创建空播放器。
        val play = ContentPlayRepository(
            FakeCourses(lessons = mapOf(conversion.lesson.id to conversion.lesson)),
            testSyllabus(),
            todayStudy(TodayPlan(date = PLAY_DATE, minutes = 0)),
        )
        val lesson = play.lesson(PlayIds.lesson(conversion.lesson.id)) ?: error("lesson not assembled")
        assertTrue(lesson.steps.isEmpty())
    }

    @Test
    fun 课时转换有跳过时打调试日志并逐条发埋点() = runTest {
        val logs = mutableListOf<String>()
        val analytics = RecordingAnalytics()
        val content = LearnCourseContent(
            remote = FixtureLearnContentApi(),
            fallback = MockContentApi(),
            localSlots = mapOf("1/exam" to COURSE_ID),
            uiLang = { Langs.ZH },
            perf = { logs += it },
            analytics = analytics,
        )

        val lesson = content.lesson(LESSON_MIXED) ?: error("lesson not converted")
        assertEquals(
            listOf("cd_fx5c10000000", "ci_fx5c1mnew000", "q_fx5q10000000"),
            lesson.sections.single().items.map { it.id },
        )
        assertTrue(
            "learn skipped lesson=$LESSON_MIXED count=4 " +
                "[drag-drop:unknown-type, choice:unsupported-version, " +
                "cloze:unknown-structure, image:missing-field]" in logs,
            "调试日志要按 lesson=<id> count=N [type:reason, …] 记录：$logs",
        )
        val events = analytics.events.filter { it.first == LEARN_CONTENT_SKIPPED_EVENT }
        assertEquals(4, events.size)
        assertEquals(
            listOf(
                "drag-drop" to "unknown-type",
                "choice" to "unsupported-version",
                "cloze" to "unknown-structure",
                "image" to "missing-field",
            ),
            events.map { it.second["type"] to it.second["reason"] },
        )
        assertTrue(events.all { it.second["courseId"] == COURSE_ID && it.second["lessonId"] == LESSON_MIXED })

        // 整节课全跳过：仍然返回课时（不崩），宿主按 0 步显示 RB-3 空态。
        val empty = content.lesson(LESSON_EMPTY) ?: error("all-skipped lesson not converted")
        assertTrue(empty.sections.flatMap { it.items }.isEmpty())
    }

    /** 回放夹具课程文档的假后端（不联网）。 */
    private inner class FixtureLearnContentApi : LearnContentApi {
        private val course = LearnCatalogCourse(
            courseId = COURSE_ID,
            packId = PACK_ID,
            subject = "zh",
            title = "FX-5",
            contentVersion = CONTENT_VERSION,
            contentHash = "sha256:" + "0".repeat(64),
        )

        override suspend fun catalog(subject: String): List<LearnCatalogCourse> = listOf(course)

        override suspend fun catalogCourse(courseId: String): LearnCatalogCourse? =
            course.takeIf { it.courseId == courseId }

        override suspend fun manifest(packId: String, contentVersion: String): JsonObject = buildJsonObject {
            put("schemaVersion", JsonPrimitive(5))
            put("kind", JsonPrimitive("course"))
            put("visibility", JsonPrimitive("public"))
            put("packId", JsonPrimitive(PACK_ID))
            put("documentId", JsonPrimitive(COURSE_ID))
            put("contentVersion", JsonPrimitive(CONTENT_VERSION))
            put("contentSchemaVersion", JsonPrimitive(2))
            put("subject", JsonPrimitive("zh"))
            put("components", buildJsonArray {})
            put(
                "artifacts",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("role", JsonPrimitive("entry"))
                            put("path", JsonPrimitive("entry.json"))
                            put("hash", JsonPrimitive("sha256:" + "0".repeat(64)))
                            put("bytes", JsonPrimitive(1))
                        },
                    )
                },
            )
            put("media", buildJsonArray {})
            put("hashAlgorithm", JsonPrimitive("sha256"))
            put("hash", JsonPrimitive("sha256:" + "0".repeat(64)))
        }

        override suspend fun entry(packId: String, contentVersion: String): JsonObject = EJson.decodeFromString(
            JsonObject.serializer(),
            LearnSamples.text("xlg-fx5-entry.json"),
        )

        override suspend fun knowledge(packId: String, contentVersion: String): JsonObject? = null

        override fun mediaUrl(packId: String, contentVersion: String, assetId: String): String =
            "https://cdn.test/media/$assetId"
    }

    private companion object {
        const val COURSE_ID = "cr_fx5skipcourse"
        const val PACK_ID = "pack-fx5"
        const val CONTENT_VERSION = "0.1.0"
        const val LESSON_MIXED = "ls_fx5l100000000"
        const val LESSON_EMPTY = "ls_fx5l200000000"
    }
}
