package com.echinese.feature.practice.studyroom

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.Langs
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.studyroom.BookSpec
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.PointKind
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/*
 * 资料层考纲与词典（B-2）的领域逻辑：考纲的章节与进度、词典的搜索与按级别列出。
 *
 * 纯函数 + 少量只读辅助，单测直接覆盖：
 * - 考纲的级别从 BookSpec.params.level 取，没有就用当前目标级别；封面进度 = 词汇 / 汉字 / 语法的已掌握比例；
 * - 词典搜索：汉字包含、拼音去掉声调后包含、印尼语释义包含；空搜索按级别列出。
 */

/** 资料书最多查 1–9 级（与探索页的级别范围一致）。 */
internal const val MAX_REFERENCE_LEVEL = 9

/** 词典一次最多列多少行（低端机只画需要的）。 */
internal const val MAX_DICTIONARY_RESULTS = 200

/** 声调字母 → 无调字母；词典搜索「拼音不带声调」用。 */
private const val TONE_MARKS = "āáǎàēéěèīíǐìōóǒòūúǔùǖǘǚǜ"
private const val TONE_BASE = "aaaaeeeeiiiioooouuuuuuuu"

/** 考纲的四个章节；[key] 用于文案键 studyroom.syllabus.chapter.<key>。 */
internal enum class SyllabusChapter(val key: String) {
    Words("word"),
    Chars("char"),
    Grammar("grammar"),
    Qtypes("qtype"),
    ;

    /** 章节对应的考点类别；题型不是 KnowledgePoint 的普通考点（由 questionTypes 接口提供）。 */
    val pointKind: String?
        get() = when (this) {
            Words -> PointKind.WORD
            Chars -> PointKind.CHAR
            Grammar -> PointKind.GRAMMAR
            Qtypes -> null
        }

    companion object {
        /** 章节顺序：词汇 / 汉字 / 语法 / 题型（原型 .chap）。 */
        val CHAPTERS: List<SyllabusChapter> = listOf(Words, Chars, Grammar, Qtypes)
    }
}

/** 考纲 / 汉字表的进度：总考点、已掌握、还没掌握（薄弱）。[fraction] 用于进度条。 */
internal data class BookProgress(val total: Int = 0, val mastered: Int = 0, val weak: Int = 0) {
    val fraction: Float get() = if (total <= 0) 0f else (mastered.toFloat() / total).coerceIn(0f, 1f)
    val percent: Int get() = (fraction * 100).toInt()
}

/** 一本书里参与进度的考点：词、字、语法（话题和题型不计，与学习记录一致）。 */
internal fun learningPoints(points: List<KnowledgePoint>): List<KnowledgePoint> =
    points.filter { point -> point is KnowledgePoint.Word || point is KnowledgePoint.Char || point is KnowledgePoint.Grammar }

/** 已掌握比例：掌握状态缺失按没学过算；薄弱 = 还没掌握（与生词本页头的口径一致）。 */
internal fun bookProgress(points: List<KnowledgePoint>, states: Map<String, KnowledgeState>): BookProgress {
    val learning = learningPoints(points)
    val mastered = learning.count { point -> states[point.id]?.mastered == true }
    return BookProgress(total = learning.size, mastered = mastered, weak = learning.size - mastered)
}

/** 考纲的显示级别：BookSpec.params.level（后端可以按级别下发多本考纲），否则用当前目标级别。 */
internal fun syllabusLevel(book: BookSpec, fallbackLevel: Int): Int =
    (book.params["level"] as? JsonPrimitive)?.intOrNull ?: fallbackLevel

/** 考纲一个章节的行：按所属课的顺序排（找不到课的排最后），课相同按汉字 / 句型。 */
internal fun syllabusRows(
    points: List<KnowledgePoint>,
    states: Map<String, KnowledgeState>,
    lessons: Map<String, BookLesson>,
    chapter: SyllabusChapter,
): List<BookRowData> = points
    .filter { point -> matchesChapter(point, chapter) }
    .sortedWith(compareBy({ lessons[it.id]?.order ?: Int.MAX_VALUE }, { pointSortKey(it) }))
    .mapNotNull { point -> bookRow(point, states[point.id], lessons) }

private fun matchesChapter(point: KnowledgePoint, chapter: SyllabusChapter): Boolean = when (chapter) {
    SyllabusChapter.Words -> point is KnowledgePoint.Word
    SyllabusChapter.Chars -> point is KnowledgePoint.Char
    SyllabusChapter.Grammar -> point is KnowledgePoint.Grammar
    SyllabusChapter.Qtypes -> false
}

private fun pointSortKey(point: KnowledgePoint): String = when (point) {
    is KnowledgePoint.Word -> point.hanzi
    is KnowledgePoint.Char -> point.char
    is KnowledgePoint.Grammar -> point.pattern
    else -> point.id
}

/** 考纲「题型」章节的行：题型名（内容，按讲解语言）+「听力 · 20 题」这种排版。 */
internal fun qtypeRows(
    qtypes: List<KnowledgePoint.QuestionType>,
    states: Map<String, KnowledgeState>,
    strings: Strings,
    lang: String,
): List<BookRowData> = qtypes.map { qtype ->
    val state = states[qtype.id]
    BookRowData(
        id = qtype.id,
        hanzi = qtype.name[lang].ifBlank { qtype.id },
        meta = strings.format(
            "studyroom.syllabus.qtype_meta",
            skillLabel(qtype.part, strings),
            qtype.questionCount,
        ),
        mastery = (state?.mastery ?: 0.0).coerceIn(0.0, 1.0),
        mastered = state?.mastered == true,
    )
}

/** 技能 / 试卷部分的名称；后端给了不认识的 part 时按原样显示，不崩溃。 */
internal fun skillLabel(part: String, strings: Strings): String = when (part) {
    "listening", "reading", "writing", "speaking", "translation" -> strings["studyroom.syllabus.part.$part"]
    else -> part
}

/** 词典的一条：词或字，级别用于「空搜索按级别列出」；[point] 留着点行和取讲解释义。 */
internal data class DictionaryEntry(
    val point: KnowledgePoint,
    val level: Int,
    val hanzi: String,
    val pinyin: String,
) {
    val id: String get() = point.id
}

/** 去掉声调、空格和隔音符号，并把 ü / v 归一成 u：「cài」「cai」「lv」「lü」都能搜到同一个词。 */
internal fun normalizePinyin(text: String): String = buildString {
    for (raw in text.lowercase()) {
        val ch = when {
            raw in TONE_MARKS -> TONE_BASE[TONE_MARKS.indexOf(raw)]
            raw == 'ü' || raw == 'v' -> 'u'
            else -> raw
        }
        if (ch.isLetterOrDigit()) append(ch)
    }
}

/** 考点 → 词典条目；话题、题型、不认识的考点不进词典。 */
internal fun dictionaryEntry(point: KnowledgePoint): DictionaryEntry? = when (point) {
    is KnowledgePoint.Word -> DictionaryEntry(point, point.level, point.hanzi, point.pinyin)
    is KnowledgePoint.Char -> DictionaryEntry(
        point = point,
        level = point.level,
        hanzi = point.char,
        pinyin = point.pinyin.filter { it.isNotBlank() }.joinToString(PINYIN_SEPARATOR),
    )

    else -> null
}

/** 搜索匹配的优先级：汉字命中 → 无调拼音命中 → 印尼语释义命中；数字越小越靠前。 */
private fun dictionaryRank(entry: DictionaryEntry, query: String, toneless: String): Int? {
    if (entry.hanzi == query) return 0
    if (entry.hanzi.startsWith(query)) return 1
    if (entry.hanzi.contains(query)) return 2
    val pinyin = normalizePinyin(entry.pinyin)
    if (pinyin == toneless) return 3
    if (pinyin.startsWith(toneless)) return 4
    if (pinyin.contains(toneless)) return 5
    val point = entry.point
    if (point is KnowledgePoint.Word && point.meaning[Langs.ID].contains(query, ignoreCase = true)) return 6
    return null
}

/**
 * 词典搜索（纯函数）：[query] 为空时按级别、汉字列出全部；
 * 汉字 / 拼音（不带声调）/ 印尼语释义任一命中都算结果，按匹配优先级、级别、汉字排序。
 */
internal fun dictionaryEntries(points: List<KnowledgePoint>, query: String): List<DictionaryEntry> {
    val trimmed = query.trim()
    val entries = points.mapNotNull(::dictionaryEntry)
    if (trimmed.isEmpty()) {
        return entries.sortedWith(compareBy({ it.level }, { it.hanzi }, { it.point.id })).take(MAX_DICTIONARY_RESULTS)
    }
    val toneless = normalizePinyin(trimmed)
    return entries
        .mapNotNull { entry -> dictionaryRank(entry, trimmed, toneless)?.let { rank -> entry to rank } }
        .sortedWith(compareBy({ it.second }, { it.first.level }, { it.first.hanzi }, { it.first.point.id }))
        .map { it.first }
        .take(MAX_DICTIONARY_RESULTS)
}

/** 词典的整页数据：可切换的级别、选中级别、当前行、全书词数、当前搜索词。 */
internal data class DictionaryView(
    val levels: List<Int> = emptyList(),
    val level: Int = 0,
    val rows: List<BookRowData> = emptyList(),
    val totalWords: Int = 0,
    val query: String = "",
) {
    /** 有搜索词时结果是跨级别的，不显示级别章节。 */
    val showLevels: Boolean get() = query.isBlank()
}

/** 词典行尾的字 / 词标签文案键（同形的字和词各出现一行时）。 */
internal const val DICTIONARY_TAG_WORD = "studyroom.dictionary.tag.word"
internal const val DICTIONARY_TAG_CHAR = "studyroom.dictionary.tag.char"

/** 词典的整页计算：空搜索只看当前级别，有搜索词时跨级别查全部词和字。 */
internal fun dictionaryView(
    points: List<KnowledgePoint>,
    states: Map<String, KnowledgeState>,
    lessons: Map<String, BookLesson>,
    query: String,
    selectedLevel: Int?,
    preferredLevel: Int,
): DictionaryView {
    val entries = dictionaryEntries(points, query)
    val levels = points.mapNotNull { point -> dictionaryEntry(point)?.level }.distinct().sorted()
    val level = when {
        query.isNotBlank() -> selectedLevel ?: preferredLevel
        selectedLevel != null && selectedLevel in levels -> selectedLevel
        preferredLevel in levels -> preferredLevel
        else -> levels.firstOrNull() ?: 0
    }
    val shown = if (query.isBlank()) entries.filter { it.level == level } else entries
    // 同一个汉字（词）既作为字、又作为词出现时，两行都加「字 / 词」标签。
    val hasChar = shown.filter { it.point is KnowledgePoint.Char }.map { it.hanzi }.toSet()
    val hasWord = shown.filter { it.point is KnowledgePoint.Word }.map { it.hanzi }.toSet()
    return DictionaryView(
        levels = levels,
        level = level,
        rows = shown.mapNotNull { entry ->
            val row = bookRow(entry.point, states[entry.point.id], lessons) ?: return@mapNotNull null
            row.copy(
                tagKey = when {
                    entry.point is KnowledgePoint.Char && entry.hanzi in hasWord -> DICTIONARY_TAG_CHAR
                    entry.point is KnowledgePoint.Word && entry.hanzi in hasChar -> DICTIONARY_TAG_WORD
                    else -> null
                },
            )
        },
        totalWords = points.count { it is KnowledgePoint.Word },
        query = query,
    )
}
