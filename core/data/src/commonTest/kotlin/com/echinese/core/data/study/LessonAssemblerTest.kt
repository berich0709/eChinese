package com.echinese.core.data.study

import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.Word
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.Material
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.study.TodayPlan
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/* 课 / 单环节 → 播放步骤（顺序、展示步骤、语法讲解卡、词卡填充、常错）。
 * 通过唯一播放入口 [ContentPlayRepository] 调用 [LessonAssembler]（W-08 删掉旧容器兼容层后仍覆盖整条链路）。 */
class LessonAssemblerTest {

    private fun play(
        lesson: CourseLesson = playLesson(),
        plan: TodayPlan = TodayPlan(date = PLAY_DATE, minutes = 0),
    ): ContentPlayRepository {
        val repos = playRepositories(plan, lesson)
        return ContentPlayRepository(repos.courses, repos.syllabus, repos.study)
    }

    /** 取一节课；测试只关心内容，取不到（null）直接失败。 */
    private suspend fun lessonOf(
        playId: String,
        lesson: CourseLesson = playLesson(),
        plan: TodayPlan = TodayPlan(date = PLAY_DATE, minutes = 0),
    ): Lesson = assertNotNull(play(lesson, plan).lesson(playId))

    @Test
    fun 整课按环节顺序展开_每步带所属环节() = runTest {
        val playId = PlayIds.lesson("L-3-04")
        val lesson = lessonOf(playId)

        assertEquals(playId, lesson.id, "课时 id 保持播放 id")
        assertEquals("在饭馆", lesson.title[Langs.ZH])
        assertEquals(
            listOf(
                "dialogue",
                "true_false",
                "word_card",
                "single_choice",
                "explain_card",
                "fill_blank",
                "multi_choice",
                "single_choice",
            ),
            lesson.steps.map { it.type },
        )
        assertEquals(
            listOf("dialogue", "dialogue", "words", "words", "grammar", "grammar", "practice", "quiz"),
            lesson.steps.map { it.section },
        )
        // 展示步骤（课文 / 语法讲解）没有 itemId，题目按内容顺序排。
        assertEquals(
            listOf("it-3-04-01", "it-3-04-02", "it-3-04-03", "it-3-04-04", "it-3-04-05", "it-3-04-06"),
            lesson.steps.mapNotNull { it.itemId },
        )
    }

    @Test
    fun 单环节只展开该环节() = runTest {
        val playId = PlayIds.lesson("L-3-04", SectionKind.GRAMMAR)
        val lesson = lessonOf(playId)

        assertEquals(playId, lesson.id)
        assertEquals(listOf("explain_card", "fill_blank"), lesson.steps.map { it.type })
        assertTrue(lesson.steps.all { it.section == SectionKind.GRAMMAR })
    }

    @Test
    fun 课文环节先插dialogue步骤_带课文考点() = runTest {
        val step = lessonOf(PlayIds.lesson("L-3-04")).steps.first()

        assertEquals("dialogue", step.type)
        assertEquals(SectionKind.DIALOGUE, step.section)
        assertEquals(listOf("W-1"), step.knowledge)
        assertEquals(dialogueMaterial, EJson.decodeFromJsonElement(Material.serializer(), step.payload))
    }

    @Test
    fun 语法环节生成V07格式的讲解卡() = runTest {
        val step = lessonOf(PlayIds.lesson("L-3-04")).steps.first { it.type == "explain_card" }

        assertEquals(SectionKind.GRAMMAR, step.section)
        assertEquals(
            "量词",
            EJson.decodeFromJsonElement(LocalizedText.serializer(), step.payload.getValue("title"))[Langs.ZH],
        )
        val blocks = step.payload.getValue("blocks").jsonArray.map { it.jsonObject }
        assertEquals(
            listOf("badge", "pattern", "p", "contrast", "pitfall", "pitfall", "example"),
            blocks.map { it.string("type") },
        )
        assertEquals("数词 + 量词 + 名词", blocks[1].string("text"))
        assertEquals(
            "HSK 3 · 语法",
            EJson.decodeFromJsonElement(LocalizedText.serializer(), blocks[0].getValue("text"))[Langs.ZH],
        )
        assertEquals(
            "数词后要加量词。",
            EJson.decodeFromJsonElement(LocalizedText.serializer(), blocks[2].getValue("text"))[Langs.ZH],
        )
        assertEquals(
            "对比印尼语",
            EJson.decodeFromJsonElement(LocalizedText.serializer(), blocks[3].getValue("title"))[Langs.ZH],
        )
        // audience = en 的常错不进入印尼学员的卡片。
        assertEquals("我要一茶。", blocks[4].string("wrong"))
        assertEquals("我要杯一茶。", blocks[5].string("wrong"))
        assertEquals("一杯茶", blocks[6].getValue("chars").jsonArray.joinToString("") { it.jsonObject.string("c") })
        assertEquals(
            "segelas teh",
            EJson.decodeFromJsonElement(LocalizedText.serializer(), blocks[6].getValue("translation"))[Langs.ID],
        )
        assertEquals("tts:一杯茶", blocks[6].getValue("audio").jsonObject.string("url"))
    }

    @Test
    fun word_card空payload按WordPoint填充() = runTest {
        val step = lessonOf(PlayIds.lesson("L-3-04", SectionKind.WORDS))
            .steps
            .first { it.type == "word_card" }
        val word = EJson.decodeFromJsonElement(Word.serializer(), step.payload.getValue("word").jsonObject)

        assertEquals("W-1", word.id)
        assertEquals("菜单", word.hanzi)
        assertEquals("càidān", word.pinyin)
        assertEquals("menu", word.meaning[Langs.ID])
        assertEquals("名词", word.partOfSpeech?.get(Langs.ZH))
        assertEquals("HSK 2", word.hskLevel)
        assertEquals("tts:菜单", word.audio?.url)
        val example = word.examples.single()
        assertEquals(listOf("菜", "单", "。"), example.chars.map { it.c })
        assertEquals("Menunya di sini.", example.translation?.get(Langs.ID))
        assertEquals("tts:菜单在这儿。", example.audio?.url)
    }

    @Test
    fun word_card已有payload时不覆盖() = runTest {
        val custom = buildJsonObject {
            put(
                "word",
                buildJsonObject {
                    put("id", "custom")
                    put("hanzi", "自定义")
                    put("pinyin", "zìdìngyì")
                    put("meaning", buildJsonObject { put("zh", "自定义") })
                },
            )
        }
        val step = lessonOf(PlayIds.lesson("L-3-04", SectionKind.WORDS), playLesson(wordPayload = custom))
            .steps
            .first { it.type == "word_card" }

        assertEquals(custom, step.payload)
    }

    @Test
    fun 作答题的常错取语法考点并过滤受众() = runTest {
        val lesson = lessonOf(PlayIds.lesson("L-3-04"))

        val fill = lesson.steps.first { it.type == "fill_blank" }
        assertEquals(listOf("我要一茶。", "我要杯一茶。"), fill.pitfalls.map { it.wrong })
        assertEquals("漏了量词", fill.pitfalls.first().note[Langs.ZH])

        // 练习题的辅考点 G-2 也有常错；主考点 W-1 没有。
        val multi = lesson.steps.first { it.type == "multi_choice" }
        assertEquals(listOf("我书"), multi.pitfalls.map { it.wrong })

        assertTrue(lesson.steps.first { it.type == "word_card" }.pitfalls.isEmpty(), "展示类步骤不带常错")
    }

}

private fun JsonObject.string(key: String): String = getValue(key).jsonPrimitive.content
