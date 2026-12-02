package com.echinese.feature.practice.studyroom

import com.echinese.core.data.content.MockContentApi
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.Langs
import com.echinese.core.model.studyroom.StudyRoomConfig
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.LevelProfiles
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * B-7 考纲词汇按主题分组：
 * - 主题来自 Word.topicIds + Topic 考点，一个词取第一个已知主题；
 * - 每组显示已掌握数 / 总数（Chinesia 式），没有主题或主题不认识的词归「其他」且排最后；
 * - 书名头下的级别扉页取 LevelProfiles（约 n 词 · m 个语法点 + canDo）。
 */
class SyllabusTopicsTest {
    private val words = studyRoomPoints().filterIsInstance<KnowledgePoint.Word>()
    private val topics = studyRoomPoints().filterIsInstance<KnowledgePoint.Topic>()
    private val states = studyRoomStates()
    private val lessons = bookLessons(studyRoomOutline(), studyRoomProgress())

    @Test
    fun 主题组按Topic考点顺序_每组带已掌握数与总数() {
        val groups = topicGroups(words.filter { it.level == 3 }, states, topics, lessons)

        assertEquals(listOf("T-3-饮食", "T-3-购物", null), groups.map { it.topicId })
        assertEquals(listOf("W-3"), groups[0].rows.map { it.id })
        assertEquals(0, groups[0].mastered)
        assertEquals(1, groups[0].total)

        assertEquals(listOf("W-4", "W-5"), groups[1].rows.map { it.id })
        assertEquals(0, groups[1].mastered)
        assertEquals(2, groups[1].total)

        assertEquals(listOf("W-1", "W-2"), groups[2].rows.map { it.id })
        assertEquals(1, groups[2].mastered)
        assertEquals(2, groups[2].total)
    }

    @Test
    fun 没有主题或主题不认识的词归其他且排最后() {
        val unknown = studyRoomWord("W-99", "新", "xīn", "baru", topics = listOf("T-3-不存在"))
        val groups = topicGroups(words.filter { it.level == 3 } + unknown, states, topics, lessons)

        assertEquals(null, groups.last().topicId)
        assertTrue(groups.last().rows.any { it.id == "W-99" })
    }

    @Test
    fun 没有Topic考点时全部归其他() {
        val groups = topicGroups(words.filter { it.level == 3 }, states, emptyList(), lessons)
        assertEquals(1, groups.size)
        assertEquals(null, groups.single().topicId)
        assertEquals(5, groups.single().total)
    }

    @Test
    fun 组内按所属课顺序_找不到课的排最后() {
        val outside = studyRoomWord("W-98", "外", "wài", "luar")
        val groups = topicGroups(words.filter { it.level == 3 } + outside, states, topics, lessons)
        val other = groups.single { it.topicId == null }
        assertEquals(listOf("W-1", "W-2", "W-98"), other.rows.map { it.id })
    }

    /** Z-2：演示考纲里的饮食词都挂了饮食主题，按主题分组时不会落到「其他」。 */
    @Test
    fun 演示考纲的饮食词都归饮食主题() = runBlocking {
        val points = MockContentApi()
            .points(level = null, kind = null, updatedSince = null, cursor = null, limit = 500)
            .items
        val foodHanzi = setOf("菜", "点菜", "菜单", "服务员", "米饭", "面条", "杯", "碗", "茶", "水", "咖啡", "好吃", "辣")
        val words = points.filterIsInstance<KnowledgePoint.Word>().filter { it.hanzi in foodHanzi }
        val topics = points.filterIsInstance<KnowledgePoint.Topic>()

        val groups = topicGroups(words, emptyMap(), topics, emptyMap())

        assertEquals(foodHanzi, words.map { it.hanzi }.toSet())
        assertEquals(listOf("T-3-饮食"), groups.map { it.topicId })
        assertEquals(words.map { it.id }.toSet(), groups.single().rows.map { it.id }.toSet())
    }

    @Test
    fun 考纲页切到按主题时生成标题行() = runBlocking {
        val repos = studyRoomRepositories()
        val model = SyllabusBookModel(repos, syllabusSpec())
        model.selectGroup(SyllabusGroup.Topic)
        val state = model.state.first { it.loaded }

        assertEquals(SyllabusGroup.Topic, state.group)
        assertEquals(3, state.rows.count { it.header })
        assertEquals(5, state.rows.count { !it.header })
        assertEquals("topic:T-3-饮食", state.rows.first().id)
        assertTrue(state.rows.first().header)
        assertEquals("0/1", state.rows.first().meta)
    }

    @Test
    fun 按课分组没有标题行() = runBlocking {
        val repos = studyRoomRepositories()
        val state = SyllabusBookModel(repos, syllabusSpec()).state.first { it.loaded }

        assertEquals(SyllabusGroup.Lesson, state.group)
        assertTrue(state.rows.none { it.header })
        assertEquals(5, state.rows.size)
    }

    @Test
    fun 级别扉页取LevelProfiles的三项() {
        val profile = LevelProfiles.of(3)
        assertEquals(973, profile?.words)
        assertEquals(81, profile?.grammarPoints)
        assertTrue(profile?.canDo?.get(Langs.ID).orEmpty().isNotBlank())

        val strings = Strings(Langs.ID, listOf(StudyRoomStrings))
        assertEquals("Sekitar 973 kata · 81 poin tata bahasa", syllabusProfileLine(profile!!, strings))
    }

    @Test
    fun 分组筛选的文案键带studyroom前缀() {
        assertEquals("studyroom.syllabus.group.lesson", syllabusGroupLabelKey(SyllabusGroup.Lesson))
        assertEquals("studyroom.syllabus.group.topic", syllabusGroupLabelKey(SyllabusGroup.Topic))
    }

    private fun syllabusSpec() = StudyRoomConfig.DEFAULT.books.first { it.id == SYLLABUS_BOOK_ID }
}
