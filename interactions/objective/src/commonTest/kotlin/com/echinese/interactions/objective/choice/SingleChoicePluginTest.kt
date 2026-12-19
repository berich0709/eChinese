package com.echinese.interactions.objective.choice

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** U-18 单选：点选即交，标准答案（选项 id）转成选项文字。 */
class SingleChoicePluginTest {
    private fun textOption(id: String, text: String, pinyin: String? = null) = buildJsonObject {
        put("id", id)
        put("render", "text")
        put("text", text)
        if (pinyin != null) put("pinyin", pinyin)
    }

    private fun imageOption(id: String, label: String? = null, alt: JsonElement? = null) = buildJsonObject {
        put("id", id)
        put("render", "image")
        if (label != null) put("label", label)
        if (alt != null) put("alt", alt)
    }

    private fun payload(vararg options: JsonObject) = buildJsonObject {
        // 旧课程包里的 layout / columns：插件忽略，统一按列表画（XLG-CS-3）。
        put("layout", "grid2")
        put("options", buildJsonArray { options.forEach { add(it) } })
    }

    /** 与 core/model/src/commonTest/resources/steps/single_choice.json 同构。 */
    private val sample = SingleChoice.decode(
        payload(
            textOption("a", "米饭", "mǐfàn"),
            textOption("b", "菜单", "càidān"),
            textOption("c", "服务员", "fúwùyuán"),
            textOption("d", "茶", "chá"),
        ),
    )

    /** 与 single_choice_tone.json 同构：声调选项只有 label，没有 text。 */
    private val tone = SingleChoice.decode(
        payload(
            buildJsonObject {
                put("id", "t1")
                put("render", "tone")
                put("label", "chā")
            },
            buildJsonObject {
                put("id", "t2")
                put("render", "tone")
                put("label", "chá")
            },
        ),
    )

    @Test
    fun 单选点选即交() {
        assertTrue(SingleChoice.submitOnSelect)
    }

    @Test
    fun 标准答案转成选项文字并带拼音() {
        assertEquals("菜单 càidān", SingleChoice.answerText(sample, JsonPrimitive("b")))
        assertEquals("米饭 mǐfàn", SingleChoice.answerText(sample, JsonPrimitive("a")))
    }

    @Test
    fun 声调选项用label() {
        assertEquals("chá", SingleChoice.answerText(tone, JsonPrimitive("t2")))
    }

    @Test
    fun 图片选项用label或alt_没有就返回null() {
        val labelled = SingleChoice.decode(
            payload(
                imageOption("a", label = "noodle"),
                imageOption("b", alt = JsonPrimitive("tea")),
                imageOption("c", alt = buildJsonObject { put("id", "nasi"); put("en", "rice") }),
                imageOption("d"),
            ),
        )
        assertEquals("noodle", SingleChoice.answerText(labelled, JsonPrimitive("a")))
        assertEquals("tea", SingleChoice.answerText(labelled, JsonPrimitive("b")))
        assertEquals("nasi", SingleChoice.answerText(labelled, JsonPrimitive("c")))
        assertNull(SingleChoice.answerText(labelled, JsonPrimitive("d")))
    }

    @Test
    fun 坏数据返回null不崩溃() {
        assertNull(SingleChoice.answerText(sample, JsonNull))
        assertNull(SingleChoice.answerText(sample, JsonObject(emptyMap())))
        assertNull(SingleChoice.answerText(sample, buildJsonArray { add(JsonPrimitive("b")) }))
        assertNull(SingleChoice.answerText(sample, JsonPrimitive(7)))
        assertNull(SingleChoice.answerText(sample, JsonPrimitive("unknown")))
    }

    @Test
    fun 选项feedback按讲解语言取_坏数据返回null() {
        val option = buildJsonObject {
            put("id", "a")
            put(
                "feedback",
                buildJsonObject {
                    put("id", "「老师好」adalah sapaan sopan.")
                    put("en", "「老师好」 is a polite greeting.")
                },
            )
        }
        assertEquals("「老师好」adalah sapaan sopan.", optionFeedbackText(option, "id"))
        assertEquals("「老师好」 is a polite greeting.", optionFeedbackText(option, "en"))
        assertEquals("「老师好」adalah sapaan sopan.", optionFeedbackText(option, "zh"))
        assertNull(optionFeedbackText(buildJsonObject { put("id", "a") }, "id"))
        assertNull(optionFeedbackText(buildJsonObject { put("feedback", JsonPrimitive("oops")) }, "id"))
        assertNull(
            optionFeedbackText(
                buildJsonObject { put("feedback", buildJsonObject { put("id", "  ") }) },
                "id",
            ),
        )
    }
}
