package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * CC-2 新版填空适配：夹具 xlg-cc2-entry.json 的 payload 取自后端
 * packages/edu/specs/src/specs/cloze.test.ts（origin/main）：
 * - 共享词库 + 示例空的 bank payload（bankPayloadInput）、同一候选被两个空共用（shared）、
 *   示例 input / 示例 select / 计分 bank 混合（MIXED_PAYLOAD）、translatable 词库、
 *   有词库但没有 bank 空（词库当干扰项）；
 * - 旧的 input / select 两个 cloze 样例（没有 bank / example 字段，仍走旧池化路径）；
 * - 三个 invalid-payload 样例：只有示例空、bank 空缺答案、bank 空答案不在词库。
 * 共 10 条后端样例（7 条可适配 + 3 条按 FX-5 跳过）。
 */
class LearnClozeAdapterTest {
    private val fixture = EJson.decodeFromString(
        CourseDocument.serializer(),
        LearnSamples.text("xlg-cc2-entry.json"),
    )
    private val version = learnVersionInt(LearnSamples.VERSION)

    private val lessonValid = "ls_cc2l100000000"
    private val lessonInvalid = "ls_cc2l200000000"

    private fun convert(lessonId: String = lessonValid, lang: LangCode = Langs.ZH): LearnLessonConversion =
        fixture.convertLesson(
            lessonId = lessonId,
            version = version,
            mediaUrl = { "https://cdn.test/media/$it" },
            knowledge = emptyMap(),
            uiLang = { lang },
        ) ?: error("lesson $lessonId not found")

    private class ItemView(val item: com.echinese.core.model.course.Item) {
        val payload: JsonObject get() = item.payload
        val spec: JsonObject get() = item.scoring?.spec ?: error("missing scoring spec")
        val rule: String? get() = item.scoring?.rule
    }

    private fun itemOf(questionId: String): ItemView {
        val item = convert().lesson.sections.single().items.firstOrNull { it.id == questionId }
            ?: error("question $questionId not converted")
        return ItemView(item)
    }

    @Test
    fun 共享词库示例空与三种空位都转成cloze布局() {
        val conversion = convert()
        assertTrue(conversion.skipped.isEmpty(), "新版填空样例都应能适配：${conversion.skipped}")
        assertEquals(
            listOf(
                "q_cc2bank10000",
                "q_cc2shared1000",
                "q_cc2mixed1000",
                "q_cc2trans1000",
                "q_cc2distract100",
                "q_cc2input1000",
                "q_cc2select1000",
            ),
            conversion.lesson.sections.single().items.map { it.id },
        )
        assertTrue(conversion.lesson.sections.single().items.all { it.type == "fill_blank" })

        val bank = itemOf("q_cc2bank10000")
        assertEquals("cloze", bank.payload.string("layout"))
        assertNull(bank.payload["candidates"])
        val bankBlanks = (bank.payload["sentence"] as JsonArray).map { it as JsonObject }
            .filter { it.string("id") != null }
        assertEquals(
            listOf("bl_cc2b1000000", "bl_cc2b2000000", "bl_cc2b3000000"),
            bankBlanks.map { it.string("id") },
        )
        assertEquals(listOf("bank", "bank", "bank"), bankBlanks.map { it.string("mode") })
        // 示例空预填答案（文字来自词库候选），非示例空不泄露答案。
        val example = bankBlanks[0]
        assertEquals(true, example["example"]?.jsonPrimitive?.boolean)
        assertEquals("爱", example.string("prefill"))
        assertNull(bankBlanks[1].string("prefill"))
        assertNull(bankBlanks[1]["example"])
        assertNull(example.string("correctOptionId"))
        // 词库是题级共享的：四个候选（含两个干扰项）。
        assertEquals(
            listOf("opt_cc2c1000000", "opt_cc2c2000000", "opt_cc2c3000000", "opt_cc2c4000000"),
            ids(bank.payload["bank"] as JsonArray),
        )
        assertEquals(listOf("爱", "天气", "喜欢", "快乐"), texts(bank.payload["bank"] as JsonArray))
        assertEquals("cloze", bank.rule)
        // 每空一个点，pointId = 空 id；示例空不进入 answers / points。
        assertEquals(
            """{"bl_cc2b2000000":["opt_cc2c2000000"],"bl_cc2b3000000":["opt_cc2c3000000"]}""",
            bank.spec["answers"].toString(),
        )
        assertEquals("""["bl_cc2b2000000","bl_cc2b3000000"]""", bank.spec["points"].toString())
        assertEquals(
            """{"bl_cc2b2000000":["opt_cc2c1000000","opt_cc2c2000000","opt_cc2c3000000","opt_cc2c4000000"],""" +
                """"bl_cc2b3000000":["opt_cc2c1000000","opt_cc2c2000000","opt_cc2c3000000","opt_cc2c4000000"]}""",
            bank.spec["candidates"].toString(),
        )
        assertNull(bank.spec["normalization"])
    }

    @Test
    fun 同一候选被两个空共用_候选可复用且各空各自一个计分点() {
        val shared = itemOf("q_cc2shared1000")
        assertEquals("cloze", shared.payload.string("layout"))
        assertEquals(
            """{"bl_cc2s1000000":["opt_cc2s1000000"],"bl_cc2s2000000":["opt_cc2s1000000"]}""",
            shared.spec["answers"].toString(),
        )
        assertEquals("""["bl_cc2s1000000","bl_cc2s2000000"]""", shared.spec["points"].toString())
    }

    @Test
    fun 混合题_示例input与示例select预填_只有计分bank空进spec() {
        val mixed = itemOf("q_cc2mixed1000")
        assertEquals("cloze", mixed.payload.string("layout"))
        val blanks = (mixed.payload["sentence"] as JsonArray).map { it as JsonObject }
            .filter { it.string("id") != null }
        assertEquals(listOf("input", "select", "bank"), blanks.map { it.string("mode") })
        assertEquals("爱", blanks[0].string("prefill"))
        assertEquals(true, blanks[0]["example"]?.jsonPrimitive?.boolean)
        // 示例 select 的预填文字是正确候选的文字，候选仍随空保存。
        assertEquals("甲", blanks[1].string("prefill"))
        assertEquals(listOf("opt_cc2ms10000", "opt_cc2ms20000"), ids(blanks[1]["candidates"] as JsonArray))
        assertNull(blanks[2].string("prefill"))
        // 词库只留「词库 / 干扰」两个候选，示例空的答案不进入 payload 答案字段。
        assertEquals(listOf("opt_cc2mb20000", "opt_cc2mb40000"), ids(mixed.payload["bank"] as JsonArray))
        assertEquals("""{"bl_cc2m3000000":["opt_cc2mb20000"]}""", mixed.spec["answers"].toString())
        assertEquals("""["bl_cc2m3000000"]""", mixed.spec["points"].toString())
        assertNull(mixed.spec["normalization"], "没有计分 input 空时不写 normalization")
        val answers = mixed.spec["answers"] as JsonObject
        assertNull(answers["bl_cc2m1000000"])
        assertNull(answers["bl_cc2m2000000"])
    }

    @Test
    fun translatable词库按界面语言取译文() {
        val english = convert(lang = Langs.EN).lesson.sections.single().items
            .first { it.id == "q_cc2trans1000" }
        assertEquals("cloze", english.payload.string("layout"))
        assertEquals(listOf("E", "F"), texts(english.payload["bank"] as JsonArray))
        val indonesian = convert(lang = Langs.ID).lesson.sections.single().items
            .first { it.id == "q_cc2trans1000" }
        assertEquals(listOf("A", "B"), texts(indonesian.payload["bank"] as JsonArray))
        assertEquals(
            """{"bl_cc2t1000000":["opt_cc2t1000000"]}""",
            english.scoring?.spec?.get("answers").toString(),
        )
    }

    @Test
    fun 有词库但没有bank空时仍是cloze布局但不展示词库() {
        val distract = itemOf("q_cc2distract100")
        assertEquals("cloze", distract.payload.string("layout"))
        assertNull(distract.payload["bank"], "没有 bank 空时不把干扰词库展示给考生")
        val blank = (distract.payload["sentence"] as JsonArray).map { it as JsonObject }
            .single { it.string("id") != null }
        assertEquals("input", blank.string("mode"))
        assertEquals("""{"bl_cc2d1000000":["爱"]}""", distract.spec["answers"].toString())
        assertEquals("""["bl_cc2d1000000"]""", distract.spec["points"].toString())
        assertNull(distract.spec["candidates"])
    }

    @Test
    fun 旧input和select样例保持池化转换与per_blank判分() {
        val input = itemOf("q_cc2input1000")
        assertNull(input.payload.string("layout"))
        assertNull(input.payload["candidates"])
        val inputBlanks = (input.payload["sentence"] as JsonArray).map { it as JsonObject }
        assertEquals(
            listOf(true, true),
            inputBlanks.filter { it["blank"] != null }.map { it["input"]?.jsonPrimitive?.boolean },
        )
        assertEquals("per_blank", input.rule)
        assertEquals("""[["好"],["MA"]]""", input.spec["answers"].toString())
        assertEquals("""["trim","trim-lower"]""", input.spec["normalization"].toString())
        assertEquals("""["bl_cc2i1000000","bl_cc2i2000000"]""", input.spec["points"].toString())

        val select = itemOf("q_cc2select1000")
        assertNull(select.payload.string("layout"))
        assertEquals(listOf("天气", "心情"), texts(select.payload["candidates"] as JsonArray))
        assertEquals("per_blank", select.rule)
        assertEquals("""[["opt_cc2sel10000"]]""", select.spec["answers"].toString())
        assertEquals("""["bl_cc2sel100000"]""", select.spec["points"].toString())
    }

    @Test
    fun 缺答案与只有示例空的题按FX5跳过() {
        val conversion = convert(lessonInvalid)
        assertTrue(conversion.lesson.sections.flatMap { it.items }.isEmpty())
        assertEquals(
            listOf(
                LearnSkippedComponent("ci_cc2onlyex1a00", "cloze", LearnSkipReason.MissingField),
                LearnSkippedComponent("ci_cc2noans1a000", "cloze", LearnSkipReason.MissingField),
                LearnSkippedComponent("ci_cc2badans1a00", "cloze", LearnSkipReason.UnknownStructure),
            ),
            conversion.skipped,
        )
    }

    @Test
    fun 对照样例数量_后端cloze样例共10条() {
        val valid = convert(lessonValid).lesson.sections.flatMap { it.items }
        val invalid = convert(lessonInvalid).skipped
        assertEquals(7, valid.size, "cloze.test.ts 可适配的样例数")
        assertEquals(3, invalid.size, "cloze.test.ts invalid-payload 样例数")
        assertEquals(10, valid.size + invalid.size, "后端 cloze.test.ts 样例总数")
    }

    @Test
    fun 示例空没有词库字段也能识别为cloze布局_候选id整题重复按结构跳过() {
        // 只有示例 select + 计分 input，没有 bank 与 mode=bank：仍按 example 字段识别为新版。
        val example = component(
            buildJsonObject {
                put("optionsLanguage", "source")
                put("stem", "例{{bl_e}}，{{bl_g}}")
                put(
                    "blanks",
                    buildJsonArray {
                        add(blankOf("bl_e", "select", example = true, candidates = listOf("opt_a" to "甲", "opt_b" to "乙"), correct = "opt_a"))
                        add(blankOf("bl_g", "input", accepted = listOf("好")))
                    },
                )
            },
        )
        val item = LearnClozeAdapter.adapt(example, context()).itemOrNull() ?: error("no item")
        assertEquals("cloze", item.payload.string("layout"))
        assertNull(item.payload["bank"])
        val blanks = (item.payload["sentence"] as JsonArray).map { it as JsonObject }
            .filter { it.string("id") != null }
        assertEquals("甲", blanks[0].string("prefill"))
        assertEquals("cloze", item.scoring?.rule)
        assertEquals("""{"bl_g":["好"]}""", item.scoring?.spec?.get("answers").toString())
        assertEquals("""["bl_g"]""", item.scoring?.spec?.get("points").toString())
        assertEquals("""{"bl_g":"trim"}""", item.scoring?.spec?.get("normalization").toString())

        // bank 与 select 候选的 id 在整题内必须唯一（后端 candidate-id-not-unique）。
        val duplicate = component(
            buildJsonObject {
                put("optionsLanguage", "source")
                put("stem", "{{bl_g}}")
                put("bank", JsonArray(listOf(candidate("opt_a", "甲"), candidate("opt_b", "乙"))))
                put(
                    "blanks",
                    buildJsonArray {
                        add(
                            blankOf(
                                "bl_g",
                                "select",
                                candidates = listOf("opt_a" to "丙", "opt_c" to "丁"),
                                correct = "opt_a",
                            ),
                        )
                    },
                )
            },
        )
        assertEquals(
            LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure),
            LearnClozeAdapter.adapt(duplicate, context()),
        )

        // bank 空缺词库 → 缺字段跳过；未知 mode → 结构跳过。
        val noBank = component(
            buildJsonObject {
                put("stem", "{{bl_g}}")
                put(
                    "blanks",
                    buildJsonArray { add(blankOf("bl_g", "bank", correct = "opt_a")) },
                )
            },
        )
        assertEquals(LearnAdaptation.Skipped(LearnSkipReason.MissingField), LearnClozeAdapter.adapt(noBank, context()))

        val unknownMode = component(
            buildJsonObject {
                put("stem", "{{bl_g}}")
                put(
                    "blanks",
                    buildJsonArray { add(blankOf("bl_g", "drag", example = true)) },
                )
            },
        )
        assertEquals(
            LearnAdaptation.Skipped(LearnSkipReason.UnknownStructure),
            LearnClozeAdapter.adapt(unknownMode, context()),
        )
    }

    @Test
    fun 计分点按blank声明顺序_与后端scoringPoints一致() {
        // 后端 cloze 的 scoringPoints 按 payload.blanks 声明顺序；题干占位符顺序可以不同。
        val cloze = component(
            buildJsonObject {
                put("optionsLanguage", "source")
                put("stem", "{{bl_b}}{{bl_a}}")
                put("bank", JsonArray(listOf(candidate("opt_x", "甲"), candidate("opt_y", "乙"))))
                put(
                    "blanks",
                    buildJsonArray {
                        add(blankOf("bl_b", "bank", correct = "opt_x"))
                        add(blankOf("bl_a", "bank", correct = "opt_y"))
                    },
                )
            },
        )
        val item = LearnClozeAdapter.adapt(cloze, context()).itemOrNull() ?: error("no item")
        assertEquals("""["bl_b","bl_a"]""", item.scoring?.spec?.get("points").toString())
        assertEquals(
            """{"bl_b":["opt_x"],"bl_a":["opt_y"]}""",
            item.scoring?.spec?.get("answers").toString(),
        )
        val sentenceBlanks = (item.payload["sentence"] as JsonArray).map { it as JsonObject }
            .filter { it.string("id") != null }
        // 插件 payload 的 sentence 仍按题干出现顺序编号 0 / 1。
        assertEquals(listOf("bl_b", "bl_a"), sentenceBlanks.map { it.string("id") })
        assertEquals(listOf(0, 1), sentenceBlanks.map { it["blank"]?.jsonPrimitive?.int })
    }

    // ── 构造 / 断言辅助 ──

    private fun context(lang: LangCode = Langs.ZH) = LearnAdapterContext(
        lessonId = "ls_x",
        itemId = "q_x",
        version = 1,
        mediaUrl = { "https://cdn.test/media/$it" },
        uiLang = { lang },
    )

    private fun component(payload: JsonObject) = ComponentInstance(
        id = "ci_cloze",
        type = "cloze",
        payload = payload,
    )

    private fun candidate(id: String, text: String): JsonObject = buildJsonObject {
        put("id", id)
        put("text", text)
    }

    private fun blankOf(
        id: String,
        mode: String,
        example: Boolean = false,
        accepted: List<String> = emptyList(),
        candidates: List<Pair<String, String>> = emptyList(),
        correct: String? = null,
    ): JsonObject = buildJsonObject {
        put("id", id)
        put("mode", mode)
        if (example) put("example", true)
        if (accepted.isNotEmpty()) put("acceptedAnswers", JsonArray(accepted.map(::JsonPrimitive)))
        if (candidates.isNotEmpty()) {
            put("candidates", JsonArray(candidates.map { (candidateId, text) -> candidate(candidateId, text) }))
        }
        if (correct != null) put("correctOptionId", correct)
    }

    private fun ids(array: JsonArray): List<String?> = array.map { (it as JsonObject).string("id") }

    private fun texts(array: JsonArray): List<String?> = array.map { (it as JsonObject).string("text") }
}
