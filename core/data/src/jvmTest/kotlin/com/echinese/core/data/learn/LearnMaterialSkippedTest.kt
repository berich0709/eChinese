package com.echinese.core.data.learn

import com.echinese.core.data.content.PerfLog
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.platform.fake.RecordingAnalytics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * CC-0 ②b（FX-5 评审 C2）：题目材料（materials / shared / stem.content）里不认识的组件也走跳过汇总。
 * 夹具 xlg-cc0-entry.json 按后端 specs 的题组模板（shared 一份文字材料 + 两道单选）构造，
 * 并放入没注册的组件、缺媒体的图片、未知类型的内容组件。
 */
class LearnMaterialSkippedTest {

    private val fixture = EJson.decodeFromString(
        CourseDocument.serializer(),
        LearnSamples.text("xlg-cc0-entry.json"),
    )

    private fun convert(): LearnLessonConversion = fixture.convertLesson(
        lessonId = LESSON,
        version = learnVersionInt(LearnSamples.VERSION),
        mediaUrl = { "https://cdn.test/media/$it" },
        knowledge = emptyMap(),
        uiLang = { Langs.ZH },
    ) ?: error("lesson $LESSON not found")

    @Test
    fun 材料里的未知组件与缺字段都进跳过汇总() {
        val conversion = convert()
        assertEquals(
            listOf(
                LearnSkippedComponent("ci_cc0s1x000000", "drag-drop", LearnSkipReason.UnknownType),
                LearnSkippedComponent("ci_cc0q1m100000", "image", LearnSkipReason.MissingField),
                LearnSkippedComponent("ci_cc0q1m200000", "marquee", LearnSkipReason.UnknownType),
                LearnSkippedComponent("ci_cc0q2c000000", "drag-drop", LearnSkipReason.UnknownType),
            ),
            conversion.skipped,
        )
        val items = conversion.lesson.sections.single().items
        assertEquals(listOf("q_cc0q10000000", "q_cc0q20000000"), items.map { it.id })
        assertTrue(items.all { it.type == "single_choice" })
        // 共享材料只转一次：未知的 shared 组件跳过，剩下的文字材料作为题组共享的一份。
        val groups = items.map { it.group ?: error("题组信息缺失") }
        assertEquals(listOf(GROUP, GROUP), groups.map { it.id })
        assertEquals(listOf(0, 1), groups.map { it.index })
        assertEquals(listOf(2, 2), groups.map { it.count })
        val shared = groups.first().shared
        assertEquals(1, shared.size)
        assertEquals("passage", shared.single().type)
        assertTrue(groups.all { it.shared == shared })
        // 题目的材料 / 内容组件里坏掉的跳过，好的才会进题干；这份夹具里题干为空。
        assertTrue(items.all { it.stem.isEmpty() })
        // 提示照常透传。
        assertEquals(listOf("看第一句。"), items.first().hints.map { it[Langs.ZH] })
        assertTrue(items.last().hints.isEmpty())
    }

    @Test
    fun 材料里跳过的组件同样进调试日志和埋点() {
        val logs = mutableListOf<String>()
        val analytics = RecordingAnalytics()
        reportSkippedComponents(
            perf = PerfLog { message -> logs += message },
            analytics = analytics,
            courseId = COURSE_ID,
            lessonId = LESSON,
            skipped = convert().skipped,
        )
        assertTrue(
            "learn skipped lesson=$LESSON count=4 [drag-drop:unknown-type, image:missing-field, " +
                "marquee:unknown-type, drag-drop:unknown-type]" in logs,
            "调试日志要包含材料里被跳过的组件：$logs",
        )
        val events = analytics.events.filter { it.first == LEARN_CONTENT_SKIPPED_EVENT }
        assertEquals(4, events.size)
        assertEquals(
            listOf(
                "drag-drop" to "unknown-type",
                "image" to "missing-field",
                "marquee" to "unknown-type",
                "drag-drop" to "unknown-type",
            ),
            events.map { it.second["type"] to it.second["reason"] },
        )
    }

    @Test
    fun 作答被跳过时题干与材料里的未知组件同样上报() {
        val doc = CourseDocument(
            id = "cr_cc0badanswer",
            outline = listOf(
                CourseOutlineNode.LessonNode(
                    LessonDocument(
                        id = "ls_cc0badanswer",
                        sections = listOf(
                            SectionDocument(
                                id = "se_cc0badanswer",
                                items = listOf(
                                    QuestionDocument(
                                        id = "q_cc0badanswer",
                                        stem = StemDocument(
                                            content = ComponentInstance(id = "ci_badcontent", type = "marquee"),
                                        ),
                                        materials = listOf(
                                            ComponentInstance(id = "ci_badmaterials", type = "marquee"),
                                        ),
                                        answer = ComponentInstance(id = "ci_badanswer", type = "match"),
                                    ),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )
        val conversion = doc.convertLesson(
            lessonId = "ls_cc0badanswer",
            version = 1,
            mediaUrl = { "https://cdn.test/media/$it" },
            knowledge = emptyMap(),
            uiLang = { Langs.ZH },
        ) ?: error("lesson not found")
        assertTrue(conversion.lesson.sections.single().items.isEmpty())
        assertEquals(
            listOf(
                LearnSkippedComponent("ci_badcontent", "marquee", LearnSkipReason.UnknownType),
                LearnSkippedComponent("ci_badmaterials", "marquee", LearnSkipReason.UnknownType),
                LearnSkippedComponent("ci_badanswer", "match", LearnSkipReason.MissingField),
            ),
            conversion.skipped,
        )
    }

    private companion object {
        const val COURSE_ID = "cr_cc0groupcourse"
        const val LESSON = "ls_cc0l100000000"
        const val GROUP = "gr_cc0g100000000"
    }
}
