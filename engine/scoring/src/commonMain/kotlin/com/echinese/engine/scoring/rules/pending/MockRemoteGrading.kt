package com.echinese.engine.scoring.rules.pending

import com.echinese.core.model.score.ScoreResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlin.random.Random

/**
 * Mock 服务端判分结果：70–95 的随机分 + 逐字问题标注。
 *
 * 逐字标注放在 `Graded.detail`：
 * - `percent`：整数百分比，与 `Graded.score`（0..1）对应；
 * - `expected`：标准文本（规则参数里的 `text` / `answer`，或作答里的 `transcript`）；
 * - `chars`：逐字 `{index, char, ok}`，正常字 `ok=true`，有问题的字 `ok=false`；参考数据带拼音时再给 `pinyin`；
 * - `issues`：有问题的字 `{index, char, kind}`，`kind` 是 `tone` / `initial` / `final` / `fluency`；
 *   tone 问题再给 `expectedTone` / `heardTone`（1–4，两者一定不同）。
 *
 * 参考文本按顺序取：规则参数（或作答）里的 `sentence`（逐字 `{c, pinyin}`，与 record payload 同构）→
 * `text` / `answer` / `transcript` 纯文本 + `pinyin` 字符串数组。这样题目 payload 里的拼音能带进逐字结果；
 * 没有参考数据时照常出分，只是没有逐字标注。
 *
 * 分数与问题字数是 Mock 出来的，不保证和真实发音质量一致；真实实现由服务端返回同样的字段。
 */
internal object MockRemoteGrading {
    val SCORE_RANGE: IntRange = 70..95
    private const val TONE_COUNT = 4
    private val ISSUE_KINDS = listOf("tone", "initial", "final", "fluency")

    fun grade(spec: JsonObject, response: JsonObject, random: Random): ScoreResult.Graded {
        val percent = random.nextInt(SCORE_RANGE.first, SCORE_RANGE.last + 1)
        val reference = referenceOf(spec, response)
        val issueIndices = issueIndices(reference.chars.size, random)
        val chars = reference.chars.mapIndexed { index, char ->
            buildJsonObject {
                put("index", JsonPrimitive(index))
                put("char", JsonPrimitive(char.char))
                put("ok", JsonPrimitive(index !in issueIndices))
                char.pinyin?.let { put("pinyin", JsonPrimitive(it)) }
            }
        }
        val issues = issueIndices.map { index ->
            buildJsonObject {
                put("index", JsonPrimitive(index))
                put("char", JsonPrimitive(reference.chars[index].char))
                val kind = ISSUE_KINDS.random(random)
                put("kind", JsonPrimitive(kind))
                if (kind == KIND_TONE) {
                    val expected = random.nextInt(1, TONE_COUNT + 1)
                    // 在 1..4 里换一个不同的声调：偏移 1..3 后取模，保证 heard != expected。
                    val heard = 1 + (expected - 1 + random.nextInt(1, TONE_COUNT)) % TONE_COUNT
                    put("expectedTone", JsonPrimitive(expected))
                    put("heardTone", JsonPrimitive(heard))
                }
            }
        }
        val detail = buildJsonObject {
            put("percent", JsonPrimitive(percent))
            put("chars", JsonArray(chars))
            put("issues", JsonArray(issues))
            if (reference.text.isNotEmpty()) put("expected", JsonPrimitive(reference.text))
        }
        return ScoreResult.Graded(percent / 100.0, detail = detail)
    }

    /** 一个参考字：汉字 + 可选拼音（拼音来自题目 payload）。 */
    private data class ReferenceChar(val char: String, val pinyin: String?)

    private data class Reference(val chars: List<ReferenceChar>) {
        val text: String get() = chars.joinToString("") { it.char }
    }

    /**
     * 参考数据：优先逐字 `sentence`（规则参数 → 作答），否则用纯文本 + 对齐的 `pinyin` 数组。
     * 字段缺失、数组元素类型不对都跳过，不崩溃。
     */
    private fun referenceOf(spec: JsonObject, response: JsonObject): Reference {
        sentenceOf(spec["sentence"])?.let { return it }
        sentenceOf(response["sentence"])?.let { return it }
        val text = textOf(spec, response)
        if (text.isEmpty()) return Reference(emptyList())
        val pinyin = pinyinOf(spec["pinyin"]) ?: pinyinOf(response["pinyin"])
        return Reference(
            text.mapIndexed { index, char -> ReferenceChar(char.toString(), pinyin?.getOrNull(index)) },
        )
    }

    /** 逐字参考：`[{"c":"请","pinyin":"qǐng"}, ...]`（兼容 `char` 键）；没有有效字时返回 null。 */
    private fun sentenceOf(element: JsonElement?): Reference? {
        val array = element as? JsonArray ?: return null
        val chars = array.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val char = (obj["c"] ?: obj["char"]).stringValue() ?: return@mapNotNull null
            ReferenceChar(char, obj["pinyin"].stringValue())
        }
        return chars.takeIf { it.isNotEmpty() }?.let(::Reference)
    }

    /** 拼音数组（与文本逐字对齐）；缺失或不是数组时返回 null。 */
    private fun pinyinOf(element: JsonElement?): List<String?>? {
        val array = element as? JsonArray ?: return null
        return array.map { it.stringValue() }
    }

    /** 标准文本：规则参数优先 `text`，其次复用 `answer` 约定，最后取作答里的 `transcript`。 */
    private fun textOf(spec: JsonObject, response: JsonObject): String =
        (spec["text"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
            ?: (spec["answer"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
            ?: (response["transcript"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
            ?: ""

    /** Mock 出 1–2 个有问题的字；没有参考字时不标注。 */
    private fun issueIndices(size: Int, random: Random): List<Int> {
        if (size == 0) return emptyList()
        val count = minOf(size, 1 + random.nextInt(2))
        return (0 until size).shuffled(random).take(count).sorted()
    }

    private const val KIND_TONE = "tone"
}

/** JSON 里非空的字符串值；JsonNull、空串、空白都按缺失处理。 */
private fun JsonElement?.stringValue(): String? =
    (this as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
