package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * CC-1 新版配对适配：夹具 xlg-cc1-entry.json 的 payload 取自后端
 * packages/edu/specs/src/specs/match.test.ts 的 payloadInput / examplePayloadInput（origin/main），
 * 另外按同一 schema 构造一条 partialCredit=none 和一条 translatable + image/audio 的样例。
 */
class LearnMatchRowsAdapterTest {
    private val fixture = EJson.decodeFromString(
        CourseDocument.serializer(),
        LearnSamples.text("xlg-cc1-entry.json"),
    )
    private val version = learnVersionInt(LearnSamples.VERSION)

    private fun context(lang: LangCode = Langs.ZH) = LearnAdapterContext(
        lessonId = LESSON,
        itemId = "q_x",
        version = 1,
        mediaUrl = { "https://cdn.test/media/$it" },
        uiLang = { lang },
    )

    private fun question(id: String): QuestionDocument =
        fixture.allLessonDocuments().flatMap { it.sections }.flatMap { it.items }
            .filterIsInstance<QuestionDocument>().first { it.id == id }

    private fun convert(): LearnLessonConversion = fixture.convertLesson(
        lessonId = LESSON,
        version = version,
        mediaUrl = { "https://cdn.test/media/$it" },
        knowledge = emptyMap(),
        uiLang = { Langs.ZH },
    ) ?: error("lesson $LESSON not found")

    @Test
    fun 候选加行转成rows布局_示例行保留答案_计分行不泄露答案() {
        val conversion = convert()
        assertTrue(conversion.skipped.isEmpty(), "新版配对都能适配：${conversion.skipped}")
        val items = conversion.lesson.sections.single().items
        assertEquals(listOf("q_cc1q10000000", "q_cc1q20000000", "q_cc1q30000000"), items.map { it.id })
        assertTrue(items.all { it.type == "match" })

        val q1 = items[0]
        val payload = q1.payload
        assertEquals("rows", payload.string("layout"))
        assertNull(payload["left"])
        assertNull(payload["right"])
        // CC-5：候选默认按题 id 打乱（后端缺省 shuffleCandidates = true）。
        // q_cc1q10000000 的 3 项排列为 [0, 2, 1]（与后端 seededPermutation 一致）。
        assertEquals(
            listOf("ct_cc1c1000000", "ct_cc1c3000000", "ct_cc1c2000000"),
            ids(payload["candidates"] as JsonArray),
        )
        assertEquals(listOf("nǐ", "wǒ", "hǎo"), texts(payload["candidates"] as JsonArray))
        val rows = payload["rows"] as JsonArray
        assertEquals(listOf("ct_cc1r1000000", "ct_cc1r2000000", "ct_cc1r3000000"), ids(rows))
        assertEquals(listOf("你", "好", "我"), texts(rows))
        // 非示例行不携带正确答案；示例行保留 correctCandidateId（预填答案）。
        val r1 = rows[0] as JsonObject
        val r2 = rows[1] as JsonObject
        val r3 = rows[2] as JsonObject
        assertNull(r1.string("correctCandidateId"))
        assertNull(r2.string("correctCandidateId"))
        assertNull(r1["example"])
        assertEquals(true, r3["example"]?.jsonPrimitive?.boolean)
        assertEquals("ct_cc1c3000000", r3.string("correctCandidateId"))
        // 后端 examplePayloadInput：正确候选共享（R1 / R2 都答 C1）、C2 是干扰项、R3 是示例行。
        assertEquals("per_row", q1.scoring?.rule)
        val spec = q1.scoring?.spec ?: error("missing scoring spec")
        assertEquals(
            """{"ct_cc1r1000000":"ct_cc1c1000000","ct_cc1r2000000":"ct_cc1c1000000"}""",
            spec["answers"].toString(),
        )
        assertEquals(
            """["ct_cc1c1000000","ct_cc1c2000000","ct_cc1c3000000"]""",
            spec["candidates"].toString(),
        )
        assertEquals("proportional", spec.string("partialCredit"))
        // CT-9：每个非示例行一个计分点（pointId = 行 id），示例行不进入 points。
        assertEquals("""["ct_cc1r1000000","ct_cc1r2000000"]""", spec["points"].toString())
        assertEquals("把汉字和拼音配对。", q1.instruction?.get(Langs.ZH))
    }

    @Test
    fun partialCredit为none时写none_计分行仍是每行一个点() {
        val q2 = question("q_cc1q20000000")
        val item = LearnMatchAdapter.adapt(q2.answer, context()).itemOrNull() ?: error("no item")
        assertEquals("per_row", item.scoring?.rule)
        val spec = item.scoring?.spec ?: error("missing scoring spec")
        assertEquals("none", spec.string("partialCredit"))
        assertEquals(
            """{"ct_cc1q2r10000":"ct_cc1q2c10000","ct_cc1q2r20000":"ct_cc1q2c20000"}""",
            spec["answers"].toString(),
        )
        assertEquals("""["ct_cc1q2r10000","ct_cc1q2r20000"]""", spec["points"].toString())
    }

    @Test
    fun translatable选项按界面语言取文字并透传图片音频字段() {
        val q3 = question("q_cc1q30000000")
        val item = LearnMatchAdapter.adapt(q3.answer, context(Langs.EN)).itemOrNull() ?: error("no item")
        val candidates = item.payload["candidates"] as JsonArray
        // q_cc1q30000000 的 2 项排列为 [1, 0]：第二项（再见）先显示，第一项（谢谢）在后；行保持原序。
        assertEquals(
            listOf("ct_cc1q3c20000", "ct_cc1q3c10000"),
            candidates.map { (it as JsonObject).string("id") },
        )
        val first = candidates.first { (it as JsonObject).string("id") == "ct_cc1q3c10000" } as JsonObject
        assertEquals("thank you", first.string("text"))
        assertEquals("text", first.string("render"))
        // CC-5：媒体地址用 context.mediaUrl 解析，imageAlt 原样保留。
        assertEquals(
            "https://cdn.test/media/media_cc1q3img00001",
            ((first["image"] as JsonObject)["url"] as JsonPrimitive).content,
        )
        assertEquals(
            "https://cdn.test/media/media_cc1q3aud00001",
            ((first["audio"] as JsonObject)["url"] as JsonPrimitive).content,
        )
        assertEquals("dua orang berterima kasih", first.string("imageAlt"))
        assertEquals(
            "goodbye",
            (candidates.first { (it as JsonObject).string("id") == "ct_cc1q3c20000" } as JsonObject).string("text"),
        )
        val rows = item.payload["rows"] as JsonArray
        assertEquals("say thank you", (rows[0] as JsonObject).string("text"))
        assertEquals("say goodbye", (rows[1] as JsonObject).string("text"))
    }

    @Test
    fun 有candidates和rows时走新布局_只有旧字段时保持pairs() {
        // 新旧字段同时出现时按字段识别为新格式。
        val both = ComponentInstance(
            id = "ci_both",
            type = "match",
            payload = buildJsonObject {
                put("optionsLanguage", "source")
                put("candidates", JsonArray(listOf(item("ct_c1", "nǐ"))))
                put("rows", JsonArray(listOf(row("ct_r1", "你", correct = "ct_c1"))))
                put("left", JsonArray(listOf(item("ct_l1", "你"))))
                put("right", JsonArray(listOf(item("ct_r1x", "nǐ"))))
                put("pairs", JsonArray(listOf(pair("pr_1", "ct_l1", "ct_r1x"))))
            },
        )
        val newItem = LearnMatchAdapter.adapt(both, context()).itemOrNull() ?: error("no item")
        assertEquals("rows", newItem.payload.string("layout"))
        assertEquals("per_row", newItem.scoring?.rule)

        val old = ComponentInstance(
            id = "ci_old",
            type = "match",
            payload = buildJsonObject {
                put("optionsLanguage", "source")
                put("left", JsonArray(listOf(item("ct_l1", "你"))))
                put("right", JsonArray(listOf(item("ct_r1", "nǐ"))))
                put("pairs", JsonArray(listOf(pair("pr_1", "ct_l1", "ct_r1"))))
            },
        )
        val oldItem = LearnMatchAdapter.adapt(old, context()).itemOrNull() ?: error("no item")
        assertEquals("pairs", oldItem.payload.string("layout"))
        assertEquals("set", oldItem.scoring?.rule)
    }

    @Test
    fun 新配对缺字段与结构错误按FX5跳过() {
        assertEquals(
            LearnAdaptation.Skipped(LearnSkipReason.MissingField),
            LearnMatchAdapter.adapt(
                component(rowsPayload(
                    candidates = listOf(item("ct_c1", "nǐ")),
                    rows = listOf(row("ct_r1", "你")),
                )),
                context(),
            ),
        )
        assertEquals(
            LearnAdaptation.Skipped(LearnSkipReason.MissingField),
            LearnMatchAdapter.adapt(
                component(rowsPayload(candidates = emptyList(), rows = listOf(row("ct_r1", "你", correct = "ct_c1")))),
                context(),
            ),
        )
        assertEquals(
            LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure),
            LearnMatchAdapter.adapt(
                component(rowsPayload(
                    candidates = listOf(item("ct_c1", "nǐ"), item("ct_c1", "hǎo")),
                    rows = listOf(row("ct_r1", "你", correct = "ct_c1")),
                )),
                context(),
            ),
        )
        assertEquals(
            LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure),
            LearnMatchAdapter.adapt(
                component(rowsPayload(
                    candidates = listOf(item("ct_c1", "nǐ")),
                    rows = listOf(row("ct_r1", "你", correct = "ct_c1"), row("ct_r1", "好", correct = "ct_c1")),
                )),
                context(),
            ),
        )
        assertEquals(
            LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure),
            LearnMatchAdapter.adapt(
                component(rowsPayload(
                    candidates = listOf(item("ct_c1", "nǐ")),
                    rows = listOf(row("ct_r1", "你", correct = "ct_missing")),
                )),
                context(),
            ),
        )
        // 示例行必须带答案（预填）；只有示例行（没有计分行）的题也跳过。
        assertEquals(
            LearnAdaptation.Skipped(LearnSkipReason.MissingField),
            LearnMatchAdapter.adapt(
                component(rowsPayload(
                    candidates = listOf(item("ct_c1", "nǐ")),
                    rows = listOf(row("ct_r1", "你", example = true)),
                )),
                context(),
            ),
        )
        assertEquals(
            LearnAdaptation.Skipped(LearnSkipReason.MissingField),
            LearnMatchAdapter.adapt(
                component(rowsPayload(
                    candidates = listOf(item("ct_c1", "nǐ")),
                    rows = listOf(row("ct_r1", "你", correct = "ct_c1", example = true)),
                )),
                context(),
            ),
        )
        // CC-5：纯音频 / 纯图片的候选不再按缺字段跳过，媒体字段透传。
        val audioOnly = buildJsonObject {
            put("id", "ct_c1")
            put("audioId", "media_a")
        }
        val audioItem = LearnMatchAdapter.adapt(
            component(rowsPayload(
                candidates = listOf(audioOnly),
                rows = listOf(row("ct_r1", "你", correct = "ct_c1")),
            )),
            context(),
        ).itemOrNull() ?: error("audio-only candidate should adapt")
        val audioJson = (audioItem.payload["candidates"] as JsonArray).single() as JsonObject
        assertNull(audioJson.string("text"))
        assertEquals(
            "https://cdn.test/media/media_a",
            ((audioJson["audio"] as JsonObject)["url"] as JsonPrimitive).content,
        )
        val imageOnly = buildJsonObject {
            put("id", "ct_c1")
            put("imageId", "media_i")
            put("imageAlt", "一张图片")
        }
        val imageItem = LearnMatchAdapter.adapt(
            component(rowsPayload(
                candidates = listOf(imageOnly),
                rows = listOf(row("ct_r1", "你", correct = "ct_c1")),
            )),
            context(),
        ).itemOrNull() ?: error("image-only candidate should adapt")
        val imageJson = (imageItem.payload["candidates"] as JsonArray).single() as JsonObject
        assertNull(imageJson.string("text"))
        assertEquals("image", imageJson.string("render"))
        assertEquals("https://cdn.test/media/media_i", ((imageJson["image"] as JsonObject)["url"] as JsonPrimitive).content)
        assertEquals("一张图片", imageJson.string("imageAlt"))
    }

    // ── 构造 / 断言辅助 ──

    private fun component(payload: JsonObject) = ComponentInstance(
        id = "ci_rows",
        type = "match",
        payload = payload,
    )

    private fun rowsPayload(
        candidates: List<JsonObject>,
        rows: List<JsonObject>,
        partialCredit: String? = null,
    ): JsonObject = buildJsonObject {
        put("optionsLanguage", "source")
        put("candidates", JsonArray(candidates))
        put("rows", JsonArray(rows))
        if (partialCredit != null) put("partialCredit", partialCredit)
    }

    private fun item(id: String, text: String): JsonObject = buildJsonObject {
        put("id", id)
        put("text", text)
    }

    private fun row(id: String, text: String, correct: String? = null, example: Boolean = false): JsonObject =
        buildJsonObject {
            put("id", id)
            put("text", text)
            if (correct != null) put("correctCandidateId", correct)
            if (example) put("example", true)
        }

    private fun pair(id: String, left: String, right: String): JsonObject = buildJsonObject {
        put("id", id)
        put("leftId", left)
        put("rightId", right)
    }

    private fun ids(array: JsonArray): List<String?> =
        array.map { (it as JsonObject).string("id") }

    private fun texts(array: JsonArray): List<String?> =
        array.map { (it as JsonObject).string("text") }

    private companion object {
        const val LESSON = "ls_cc1l100000000"
    }
}
