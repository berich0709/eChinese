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
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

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
    fun 字考点给拼音_单字词只兜底释义_组词按级别和长度排序() = runTest {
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
        assertEquals("C-茶", entry.pointId)
        // B-24：单字词「茶」只用于释义，不出现在组词里。
        assertEquals(listOf("喝茶", "茶馆"), entry.words.map { it.hanzi })
        assertEquals("kedai teh", entry.words.last().meaning[Langs.ID])
    }

    @Test
    fun 查菜时组词不含菜本身_含菜单和点菜() = runTest {
        val charCai = KnowledgePoint.Char(id = "C-菜", level = 2, char = "菜", pinyin = listOf("cài"))
        val dish = word("W-菜", level = 1, hanzi = "菜", meaning = "masakan")
        val menu = word("W-菜单", level = 2, hanzi = "菜单", meaning = "menu")
        val orderDish = word("W-点菜", level = 2, hanzi = "点菜", meaning = "memesan makanan")
        val lookup = SyllabusLookup(
            testSyllabus(
                levels = listOf(testLevel(level = 1), testLevel(level = 2)),
                points = listOf(charCai, dish, menu, orderDish),
            ),
        )

        val entry = lookup.lookup("菜")!!

        assertEquals("cài", entry.pinyin)
        // 单字词「菜」被排除出组词，但仍用于兜底释义。
        assertEquals("masakan", entry.meaning[Langs.ID])
        assertFalse(entry.words.any { it.hanzi == "菜" })
        assertEquals(setOf("菜单", "点菜"), entry.words.map { it.hanzi }.toSet())
    }

    @Test
    fun 只有单字词没有字考点时仍返回词条_组词为空() = runTest {
        val lookup = SyllabusLookup(
            testSyllabus(levels = listOf(testLevel(level = 1)), points = listOf(tea)),
        )

        val entry = lookup.lookup("茶")!!

        assertEquals("", entry.pinyin)
        assertEquals("teh", entry.meaning[Langs.ID])
        assertTrue(entry.words.isEmpty())
        assertEquals("W-茶", entry.pointId, "没有字考点时用同形单字词作为生词本落点")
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
        assertNull(entry.pointId, "只有多字词时没有同形考点，查词面板不显示加入生词本")
    }

    @Test
    fun 字义优先取字考点_空字义才退回单字词() = runTest {
        val charWithMeaning = char.copy(
            meaning = LocalizedText.of(Langs.ID to "teh daun", Langs.EN to "tea", Langs.ZH to "茶"),
        )
        val lookup = SyllabusLookup(
            testSyllabus(
                levels = listOf(testLevel(level = 1), testLevel(level = 2)),
                points = listOf(charWithMeaning, tea),
            ),
        )

        val entry = lookup.lookup("茶")!!

        assertEquals("teh daun", entry.meaning[Langs.ID])
        assertEquals("tea", entry.meaning[Langs.EN])
        assertEquals("C-茶", entry.pointId)
    }

    @Test
    fun 组词最多六个() = runTest {
        val extras = (1..8).map { index -> word("W-茶$index", level = 1, hanzi = "茶$index", meaning = "m$index") }
        // 字本身也在考点表里：排除后仍应取满 6 个组词。
        val lookup = SyllabusLookup(
            testSyllabus(levels = listOf(testLevel(level = 1)), points = extras + tea),
        )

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
