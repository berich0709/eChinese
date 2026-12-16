package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * CC-5 ContentItem 多模态适配：choice / order / match / cloze bank 把 text、图片媒体地址、
 * 音频媒体地址、imageAlt 原样转进插件 payload（夹具 xlg-cc5-entry.json），
 * 并覆盖新版配对的 shuffleCandidates 缺省打乱（种子 = 题 id，同题稳定）。
 */
class LearnContentItemsAdapterTest {
    private val version = learnVersionInt(LearnSamples.VERSION)
    private val fixture = EJson.decodeFromString(
        CourseDocument.serializer(),
        LearnSamples.text("xlg-cc5-entry.json"),
    )

    private fun context(itemId: String, mediaUrl: (String) -> String = { "https://cdn.test/media/$it" }) =
        LearnAdapterContext(
            lessonId = "ls_cc5l100000000",
            itemId = itemId,
            version = 1,
            mediaUrl = mediaUrl,
            uiLang = { Langs.ZH },
        )

    private fun converted(): List<com.echinese.core.model.course.Item> =
        fixture.convertLesson(
            lessonId = "ls_cc5l100000000",
            version = version,
            mediaUrl = { "https://cdn.test/media/$it" },
            knowledge = emptyMap(),
            uiLang = { Langs.ZH },
        )?.also { assertTrue(it.skipped.isEmpty(), "CC-5 样例都应能适配：${it.skipped}") }
            ?.lesson?.sections?.single()?.items
            ?: error("lesson not converted")

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.mediaUrl(key: String): String? =
        (this[key] as? JsonObject)?.string("url")

    @Test
    fun 单选选项透传文字图片音频与imageAlt_纯图纯音也能适配() {
        val choice = converted().first()
        assertEquals("single_choice", choice.type)
        assertEquals("exact", choice.scoring?.rule)
        val options = choice.payload["options"] as JsonArray
        assertEquals(4, options.size)

        val full = options.first { (it as JsonObject).string("id") == "ct_cc5o1000000" } as JsonObject
        assertEquals("米饭", full.string("text"))
        assertEquals("text", full.string("render"))
        assertEquals("https://cdn.test/media/media_cc5o1img00000", full.mediaUrl("image"))
        assertEquals("https://cdn.test/media/media_cc5o1aud00000", full.mediaUrl("audio"))
        assertEquals("semangkuk nasi", full.string("imageAlt"))

        val textOnly = options.first { (it as JsonObject).string("id") == "ct_cc5o2000000" } as JsonObject
        assertEquals("茶", textOnly.string("text"))
        assertNull(textOnly["image"])
        assertNull(textOnly["audio"])
        assertNull(textOnly["imageAlt"])

        // 纯图选项：imageAlt 原样保留，不再把 imageAlt 当作可见文字。
        val imageOnly = options.first { (it as JsonObject).string("id") == "ct_cc5o3000000" } as JsonObject
        assertNull(imageOnly.string("text"))
        assertEquals("image", imageOnly.string("render"))
        assertEquals("https://cdn.test/media/media_cc5o3img00000", imageOnly.mediaUrl("image"))
        assertEquals("gambar", imageOnly.string("imageAlt"))

        // 纯音频选项。
        val audioOnly = options.first { (it as JsonObject).string("id") == "ct_cc5o4000000" } as JsonObject
        assertNull(audioOnly.string("text"))
        assertEquals("https://cdn.test/media/media_cc5o4aud00000", audioOnly.mediaUrl("audio"))
    }

    @Test
    fun 排序词块透传音频与文字() {
        val order = converted()[1]
        assertEquals("reorder", order.type)
        val tokens = order.payload["tokens"] as JsonArray
        assertEquals(listOf("ct_cc5t1000000", "ct_cc5t2000000", "ct_cc5t3000000"), tokens.map { (it as JsonObject).string("id") })
        val first = tokens[0] as JsonObject
        assertEquals("我", first.string("text"))
        assertEquals("https://cdn.test/media/media_cc5t1aud00000", first.mediaUrl("audio"))
        val second = tokens[1] as JsonObject
        assertEquals("要", second.string("text"))
        assertNull(second["audio"])
        assertEquals("https://cdn.test/media/media_cc5t3aud00000", (tokens[2] as JsonObject).mediaUrl("audio"))
        assertEquals("order", order.scoring?.rule)
    }

    @Test
    fun 新版配对候选默认按题id打乱_纯图纯音候选与行不再跳过() {
        val match = converted()[2]
        assertEquals("match", match.type)
        val payload = match.payload
        assertEquals("rows", payload.string("layout"))
        // 种子 = q_cc5q30000000，3 项排列 [1, 2, 0]；行保持作者顺序。
        assertEquals(
            listOf("ct_cc5c2000000", "ct_cc5c3000000", "ct_cc5c1000000"),
            (payload["candidates"] as JsonArray).map { (it as JsonObject).string("id") },
        )
        val imageOnly = (payload["candidates"] as JsonArray)
            .first { (it as JsonObject).string("id") == "ct_cc5c1000000" } as JsonObject
        assertNull(imageOnly.string("text"))
        assertEquals("https://cdn.test/media/media_cc5c1img00000", imageOnly.mediaUrl("image"))
        assertEquals("gambar rice", imageOnly.string("imageAlt"))
        val audioItem = (payload["candidates"] as JsonArray)
            .first { (it as JsonObject).string("id") == "ct_cc5c2000000" } as JsonObject
        assertEquals("茶", audioItem.string("text"))
        assertEquals("https://cdn.test/media/media_cc5c2aud00000", audioItem.mediaUrl("audio"))
        val rows = payload["rows"] as JsonArray
        assertEquals(listOf("ct_cc5r1000000", "ct_cc5r2000000", "ct_cc5r3000000"), rows.map { (it as JsonObject).string("id") })
        val example = rows[2] as JsonObject
        assertEquals(true, example["example"]?.toString()?.toBoolean())
        assertEquals("ct_cc5c3000000", example.string("correctCandidateId"))
        assertNull((rows[0] as JsonObject)["correctCandidateId"])
        assertEquals("per_row", match.scoring?.rule)
        assertEquals(
            """{"ct_cc5r1000000":"ct_cc5c1000000","ct_cc5r2000000":"ct_cc5c2000000"}""",
            match.scoring?.spec?.get("answers").toString(),
        )
        assertEquals("""["ct_cc5r1000000","ct_cc5r2000000"]""", match.scoring?.spec?.get("points").toString())
    }

    @Test
    fun cloze词库透传图片音频与imageAlt() {
        val cloze = converted()[3]
        assertEquals("fill_blank", cloze.type)
        assertEquals("cloze", cloze.payload.string("layout"))
        val bank = cloze.payload["bank"] as JsonArray
        assertEquals(3, bank.size)
        val audioBank = bank[0] as JsonObject
        assertEquals("喝", audioBank.string("text"))
        assertEquals("https://cdn.test/media/media_cc5o5aud00000", audioBank.mediaUrl("audio"))
        val imageBank = bank[1] as JsonObject
        assertEquals("https://cdn.test/media/media_cc5o6img00000", imageBank.mediaUrl("image"))
        val imageOnly = bank[2] as JsonObject
        assertNull(imageOnly.string("text"))
        assertEquals("https://cdn.test/media/media_cc5o7img00000", imageOnly.mediaUrl("image"))
        assertEquals("gambar teh", imageOnly.string("imageAlt"))
        assertEquals("cloze", cloze.scoring?.rule)
    }

    @Test
    fun 课时媒体清单包含选项词块候选里的图片与音频() {
        val lesson = fixture.convertLesson(
            lessonId = "ls_cc5l100000000",
            version = version,
            mediaUrl = { "https://cdn.test/media/$it" },
            knowledge = emptyMap(),
            uiLang = { Langs.ZH },
        )?.lesson ?: error("lesson not converted")
        val urls = lesson.mediaUrls().map { it.url }.toSet()
        listOf(
            "media_cc5o1img00000",
            "media_cc5o1aud00000",
            "media_cc5o4aud00000",
            "media_cc5t1aud00000",
            "media_cc5c1img00000",
            "media_cc5o6img00000",
            "media_cc5o7img00000",
        ).forEach { id ->
            assertTrue("https://cdn.test/media/$id" in urls, "媒体清单缺少 $id")
        }
    }

    // ── 新版配对的 shuffleCandidates ──

    @Test
    fun 候选默认按题id打乱_同题稳定_不同题不同() {
        val component = matchComponent()
        val first = adapt(component, "q_seed_a")
        val again = adapt(component, "q_seed_a")
        assertEquals(ids(first), ids(again))
        // 5 项排列 [2, 3, 1, 0, 4]（与后端 seededShuffle 一致）。
        assertEquals(listOf("c3", "c4", "c2", "c1", "c5"), ids(first))
        // 不同题 id 种子不同。
        assertEquals(listOf("c5", "c3", "c1", "c4", "c2"), ids(adapt(component, "q_seed_b")))
    }

    @Test
    fun shuffleCandidates为false时保持作者顺序() {
        val component = matchComponent(shuffle = false)
        assertEquals(listOf("c1", "c2", "c3", "c4", "c5"), ids(adapt(component, "q_seed_a")))
    }

    @Test
    fun 候选列与非示例行正确候选逐位对齐时继续重排() {
        // 种子 q_al_2 的默认排列是 [0, 1, 3, 2]：前两位恰好与两行正确候选 c1 / c2 对齐，被拒绝后派生种子重排为 [0, 2, 1, 3]。
        val aligned = buildJsonObject {
            put("optionsLanguage", "source")
            put("candidates", buildJsonArray {
                add(candidate("c1", "一"))
                add(candidate("c2", "二"))
                add(candidate("c3", "三"))
                add(candidate("c4", "四"))
            })
            put("rows", buildJsonArray {
                add(row("r1", "行一", "c1"))
                add(row("r2", "行二", "c2"))
            })
        }
        val component = ComponentInstance(id = "ci_match", type = "match", payload = aligned)
        assertEquals(listOf("c1", "c3", "c2", "c4"), ids(adapt(component, "q_al_2")))
    }

    // ── 辅助 ──

    private fun matchComponent(shuffle: Boolean? = null): ComponentInstance = ComponentInstance(
        id = "ci_match",
        type = "match",
        payload = buildJsonObject {
            put("optionsLanguage", "source")
            put("candidates", buildJsonArray { (1..5).forEach { add(candidate("c$it", "t$it")) } })
            put("rows", buildJsonArray {
                add(row("r1", "一", "c1"))
                add(row("r2", "二", "c1"))
                add(row("r3", "示例", "c2", example = true))
            })
            if (shuffle != null) put("shuffleCandidates", shuffle)
        },
    )

    private fun adapt(component: ComponentInstance, itemId: String): JsonObject =
        LearnMatchAdapter.adapt(component, context(itemId)).itemOrNull()?.payload ?: error("not adapted")

    private fun ids(payload: JsonObject): List<String?> =
        (payload["candidates"] as JsonArray).map { (it as JsonObject).string("id") }

    private fun candidate(id: String, text: String): JsonObject = buildJsonObject {
        put("id", id)
        put("text", text)
    }

    private fun row(id: String, text: String, correct: String, example: Boolean = false): JsonObject =
        buildJsonObject {
            put("id", id)
            put("text", text)
            put("correctCandidateId", correct)
            if (example) put("example", true)
        }
}
