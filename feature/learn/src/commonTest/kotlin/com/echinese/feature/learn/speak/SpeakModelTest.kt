package com.echinese.feature.learn.speak

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.course.SectionKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * RV-03 口语 Tab 的单测：
 * - 情景对话按课程大纲的单元 / 话题分组，标题取考纲 Topic，没有话题时用单元标题；
 * - 没有 dialogue 环节的课 / 单元不出现；同一话题的多个单元合并；
 * - 默认级别、级别切换；仓库缺数据时降级为空态；文案表三语完整。
 */
class SpeakModelTest {

    @Test
    fun 话题按单元顺序分组并取考纲标题() {
        val topics = speakTopics(speakOutline, speakTopicPoints)

        assertEquals(listOf("T-3-自我介绍", "T-3-饮食", "T-3-出行"), topics.map { it.id })
        assertEquals(
            listOf("Perkenalan diri", "Makan", "Bepergian"),
            topics.map { it.title[Langs.ID] },
        )
        assertEquals(
            listOf("L-3-01", "L-3-02", "L-3-03"),
            topics.first().dialogues.map { it.lessonId },
        )
        assertEquals("Hello", topics.first().dialogues.first().title[Langs.EN])
        assertEquals(
            "Hari pertama sekolah, dua siswa baru bertemu.",
            topics.first().dialogues.first().scene[Langs.ID],
        )
    }

    @Test
    fun 组的时长是组内对话环节时长之和() {
        val topics = speakTopics(speakOutline, speakTopicPoints)

        assertEquals(12, topics.first().minutes, "3 个对话 × 4 分钟")
        assertEquals(4, topics.first().dialogues.first().minutes)
    }

    @Test
    fun 单元没有话题Id时用单元标题当话题() {
        val outline = speakOutline.copy(
            units = speakOutline.units.map { unit ->
                if (unit.id == "U-3-3") {
                    unit.copy(
                        title = speakLocalized("Perjalanan", "Travel", "旅行"),
                        topicIds = emptyList(),
                    )
                } else {
                    unit
                }
            },
        )

        val topics = speakTopics(outline, speakTopicPoints)

        assertEquals(3, topics.size)
        assertEquals("unit:U-3-3", topics.last().id)
        assertEquals("Perjalanan", topics.last().title[Langs.ID])
        assertEquals(3, topics.last().dialogues.size)
    }

    @Test
    fun 话题Id在考纲里找不到时退回单元标题() {
        val outline = speakOutline.copy(
            units = speakOutline.units.map { unit ->
                if (unit.id == "U-3-2") unit.copy(title = speakLocalized("Makan malam", "Dinner", "晚饭"), topicIds = listOf("T-9-missing")) else unit
            },
        )

        val topics = speakTopics(outline, speakTopicPoints)

        assertEquals("unit:U-3-2", topics[1].id)
        assertEquals("Makan malam", topics[1].title[Langs.ID])
    }

    @Test
    fun 没有对话环节的课不出现() {
        val outline = speakOutline.copy(
            units = speakOutline.units.map { unit ->
                if (unit.id == "U-3-1") {
                    unit.copy(
                        lessons = unit.lessons + speakLesson(
                            10, "Hanya kosakata", "Words only", "只有生词",
                            "Latihan kosakata saja.", "Vocabulary only.", "只学生词。",
                            withDialogue = false,
                        ),
                    )
                } else {
                    unit
                }
            },
        )

        val topics = speakTopics(outline, speakTopicPoints)

        assertEquals(3, topics.first().dialogues.size, "没有 dialogue 环节的课被排除")
    }

    @Test
    fun 没有对话的单元整组不出现() {
        val outline = speakOutline.copy(
            units = speakOutline.units.map { unit ->
                if (unit.id == "U-3-1") {
                    unit.copy(lessons = unit.lessons.map { it.copy(sections = it.sections.filter { section -> section.kind != SectionKind.DIALOGUE }) })
                } else {
                    unit
                }
            },
        )

        val topics = speakTopics(outline, speakTopicPoints)

        assertEquals(listOf("T-3-饮食", "T-3-出行"), topics.map { it.id })
    }

    @Test
    fun 同一话题的多个单元合并成一组() {
        val outline = speakOutline.copy(
            units = speakOutline.units.map { unit ->
                if (unit.id == "U-3-2") unit.copy(topicIds = listOf("T-3-自我介绍")) else unit
            },
        )

        val topics = speakTopics(outline, speakTopicPoints)

        assertEquals(2, topics.size)
        assertEquals(6, topics.first().dialogues.size)
        assertEquals(listOf("L-3-01", "L-3-02", "L-3-03", "L-3-04", "L-3-05", "L-3-06"), topics.first().dialogues.map { it.lessonId })
    }

    @Test
    fun 大纲为空时没有话题() {
        assertEquals(emptyList(), speakTopics(null, speakTopicPoints))
    }

    @Test
    fun 默认级别按目标级别并回退到不超过目标的最高级别() {
        assertEquals(3, defaultSpeakLevel(3, listOf(1, 3)))
        assertEquals(1, defaultSpeakLevel(1, listOf(1, 3)))
        assertEquals(1, defaultSpeakLevel(2, listOf(1, 3)))
        assertEquals(3, defaultSpeakLevel(9, listOf(1, 3)))
        assertEquals(5, defaultSpeakLevel(5, emptyList()))
    }

    @Test
    fun 级别切换在可用级别之间循环() {
        assertEquals(3, nextSpeakLevel(listOf(1, 3), 1))
        assertEquals(1, nextSpeakLevel(listOf(1, 3), 3))
        assertEquals(1, nextSpeakLevel(listOf(1, 3), 9))
    }

    @Test
    fun 模型按目标级别加载话题() = runTest {
        val state = SpeakModel(speakRepositories()).state.first { it.loaded }

        assertEquals(3, state.level)
        assertEquals(listOf(3), state.levels)
        assertEquals("hsk3", state.courseId)
        assertEquals(3, state.topics.size)
        assertEquals(9, state.dialogueCount)
    }

    @Test
    fun 没有目标时整页引导() = runTest {
        val state = SpeakModel(speakRepositories(goal = null)).state.first { it.loaded }

        assertTrue(state.goalMissing)
        assertTrue(state.topics.isEmpty())
    }

    @Test
    fun 没有课程时降级为空态不崩溃() = runTest {
        val state = SpeakModel(speakRepositories(course = null)).state.first { it.loaded }

        assertTrue(state.topics.isEmpty())
        assertEquals("", state.courseId)
    }

    @Test
    fun 文案表三语完整() {
        assertEquals(emptyList<String>(), SpeakStrings.problems())
    }
}
