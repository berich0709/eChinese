package com.echinese.engine.scoring.rules.pending

import com.echinese.core.model.score.ScoreUpdate
import com.echinese.core.model.content.ScoringSpec
import com.echinese.core.model.score.Grader
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MockPendingScoreServiceTest {
    private val spec = Json.parseToJsonElement("""{"text":"你好中文"}""") as JsonObject
    private val response = Json.parseToJsonElement("""{"audioRef":"audio-1","durationMs":1200}""") as JsonObject

    @Test
    fun 判分返回待出分后两秒回填为已出分() = runTest {
        val engine = ScoringEngine(builtInRules())
        val pending = engine.score(ScoringSpec("remote", spec), response)
        assertTrue(pending is ScoreResult.Pending)

        val service = MockPendingScoreService(backgroundScope, Random(7))
        val updates = mutableListOf<ScoreUpdate>()
        backgroundScope.launch { service.updates.collect { updates += it } }
        runCurrent()

        service.submit(pending as ScoreResult.Pending, spec, response)
        advanceTimeBy(1_999)
        runCurrent()
        assertTrue(updates.isEmpty(), "2 秒前不应该回填")

        advanceTimeBy(2)
        runCurrent()
        assertEquals(1, updates.size)
        val update = updates.single()
        assertEquals(pending.ticket, update.ticket)
        assertTrue(update.result is ScoreResult.Graded, "回填结果应该是 Graded")
    }

    @Test
    fun remote回填70到95分并带逐字问题标注() = runTest {
        val service = MockPendingScoreService(backgroundScope, Random(11))
        val updates = mutableListOf<ScoreUpdate>()
        backgroundScope.launch { service.updates.collect { updates += it } }
        runCurrent()

        service.submit(ScoreResult.Pending(Grader.Remote, "remote-1"), spec, response)
        advanceTimeBy(MOCK_REMOTE_BACKFILL_DELAY_MS + 1)
        runCurrent()

        val graded = updates.single().result as ScoreResult.Graded
        assertTrue(graded.score in 0.70..0.95, "score=${graded.score}")
        val detail = graded.detail!!
        val percent = detail["percent"]!!.jsonPrimitive.int
        assertTrue(percent in 70..95, "percent=$percent")
        assertEquals(percent / 100.0, graded.score)
        assertEquals("你好中文", detail["expected"]!!.jsonPrimitive.content)

        val chars = detail["chars"]!!.jsonArray
        assertEquals(4, chars.size)
        chars.forEachIndexed { index, element ->
            val char = element.jsonObject
            assertEquals(index, char["index"]!!.jsonPrimitive.int)
            assertEquals("你好中文"[index].toString(), char["char"]!!.jsonPrimitive.content)
        }

        val issues = detail["issues"]!!.jsonArray
        assertTrue(issues.size in 1..2, "problems=${issues.size}")
        val issueIndices = issues.map { it.jsonObject["index"]!!.jsonPrimitive.int }
        assertEquals(issueIndices.sorted(), issueIndices)
        issues.forEach { issue ->
            val json = issue.jsonObject
            val index = json["index"]!!.jsonPrimitive.int
            assertTrue(index in 0..3)
            assertEquals("你好中文"[index].toString(), json["char"]!!.jsonPrimitive.content)
            assertTrue(json["kind"]!!.jsonPrimitive.content in setOf("tone", "initial", "final", "fluency"))
            assertFalse(chars[index].jsonObject["ok"]!!.jsonPrimitive.boolean)
        }
        chars.forEachIndexed { index, element ->
            if (index !in issueIndices) assertTrue(element.jsonObject["ok"]!!.jsonPrimitive.boolean)
        }
    }

    @Test
    fun teacher永不回填() = runTest {
        val service = MockPendingScoreService(backgroundScope, Random(3))
        val updates = mutableListOf<ScoreUpdate>()
        backgroundScope.launch { service.updates.collect { updates += it } }
        runCurrent()

        service.submit(ScoreResult.Pending(Grader.Teacher, "teacher-1"), spec, response)
        advanceTimeBy(10_000)
        runCurrent()

        assertTrue(updates.isEmpty(), "老师批改不应该自动回填")
    }

    @Test
    fun 没有工单号不排期() = runTest {
        val service = MockPendingScoreService(backgroundScope, Random(3))
        val updates = mutableListOf<ScoreUpdate>()
        backgroundScope.launch { service.updates.collect { updates += it } }
        runCurrent()

        service.submit(ScoreResult.Pending(Grader.Remote, null), spec, response)
        advanceTimeBy(10_000)
        runCurrent()

        assertTrue(updates.isEmpty())
    }

    @Test
    fun 文本为空时仍然出分只是没有逐字标注() = runTest {
        val service = MockPendingScoreService(backgroundScope, Random(5))
        val updates = mutableListOf<ScoreUpdate>()
        backgroundScope.launch { service.updates.collect { updates += it } }
        runCurrent()

        service.submit(ScoreResult.Pending(Grader.Remote, "remote-2"), JsonObject(emptyMap()), response)
        advanceTimeBy(MOCK_REMOTE_BACKFILL_DELAY_MS + 1)
        runCurrent()

        val graded = updates.single().result as ScoreResult.Graded
        assertTrue(graded.score in 0.70..0.95)
        assertEquals(0, graded.detail!!["chars"]!!.jsonArray.size)
        assertEquals(0, graded.detail!!["issues"]!!.jsonArray.size)
    }
}
