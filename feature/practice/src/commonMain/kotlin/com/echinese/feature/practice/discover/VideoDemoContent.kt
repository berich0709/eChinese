package com.echinese.feature.practice.discover

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject

/**
 * 视频 Demo（探索 → Demo）的内容：一段 2:31 的新闻视频，24 句、187 个词。
 *
 * 数据来自 design/video-demo/data.js（build/enrich.py + app.py 生成 [VIDEO_DEMO_JSON]）：
 * 每句有起止时间、中文、印尼语翻译、分词（拼音 / HSK / 所在小句）、小句起点、句子结构与带例句的语法点；
 * 词典有拼音、HSK、词性、印尼语释义、印尼语/中文用法说明、给印尼学习者的提示、常用搭配、英文释义与带拼音的例句。
 */
internal data class VideoDemoContent(
    val source: DemoSource,
    val summary: DemoSummary,
    val sentences: List<DemoSentence>,
    val dict: Map<String, DemoWord>,
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** 解析内置内容；字段缺失时用空值，不抛异常（Demo 页不能因为一个字段打不开）。 */
        fun parse(text: String = VIDEO_DEMO_JSON): VideoDemoContent {
            val root = json.parseToJsonElement(text).jsonObject
            val source = root.obj("source")
            val summary = root.obj("summary")
            return VideoDemoContent(
                source = DemoSource(
                    title = source.str("title"),
                    author = source.str("author"),
                    license = source.str("license"),
                    url = source.str("url"),
                ),
                summary = DemoSummary(
                    zh = summary.str("zh"),
                    id = summary.str("id"),
                    words = summary.strings("words"),
                    grammar = summary.strings("grammar"),
                    grammarDetail = summary.array("grammarDetail").mapNotNull { it as? JsonObject }.map { g ->
                        DemoSummaryGrammar(
                            pattern = g.str("pattern"),
                            gloss = g.str("gloss"),
                            example = (g["example"] as? JsonObject)?.let(::example),
                        )
                    },
                ),
                sentences = root.array("sentences").mapIndexed { index, element -> sentence(index, element.jsonObject) },
                dict = root.obj("dict").mapValues { (key, value) -> word(key, value.jsonObject) },
            )
        }

        private fun sentence(index: Int, o: JsonObject): DemoSentence {
            val startMs = o.seconds("start")
            val clauses = o.array("cs").mapNotNull { (it as? JsonPrimitive)?.doubleOrNull?.let { s -> (s * 1000).toLong() } }
            return DemoSentence(
                index = index,
                startMs = startMs,
                endMs = o.seconds("end"),
                zh = o.str("zh"),
                id = o.str("id"),
                tokens = o.array("tokens").map { element ->
                    val t = element.jsonObject
                    DemoToken(
                        w = t.str("w"),
                        py = t.strOrNull("py"),
                        hsk = t.strOrNull("hsk"),
                        clause = (t["c"] as? JsonPrimitive)?.doubleOrNull?.toInt() ?: 0,
                        punct = (t["p"] as? JsonPrimitive)?.booleanOrNull == true,
                    )
                },
                cards = o.strings("cards"),
                clauseStartsMs = clauses.ifEmpty { listOf(startMs) },
                structure = o.array("structure").map { DemoNote(it.jsonObject.str("zh"), it.jsonObject.str("id")) },
                grammar = when (val g = o["grammar"]) {
                    is JsonObject -> listOf(g)
                    is JsonArray -> g.mapNotNull { it as? JsonObject }
                    else -> emptyList()
                }.map { g ->
                    DemoGrammar(
                        pattern = g.str("pattern"),
                        gloss = g.str("gloss"),
                        zh = g.str("zh"),
                        id = g.str("id"),
                        examples = g.array("examples").mapNotNull { it as? JsonObject }.map(::example),
                    )
                },
            )
        }

        private fun word(key: String, o: JsonObject) = DemoWord(
            w = o.strOrNull("w") ?: key,
            py = o.str("py"),
            hsk = o.strOrNull("hsk"),
            pos = o.strings("pos"),
            en = o.strOrNull("en"),
            id = o.strOrNull("id"),
            note = o.strOrNull("note"),
            noteId = o.strOrNull("noteId"),
            tipId = o.strOrNull("tipId"),
            colloc = o.array("colloc").mapNotNull { it as? JsonObject }.map(::example),
            examples = o.array("examples").mapNotNull { it as? JsonObject }.map(::example),
        )

        private fun example(o: JsonObject) = DemoExample(
            zh = o.str("zh"),
            py = o.str("py"),
            id = o.str("id"),
        )

        private fun JsonObject.obj(key: String): JsonObject = this[key] as? JsonObject ?: JsonObject(emptyMap())
        private fun JsonObject.array(key: String): JsonArray = this[key] as? JsonArray ?: JsonArray(emptyList())
        private fun JsonObject.strOrNull(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        private fun JsonObject.str(key: String): String = strOrNull(key).orEmpty()
        private fun JsonObject.strings(key: String): List<String> = array(key).mapNotNull(JsonElement::stringOrNull)
        private fun JsonObject.seconds(key: String): Long =
            ((this[key] as? JsonPrimitive)?.doubleOrNull?.times(1000))?.toLong() ?: 0L
    }
}

private fun JsonElement.stringOrNull(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

internal data class DemoSource(val title: String, val author: String, val license: String, val url: String)

internal data class DemoSummary(
    val zh: String,
    val id: String,
    val words: List<String>,
    val grammar: List<String>,
    val grammarDetail: List<DemoSummaryGrammar> = emptyList(),
)

internal data class DemoSummaryGrammar(val pattern: String, val gloss: String, val example: DemoExample?)

/** 带拼音和印尼语翻译的实用例句。 */
internal data class DemoExample(val zh: String, val py: String, val id: String)

/** 一句字幕。[clauseStartsMs] 是每个小句的开始时间（字幕层一次只显示当前小句）。 */
internal data class DemoSentence(
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val zh: String,
    val id: String,
    val tokens: List<DemoToken>,
    val cards: List<String>,
    val clauseStartsMs: List<Long>,
    val structure: List<DemoNote>,
    val grammar: List<DemoGrammar>,
) {
    /** 第 [clause] 个小句的词。 */
    fun clauseTokens(clause: Int): List<DemoToken> = tokens.filter { it.clause == clause }

    /** 本句重点词（[cards] 对应的词典条，按标注顺序去重）。 */
    fun keyWords(dict: Map<String, DemoWord>): List<DemoWord> =
        cards.mapNotNull { dict[it] }.distinctBy { it.w }

    /** 句中除重点词外的其余可查词，按出现顺序去重。 */
    fun otherWords(dict: Map<String, DemoWord>): List<DemoWord> {
        val keys = cards.toSet()
        return tokens.filter { !it.punct && it.w !in keys }.mapNotNull { dict[it.w] }.distinctBy { it.w }
    }
}

/** 分词。[hsk] 为 1–6 / 7-9 / 超纲 / 专名，数字和由已知词组成的词为 null。 */
internal data class DemoToken(
    val w: String,
    val py: String?,
    val hsk: String?,
    val clause: Int,
    val punct: Boolean,
)

internal data class DemoNote(val zh: String, val id: String)

internal data class DemoGrammar(
    val pattern: String,
    val gloss: String,
    val zh: String,
    val id: String,
    val examples: List<DemoExample> = emptyList(),
)

internal data class DemoWord(
    val w: String,
    val py: String,
    val hsk: String?,
    val pos: List<String>,
    val en: String?,
    val id: String?,
    val note: String?,
    val noteId: String? = null,
    /** 给印尼学习者的提示（易错点、和印尼语的差别）。 */
    val tipId: String? = null,
    /** 常用搭配：中文 / 拼音 / 印尼语。 */
    val colloc: List<DemoExample> = emptyList(),
    val examples: List<DemoExample> = emptyList(),
)

/** 当前句：开始时间不晚于 [positionMs] 的最后一句；第一句之前返回 -1。 */
internal fun demoSentenceAt(sentences: List<DemoSentence>, positionMs: Long): Int {
    var lo = 0
    var hi = sentences.size - 1
    var found = -1
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (sentences[mid].startMs <= positionMs) {
            found = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    return found
}

/** 当前小句：开始时间不晚于 [positionMs] 的最后一个小句（至少是 0）。 */
internal fun demoClauseAt(sentence: DemoSentence, positionMs: Long): Int =
    sentence.clauseStartsMs.indexOfLast { it <= positionMs }.coerceAtLeast(0)
