package com.echinese.engine.scoring.rules

import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringRule
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * order：顺序判分，组句（reorder）与部首组字（char_compose）共用。
 *
 * 规则参数：
 * - answers：多个可接受的顺序，例如 [["t2","t5","t6"],["t5","t2","t6"]]。
 *   内层每个数组是一种完整的可接受顺序；作答命中任意一种即得满分。
 * - partialCredit：可选。position（按位置给分：位置正确数 / 槽位数，与后端 order 组件的默认规则一致）
 *   或 none（默认：完全命中某一种可接受顺序才给分，保持既有判分不变）。
 *   多种可接受顺序时，position 以第一种为参考顺序（后端只有一个 correctOrder）。
 * - ignore_punctuation：可选，默认 false。为 true 时从每个元素中删掉标点字符，
 *   删除后为空的元素（例如单独的「。」）直接丢弃。
 * - ignore_whitespace：可选，默认 false。为 true 时从每个元素中删掉空白字符，
 *   删除后为空的元素（例如单独的空格）直接丢弃。
 *
 * 作答结果：{"order": [...]}，元素与 answers 内层同构（组句是 token id，部首组字是部件 id）。
 * 顺序敏感、重复项敏感：全部命中才算对；position 模式按逐位置命中数给分。
 * 参数缺失、answers 为空或规范化后某种顺序为空时返回 Ungraded；
 * 作答缺失或不是数组时得 0 分。重复项、超过槽位数（与后端一致）得 0 分。
 */
object OrderRule : ScoringRule {
    override val type = "order"

    override fun score(spec: JsonObject, response: JsonObject): ScoreResult {
        val normalize = OrderNormalizer(
            punctuation = flag(spec, "ignore_punctuation"),
            whitespace = flag(spec, "ignore_whitespace"),
        )
        val accepted = acceptedOrders(spec, normalize) ?: return ScoreResult.Ungraded
        // 约定：detail.expected 放第一种可接受顺序，插件据此展示正确答案
        val expected = (spec["answers"] as? JsonArray)?.firstOrNull()
        val pointIds = spec.pointIds()
        val slots = accepted.first().size
        val raw = response["order"] as? JsonArray
        val actual = raw?.mapNotNull(normalize)
        // 逐计分点（后端 order 只声明一个点 = 作答组件实例 id）：满分 = 槽位数，得分 = 位置正确数 / 全对。
        val pointScore: Double
        // 规范化后为空的元素 / 重复项 / 超过槽位数都是非法作答（后端 readOrder 同样判 0）。
        val valid = raw != null && actual != null &&
            actual.size == raw.size && actual.size <= slots && actual.distinct().size == actual.size
        if (!valid) {
            pointScore = 0.0
        } else if (byPosition(spec)) {
            pointScore = actual!!.indices.count { actual[it] == accepted.first()[it] }.toDouble()
        } else {
            pointScore = if (actual!! in accepted) slots.toDouble() else 0.0
        }
        val maxScore = slots.toDouble()
        val points = pointIds?.let { ids -> listOf(scorePoint(ids.first(), pointScore, maxScore)) }
        val detail = expected?.let { JsonObject(mapOf("expected" to it)) }?.withPoints(points)
        val ratio = if (slots == 0) 0.0 else pointScore / slots
        return ScoreResult.Graded(ratio, detail = detail)
    }

    private fun acceptedOrders(spec: JsonObject, normalize: (JsonElement) -> String?): List<List<String>>? {
        val answers = spec["answers"] as? JsonArray ?: return null
        val orders = answers.map { order ->
            val items = order as? JsonArray ?: return null
            items.mapNotNull(normalize)
        }
        return orders.takeIf { list -> list.isNotEmpty() && list.all { it.isNotEmpty() } }
    }

    private fun byPosition(spec: JsonObject): Boolean =
        (spec["partialCredit"] as? JsonPrimitive)?.content?.lowercase() == "position"

    private fun flag(spec: JsonObject, key: String): Boolean {
        val raw = (spec[key] as? JsonPrimitive)?.content?.lowercase() ?: return false
        return raw == "true" || raw == "1"
    }
}

/** 规范化单个元素；返回 null 表示这个元素在忽略标点/空格后为空，需要丢弃。 */
private class OrderNormalizer(
    private val punctuation: Boolean,
    private val whitespace: Boolean,
) : (JsonElement) -> String? {
    override fun invoke(element: JsonElement): String? {
        val raw = (element as? JsonPrimitive)?.content ?: element.setKey()
        var text = raw
        if (whitespace) text = text.filterNot { it.isWhitespace() }
        if (punctuation) text = text.filterNot { it in ORDER_PUNCTUATION }
        return text.takeIf { it.isNotEmpty() || raw.isEmpty() }
    }
}

/** 常见中英文标点；分词后的顺序里标点通常可以不给。 */
private val ORDER_PUNCTUATION: Set<Char> =
    ("。，、；：？！…—·「」『』（）《》〈〉【】〔〕“”‘’" +
        "!\"#\$%&'()*+,-./:;<=>?@[\\]^_`{|}~" +
        "．，！？；：＂＇（）：；＜＞［］｛｝／＼｜＠＃＄％＾＆＊－＿＋＝～").toSet()
