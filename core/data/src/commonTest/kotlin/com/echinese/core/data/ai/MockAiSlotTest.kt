package com.echinese.core.data.ai

import com.echinese.core.model.Langs
import com.echinese.core.model.ai.AiCapabilities
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiSlots
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** MockAiService.slot：三栏格式、按语言、小结、逐字流出、离线 / 次数。 */
class MockAiSlotTest {

    @Test
    fun explain固定三栏并逐字流出() = runTest {
        val service = newService()
        val chunks = service.slot(
            slot = AiSlots.STEP_AFTER_ANSWER,
            capability = AiCapabilities.EXPLAIN,
            context = AiContext(lang = Langs.ZH),
            payload = wrongAnswerPayload(),
        ).toList()

        assertIs<AiChunk.Done>(chunks.last())
        val deltas = chunks.filterIsInstance<AiChunk.Delta>()
        assertTrue(deltas.size > 1, "应当是逐字流出")
        assertTrue(deltas.all { it.text.length in 2..4 })
        assertTrue(chunks.none { it is AiChunk.Failed || it is AiChunk.Correction })
        val text = deltas.joinToString("") { it.text }
        assertTrue(text.contains("对的地方："), text)
        assertTrue(text.contains("错的地方："), text)
        assertTrue(text.contains("例句："), text)
        assertTrue(text.contains("菜单"), text)
        assertEquals(1, service.quota.value.used)
    }

    @Test
    fun explain的栏目标题按讲解语言给印尼语和英语() = runTest {
        val id = streamed(newService().slot(AiSlots.STEP_AFTER_ANSWER, AiCapabilities.EXPLAIN, AiContext(lang = Langs.ID), wrongAnswerPayload()))
        assertTrue(id.contains("Yang benar:"), id)
        assertTrue(id.contains("Yang salah:"), id)
        assertTrue(id.contains("Contoh:"), id)

        val en = streamed(newService().slot(AiSlots.STEP_AFTER_ANSWER, AiCapabilities.EXPLAIN, AiContext(lang = Langs.EN), wrongAnswerPayload()))
        assertTrue(en.contains("What's right:"), en)
        assertTrue(en.contains("What's wrong:"), en)
        assertTrue(en.contains("Example:"), en)
    }

    @Test
    fun 课文句子的解释也给三栏且带例句() = runTest {
        val payload = buildJsonObject {
            put("sentence", "今天天气很好。")
            put("translation", "Hari ini cuacanya bagus.")
        }
        val text = streamed(newService().slot(AiSlots.TEXT_SENTENCE, AiCapabilities.EXPLAIN, AiContext(lang = Langs.ZH), payload))
        assertTrue(text.contains("对的地方："), text)
        assertTrue(text.contains("错的地方："), text)
        assertTrue(text.contains("例句："), text)
        assertTrue(text.contains("今天天气很好"), text)
    }

    @Test
    fun summary给两三句并引用本次作答数字() = runTest {
        val payload = buildJsonObject {
            put("lessonId", "ls-1")
            put("answered", 12)
            put("correct", 9)
            put("minutes", 14)
        }
        val text = streamed(newService().slot(AiSlots.SESSION_COMPLETE, AiCapabilities.SUMMARY, AiContext(lang = Langs.ZH), payload))
        assertTrue(text.contains("12"), text)
        assertTrue(text.contains("9"), text)
        assertTrue(text.count { it == '。' } >= 2, text)
        assertTrue(text.length <= MAX_REPLY_CHARS)
    }

    @Test
    fun 情景小结引用完成的目标与轮次() = runTest {
        val payload = buildJsonObject {
            put("scenarioId", "u2")
            put("goals", 3)
            put("done", 2)
            put("turns", 4)
        }
        val text = streamed(newService().slot(AiSlots.SESSION_COMPLETE, AiCapabilities.SUMMARY, AiContext(lang = Langs.ID), payload))
        assertTrue(text.contains("2/3"), text)
        assertTrue(text.contains("4"), text)
        assertTrue(text.length <= MAX_REPLY_CHARS)
    }

    @Test
    fun 其他能力也有预设回复且不超过120字() = runTest {
        val service = newService()
        listOf(AiCapabilities.SIMILAR, AiCapabilities.EXAMPLES, AiCapabilities.REASON, AiCapabilities.CORRECT).forEach { capability ->
            val text = streamed(service.slot(AiSlots.STEP_AFTER_ANSWER, capability, AiContext(lang = Langs.EN), wrongAnswerPayload()))
            assertTrue(text.isNotBlank(), capability)
            assertTrue(text.length <= MAX_REPLY_CHARS, capability)
        }
    }

    @Test
    fun 离线时首块是Offline且不消耗次数() = runTest {
        val service = MockAiService(MutableStateFlow(false), FakeClock(), limit = 2)
        val chunks = service.slot(AiSlots.STEP_AFTER_ANSWER, AiCapabilities.EXPLAIN, AiContext(lang = Langs.ID), wrongAnswerPayload()).toList()
        assertEquals(listOf<AiChunk>(AiChunk.Failed(AiFailure.Offline)), chunks)
        assertEquals(0, service.quota.value.used)
    }

    @Test
    fun 次数用完后返回QuotaExceeded() = runTest {
        val service = newService(limit = 1)
        assertIs<AiChunk.Done>(
            service.slot(AiSlots.STEP_AFTER_ANSWER, AiCapabilities.EXPLAIN, AiContext(lang = Langs.ID), wrongAnswerPayload()).toList().last(),
        )
        val second = service.slot(AiSlots.STEP_AFTER_ANSWER, AiCapabilities.EXPLAIN, AiContext(lang = Langs.ID), wrongAnswerPayload()).toList()
        assertEquals(listOf<AiChunk>(AiChunk.Failed(AiFailure.QuotaExceeded)), second)
        assertEquals(1, service.quota.value.used)
    }

    private fun newService(limit: Int? = null): MockAiService =
        MockAiService(MutableStateFlow(true), FakeClock(), limit)

    private fun wrongAnswerPayload(): JsonObject = buildJsonObject {
        put("stepId", "st-1")
        put("stepType", "single_choice")
        put("kind", "listening")
        put("correct", false)
        put("answer", "米饭")
        put("expected", "菜单")
        put("instruction", "Pilih kata yang Anda dengar")
    }

    private suspend fun streamed(flow: kotlinx.coroutines.flow.Flow<AiChunk>): String =
        flow.toList().filterIsInstance<AiChunk.Delta>().joinToString("") { it.text }
}
