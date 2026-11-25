package com.echinese.core.data.study

import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.Word
import com.echinese.core.model.v2.CourseLesson
import com.echinese.core.model.v2.Material
import com.echinese.core.model.v2.PlayIds
import com.echinese.core.model.v2.SectionKind
import com.echinese.core.model.v2.TodayPlanV2
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/* 课 / 单环节 → 播放步骤（顺序、展示步骤、语法讲解卡、词卡填充、常错）。
 * 通过旧容器兼容层 V2CourseBridge 调用 [LessonAssembler]；旧容器在 W-08 删除，这里同时覆盖它的 v1 回退。 */
class LessonAssemblerTest {

    private fun bridge(
        lesson: CourseLesson = playLesson(),
        plan: TodayPlanV2 = TodayPlanV2(date = PLAY_DATE, minutes = 0),
    ): V2CourseBridge = V2CourseBridge(RecordingCourses(), playRepositories(plan, lesson))

    @Test
    fun 整课按环节顺序展开_每步带所属环节() = runTest {
        val playId = PlayIds.lesson("L-3-04")
        val lesson = bridge().lesson(playId)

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
        val lesson = bridge().lesson(playId)

        assertEquals(playId, lesson.id)
        assertEquals(listOf("explain_card", "fill_blank"), lesson.steps.map { it.type })
        assertTrue(lesson.steps.all { it.section == SectionKind.GRAMMAR })
    }

    @Test
    fun 课文环节先插dialogue步骤_带课文考点() = runTest {
        val step = bridge().lesson(PlayIds.lesson("L-3-04")).steps.first()

        assertEquals("dialogue", step.type)
        assertEquals(SectionKind.DIALOGUE, step.section)
        assertEquals(listOf("W-1"), step.knowledge)
        assertEquals(dialogueMaterial, EJson.decodeFromJsonElement(Material.serializer(), step.payload))
    }

    @Test
    fun 语法环节生成V07格式的讲解卡() = runTest {
        val step = bridge().lesson(PlayIds.lesson("L-3-04")).steps.first { it.type == "explain_card" }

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
        val step = bridge().lesson(PlayIds.lesson("L-3-04", SectionKind.WORDS))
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
        val step = bridge(playLesson(wordPayload = custom))
            .lesson(PlayIds.lesson("L-3-04", SectionKind.WORDS))
            .steps
            .first { it.type == "word_card" }

        assertEquals(custom, step.payload)
    }

    @Test
    fun 作答题的常错取语法考点并过滤受众() = runTest {
        val lesson = bridge().lesson(PlayIds.lesson("L-3-04"))

        val fill = lesson.steps.first { it.type == "fill_blank" }
        assertEquals(listOf("我要一茶。", "我要杯一茶。"), fill.pitfalls.map { it.wrong })
        assertEquals("漏了量词", fill.pitfalls.first().note[Langs.ZH])

        // 练习题的辅考点 G-2 也有常错；主考点 W-1 没有。
        val multi = lesson.steps.first { it.type == "multi_choice" }
        assertEquals(listOf("我书"), multi.pitfalls.map { it.wrong })

        assertTrue(lesson.steps.first { it.type == "word_card" }.pitfalls.isEmpty(), "展示类步骤不带常错")
    }

    @Test
    fun 非v2播放id交给delegate() = runTest {
        val delegate = RecordingCourses(Lesson(id = "ls-u3l3", title = LocalizedText.of(Langs.ZH to "旧课")))
        val bridge = V2CourseBridge(delegate, playRepositories())

        val lesson = bridge.lesson("ls-u3l3")

        assertSame(delegate.v1Lesson, lesson)
        assertEquals("ls-u3l3", delegate.requestedLessonId)
        bridge.completeNode("hsk1", "u1l1", 3)
        assertEquals(Triple("hsk1", "u1l1", 3), delegate.completedNode)
        assertTrue(bridge.courses("hsk1").first().isEmpty())
        assertEquals("hsk1", bridge.tree("hsk1").first().courseId)
    }
}

private fun JsonObject.string(key: String): String = getValue(key).jsonPrimitive.content
