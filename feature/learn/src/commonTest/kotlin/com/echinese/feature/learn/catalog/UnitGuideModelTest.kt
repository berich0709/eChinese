package com.echinese.feature.learn.catalog

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.Sentence
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * P07 单元指南：关键句逐字拼音、词 / 语法分组、掌握小圈、跳过测试入口与缺失降级。
 * 数据用 [catalogRepositories] 的内存假仓库，不联网。
 */
class UnitGuideModelTest {
    @Test
    fun 单元指南汇总话题关键句考点与跳过测试() = runTest {
        val model = UnitGuideModel(catalogRepositories(), "hsk3", "U-3-2")
        val state = model.state.first { it.loaded }
        assertTrue(state.loaded)
        assertEquals(2, state.unitOrder)
        assertEquals("Bisa memesan makanan", state.unitTitle[Langs.ID])
        assertEquals(listOf("Makan"), state.topics.map { it[Langs.ID] })
        assertEquals(3, state.keySentences.size)
        assertEquals("P-3-testout", state.testOutPaperId)

        val sentence = state.keySentences.first()
        assertEquals("fú wù yuán qǐng gěi wǒ cài dān", sentence.pinyin)
        assertEquals("Pelayan, tolong beri saya menu.", sentence.translation[Langs.ID])
        assertEquals("tts:服务员，请给我菜单。", sentence.audio?.url)

        assertEquals(listOf(GuideGroupKind.Word, GuideGroupKind.Grammar), state.groups.map { it.kind })
        val words = state.groups.first { it.kind == GuideGroupKind.Word }.points
        val grammar = state.groups.first { it.kind == GuideGroupKind.Grammar }.points
        assertEquals(9, words.size)
        assertEquals(2, grammar.size)
        assertEquals("W-菜单", words.first().point.id)
        assertTrue(words.first().mastered)
        assertEquals(0.95, words.first().mastery)
        assertEquals(false, words.first { it.point.id == "W-碗" }.mastered)
        assertEquals("G-3-量词-01", grammar.first().point.id)
    }

    @Test
    fun 收藏写回仓库并点亮星标() = runTest {
        val repos = catalogRepositories(favorites = setOf("W-菜单"))
        val model = UnitGuideModel(repos, "hsk3", "U-3-2")
        val state = model.state.first { it.loaded }
        assertTrue("W-菜单" in state.favoriteIds)

        model.setFavorite("W-碗", true)
        val updated = model.state.first { "W-碗" in it.favoriteIds }
        assertTrue("W-菜单" in updated.favoriteIds)
        assertTrue("W-碗" in updated.favoriteIds)
    }

    @Test
    fun 单元取不到时标记缺失() = runTest {
        val model = UnitGuideModel(catalogRepositories(), "hsk3", "U-missing")
        val state = model.state.first { it.loaded }
        assertTrue(state.missing)
        assertEquals(0, state.keySentences.size)
        assertTrue(state.groups.isEmpty())
        assertNull(state.testOutPaperId)
    }

    @Test
    fun 考点分组只收词与语法并保持顺序() {
        val wordA = word("W-a", "甲", "jiǎ")
        val wordB = word("W-b", "乙", "yǐ")
        val grammar = grammar("G-a", "句型", "pattern", "Pattern", "句型")
        val char = KnowledgePoint.Char(id = "C-a", level = 3, char = "甲")
        val topic = topic("T-a", "Topik", "Topic", "话题")
        val groups = buildGuideGroups(
            points = listOf(wordA, char, grammar, topic, wordB),
            states = mapOf("W-a" to knowledge("W-a", 0.9)),
        )
        assertEquals(listOf(GuideGroupKind.Word, GuideGroupKind.Grammar), groups.map { it.kind })
        assertEquals(listOf("W-a", "W-b"), groups.first().points.map { it.point.id })
        assertEquals(listOf("G-a"), groups.last().points.map { it.point.id })
        assertTrue(groups.first().points.first().mastered)
        assertEquals(false, groups.first().points.last().mastered)
    }

    @Test
    fun 考点文案用汉字与句型() {
        val word = word("W-菜单", "菜单", "càidān")
        assertEquals("菜单", guidePointLabel(word, Langs.ID))
        assertEquals(
            "数词 + 量词 + 名词",
            guidePointLabel(grammar("G-a", "数词 + 量词 + 名词", "id", "en", "zh"), Langs.ZH),
        )
        // 没有句型时退到当前语言标题。
        assertEquals(
            "一 + 量词 + 名词",
            guidePointLabel(grammar("G-b", "", "id", "en", "一 + 量词 + 名词"), Langs.ZH),
        )
    }

    @Test
    fun 关键句拼音跳过标点() {
        assertEquals("fú wù yuán qǐng gěi wǒ cài dān", sentencePinyin(catalogSentences.first()))
        assertEquals("", sentencePinyin(Sentence(text = "你好")))
    }

    @Test
    fun 话题行跳过空标题() {
        val topics = listOf(
            LocalizedText.Empty,
            localized("Makan", "Eating out", "吃饭"),
        )
        assertEquals("Makan", topicsText(topics, Langs.ID))
        assertEquals("吃饭", topicsText(topics, Langs.ZH))
        assertEquals("", topicsText(emptyList(), Langs.ID))
    }

    @Test
    fun 分组标题按语言拼接数量() {
        val zh = Strings(Langs.ZH, listOf(CatalogStrings))
        val id = Strings(Langs.ID, listOf(CatalogStrings))
        assertEquals("词汇 9", guideGroupTitle(GuideGroupKind.Word, 9, zh))
        assertEquals("语法 2", guideGroupTitle(GuideGroupKind.Grammar, 2, zh))
        assertEquals("Kosakata 9", guideGroupTitle(GuideGroupKind.Word, 9, id))
    }

    @Test
    fun 顶栏标题与入口同名要点() {
        val zh = Strings(Langs.ZH, listOf(CatalogStrings))
        val id = Strings(Langs.ID, listOf(CatalogStrings))
        assertEquals("要点", unitGuideTitle(zh))
        assertEquals("Poin kunci", unitGuideTitle(id))
    }
}
