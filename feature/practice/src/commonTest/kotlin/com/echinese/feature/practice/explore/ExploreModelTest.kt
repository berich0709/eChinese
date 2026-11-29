package com.echinese.feature.practice.explore

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.KnowledgeState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * RV-02 探索页：
 * - 词汇按 Word.topicIds → Topic 分组，缺主题 / 主题不存在的词进「其他」；
 * - 每组掌握进度、页头按词去重的进度、汉字的掌握进度；
 * - 默认级别取目标级别，⇄ 只在 1–9 中有考纲数据的级别间循环。
 * 仓库用 [exploreRepositories] 的假数据，不联网。
 */
class ExploreModelTest {
    @Test
    fun 文案三语一致() {
        assertTrue(ExploreStrings.problems().isEmpty(), ExploreStrings.problems().toString())
    }

    @Test
    fun 词汇按主题分组且没有主题的词进其他() {
        val words = listOf(
            exploreWord("W-a", "甲", "jiǎ", "satu", "one", "甲", topicIds = listOf("T-a")),
            exploreWord("W-b", "乙", "yǐ", "dua", "two", "乙"),
            exploreWord("W-c", "丙", "bǐng", "tiga", "three", "丙", topicIds = listOf("T-missing")),
            exploreWord("W-d", "丁", "dīng", "empat", "four", "丁", topicIds = listOf("T-a", "T-b")),
        )
        val topics = listOf(
            exploreTopic("T-a", "A", "A", "甲组"),
            exploreTopic("T-b", "B", "B", "乙组"),
            exploreTopic("T-empty", "Kosong", "Empty", "空组"),
        )

        val groups = exploreWordGroups(words, topics, emptyMap())

        assertEquals(listOf("T-a", "T-b", OTHER_TOPIC_ID), groups.map { it.id })
        assertEquals(listOf("W-a", "W-d"), groups[0].rows.map { it.id })
        assertEquals(listOf("W-d"), groups[1].rows.map { it.id })
        assertEquals(listOf("W-b", "W-c"), groups[2].rows.map { it.id })
        assertTrue(groups[2].other)
    }

    @Test
    fun 每组进度按该组词计算且已熟悉算已掌握() {
        val words = listOf(
            exploreWord("W-a", "甲", "jiǎ", "satu", "one", "甲", topicIds = listOf("T-a")),
            exploreWord("W-b", "乙", "yǐ", "dua", "two", "乙", topicIds = listOf("T-a")),
            exploreWord("W-c", "丙", "bǐng", "tiga", "three", "丙", topicIds = listOf("T-b")),
        )
        val topics = listOf(exploreTopic("T-a", "A", "A", "甲组"), exploreTopic("T-b", "B", "B", "乙组"))
        val states = mapOf(
            "W-a" to state("W-a", 0.90),
            // 「已熟悉」即使掌握度低也算已掌握（与 KnowledgeState.mastered 一致）。
            "W-b" to state("W-b", 0.10, familiar = true),
            "W-c" to state("W-c", 0.60),
        )

        val groups = exploreWordGroups(words, topics, states)

        assertEquals(2, groups[0].mastered)
        assertEquals(2, groups[0].total)
        assertEquals(100, groups[0].percent)
        assertEquals(0, groups[1].mastered)
        assertEquals(1, groups[1].total)
    }

    @Test
    fun 页头进度按词去重且多主题不重复计数() {
        val words = listOf(
            exploreWord("W-a", "甲", "jiǎ", "satu", "one", "甲", topicIds = listOf("T-a", "T-b")),
            exploreWord("W-b", "乙", "yǐ", "dua", "two", "乙", topicIds = listOf("T-b")),
            exploreWord("W-c", "丙", "bǐng", "tiga", "three", "丙"),
        )
        val states = mapOf(
            "W-a" to state("W-a", 0.95),
            "W-b" to state("W-b", 0.20),
        )

        val progress = exploreWordProgress(words, states)

        assertEquals(ExploreProgressUi(mastered = 1, total = 3), progress)
    }

    @Test
    fun 汉字进度与字表() {
        val chars = listOf(
            exploreChar("C-1", "口", "kǒu"),
            exploreChar("C-2", "碗", "wǎn"),
            exploreChar("C-3", "你", "nǐ", level = 2),
        )
        val states = mapOf(
            "C-1" to state("C-1", 0.90),
            "C-2" to state("C-2", 0.30),
            "C-3" to state("C-3", 0.99),
        )

        val rows = exploreChars(chars, states)
        val progress = exploreCharProgress(chars, states)

        assertEquals(listOf("C-1", "C-2", "C-3"), rows.map { it.id })
        assertEquals("wǎn", rows[1].pinyin)
        assertEquals(ExploreProgressUi(mastered = 2, total = 3), progress)
    }

    @Test
    fun 默认级别取目标级别否则取最近的低级别() {
        assertEquals(3, defaultExploreLevel(3, listOf(1, 2, 3, 4)))
        assertEquals(2, defaultExploreLevel(3, listOf(1, 2, 5)))
        assertEquals(5, defaultExploreLevel(6, listOf(1, 2, 5)))
        assertEquals(9, defaultExploreLevel(9, emptyList()))
        assertEquals(1, defaultExploreLevel(0, listOf(1, 2, 3)))
    }

    @Test
    fun 级别切换在可切换级别间循环() {
        assertEquals(2, nextExploreLevel(listOf(1, 2, 3), 1))
        assertEquals(3, nextExploreLevel(listOf(1, 2, 3), 2))
        assertEquals(1, nextExploreLevel(listOf(1, 2, 3), 3))
        assertEquals(1, nextExploreLevel(listOf(1, 2, 3), 9))
        assertEquals(5, nextExploreLevel(emptyList(), 5))
    }

    @Test
    fun 模型只列出有数据的级别并默认目标级别() = runTest {
        val model = ExploreModel(exploreRepositories())

        val state = model.state.first()

        assertEquals(3, state.level)
        // 4 级只有 levels() 声明、没有考点，不参与切换。
        assertEquals(listOf(2, 3), state.levels)
        assertEquals(4, state.wordGroups.size)
        assertEquals(ExploreProgressUi(mastered = 5, total = 9), state.wordsProgress)
        assertEquals(ExploreProgressUi(mastered = 4, total = 8), state.hanziProgress)
    }

    @Test
    fun 切换到二级后显示二级的词与汉字() = runTest {
        val model = ExploreModel(exploreRepositories())
        model.state.first()

        model.selectLevel(2)
        val state = model.state.first()

        assertEquals(2, state.level)
        assertEquals(1, state.wordGroups.size)
        assertEquals("W-你好", state.wordGroups.single().rows.single().id)
        assertTrue(state.wordGroups.single().other)
        assertEquals(listOf("C-你"), state.chars.map { it.id })
        assertEquals(ExploreProgressUi(mastered = 0, total = 1), state.wordsProgress)
    }

    @Test
    fun 选中主题后换子页会回到组列表() = runTest {
        val model = ExploreModel(exploreRepositories())
        model.state.first()

        model.selectTopic("T-3-饮食")
        assertEquals("T-3-饮食", model.state.first().selectedTopicId)

        model.selectPage(ExplorePage.Pinyin)
        val state = model.state.first()

        assertEquals(ExplorePage.Pinyin, state.page)
        assertNull(state.selectedTopicId)
    }

    @Test
    fun 没有目标时显示引导() = runTest {
        val model = ExploreModel(exploreRepositories(goal = null))

        val state = model.state.first()

        assertTrue(state.goalMissing)
        assertTrue(state.wordGroups.isEmpty())
    }

    @Test
    fun 不存在的主题选择会自动失效() {
        val state = exploreUiState(
            level = 3,
            levels = listOf(3),
            filters = ExploreFilters(level = 3, topicId = "T-missing"),
            words = exploreWords(),
            chars = exploreChars(),
            topics = exploreTopics(),
            states = exploreStates(),
        )

        assertNull(state.selectedTopicId)
    }

    @Test
    fun 主题标题和词条内容来自数据而不是界面文案() {
        val words = listOf(
            exploreWord("W-a", "甲", "jiǎ", "satu", "one", "甲", topicIds = listOf("T-a")),
        )
        val topics = listOf(
            exploreTopic("T-a", "Grup A", "Group A", "甲组"),
        )
        val groups = exploreWordGroups(words, topics, emptyMap())

        assertEquals("甲组", groups.single().title["zh"])
        assertEquals("甲", groups.single().rows.single().hanzi)
        assertEquals("satu", groups.single().rows.single().meaning["id"])
    }

    @Test
    fun 未知考点不算有数据() {
        val unknown = KnowledgePoint.Unknown(id = "X-1", level = 5)
        val state = exploreUiState(
            level = 5,
            levels = listOf(5),
            filters = ExploreFilters(level = 5),
            words = listOf(unknown),
            chars = listOf(unknown),
            topics = listOf(unknown),
            states = emptyMap<String, KnowledgeState>(),
        )
        assertEquals(ExploreProgressUi(), state.wordsProgress)
        assertEquals(ExploreProgressUi(), state.hanziProgress)
        assertTrue(state.wordGroups.isEmpty())
    }
}
