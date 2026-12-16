package com.echinese.core.data.learn

import com.echinese.core.model.Langs
import com.echinese.core.model.course.CourseLesson
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * CT-2 四个适配器：match / order / cloze / input → 现有 match / reorder / fill_blank 插件。
 * 用 resources/learn-v5 的真实样例（2026-12-14 预发服务器）跑一遍转换，断言 payload 形状与 scoring 与后端判分规则对齐。
 */
class LearnAdaptedComponentsTest {

    private val version = learnVersionInt(LearnSamples.VERSION)
    private val document1 = LearnSamples.document(LearnSamples.PACK1)
    private val document2 = LearnSamples.document(LearnSamples.PACK2)
    private val knowledge1 = LearnSamples.knowledge(LearnSamples.PACK1)
    private val knowledge2 = LearnSamples.knowledge(LearnSamples.PACK2)

    @Test
    fun 配对组件转成现有match插件并按对判分() {
        val lesson = lessonOf(document1, LearnSamples.PACK1, knowledge1, "ls_h1l200000000")
        assertEquals(
            listOf("composite_card", "match", "fill_blank"),
            lesson.sections.flatMap { it.items }.map { it.type },
        )
        val match = lesson.sections[1].items.first { it.id == "q_h1l2q1000000" }
        assertEquals("pairs", match.payload.string("layout"))
        val left = match.payload["left"] as JsonArray
        val right = match.payload["right"] as JsonArray
        assertEquals(listOf("谢谢！", "对不起！", "再见！", "你好！"), texts(left))
        assertEquals(listOf("不客气。", "没关系。", "明天见！", "你好！"), texts(right))
        assertEquals("set", match.scoring?.rule)
        val answer = match.scoring?.spec?.get("answer") as JsonArray
        assertEquals(4, answer.size)
        assertEquals("""["ct_h1l2q1l10000","ct_h1l2q1r10000"]""", answer[0].toString())
        // 默认 partialCredit=proportional → set 的 matched 模式（命中配对数 / 总对数）。
        assertEquals("matched", match.scoring?.spec?.string("mode"))
        assertEquals("把左边的话和右边合适的回答连起来。", match.instruction?.get(Langs.ZH))
        // 汉字对拼音的配对同样走文字。
        val hsk2 = lessonOf(document2, LearnSamples.PACK2, knowledge2, "ls_h2l300000000")
        val pinyinMatch = hsk2.sections[1].items.first { it.id == "q_h2l3q1000000" }
        assertEquals(listOf("chá", "shuǐguǒ", "kāfēi", "shuǐ"), texts(pinyinMatch.payload["right"] as JsonArray))
    }

    @Test
    fun 排序组件转成现有reorder插件并按位置判分() {
        val lesson = lessonOf(document1, LearnSamples.PACK1, knowledge1, "ls_h1l300000000")
        assertEquals(
            listOf("composite_card", "reorder", "fill_blank", "single_choice", "single_choice"),
            lesson.sections.flatMap { it.items }.map { it.type },
        )
        val order = lesson.sections[1].items.first { it.id == "q_h1l3q1000000" }
        assertEquals("reorder", order.type)
        assertEquals(listOf("你", "叫", "什么", "名字"), texts(order.payload["tokens"] as JsonArray))
        assertEquals("order", order.scoring?.rule)
        assertEquals("position", order.scoring?.spec?.string("partialCredit"))
        assertEquals(
            """[["ct_h1l3q1t10000","ct_h1l3q1t20000","ct_h1l3q1t30000","ct_h1l3q1t40000"]]""",
            (order.scoring?.spec?.get("answers") as JsonArray).toString(),
        )
        assertEquals("把词语排成一句话。", order.instruction?.get(Langs.ZH))

        val hsk2 = lessonOf(document2, LearnSamples.PACK2, knowledge2, "ls_h2l200000000")
        val five = hsk2.sections[1].items.first { it.id == "q_h2l2q1000000" }
        assertEquals(listOf("我", "想", "买", "两斤", "苹果"), texts(five.payload["tokens"] as JsonArray))
    }

    @Test
    fun 填空组件把占位符拆成空槽并区分打字与候选() {
        val lesson = lessonOf(document1, LearnSamples.PACK1, knowledge1, "ls_h1l400000000")
        val cloze = lesson.sections[1].items.first { it.id == "q_h1l4q2000000" }
        assertEquals("fill_blank", cloze.type)
        val sentence = (cloze.payload["sentence"] as JsonArray).map { it as JsonObject }
        assertEquals(listOf(0, 1), sentence.mapNotNull { it["blank"]?.jsonPrimitive?.intOrNull })
        val blanks = sentence.filter { it["blank"] != null }
        assertEquals(true, blanks[0]["input"]?.jsonPrimitive?.boolean)
        assertNull(blanks[1]["input"])
        val candidates = cloze.payload["candidates"] as JsonArray
        assertEquals(
            listOf("opt_h1l4q2b2c100", "opt_h1l4q2b2c200", "opt_h1l4q2b2c300"),
            candidates.map { (it as JsonObject).string("id") },
        )
        assertEquals(listOf("汉语", "老师", "茶"), texts(candidates))
        val spec = cloze.scoring?.spec
        assertEquals("per_blank", cloze.scoring?.rule)
        assertEquals(
            """[["是"],["opt_h1l4q2b2c100"]]""",
            (spec?.get("answers") as JsonArray).toString(),
        )
        assertEquals("""["trim","trim"]""", (spec?.get("normalization") as JsonArray).toString())
        // 句子里的汉字按顺序保留（换行转空格）。
        val chars = sentence.mapNotNull { it["c"]?.jsonPrimitive?.contentOrNull }
        assertEquals("我中国人，我在大学学习。", chars.joinToString(""))
        assertEquals("选择或填写合适的词语。", cloze.instruction?.get(Langs.ZH))
    }

    @Test
    fun 只有打字空的cloze不写候选词区() {
        val lesson = lessonOf(document1, LearnSamples.PACK1, knowledge1, "ls_h1l200000000")
        val cloze = lesson.sections[1].items.first { it.id == "q_h1l2q2000000" }
        assertEquals("fill_blank", cloze.type)
        assertNull(cloze.payload["candidates"])
        val sentence = (cloze.payload["sentence"] as JsonArray).map { it as JsonObject }
        val blank = sentence.single { it["blank"] != null }
        assertEquals(0, blank["blank"]?.jsonPrimitive?.intOrNull)
        assertEquals(true, blank["input"]?.jsonPrimitive?.boolean)
        val answers = cloze.scoring?.spec?.get("answers") as JsonArray
        assertEquals("""[["不"]]""", answers.toString())
    }

    @Test
    fun 输入组件转成单空打字形态() {
        val lesson = lessonOf(document1, LearnSamples.PACK1, knowledge1, "ls_h1l300000000")
        val input = lesson.sections[1].items.first { it.id == "q_h1l3q2000000" }
        assertEquals("fill_blank", input.type)
        assertNull(input.payload["candidates"])
        val blank = (input.payload["sentence"] as JsonArray).single() as JsonObject
        assertEquals(0, blank["blank"]?.jsonPrimitive?.intOrNull)
        assertEquals(true, blank["input"]?.jsonPrimitive?.boolean)
        assertNull(blank["inputMode"])
        assertEquals("""[["mingzi","ming zi"]]""", (input.scoring?.spec?.get("answers") as JsonArray).toString())
        assertEquals("""["trim-lower"]""", (input.scoring?.spec?.get("normalization") as JsonArray).toString())
        assertNull(input.scoring?.spec?.get("numeric"))
        assertEquals("用拼音写出「名字」（不用写声调）。", input.instruction?.get(Langs.ZH))
    }

    @Test
    fun 数字输入声明数字键盘与数值判分() {
        val lesson = lessonOf(document2, LearnSamples.PACK2, knowledge2, "ls_h2l100000000")
        val input = lesson.sections[1].items.first { it.id == "q_h2l1q2000000" }
        assertEquals("fill_blank", input.type)
        val blank = (input.payload["sentence"] as JsonArray).single() as JsonObject
        assertEquals("number", blank["inputMode"]?.jsonPrimitive?.contentOrNull)
        assertEquals("""[["8"]]""", (input.scoring?.spec?.get("answers") as JsonArray).toString())
        assertEquals(true, input.scoring?.spec?.get("numeric")?.jsonPrimitive?.boolean)
        assertEquals("trim", (input.scoring?.spec?.get("normalization") as JsonArray)[0].jsonPrimitive.content)
        // 题干材料（价格牌图片）仍然进 stem，与 CT-1 的行为一致。
        assertTrue(input.stem.isEmpty())
    }

    @Test
    fun 大纲的题数计入新适配的组件() {
        val outline = document1.toCourseOutline(LearnSamples.HSK1, level = 1, version = version)
        val lessons = outline.units.flatMap { it.lessons }
        val second = lessons.first { it.id == "ls_h1l200000000" }
        assertEquals(listOf(1, 2), second.sections.map { it.itemCount })
        val third = lessons.first { it.id == "ls_h1l300000000" }
        assertEquals(listOf(1, 2, 2), third.sections.map { it.itemCount })
        val fourth = lessons.first { it.id == "ls_h1l400000000" }
        assertEquals(listOf(1, 3), fourth.sections.map { it.itemCount })
    }

    @Test
    fun translatable内容项按界面语言取译文() {
        val component = ComponentInstance(
            id = "ci_order",
            type = "order",
            payload = JsonObject(
                mapOf(
                    "optionsLanguage" to JsonPrimitive("translatable"),
                    "tokens" to JsonArray(
                        listOf(
                            node("ct_a", "你", "you"),
                            node("ct_b", "好", "good"),
                        ),
                    ),
                    "correctOrder" to JsonArray(listOf(JsonPrimitive("ct_a"), JsonPrimitive("ct_b"))),
                ),
            ),
        )
        val context = LearnAdapterContext(
            lessonId = "ls_x",
            itemId = "q_x",
            version = 1,
            mediaUrl = { "u/$it" },
            uiLang = { Langs.EN },
        )
        val item = LearnOrderAdapter.adapt(component, context).itemOrNull() ?: error("no item")
        assertEquals(listOf("you", "good"), texts(item.payload["tokens"] as JsonArray))
    }

    @Test
    fun 只有图片的内容项透传图片与imageAlt_不再把imageAlt当文字() {
        val component = ComponentInstance(
            id = "ci_match",
            type = "match",
            payload = JsonObject(
                mapOf(
                    "optionsLanguage" to JsonPrimitive("source"),
                    "left" to JsonArray(listOf(imageNode("ct_l", "一张图片"))),
                    "right" to JsonArray(listOf(nodeSource("ct_r", "图片"))),
                    "pairs" to JsonArray(
                        listOf(
                            JsonObject(
                                mapOf(
                                    "id" to JsonPrimitive("pr_1"),
                                    "leftId" to JsonPrimitive("ct_l"),
                                    "rightId" to JsonPrimitive("ct_r"),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )
        val context = LearnAdapterContext(
            lessonId = "ls_x",
            itemId = "q_x",
            version = 1,
            mediaUrl = { "u/$it" },
            uiLang = { Langs.ZH },
        )
        val item = LearnMatchAdapter.adapt(component, context).itemOrNull() ?: error("no item")
        val left = (item.payload["left"] as JsonArray).single() as JsonObject
        assertNull(left.string("text"))
        assertEquals("image", left.string("render"))
        assertEquals("u/media_x", ((left["image"] as JsonObject)["url"] as JsonPrimitive).content)
        assertEquals("一张图片", left.string("imageAlt"))
    }

    @Test
    fun 坏数据的组件返回null按现有降级跳过() {
        val context = LearnAdapterContext(
            lessonId = "ls_x",
            itemId = "q_x",
            version = 1,
            mediaUrl = { "u/$it" },
            uiLang = { Langs.ZH },
        )
        // 题干占位符没有对应空位。
        val unknownBlank = ComponentInstance(
            id = "ci_cloze",
            type = "cloze",
            payload = JsonObject(
                mapOf(
                    "stem" to JsonPrimitive("你好{{bl_missing}}"),
                    "blanks" to JsonArray(
                        listOf(
                            JsonObject(
                                mapOf(
                                    "id" to JsonPrimitive("bl_real"),
                                    "mode" to JsonPrimitive("input"),
                                    "acceptedAnswers" to JsonArray(listOf(JsonPrimitive("好"))),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )
        assertNull(LearnClozeAdapter.adapt(unknownBlank, context).itemOrNull())
        // 配对一对多。
        val badMatch = ComponentInstance(
            id = "ci_match",
            type = "match",
            payload = JsonObject(
                mapOf(
                    "left" to JsonArray(listOf(nodeSource("ct_l", "你"))),
                    "right" to JsonArray(
                        listOf(nodeSource("ct_r1", "ni"), nodeSource("ct_r2", "hao")),
                    ),
                    "pairs" to JsonArray(
                        listOf(
                            pair("pr_1", "ct_l", "ct_r1"),
                            pair("pr_2", "ct_l", "ct_r2"),
                        ),
                    ),
                ),
            ),
        )
        assertNull(LearnMatchAdapter.adapt(badMatch, context).itemOrNull())
    }

    // ── 构造 / 断言辅助 ──

    private fun lessonOf(
        document: CourseDocument,
        packId: String,
        knowledge: Map<String, KnowledgeEntry>,
        lessonId: String,
    ): CourseLesson = document.convertLesson(
        lessonId = lessonId,
        version = version,
        mediaUrl = LearnSamples.mediaUrl(packId),
        knowledge = knowledge,
        uiLang = { Langs.ZH },
    )?.lesson ?: error("lesson $lessonId not found")

    private fun texts(array: JsonArray): List<String?> =
        array.map { (it as JsonObject).string("text") }

    private fun node(id: String, zh: String, en: String): JsonObject = JsonObject(
        mapOf(
            "id" to JsonPrimitive(id),
            "text" to JsonObject(mapOf("zh" to JsonPrimitive(zh), "en" to JsonPrimitive(en))),
        ),
    )

    private fun nodeSource(id: String, text: String): JsonObject = JsonObject(
        mapOf("id" to JsonPrimitive(id), "text" to JsonPrimitive(text)),
    )

    private fun imageNode(id: String, alt: String): JsonObject = JsonObject(
        mapOf("id" to JsonPrimitive(id), "imageId" to JsonPrimitive("media_x"), "imageAlt" to JsonPrimitive(alt)),
    )

    private fun pair(id: String, left: String, right: String): JsonObject = JsonObject(
        mapOf(
            "id" to JsonPrimitive(id),
            "leftId" to JsonPrimitive(left),
            "rightId" to JsonPrimitive(right),
        ),
    )
}
