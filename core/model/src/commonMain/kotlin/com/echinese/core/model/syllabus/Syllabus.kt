package com.echinese.core.model.syllabus

import com.echinese.core.model.KindSerializer
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef
import kotlinx.serialization.Serializable

/*
 * 契约 repos · 考纲（docs/api/openapi.yaml「考纲」，docs/sop/07-数据模型.md）。
 * 考点是一等实体：课程、题目、作答、掌握度都只引用考点 id（W- 词 / C- 字 / G- 语法 / T- 话题 / Q- 题型）。
 * 枚举类字段一律用字符串（开放集合），不认识的值不崩溃。
 */

/** 考点类别。 */
object PointKind {
    const val WORD = "word"
    const val CHAR = "char"
    const val GRAMMAR = "grammar"
    const val TOPIC = "topic"
    const val QTYPE = "qtype"
}

/** 技能 / 试卷部分：listening / reading / writing / speaking / translation。 */
object Skill {
    const val LISTENING = "listening"
    const val READING = "reading"
    const val WRITING = "writing"
    const val SPEAKING = "speaking"
    const val TRANSLATION = "translation"
}

/** 一个等级的考纲概况（目标页「约 x 词 + y 语法 + 能做什么」）。 */
@Serializable
data class SyllabusLevel(
    val level: Int,
    /** 累计词数。 */
    val wordCount: Int,
    val charCount: Int = 0,
    val grammarCount: Int,
    val canDo: LocalizedText = LocalizedText.Empty,
    val examStructure: List<KnowledgePoint.QuestionType> = emptyList(),
    /** 官方未公布时为 null，界面显示估算。 */
    val passLine: Int? = null,
    val totalMax: Int = 0,
)

/** 句子：逐字拼音用于拼音显示与点字查词。 */
@Serializable
data class Sentence(
    val text: String,
    val chars: List<SentenceChar> = emptyList(),
    val translation: LocalizedText = LocalizedText.Empty,
    val audio: MediaRef? = null,
    /** 需要高亮的考点 id。 */
    val highlight: List<String> = emptyList(),
)

@Serializable
data class SentenceChar(val c: String, val pinyin: String = "", val pointId: String? = null)

@Serializable
data class PosLevel(val pos: String, val level: Int? = null)

@Serializable
data class Pitfall(
    val wrong: String,
    val right: String,
    val note: LocalizedText = LocalizedText.Empty,
    /** 适用人群，如 id（印尼语母语者）。 */
    val audience: String? = null,
)

/**
 * 一笔的形状（坐标 0–100 的田字格）：[path] 为 SVG path，缺失时用 [median] 折线画；
 * [median] 是按书写方向的中线点列 [[x, y], …]。与 interactions 描红题型的笔画数据同构，可直接拷贝。
 */
@Serializable
data class StrokeShape(
    val name: String = "",
    val path: String? = null,
    val median: List<List<Float>> = emptyList(),
)

/** 考点。JSON 用 "kind" 区分子类型；不认识的 kind 解析为 [Unknown]。 */
@Serializable(with = KnowledgePointSerializer::class)
sealed interface KnowledgePoint {
    val id: String
    val level: Int
    val version: Int

    @Serializable
    data class Word(
        override val id: String,
        override val level: Int,
        override val version: Int = 1,
        val syllabusRef: String? = null,
        val hanzi: String,
        val pinyin: String,
        val meaning: LocalizedText = LocalizedText.Empty,
        val pos: List<PosLevel> = emptyList(),
        val audio: MediaRef? = null,
        val image: MediaRef? = null,
        val examples: List<Sentence> = emptyList(),
        val collocations: List<String> = emptyList(),
        val charIds: List<String> = emptyList(),
        val homographNo: Int? = null,
        /** 所属主题（[Topic] 的 id）：探索 → 词汇按「级别 → 主题组」展示（sop/16 §7）。空时归入「其他」。 */
        val topicIds: List<String> = emptyList(),
    ) : KnowledgePoint

    @Serializable
    data class Char(
        override val id: String,
        override val level: Int,
        override val version: Int = 1,
        val syllabusRef: String? = null,
        val char: String,
        val pinyin: List<String> = emptyList(),
        /** 字义（讲解语言）；词典里同形的「字」一行用它（Z-1 遗留）。 */
        val meaning: com.echinese.core.model.LocalizedText = com.echinese.core.model.LocalizedText.Empty,
        val readLevel: Int? = null,
        val writeLevel: Int? = null,
        val strokes: MediaRef? = null,
        /** 笔顺（内嵌；与 stroke_trace 题型的 payload 同构）。空表示没有笔顺数据，字详情不显示笔顺卡（B-7）。 */
        val strokeOrder: List<StrokeShape> = emptyList(),
        val componentIds: List<String> = emptyList(),
    ) : KnowledgePoint

    @Serializable
    data class Grammar(
        override val id: String,
        override val level: Int,
        override val version: Int = 1,
        val syllabusRef: String? = null,
        val title: LocalizedText = LocalizedText.Empty,
        val pattern: String,
        val explain: LocalizedText = LocalizedText.Empty,
        /** 与学习者母语的对比（如印尼语）。 */
        val localContrast: LocalizedText = LocalizedText.Empty,
        val pitfalls: List<Pitfall> = emptyList(),
        val examples: List<Sentence> = emptyList(),
        /** 2021 标准的编号，如【一01】。 */
        val legacyRef: String? = null,
    ) : KnowledgePoint

    @Serializable
    data class Topic(
        override val id: String,
        override val level: Int,
        override val version: Int = 1,
        val title: LocalizedText = LocalizedText.Empty,
        val parentId: String? = null,
    ) : KnowledgePoint

    @Serializable
    data class QuestionType(
        override val id: String,
        override val level: Int,
        override val version: Int = 1,
        /** [Skill] 之一。 */
        val part: String,
        val name: LocalizedText = LocalizedText.Empty,
        val questionCount: Int = 0,
        val minutes: Double = 0.0,
        /** 该题型在本级该部分的题数占比（预计分数权重）。 */
        val examWeight: Double = 0.0,
    ) : KnowledgePoint

    @Serializable
    data class Unknown(
        override val id: String = "",
        override val level: Int = 0,
        override val version: Int = 0,
    ) : KnowledgePoint
}

/** 考点 id 前缀 → 类别（W- / C- / G- / T- / Q-）。 */
fun pointKindOf(pointId: String): String? = when (pointId.substringBefore('-', "")) {
    "W" -> PointKind.WORD
    "C" -> PointKind.CHAR
    "G" -> PointKind.GRAMMAR
    "T" -> PointKind.TOPIC
    "Q" -> PointKind.QTYPE
    else -> null
}

object KnowledgePointSerializer : KindSerializer<KnowledgePoint>(
    serialName = "KnowledgePoint",
    kinds = mapOf(
        PointKind.WORD to KnowledgePoint.Word.serializer(),
        PointKind.CHAR to KnowledgePoint.Char.serializer(),
        PointKind.GRAMMAR to KnowledgePoint.Grammar.serializer(),
        PointKind.TOPIC to KnowledgePoint.Topic.serializer(),
        PointKind.QTYPE to KnowledgePoint.QuestionType.serializer(),
        "unknown" to KnowledgePoint.Unknown.serializer(),
    ),
    kindOf = {
        when (it) {
            is KnowledgePoint.Word -> PointKind.WORD
            is KnowledgePoint.Char -> PointKind.CHAR
            is KnowledgePoint.Grammar -> PointKind.GRAMMAR
            is KnowledgePoint.Topic -> PointKind.TOPIC
            is KnowledgePoint.QuestionType -> PointKind.QTYPE
            is KnowledgePoint.Unknown -> "unknown"
        }
    },
    unknown = KnowledgePoint.Unknown(),
)
