package com.echinese.core.data.ai

import com.echinese.core.model.Langs
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiText
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** C-2：MockAiService.readingText 的选篇、轮换、三语翻译与 knownWordCount。 */
class MockReadingTextTest {

    @Test
    fun 离线返回null不消耗次数() = runTest {
        val service = MockAiService(MutableStateFlow(false), FakeClock())

        assertNull(service.readingText(AiContext(lang = Langs.ID, hskLevel = "HSK 3"), listOf("菜单")))

        assertEquals(0, service.quota.value.used)
    }

    @Test
    fun 按级别挑最接近的一篇() = runTest {
        assertEquals("reading-hsk1-day", text("HSK 1").id)
        assertEquals("reading-hsk1-day", text("HSK 2").id)
        assertEquals("reading-hsk3-meal", text("HSK 3").id)
        assertEquals("reading-hsk3-meal", text("HSK 4").id)
        assertEquals("reading-hsk5-pay", text("HSK 5").id)
        assertEquals("reading-hsk5-pay", text("HSK 9").id)
        assertEquals("reading-hsk1-day", text(null).id)
    }

    @Test
    fun 同一级别连续请求会轮换到下一篇() = runTest {
        val service = service()

        assertEquals("reading-hsk3-meal", service.readingText(context("HSK 3"), emptyList())?.id)
        assertEquals("reading-hsk5-pay", service.readingText(context("HSK 3"), emptyList())?.id)
        assertEquals("reading-hsk1-day", service.readingText(context("HSK 3"), emptyList())?.id)
        assertEquals("reading-hsk3-meal", service.readingText(context("HSK 3"), emptyList())?.id)
    }

    @Test
    fun knownWordCount是学过的词与课文用词的交集() = runTest {
        val text = text("HSK 3", listOf("菜单", "便宜", "服务员", "没学过", "菜单"))

        assertEquals(3, text.knownWordCount)
    }

    @Test
    fun 翻译按讲解语言给出三语之一() = runTest {
        assertTrue(text("HSK 3", lang = Langs.ID).sentences.first().translation.contains("restoran"))
        assertTrue(text("HSK 3", lang = Langs.EN).sentences.first().translation.contains("restaurant"))
        assertTrue(text("HSK 3", lang = Langs.ZH).sentences.first().translation.contains("饭馆"))
    }

    @Test
    fun 每篇都有拼音和读后题且新词不超过两个() = runTest {
        for (level in listOf(1, 3, 5)) {
            val text = text("HSK $level")
            assertTrue(text.sentences.isNotEmpty())
            assertTrue(text.sentences.all { it.zh.isNotBlank() && it.pinyin.isNotBlank() })
            assertTrue(text.questions.isNotEmpty())
            assertTrue(text.newWords.size <= 2, "$level 新词超过 2 个")
            assertTrue(text.questions.all { it.options.size >= 2 && it.answerIndex in it.options.indices })
        }
    }

    @Test
    fun 精选课文按级别给且离线也能读() = runTest {
        val service = MockAiService(MutableStateFlow(false), FakeClock())
        val curated = service.curatedTexts(AiContext(lang = Langs.ID, hskLevel = "HSK 3"))

        assertEquals(listOf("reading-hsk3-meal"), curated.map { it.id })
        assertEquals(0, service.quota.value.used)
    }

    @Test
    fun featured是内置第一篇并可计算用过词数() = runTest {
        val text = MockReadingTexts.featured(Langs.ID, listOf("公园", "你好", "不存在"))

        assertEquals("reading-hsk1-day", text.id)
        assertEquals(2, text.knownWordCount)
    }

    @Test
    fun forLevel可按截图需要取指定级别() = runTest {
        val text = MockReadingTexts.forLevel(3, Langs.ID, listOf("菜单"))

        assertEquals("reading-hsk3-meal", text.id)
        assertEquals(1, text.knownWordCount)
    }

    private fun service(): MockAiService = MockAiService(MutableStateFlow(true), FakeClock())

    private suspend fun text(
        hskLevel: String?,
        knownWords: List<String> = emptyList(),
        lang: String = Langs.ID,
    ): AiText = service().readingText(context(hskLevel, lang), knownWords)!!

    private fun context(hskLevel: String?, lang: String = Langs.ID): AiContext =
        AiContext(lang = lang, hskLevel = hskLevel)
}
