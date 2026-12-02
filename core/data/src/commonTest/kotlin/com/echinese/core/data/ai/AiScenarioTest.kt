package com.echinese.core.data.ai

import com.echinese.core.model.Langs
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 情景对话脚本：opening、目标推进、`[goal:N]` 标记、常见错误纠正。 */
class AiScenarioTest {

    @Test
    fun 缺量词时先发Correction再推进目标() = runTest {
        val service = newService()
        val chunks = service.reply(listOf(userMsg("我要茶")), ctx(scenarioId = "u2")).toList()

        val correction = assertIs<AiChunk.Correction>(chunks.first())
        assertEquals("我要茶", correction.correction.original)
        assertEquals("我要一杯茶。", correction.correction.corrected)
        assertNotNull(correction.correction.note)

        assertIs<AiChunk.Delta>(chunks[1])
        assertTrue(streamed(chunks).startsWith("[goal:1]"))
        assertIs<AiChunk.Done>(chunks.last())
        assertEquals(1, service.quota.value.used)
    }

    @Test
    fun 缺是时纠正自我介绍() = runTest {
        val chunks = newService().reply(listOf(userMsg("我印尼人")), ctx(scenarioId = "u1")).toList()
        val correction = assertIs<AiChunk.Correction>(chunks.first())
        assertEquals("我是印尼人。", correction.correction.corrected)
        assertTrue(streamed(chunks).startsWith("[goal:1]"))
    }

    @Test
    fun 语序错误时纠正() = runTest {
        val chunks = newService().reply(listOf(userMsg("我茶要")), ctx(scenarioId = "u2")).toList()
        val correction = assertIs<AiChunk.Correction>(chunks.first())
        assertEquals("我要一杯茶。", correction.correction.corrected)
    }

    @Test
    fun 没有错误时直接回复() = runTest {
        val chunks = newService().reply(listOf(userMsg("我要一杯茶")), ctx(scenarioId = "u2")).toList()
        assertTrue(chunks.none { it is AiChunk.Correction })
        assertTrue(streamed(chunks).startsWith("[goal:1]"))
    }

    @Test
    fun 按目标推进并在最后给总结() = runTest {
        val service = newService()
        val history = mutableListOf<AiMessage>()
        val replies = listOf("我要面条", "我要一杯茶", "多少钱")
        val texts = replies.mapIndexed { i, text ->
            history += userMsg(text, at = i.toLong())
            val chunks = service.reply(history.toList(), ctx(scenarioId = "u2")).toList()
            streamed(chunks).also { reply ->
                history += AiMessage("a-$i", AiRole.Assistant, reply, i.toLong() + 100)
            }
        }

        assertTrue(texts[0].startsWith("[goal:1]"))
        assertTrue(texts[1].startsWith("[goal:2]"))
        assertTrue(texts[2].startsWith("[goal:3]"))
        assertTrue(texts[2].contains("58"))
        assertEquals(3, service.quota.value.used)
    }

    @Test
    fun 目标完成后继续说话给收尾不再打勾() = runTest {
        val service = newService()
        val history = mutableListOf<AiMessage>()
        repeat(3) { i ->
            history += userMsg("第${i + 1}句", at = i.toLong())
            history += AiMessage("a-$i", AiRole.Assistant, "[goal:${i + 1}] ok", i.toLong() + 100)
        }
        history += userMsg("第四句", at = 10)
        val text = streamed(service.reply(history.toList(), ctx(scenarioId = "u2")).toList())
        assertFalse(text.startsWith("["))
    }

    @Test
    fun 六个大类各至少一个三语情景() = runTest {
        val scenarios = newService().scenarios("hsk1")
        assertEquals(
            listOf("self_intro", "food", "shopping", "transport", "family", "work"),
            scenarios.map { it.category },
        )
        assertEquals(listOf("u1", "u2", "u3", "u4", "u5", "u6"), scenarios.map { it.id })
        assertEquals(listOf("u1", "u2", "u3", "u4", "u5", "u6"), scenarios.map { it.unitId })
        scenarios.forEach { scenario ->
            assertTrue(scenario.opening.isNotBlank())
            assertEquals(3, scenario.title.values.size)
            assertEquals(3, scenario.aiRole.values.size)
            assertEquals(3, scenario.userRole.values.size)
            assertTrue(scenario.goals.isNotEmpty())
            assertTrue(scenario.goals.all { it.values.size == 3 })
        }
        assertEquals(2, scenarios[0].goals.size)
        assertEquals(3, scenarios[1].goals.size)
    }

    @Test
    fun 情景大类只有六个取值且没有未知值() {
        val categories = ScenarioScripts.all.map { it.scenario.category }.toSet()
        assertEquals(setOf("self_intro", "food", "shopping", "transport", "family", "work"), categories)
    }

    @Test
    fun 情景脚本回复加目标标记也不超过120字() {
        ScenarioScripts.all.forEach { script ->
            script.turns.forEach { turn ->
                val marker = "[goal:${turn.goal}] "
                for (lang in listOf(Langs.ID, Langs.EN, Langs.ZH)) {
                    val text = marker + turn.text.get(lang)
                    assertTrue(text.length <= MAX_REPLY_CHARS, "${script.scenario.id} $lang: $text")
                }
            }
            for (lang in listOf(Langs.ID, Langs.EN, Langs.ZH)) {
                assertTrue(script.wrapUp.get(lang).length <= MAX_REPLY_CHARS)
            }
        }
    }

    @Test
    fun 中文语境下纠正说明也是中文() = runTest {
        val chunks = newService().reply(listOf(userMsg("我要茶")), ctx(Langs.ZH, scenarioId = "u2")).toList()
        val correction = assertIs<AiChunk.Correction>(chunks.first())
        assertTrue(correction.correction.note!!.contains("量词"))
    }

    @Test
    fun 纠正说明按讲解语言给印尼语英语中文() = runTest {
        val notes = listOf(Langs.ID, Langs.EN, Langs.ZH).associateWith { lang ->
            val chunks = newService().reply(listOf(userMsg("我要茶")), ctx(lang, scenarioId = "u2")).toList()
            assertIs<AiChunk.Correction>(chunks.first()).correction.note.orEmpty()
        }
        assertTrue(notes.getValue(Langs.ID).startsWith("Tambahkan kata penggolong"), notes.getValue(Langs.ID))
        assertTrue(notes.getValue(Langs.EN).startsWith("Add a measure word"), notes.getValue(Langs.EN))
        assertTrue(notes.getValue(Langs.ZH).contains("量词"), notes.getValue(Langs.ZH))
    }

    private fun newService(): MockAiService = MockAiService(MutableStateFlow(true), FakeClock())

    private fun ctx(lang: String = Langs.ID, scenarioId: String? = null): AiContext =
        AiContext(lang = lang, scenarioId = scenarioId)

    private fun userMsg(text: String, at: Long = 0): AiMessage =
        AiMessage("u-${text}-$at", AiRole.User, text, at)

    private fun streamed(chunks: List<AiChunk>): String =
        chunks.filterIsInstance<AiChunk.Delta>().joinToString("") { it.text }
}
