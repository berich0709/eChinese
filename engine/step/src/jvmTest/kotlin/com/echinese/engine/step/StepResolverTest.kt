package com.echinese.engine.step

import androidx.compose.runtime.Composable
import com.echinese.core.model.content.Step
import com.echinese.engine.step.api.PayloadException
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.api.StepResolver
import com.echinese.engine.step.api.StepUiState
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

private class Fake(
    override val type: String,
    override val version: Int = 1,
    override val supportedModes: Set<StepMode> = StepMode.entries.toSet(),
    override val capabilities: Set<String> = emptySet(),
) : StepPlugin<String, String> {
    override val answerable = true
    override fun decode(payload: JsonObject): String =
        (payload["ok"] as? JsonPrimitive)?.content ?: throw PayloadException("缺少 ok")
    override fun encodeResponse(response: String) = JsonObject(mapOf("answer" to JsonPrimitive(response)))
    override fun decodeResponse(json: JsonObject) = (json["answer"] as JsonPrimitive).content
    @Composable override fun Content(payload: String, state: StepUiState<String>, host: StepHost) {}
}

class StepResolverTest {
    private val ok = JsonObject(mapOf("ok" to JsonPrimitive("y")))
    private val catalog = StepCatalog(
        steps = listOf(Fake("single_choice"), Fake("learn_only", supportedModes = setOf(StepMode.Learn)), Fake("needs_pen", capabilities = setOf("stylus"))),
        stems = emptyList(), options = emptyList(),
    )
    private fun step(type: String, version: Int = 1, payload: JsonObject = ok, fallback: List<Step> = emptyList()) =
        Step(id = "s-$type", type = type, version = version, payload = payload, fallback = fallback)

    @Test fun 已注册直接播放() {
        val r = assertIs<Resolution.Playable>(StepResolver.resolve(step("single_choice"), catalog, StepMode.Learn))
        assertEquals(false, r.degraded); assertEquals("y", r.payload)
    }

    @Test fun 未注册时按降级链播放() {
        val s = step("drag_classify", fallback = listOf(step("single_choice")))
        val r = assertIs<Resolution.Playable>(StepResolver.resolve(s, catalog, StepMode.Learn))
        assertTrue(r.degraded); assertEquals("single_choice", r.step.type)
    }

    @Test fun 版本过高视为不支持() {
        val r = assertIs<Resolution.Unsupported>(StepResolver.resolve(step("single_choice", version = 2), catalog, StepMode.Learn))
        assertTrue("version" in r.reason)
    }

    @Test fun 不支持当前模式() = assertIs<Resolution.Unsupported>(StepResolver.resolve(step("learn_only"), catalog, StepMode.Exam)).let { }
    @Test fun 缺少宿主能力() = assertIs<Resolution.Unsupported>(StepResolver.resolve(step("needs_pen"), catalog, StepMode.Learn)).let { }
    @Test fun payload不合法时降级() {
        val s = step("single_choice", payload = JsonObject(emptyMap()), fallback = listOf(step("learn_only")))
        assertEquals("learn_only", assertIs<Resolution.Playable>(StepResolver.resolve(s, catalog, StepMode.Learn)).step.type)
    }

    @Test fun 考试开考前预检() {
        val bad = StepResolver.preflight(listOf(step("single_choice"), step("unknown"), step("learn_only")), catalog)
        assertEquals(listOf("unknown", "learn_only"), bad.map { it.step.type })
    }
}
