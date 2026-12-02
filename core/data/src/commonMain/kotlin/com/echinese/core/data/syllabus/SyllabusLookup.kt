package com.echinese.core.data.syllabus

import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.DictEntry
import com.echinese.core.model.play.DictWord
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.PointKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/*
 * 点字查词：从考纲考点直接生成词条（重构 W-05，不再用旧词典数据）。
 *
 * - 字：同名的 KnowledgePoint.Char 提供拼音与字义（Z-1 / Z-2）；没有字考点时，用「以该字开头的最短词」的释义；
 * - 组词：包含该字、且不是该字本身的 Word 考点（B-24），最多 [MAX_WORDS] 个，按级别、词长排序；
 * - pointId：同形的字考点优先，其次同形的单字词考点（查词面板「加入生词本」落库用）；都没有时为 null；
 * - 字和组词都没有时返回 null（查词面板显示「没找到」）。
 *
 * 考点按级别取一次后缓存在内存里：查词面板在课时里反复点同一个字，不重复请求。
 * 接口失败只影响本次查询（返回 null），不抛给界面。
 */

/** 组词最多显示几个（查词面板的高度有限）。 */
private const val MAX_WORDS = 6

private val WORD_ORDER = compareBy<KnowledgePoint.Word>({ it.level }, { it.hanzi.length }, { it.id })

class SyllabusLookup(private val syllabus: SyllabusRepository) : DictionaryRepository {

    /** 考点索引；`null` 表示还没加载（或上次加载完全失败，下次重试）。 */
    private var index: LookupIndex? = null
    private val lock = Mutex()

    override suspend fun lookup(char: String): DictEntry? {
        if (char.isBlank()) return null
        val loaded = index ?: loadIndex()
        val charPoint = loaded.chars[char]
        val candidates = loaded.words
            .filter { char in it.hanzi }
            .sortedWith(WORD_ORDER)
        // 同形的单字词：没有字考点时作为 pointId 的落点（按级别、词长、id 取第一个）。
        val exactWord = candidates.firstOrNull { it.hanzi == char }
        // B-24：组词不列查询字本身；该字的单字词只用于兜底释义，不作为组词。
        val words = candidates
            .filter { it.hanzi != char }
            .take(MAX_WORDS)
        // 字、组词都没有：面板显示「没找到」。
        if (charPoint == null && candidates.isEmpty()) return null
        // Z-2：字义优先取字考点；旧数据 / 没有字考点时退回「以该字开头的最短词」。
        val meaning = charPoint?.meaning?.takeIf { it.values.isNotEmpty() }
            ?: candidates
                .filter { it.hanzi.startsWith(char) }
                .minWithOrNull(WORD_ORDER)
                ?.meaning
            ?: LocalizedText.Empty
        return DictEntry(
            char = char,
            pinyin = charPoint?.pinyin?.joinToString(PINYIN_SEPARATOR).orEmpty(),
            meaning = meaning,
            words = words.map { word -> DictWord(word.hanzi, word.pinyin, word.meaning) },
            // Z-2：同形的字考点优先；没有字考点时用考纲里的单字词，保证「加入生词本」有落点。
            pointId = charPoint?.id ?: exactWord?.id,
        )
    }

    private suspend fun loadIndex(): LookupIndex = lock.withLock {
        index ?: buildIndex().also { built ->
            // 全部级别都没取到（离线且无缓存）时不缓存空结果，下次点字再试。
            if (built.chars.isNotEmpty() || built.words.isNotEmpty()) index = built
        }
    }

    private suspend fun buildIndex(): LookupIndex {
        val chars = LinkedHashMap<String, KnowledgePoint.Char>()
        val words = mutableListOf<KnowledgePoint.Word>()
        val levels = tryOrNull { syllabus.levels() }.orEmpty().map { it.level }.distinct().sorted()
        for (level in levels) {
            tryOrNull { syllabus.points(level, PointKind.CHAR).first() }.orEmpty().forEach { point ->
                if (point is KnowledgePoint.Char && point.char.isNotBlank()) {
                    chars.putIfAbsent(point.char, point)
                }
            }
            tryOrNull { syllabus.points(level, PointKind.WORD).first() }.orEmpty().forEach { point ->
                if (point is KnowledgePoint.Word && point.hanzi.isNotBlank()) words += point
            }
        }
        return LookupIndex(chars, words)
    }

    private data class LookupIndex(
        val chars: Map<String, KnowledgePoint.Char>,
        val words: List<KnowledgePoint.Word>,
    )

    private companion object {
        const val PINYIN_SEPARATOR = " / "
    }
}

/** 接口失败按 null 降级；协程取消照常抛出。 */
private suspend fun <T> tryOrNull(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
