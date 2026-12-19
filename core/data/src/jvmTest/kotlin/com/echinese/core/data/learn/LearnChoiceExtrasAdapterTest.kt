package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.course.Item
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * XLG-CC-6 choice 适配：选项 feedback 原样透传（LocalizedText）、selectCount 写进 multi_choice payload；
 * selectCount 缺失 / 非法时不写（保持不限选）。夹具 xlg-cc6-entry.json 按后端 choice.ts / choice.test.ts 样例构造。
 */
class LearnChoiceExtrasAdapterTest {
    private val version = learnVersionInt(LearnSamples.VERSION)
    private val fixture = EJson.decodeFromString(
        CourseDocument.serializer(),
        LearnSamples.text("xlg-cc6-entry.json"),
    )

    private fun converted(): List<Item> =
        fixture.convertLesson(
            lessonId = "ls_cc6l100000000",
            version = version,
            mediaUrl = { "https://cdn.test/media/$it" },
            knowledge = emptyMap(),
            uiLang = { Langs.ZH },
        )?.also { assertTrue(it.skipped.isEmpty(), "CC-6 样例都应能适配：${it.skipped}") }
            ?.lesson?.sections?.single()?.items
            ?: error("lesson not converted")

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    @Test
    fun 单选选项feedback原样透传_没有feedback的选项不写() {
        val choice = converted().first()
        assertEquals("single_choice", choice.type)
        val options = choice.payload["options"] as JsonArray
        val withFeedback = options.first { (it as JsonObject).string("id") == "ct_cc6o1000000" } as JsonObject
        val feedback = withFeedback["feedback"] as JsonObject
        assertEquals("「老师好」是最直接的礼貌问候。", (feedback["zh-Hans"] as JsonPrimitive).content)
        assertEquals("「老师好」adalah sapaan sopan yang paling langsung.", (feedback["id"] as JsonPrimitive).content)
        assertEquals("「老师好」 is the most direct polite greeting.", (feedback["en"] as JsonPrimitive).content)

        val withoutFeedback = options.first { (it as JsonObject).string("id") == "ct_cc6o2000000" } as JsonObject
        assertNull(withoutFeedback["feedback"])
        // errorTags 不在本卡透传范围：选项只多出 feedback，其余字段仍是 CC-5 的形状。
        assertNull(withFeedback["errorTags"])
    }

    @Test
    fun 多选selectCount写进payload_未设置的多选不写() {
        val items = converted()
        val withCount = items[1]
        assertEquals("multi_choice", withCount.type)
        assertEquals("2", (withCount.payload["selectCount"] as JsonPrimitive).content)
        assertEquals("proportional", (withCount.scoring?.spec?.get("mode") as JsonPrimitive).content)

        val options = withCount.payload["options"] as JsonArray
        val feedbackOption = options.first { (it as JsonObject).string("id") == "ct_cc6m1000000" } as JsonObject
        assertEquals("主语 + 是 + 名词，语序正确。", ((feedbackOption["feedback"] as JsonObject)["zh-Hans"] as JsonPrimitive).content)

        val withoutCount = items[2]
        assertEquals("multi_choice", withoutCount.type)
        assertNull(withoutCount.payload["selectCount"])
    }

    @Test
    fun 选择题适配不再写layout与columns() {
        // 短词（旧规则会选网格）现在也不写排版字段：单选 / 多选统一列表由插件固定。
        val singlePayload = buildJsonObject {
            put("optionsLanguage", "source")
            put("mode", "single")
            put("correctOptionIds", buildJsonArray { add(JsonPrimitive("opt_a")) })
            put(
                "options",
                buildJsonArray {
                    add(buildJsonObject { put("id", "opt_a"); put("text", "河") })
                    add(buildJsonObject { put("id", "opt_b"); put("text", "海") })
                },
            )
        }
        val single = adapt(singlePayload)
        assertEquals("single_choice", single.type)
        assertNull(single.payload["layout"])
        assertNull(single.payload["columns"])

        val multiple = adaptMultiple(JsonPrimitive(2))
        assertEquals("multi_choice", multiple.type)
        assertNull(multiple.payload["layout"])
        assertNull(multiple.payload["columns"])
    }

    @Test
    fun 提示照常进Item() {
        val choice = converted().first()
        assertEquals(2, choice.hints.size)
        assertEquals("对老师要有礼貌。", choice.hints[0].get("zh-Hans"))
        assertEquals("Bersikap sopan kepada guru.", choice.hints[0].get(Langs.ID))
        assertEquals("Saat menyapa orang yang lebih tua, gunakan 「您好」 atau 「老师好」.", choice.hints[1].get(Langs.ID))
    }

    @Test
    fun 判断题两个选项的feedback写进true_false_payload() {
        val tf = converted()[3]
        assertEquals("true_false", tf.type)
        assertEquals("true", (tf.scoring?.spec?.get("answer") as JsonPrimitive).content)
        val trueFeedback = tf.payload["feedbackTrue"] as JsonObject
        assertEquals("「您」是尊称，对长辈和老师常用。", (trueFeedback["zh-Hans"] as JsonPrimitive).content)
        assertEquals("「您」adalah bentuk hormat.", (trueFeedback["id"] as JsonPrimitive).content)
        val falseFeedback = tf.payload["feedbackFalse"] as JsonObject
        assertEquals("This sentence is true.", (falseFeedback["en"] as JsonPrimitive).content)
    }

    private fun adapt(payload: JsonObject): Item {
        val component = ComponentInstance(id = "ci_choice", type = "choice", version = 1, payload = payload)
        val context = LearnAdapterContext(
            lessonId = "ls_choice",
            itemId = "q_choice",
            version = 1,
            mediaUrl = { "https://cdn.test/media/$it" },
            uiLang = { Langs.ZH },
        )
        return (LearnChoiceAdapter.adapt(component, context) as LearnAdaptation.Adapted).item
    }

    private fun adaptMultiple(selectCount: JsonElement?): Item {
        val payload = buildJsonObject {
            put("optionsLanguage", "source")
            put("mode", "multiple")
            put("correctOptionIds", buildJsonArray { add(JsonPrimitive("opt_a")) })
            put(
                "options",
                buildJsonArray {
                    add(buildJsonObject { put("id", "opt_a"); put("text", "A") })
                    add(buildJsonObject { put("id", "opt_b"); put("text", "B") })
                },
            )
            if (selectCount != null) put("selectCount", selectCount)
        }
        val component = ComponentInstance(id = "ci_cc6test", type = "choice", version = 1, payload = payload)
        val context = LearnAdapterContext(
            lessonId = "ls_cc6test",
            itemId = "q_cc6test",
            version = 1,
            mediaUrl = { "https://cdn.test/media/$it" },
            uiLang = { Langs.ZH },
        )
        val adaptation = LearnChoiceAdapter.adapt(component, context)
        return (adaptation as LearnAdaptation.Adapted).item
    }

    @Test
    fun 合法selectCount照写_非法值按不限选处理() {
        assertEquals("1", (adaptMultiple(JsonPrimitive(1)).payload["selectCount"] as JsonPrimitive).content)
        assertEquals("2", (adaptMultiple(JsonPrimitive(2)).payload["selectCount"] as JsonPrimitive).content)

        listOf<JsonElement>(
            JsonPrimitive(0),
            JsonPrimitive(-1),
            JsonPrimitive(3),
            JsonPrimitive("two"),
            JsonPrimitive(2.5),
            buildJsonArray { add(JsonPrimitive(2)) },
        ).forEach { value ->
            assertNull(adaptMultiple(value).payload["selectCount"], "selectCount=$value 不应写进 payload")
        }
    }
}
