package com.echinese.core.data.ai

import com.echinese.core.model.LangCode
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.Langs
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** 关键词路由、三语预设、词库提取和 120 字上限。 */
class AiContentTest {

    @Test
    fun 关键词路由覆盖七类意图() {
        assertEquals(AiIntent.Meaning, routeIntent("这个词什么意思？"))
        assertEquals(AiIntent.Sentence, routeIntent("帮我造个句"))
        assertEquals(AiIntent.Correction, routeIntent("帮我改句子"))
        assertEquals(AiIntent.Grammar, routeIntent("语法怎么学"))
        assertEquals(AiIntent.Exam, routeIntent("我的 HSK 考试怎么准备"))
        assertEquals(AiIntent.Greeting, routeIntent("你好"))
        assertEquals(AiIntent.General, routeIntent("今天天气怎么样"))
        assertEquals(AiIntent.Meaning, routeIntent("茶"))
    }

    @Test
    fun 英文与印尼语关键词也能路由() {
        assertEquals(AiIntent.Meaning, routeIntent("What does this word mean?"))
        assertEquals(AiIntent.Sentence, routeIntent("Make a sentence"))
        assertEquals(AiIntent.Correction, routeIntent("Please correct my sentence"))
        assertEquals(AiIntent.Grammar, routeIntent("I want to learn grammar"))
        assertEquals(AiIntent.Exam, routeIntent("How to prepare for HSK?"))
        assertEquals(AiIntent.Greeting, routeIntent("Halo, apa kabar?"))
        assertEquals(AiIntent.General, routeIntent("Saya suka makan"))

        assertEquals(AiIntent.Meaning, routeIntent("Apa arti kata ini?"))
        assertEquals(AiIntent.Sentence, routeIntent("Buat kalimat"))
        assertEquals(AiIntent.Correction, routeIntent("Perbaiki kalimat saya"))
        assertEquals(AiIntent.Grammar, routeIntent("Tata bahasa Mandarin"))
        assertEquals(AiIntent.Exam, routeIntent("Ujian HSK"))
    }

    @Test
    fun 从问句里认出词库中的词() {
        assertEquals("茶", findWord("茶是什么意思")?.word)
        assertEquals("菜单", findWord("菜单怎么读")?.word)
        assertEquals("服务员", findWord("服务员用中文怎么说")?.word)
        assertEquals(null, findWord("今天天气怎么样"))
    }

    @Test
    fun 全部词条的三语问义与造句都不超过120字() = runTest {
        for (word in aiWords) {
            for (lang in listOf(Langs.ID, Langs.EN, Langs.ZH)) {
                for (intent in listOf(AiIntent.Meaning, AiIntent.Sentence)) {
                    val text = presetReply(intent, word.word, lang)
                    assertTrue(text.isNotBlank(), "$lang ${word.word} $intent")
                    assertTrue(text.length <= MAX_REPLY_CHARS, "$lang ${word.word} $intent: $text")
                }
            }
        }
    }

    @Test
    fun 回复跟随讲解语言并带拼音() = runTest {
        val service = service()
        val id = streamed(service.reply(listOf(userMsg("你好")), ctx(Langs.ID)).toList())
        val en = streamed(service.reply(listOf(userMsg("你好")), ctx(Langs.EN)).toList())
        val zh = streamed(service.reply(listOf(userMsg("你好")), ctx(Langs.ZH)).toList())

        assertTrue(id.contains("Halo"))
        assertTrue(en.contains("Hi!"))
        assertTrue(zh.contains("你好"))
        // 中文句子都带拼音
        assertTrue(id.contains("nǐ hǎo"))
        assertTrue(en.contains("nǐ hǎo"))
        assertTrue(zh.contains("nǐ hǎo", ignoreCase = true))
    }

    @Test
    fun 未知语言按印尼语处理() = runTest {
        val text = streamed(service().reply(listOf(userMsg("你好")), ctx("fr")).toList())
        assertTrue(text.contains("Halo"))
    }

    @Test
    fun 七类意图的回复都不超过120字且以Done结束() = runTest {
        val queries = listOf(
            "这个词什么意思",
            "帮我造个句",
            "帮我改句子",
            "语法怎么学",
            "HSK 考试怎么准备",
            "你好",
            "今天天气怎么样",
        )
        val service = service()
        for (lang in listOf(Langs.ID, Langs.EN, Langs.ZH)) {
            for (query in queries) {
                val chunks = service.reply(listOf(userMsg(query)), ctx(lang)).toList()
                assertIs<AiChunk.Done>(chunks.last())
                val text = streamed(chunks)
                assertTrue(text.isNotBlank(), "$lang $query")
                assertTrue(text.length <= MAX_REPLY_CHARS, "$lang $query: $text")
            }
        }
    }

    @Test
    fun 超长文本会截断到120字以内() {
        val long = "字".repeat(200)
        val cut = fitReply(long)
        assertTrue(cut.length <= MAX_REPLY_CHARS)
        assertTrue(cut.endsWith("…"))
    }

    private fun service(): MockAiService = MockAiService(MutableStateFlow(true), FakeClock())

    private fun ctx(lang: LangCode): AiContext = AiContext(lang = lang)

    private fun userMsg(text: String): AiMessage = AiMessage("u-$text", AiRole.User, text, 0)

    private fun streamed(chunks: List<AiChunk>): String =
        chunks.filterIsInstance<AiChunk.Delta>().joinToString("") { it.text }
}
