package com.echinese.engine.scoring.rules.pending

import com.echinese.core.model.content.ScoringSpec
import com.echinese.core.model.score.Grader
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PendingRulesTest {
    private val engine = ScoringEngine(builtInRules())

    private fun score(
        rule: String,
        spec: String = "{}",
        response: String = """{"audioRef":"audio-1","durationMs":1200}""",
    ): ScoreResult = engine.score(
        ScoringSpec(rule, Json.parseToJsonElement(spec) as JsonObject),
        Json.parseToJsonElement(response) as JsonObject,
    )

    private fun pending(result: ScoreResult): ScoreResult.Pending = result as ScoreResult.Pending

    @Test
    fun remote返回待出分并带工单号() {
        val result = pending(score("remote"))
        assertEquals(Grader.Remote, result.by)
        val ticket = assertNotNull(result.ticket)
        assertTrue(ticket.startsWith("remote-"), ticket)
    }

    @Test
    fun teacher返回待出分并带工单号() {
        val result = pending(score("teacher"))
        assertEquals(Grader.Teacher, result.by)
        val ticket = assertNotNull(result.ticket)
        assertTrue(ticket.startsWith("teacher-"), ticket)
    }

    @Test
    fun 规则参数里的工单号优先() {
        val result = pending(score("remote", spec = """{"ticket":"server-ticket-42"}"""))
        assertEquals("server-ticket-42", result.ticket)
    }

    @Test
    fun 同一个作答重复判分工单号稳定() {
        val first = pending(score("teacher", spec = """{"payload":{"id":1}}"""))
        val second = pending(score("teacher", spec = """{"payload":{"id":1}}"""))
        assertEquals(first.ticket, second.ticket)
    }

    @Test
    fun 不同作答的工单号不同() {
        val first = pending(score("remote", response = """{"audioRef":"audio-1"}"""))
        val second = pending(score("remote", response = """{"audioRef":"audio-2"}"""))
        assertNotEquals(first.ticket, second.ticket)
    }

    @Test
    fun remote和teacher都注册在内置规则里() {
        assertTrue("remote" in engine.supportedRules)
        assertTrue("teacher" in engine.supportedRules)
    }
}
