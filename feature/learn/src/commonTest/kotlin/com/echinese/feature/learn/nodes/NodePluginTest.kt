package com.echinese.feature.learn.nodes

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.designsystem.slot.NodePlugin
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.LockReason
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.route.Route
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NodePluginTest {
    private val lessonPayload = buildJsonObject { put("lessonId", "ls-u3l1") }
    private val paperPayload = buildJsonObject { put("paperId", "pp-u3") }

    private val unlocked = listOf(
        "done" to NodeState.Done(3),
        "available" to NodeState.Available,
        "in_progress" to NodeState.InProgress(0.4f),
    )

    private val notOpenable = listOf(
        "locked_prerequisite" to NodeState.Locked(LockReason.Prerequisite),
        "locked_entitlement" to NodeState.Locked(LockReason.NoEntitlement(listOf("of-hsk2"))),
        "locked_not_yet" to NodeState.Locked(LockReason.NotYet(1_796_000_000_000)),
        "unknown" to NodeState.Unknown,
    )

    private fun node(type: String, payload: JsonObject = JsonObject(emptyMap())): Node = Node(
        id = "node-$type",
        type = type,
        title = LocalizedText.of("id" to "Judul", "en" to "Title", "zh" to "标题"),
        payload = payload,
    )

    private fun assertRoute(plugin: NodePlugin, type: String, payload: JsonObject, route: Route?) {
        unlocked.forEach { (name, state) ->
            assertEquals(route, plugin.open("hsk2", node(type, payload), state), "$type / $name")
        }
        notOpenable.forEach { (name, state) ->
            assertNull(plugin.open("hsk2", node(type, payload), state), "$type / $name")
        }
    }

    @Test
    fun everyNodeOpensTheExpectedRouteForEveryState() {
        val lessonRoute = Route.LessonRoute("hsk2", "node-lesson", "ls-u3l1")
        val reviewRoute = Route.LessonRoute("hsk2", "node-review", "ls-u3l1")
        val paperRoute = Route.PaperRoute("pp-u3")

        assertRoute(LessonNode, "lesson", lessonPayload, lessonRoute)
        assertRoute(ReviewNode, "review", lessonPayload, reviewRoute)
        assertRoute(CheckpointNode, "checkpoint", paperPayload, paperRoute)
        assertRoute(PaperNode, "paper", paperPayload, paperRoute)
        // 里程碑暂不支持领取宝箱：任何状态都不跳转。
        assertRoute(MilestoneNode, "milestone", JsonObject(emptyMap()), null)
    }

    @Test
    fun missingOrWrongPayloadDoesNotOpen() {
        val missing = JsonObject(emptyMap())
        unlocked.forEach { (name, state) ->
            assertNull(LessonNode.open("hsk2", node("lesson", missing), state), "lesson 缺 lessonId / $name")
            assertNull(ReviewNode.open("hsk2", node("review", missing), state), "review 缺 lessonId / $name")
            assertNull(CheckpointNode.open("hsk2", node("checkpoint", missing), state), "checkpoint 缺 paperId / $name")
            assertNull(PaperNode.open("hsk2", node("paper", missing), state), "paper 缺 paperId / $name")
        }
        val numeric = buildJsonObject { put("lessonId", 42) }
        assertNull(LessonNode.open("hsk2", node("lesson", numeric), NodeState.Available))
    }

    @Test
    fun nodeTypesMatchRegistryKeys() {
        assertEquals("lesson", LessonNode.type)
        assertEquals("review", ReviewNode.type)
        assertEquals("checkpoint", CheckpointNode.type)
        assertEquals("paper", PaperNode.type)
        assertEquals("milestone", MilestoneNode.type)
    }

    @Test
    fun nodeStringsAreComplete() {
        assertTrue(NodeStrings.problems().isEmpty(), NodeStrings.problems().joinToString())
    }
}
