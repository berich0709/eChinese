package com.echinese.core.data.ai

import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.content.Step
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** MockAiService：流式顺序、虚拟时间、离线、次数、讲解、线程。 */
class MockAiServiceTest {

    @Test
    fun 流式顺序是若干Delta后Done() = runTest {
        val chunks = newService().reply(listOf(userMsg("你好")), ctx()).toList()

        assertIs<AiChunk.Done>(chunks.last())
        val deltas = chunks.dropLast(1)
        assertTrue(deltas.isNotEmpty())
        assertTrue(deltas.all { it is AiChunk.Delta })
        // 每块 2–4 个字符
        assertTrue(deltas.all { (it as AiChunk.Delta).text.length in 2..4 })
        assertTrue(chunks.none { it is AiChunk.Failed || it is AiChunk.Correction })
        assertTrue(streamed(chunks).contains("Lin Laoshi"))
    }

    @Test
    fun 逐字流出的第一块在40ms后出现() = runTest {
        val chunks = mutableListOf<AiChunk>()
        val job = launch {
            newService().reply(listOf(userMsg("你好")), ctx()).collect { chunks += it }
        }
        runCurrent()
        assertTrue(chunks.isEmpty())

        advanceTimeBy(39)
        runCurrent()
        assertTrue(chunks.isEmpty())

        advanceTimeBy(1)
        runCurrent()
        assertIs<AiChunk.Delta>(chunks.first())

        advanceUntilIdle()
        job.join()
        assertIs<AiChunk.Done>(chunks.last())
    }

    @Test
    fun 离线时首块是Failed_Offline且不消耗次数() = runTest {
        val online = MutableStateFlow(false)
        val service = MockAiService(online, FakeClock(), limit = 2)

        val reply = service.reply(listOf(userMsg("你好")), ctx()).toList()
        assertEquals(listOf<AiChunk>(AiChunk.Failed(AiFailure.Offline)), reply)
        assertEquals(0, service.quota.value.used)

        val explain = service.explain(step(), null, "菜单", ctx()).toList()
        assertEquals(AiChunk.Failed(AiFailure.Offline), explain.single())
        assertEquals(0, service.quota.value.used)

        // 恢复联网后同一个实例可以继续用
        online.value = true
        assertIs<AiChunk.Done>(service.reply(listOf(userMsg("你好")), ctx()).toList().last())
        assertEquals(1, service.quota.value.used)
    }

    @Test
    fun 次数用完后续流式请求返回QuotaExceeded() = runTest {
        val service = newService(limit = 1)

        assertIs<AiChunk.Done>(service.reply(listOf(userMsg("你好")), ctx()).toList().last())
        assertEquals(1, service.quota.value.used)
        assertTrue(service.quota.value.exhausted)

        val second = service.reply(listOf(userMsg("你好")), ctx()).toList()
        assertEquals(listOf<AiChunk>(AiChunk.Failed(AiFailure.QuotaExceeded)), second)
        assertEquals(1, service.quota.value.used)

        val explain = service.explain(step(), null, "菜单", ctx()).toList()
        assertEquals(AiChunk.Failed(AiFailure.QuotaExceeded), explain.single())
        assertEquals(1, service.quota.value.used)
    }

    @Test
    fun 不限次数时持续可用() = runTest {
        val service = newService(limit = null)
        repeat(3) {
            assertIs<AiChunk.Done>(service.reply(listOf(userMsg("你好")), ctx()).toList().last())
        }
        assertEquals(3, service.quota.value.used)
        assertFalse(service.quota.value.exhausted)
    }

    @Test
    fun 讲解使用解析和答案并给出类似例句() = runTest {
        val service = newService()
        val chunks = service.explain(stepWithExplanation(), null, "茶 chá", ctx(Langs.ID)).toList()
        val text = streamed(chunks)

        assertIs<AiChunk.Done>(chunks.last())
        assertTrue(text.contains("teh"))
        assertTrue(text.contains("茶"))
        assertTrue(text.contains("Wǒ hē chá"))
        assertTrue(text.length <= MAX_REPLY_CHARS)
        assertEquals(1, service.quota.value.used)

        val zh = streamed(service.explain(stepWithExplanation(), null, "茶 chá", ctx(Langs.ZH)).toList())
        assertTrue(zh.contains("因为"))
        assertTrue(zh.contains("例句"))
        assertTrue(zh.length <= MAX_REPLY_CHARS)
    }

    @Test
    fun 没有解析时用通用模板且超长会被截断() = runTest {
        val service = newService()
        val plain = streamed(service.explain(Step(id = "s2", type = "single_choice"), null, "菜单", ctx(Langs.EN)).toList())
        assertTrue(plain.contains("This question tests"))
        assertTrue(plain.contains("菜单"))
        assertTrue(plain.length <= MAX_REPLY_CHARS)

        val long = Step(
            id = "s3",
            type = "single_choice",
            explanation = LocalizedText.of(Langs.EN to "x".repeat(300)),
        )
        val truncated = streamed(service.explain(long, null, "菜单", ctx(Langs.EN)).toList())
        assertTrue(truncated.length <= MAX_REPLY_CHARS)
    }

    @Test
    fun 线程按时间保存且互不影响并可清空() = runTest {
        val service = newService()
        assertTrue(service.thread("free").first().isEmpty())

        service.append("free", userMsg("第二句", at = 2_000))
        service.append("free", userMsg("第一句", at = 1_000))
        assertEquals(listOf("第一句", "第二句"), service.thread("free").first().map { it.text })
        assertTrue(service.thread("scenario/u2").first().isEmpty())

        service.clearThread("free")
        assertTrue(service.thread("free").first().isEmpty())
    }

    @Test
    fun append补齐缺失的id和时间() = runTest {
        val service = MockAiService(MutableStateFlow(true), FakeClock(now = 1_234))
        service.append("free", AiMessage("", AiRole.User, "你好", 0))

        val message = service.thread("free").first().single()
        assertTrue(message.id.isNotBlank())
        assertEquals(1_234L, message.atMs)
    }

    @Test
    fun 未知情景按自由问答处理() = runTest {
        val text = streamed(newService().reply(listOf(userMsg("你好")), ctx(scenarioId = "nope")).toList())
        assertTrue(text.contains("Lin Laoshi"))
    }

    private fun newService(limit: Int? = null): MockAiService =
        MockAiService(MutableStateFlow(true), FakeClock(), limit)

    private fun ctx(lang: LangCode = Langs.ID, scenarioId: String? = null): AiContext =
        AiContext(lang = lang, scenarioId = scenarioId)

    private fun userMsg(text: String, at: Long = 0): AiMessage =
        AiMessage("u-${text}-$at", AiRole.User, text, at)

    private fun step(): Step = Step(id = "s1", type = "single_choice")

    private fun stepWithExplanation(): Step = Step(
        id = "s1",
        type = "single_choice",
        explanation = LocalizedText.of(
            Langs.ID to "「茶」berarti teh.",
            Langs.EN to "茶 means tea.",
            Langs.ZH to "「茶」：用茶叶泡的饮料。",
        ),
        knowledge = listOf("word:茶"),
    )

    private fun streamed(chunks: List<AiChunk>): String =
        chunks.filterIsInstance<AiChunk.Delta>().joinToString("") { it.text }
}
