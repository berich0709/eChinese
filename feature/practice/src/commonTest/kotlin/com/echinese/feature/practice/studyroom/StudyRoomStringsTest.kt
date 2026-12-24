package com.echinese.feature.practice.studyroom

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.studyroom.ShelfKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** B-1 书房文案表：三语齐全、键名带前缀，代码里用到的键都在表里。 */
class StudyRoomStringsTest {
    @Test
    fun 文案表三种语言完整且键名带前缀() {
        assertEquals(emptyList(), StudyRoomStrings.problems())
    }

    @Test
    fun 书房首页用到的文案键都在文案表里() {
        val used = listOf(
            "studyroom.tab",
            "studyroom.title",
            "studyroom.desk.kicker",
            "studyroom.desk.ai",
            "studyroom.desk.start",
            "studyroom.desk.review_title",
            "studyroom.desk.review_reason",
            "studyroom.desk.drills_title",
            "studyroom.desk.drills_reason",
            "studyroom.desk.drills_generic_reason",
            "studyroom.desk.words_title",
            "studyroom.desk.words_reason",
            // 三层书架的标题键由 shelfTitleKey 决定。
            "studyroom.shelf.more",
            "studyroom.shelf.collapse",
            // 三本书封面与书内页。
            "studyroom.mistakes.caption",
            "studyroom.words.caption",
            "studyroom.favorites.caption",
            "studyroom.book.back",
            "studyroom.book.practice",
            "studyroom.book.empty",
            "studyroom.book.lesson_learned",
            "studyroom.book.lesson_upcoming",
            "studyroom.book.mistakes.caption",
            "studyroom.mistakes.fallback.title",
            "studyroom.mistakes.fallback.meta",
            "studyroom.book.words.caption",
            "studyroom.book.favorites.caption",
            "studyroom.book.unsupported.title",
            "studyroom.book.unsupported.body",
            "studyroom.book.unsupported.back",
            "studyroom.words.level",
        )
        assertEquals(emptyList(), used.filterNot { it in StudyRoomStrings.id })
    }

    @Test
    fun 三层书架的标题键都在文案表里() {
        val keys = ShelfKind.entries.map(::shelfTitleKey)
        assertEquals(
            listOf("studyroom.shelf.accumulate", "studyroom.shelf.reference", "studyroom.shelf.training"),
            keys,
        )
        assertTrue(keys.all { it in StudyRoomStrings.id })
    }

    @Test
    fun 资料书用到的文案键都在文案表里() {
        val keys = SyllabusChapter.CHAPTERS.map(::syllabusChapterLabelKey) + listOf(
            "studyroom.level",
            "studyroom.syllabus.caption",
            "studyroom.book.syllabus.caption",
            "studyroom.syllabus.part.listening",
            "studyroom.syllabus.part.reading",
            "studyroom.syllabus.part.writing",
            "studyroom.syllabus.part.speaking",
            "studyroom.syllabus.part.translation",
            "studyroom.syllabus.qtype_meta",
            "studyroom.syllabus.empty",
            "studyroom.dictionary.caption",
            "studyroom.book.dictionary.caption",
            "studyroom.dictionary.search",
            "studyroom.dictionary.empty",
            "studyroom.hanzi.caption",
            "studyroom.book.hanzi.caption",
            "studyroom.hanzi.empty",
            "studyroom.pinyin.caption",
            "studyroom.pinyin.sub",
            "studyroom.pinyin.tab.tone",
            "studyroom.pinyin.tab.initial",
            "studyroom.pinyin.tab.final",
            "studyroom.pinyin.group.simple",
            "studyroom.pinyin.group.compound",
            "studyroom.pinyin.group.nasal",
            "studyroom.pinyin.tone.label",
        )
        assertEquals(emptyList(), keys.filterNot { it in StudyRoomStrings.id })
    }

    @Test
    fun 生词本筛选档的文案键都在文案表里() {
        val keys = WordFilter.FILTERS.map { "studyroom.words.filter.${it.key}" }
        assertEquals(
            listOf(
                "studyroom.words.filter.all",
                "studyroom.words.filter.new",
                "studyroom.words.filter.weak",
                "studyroom.words.filter.mastered",
            ),
            keys,
        )
        assertEquals(emptyList(), keys.filterNot { it in StudyRoomStrings.id })
    }
}
