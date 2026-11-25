package com.echinese.core.data.syllabus

import com.echinese.core.data.study.testLevel
import com.echinese.core.data.study.testPoints
import com.echinese.core.data.study.testSyllabus
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.syllabus.KnowledgePoint
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 重构 W-05：点字查词直接查考纲考点（字 + 含该字的词），不再用旧词典数据。 */
class SyllabusLookupTest {

    private fun word(id: String, level: Int, hanzi: String, meaning: String) = KnowledgePoint.Word(
        id = id,
        level = level,
        hanzi = hanzi,
        pinyin = "p-$id",
        meaning = LocalizedText.of(Langs.ID to meaning),
    )

    private val char = KnowledgePoint.Char(id = "C-茶", level = 2, char = "茶", pinyin = listOf("chá", "zhā"))
    private val tea = word("W-茶", level = 1, hanzi = "茶", meaning = "teh")
    private val drinkTea = word("W-喝茶", level = 1, hanzi = "喝茶", meaning = "minum teh")
    private val teaHouse = word("W-茶馆", level = 2, hanzi = "茶馆", meaning = "kedai teh")

    @Test
    fun 字考点给拼音_释义用最短的以该字开头的词_组词按级别和长度排序() = runTest {
        val lookup = SyllabusLookup(
            testSyllabus(
                levels = listOf(testLevel(level = 1), testLevel(level = 2)),
                points = listOf(char, teaHouse, drinkTea, tea),
            ),
        )

        val entry = lookup.lookup("茶")!!

        assertEquals("茶", entry.char)
        assertEquals("chá / zhā", entry.pinyin)
        assertEquals("teh", entry.meaning[Langs.ID])
        assertEquals(listOf("茶", "喝茶", "茶馆"), entry.words.map { it.hanzi })
        assertEquals("kedai teh", entry.words.last().meaning[Langs.ID])
    }

    @Test
    fun 没有字考点也能只凭组词返回词条() = runTest {
        val lookup = SyllabusLookup(
            testSyllabus(
                levels = listOf(testLevel(level = 1), testLevel(level = 2)),
                points = listOf(teaHouse, drinkTea),
            ),
        )

        val entry = lookup.lookup("茶")!!

        assertEquals("", entry.pinyin)
        assertEquals("kedai teh", entry.meaning[Langs.ID])
        assertEquals(listOf("喝茶", "茶馆"), entry.words.map { it.hanzi })
    }

    @Test
    fun 组词最多六个() = runTest {
        val extras = (1..8).map { index -> word("W-茶$index", level = 1, hanzi = "茶$index", meaning = "m$index") }
        val lookup = SyllabusLookup(testSyllabus(levels = listOf(testLevel(level = 1)), points = extras))

        val entry = lookup.lookup("茶")!!

        assertEquals(6, entry.words.size)
        // 同级别按词长、再按 id 排序。
        assertEquals(listOf("茶1", "茶2", "茶3", "茶4", "茶5", "茶6"), entry.words.map { it.hanzi })
    }

    @Test
    fun 字和组词都没有时返回null() = runTest {
        val lookup = SyllabusLookup(testSyllabus(points = testPoints()))

        assertNull(lookup.lookup("龘"))
        assertNull(lookup.lookup(""))
    }
}
