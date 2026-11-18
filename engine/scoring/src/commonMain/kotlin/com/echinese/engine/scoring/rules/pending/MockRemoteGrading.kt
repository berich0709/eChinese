package com.echinese.engine.scoring.rules.pending

import com.echinese.core.model.score.ScoreResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlin.random.Random

/**
 * Mock 服务端判分结果：70–95 的随机分 + 逐字问题标注。
 *
 * 逐字标注放在 `Graded.detail`：
 * - `percent`：整数百分比，与 `Graded.score`（0..1）对应；
 * - `expected`：标准文本（规则参数里的 `text` / `answer`，或作答里的 `transcript`）；
 * - `chars`：逐字 `{index, char, ok}`，正常字 `ok=true`，有问题的字 `ok=false`；
 * - `issues`：有问题的字 `{index, char, kind}`，`kind` 是 `tone` / `initial` / `final` / `fluency`。
 *
 * 分数与问题字数是 Mock 出来的，不保证和真实发音质量一致；真实实现由服务端返回同样的字段。
 */
internal object MockRemoteGrading {
    val SCORE_RANGE: IntRange = 70..95
    private val ISSUE_KINDS = listOf("tone", "initial", "final", "fluency")

    fun grade(spec: JsonObject, response: JsonObject, random: Random): ScoreResult.Graded {
        val percent = random.nextInt(SCORE_RANGE.first, SCORE_RANGE.last + 1)
        val text = textOf(spec, response)
        val issueIndices = issueIndices(text, random)
        val chars = text.mapIndexed { index, char ->
            buildJsonObject {
                put("index", JsonPrimitive(index))
                put("char", JsonPrimitive(char.toString()))
                put("ok", JsonPrimitive(index !in issueIndices))
            }
        }
        val issues = issueIndices.map { index ->
            buildJsonObject {
                put("index", JsonPrimitive(index))
                put("char", JsonPrimitive(text[index].toString()))
                put("kind", JsonPrimitive(ISSUE_KINDS.random(random)))
            }
        }
        val detail = buildJsonObject {
            put("percent", JsonPrimitive(percent))
            put("chars", JsonArray(chars))
            put("issues", JsonArray(issues))
            if (text.isNotEmpty()) put("expected", JsonPrimitive(text))
        }
        return ScoreResult.Graded(percent / 100.0, detail = detail)
    }

    /** 标准文本：规则参数优先 `text`，其次复用 `answer` 约定，最后取作答里的 `transcript`。 */
    private fun textOf(spec: JsonObject, response: JsonObject): String =
        (spec["text"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
            ?: (spec["answer"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
            ?: (response["transcript"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
            ?: ""

    /** Mock 出 1–2 个有问题的字；文本为空时不标注。 */
    private fun issueIndices(text: String, random: Random): List<Int> {
        if (text.isEmpty()) return emptyList()
        val count = minOf(text.length, 1 + random.nextInt(2))
        return text.indices.shuffled(random).take(count).sorted()
    }
}
