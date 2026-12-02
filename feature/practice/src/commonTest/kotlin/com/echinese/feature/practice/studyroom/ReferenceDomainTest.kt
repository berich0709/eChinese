package com.echinese.feature.practice.studyroom

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.studyroom.BookSpec
import com.echinese.core.model.studyroom.ShelfKind
import com.echinese.core.model.syllabus.KnowledgePoint
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * B-2 资料书的领域逻辑：
 * - 词典搜索：汉字包含、拼音去掉声调、印尼语释义；空搜索按级别列出；
 * - 考纲：封面进度 = 词 / 字 / 语法的已掌握比例，章节按考点类型取行，题型行带「听力 · 20 题」；
 * - 汉字表：字、读音、掌握度。
 * 数据用 B-1 的 [studyRoomPoints] / [studyRoomStates]（HSK 3 考级学员），不联网。
 */
class ReferenceDomainTest {
    private val points = studyRoomPoints()
    private val levelPoints = points.filter { it.level == 3 }
    private val states = studyRoomStates()
    private val lessons = bookLessons(studyRoomOutline(), studyRoomProgress())

    @Test
    fun 词典按汉字搜索_先完全匹配再包含() {
        val entries = dictionaryEntries(points, "菜")
        assertEquals(listOf("C-1", "W-1", "W-6", "W-2"), entries.map { it.id })
    }

    @Test
    fun 词典按拼音搜索_不带声调也能命中() {
        assertEquals(dictionaryEntries(points, "cai").map { it.id }, dictionaryEntries(points, "cài").map { it.id })
        assertEquals(listOf("C-1", "W-1", "W-6", "W-2"), dictionaryEntries(points, "cai").map { it.id })
        assertEquals("cai", normalizePinyin("cài"))
        assertEquals("lu", normalizePinyin("lǜ"))
        assertEquals("duoshaoqian", normalizePinyin("duōshao qián"))
    }

    @Test
    fun 词典按印尼语释义搜索() {
        assertEquals(listOf("W-1"), dictionaryEntries(points, "sayur").map { it.id })
        assertEquals(listOf("W-4"), dictionaryEntries(points, "MURAH").map { it.id })
    }

    @Test
    fun 词典空搜索按级别列出且统计考纲词数() {
        val view = dictionaryView(points, states, lessons, query = "", selectedLevel = null, preferredLevel = 3)
        assertEquals(listOf(1, 2, 3), view.levels)
        assertEquals(3, view.level)
        // 空搜索按汉字（Unicode）排序：便宜 / 点菜 / 结账 / 菜（字、词同字按 id）/ 辣。
        assertEquals(listOf("W-4", "W-2", "W-5", "C-1", "W-1", "W-3"), view.rows.map { it.id })
        assertEquals(9, view.totalWords)
        assertTrue(view.showLevels)
    }

    @Test
    fun 同形的字和词各一行时都带字词标签() {
        val rows = dictionaryView(points, states, lessons, query = "菜", selectedLevel = null, preferredLevel = 3).rows
        assertEquals(DICTIONARY_TAG_CHAR, rows.first { it.id == "C-1" }.tagKey)
        assertEquals(DICTIONARY_TAG_WORD, rows.first { it.id == "W-1" }.tagKey)
        assertNull(rows.first { it.id == "W-6" }.tagKey, "菜单只作为词出现，不加字 / 词标签")
    }

    @Test
    fun 词典有搜索词时跨级别并隐藏级别章节() {
        val view = dictionaryView(points, states, lessons, query = "cai", selectedLevel = 1, preferredLevel = 3)
        assertEquals(4, view.rows.size)
        assertEquals(listOf("C-1", "W-1", "W-6", "W-2"), view.rows.map { it.id })
        assertFalse(view.showLevels)
        // 搜不到时给空行（界面显示空态）。
        assertTrue(dictionaryView(points, states, lessons, "zzz", null, 3).rows.isEmpty())
    }

    @Test
    fun 考纲进度按词字语的掌握状态统计() {
        val progress = bookProgress(levelPoints, states)
        assertEquals(7, progress.total)
        assertEquals(1, progress.mastered)
        assertEquals(6, progress.weak)
        assertEquals(1f / 7f, progress.fraction, 0.0001f)
    }

    @Test
    fun 考纲章节按考点类型取行且按课顺序排() {
        assertEquals(
            listOf("W-1", "W-2", "W-3", "W-4", "W-5"),
            syllabusRows(levelPoints, states, lessons, SyllabusChapter.Words).map { it.id },
        )
        assertEquals(listOf("C-1"), syllabusRows(levelPoints, states, lessons, SyllabusChapter.Chars).map { it.id })
        assertEquals(listOf("G-1"), syllabusRows(levelPoints, states, lessons, SyllabusChapter.Grammar).map { it.id })
        assertTrue(syllabusRows(levelPoints, states, lessons, SyllabusChapter.Qtypes).isEmpty())
        val weak = syllabusRows(levelPoints, states, lessons, SyllabusChapter.Words).first { it.id == "W-3" }
        assertTrue(weak.weak)
    }

    @Test
    fun 考纲题型行显示部分与题数() {
        val qtype = KnowledgePoint.QuestionType(
            id = "Q-3-listening",
            level = 3,
            part = "listening",
            name = studyRoomText("Mendengarkan"),
            questionCount = 20,
        )
        val rows = qtypeRows(listOf(qtype), emptyMap(), Strings(Langs.ID, listOf(StudyRoomStrings)), Langs.ID)
        assertEquals("Mendengarkan", rows.single().hanzi)
        assertEquals("Mendengarkan · 20 soal", rows.single().meta)
        assertNull(rows.single().lessonOrder)
    }

    @Test
    fun 考纲级别优先取书上的参数() {
        val book = BookSpec(
            id = "syllabus",
            type = "syllabus",
            shelf = ShelfKind.Reference,
            title = studyRoomText("Silabus HSK"),
            params = JsonObject(mapOf("level" to JsonPrimitive(2))),
        )
        assertEquals(2, syllabusLevel(book, fallbackLevel = 3))
        val noLevel = book.copy(params = JsonObject(emptyMap()))
        assertEquals(3, syllabusLevel(noLevel, fallbackLevel = 3))
    }

    @Test
    fun 词典里的字行带三语字义() {
        val meaning = LocalizedText.of(Langs.ID to "teh", Langs.EN to "tea", Langs.ZH to "茶")
        val char = KnowledgePoint.Char(
            id = "C-2",
            level = 3,
            char = "茶",
            pinyin = listOf("chá"),
            meaning = meaning,
        )

        val row = bookRow(char, state = null, lessons = emptyMap())!!

        assertEquals(meaning, row.meaning)
        assertEquals("teh", row.meaning[Langs.ID])
        assertEquals("tea", row.meaning[Langs.EN])
    }

    @Test
    fun 汉字表给出字读音与掌握度() {
        val chars = hanziChars(points, states)
        assertEquals(1, chars.size)
        assertEquals("菜", chars.single().char)
        assertEquals("cài", chars.single().pinyin)
        assertEquals(0.7f, chars.single().fraction)
        assertFalse(chars.single().mastered)
    }
}
