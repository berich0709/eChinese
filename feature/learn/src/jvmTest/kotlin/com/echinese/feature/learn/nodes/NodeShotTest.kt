package com.echinese.feature.learn.nodes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.slot.NodePlugin
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.Registry
import com.echinese.core.model.content.Course
import com.echinese.core.model.content.LockReason
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import com.echinese.feature.learn.layout.path.PathLayout
import com.echinese.feature.learn.layout.path.PathStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test

/**
 * L-03 截图：
 * - nodes_all_states：五种节点 × 完成 / 当前 / 锁定；
 * - learn_path：真实 PathLayout + Mock 课程树 + 五个真实节点插件。
 * 动效用 Reduced，避免呼吸环在截图里停在不同帧。
 */
@OptIn(ExperimentalTestApi::class)
class NodeShotTest {
    private val allNodes: List<NodePlugin> = listOf(
        LessonNode,
        ReviewNode,
        CheckpointNode,
        PaperNode,
        MilestoneNode,
    )

    private fun node(
        id: String,
        type: String,
        title: String,
        parentId: String? = null,
        order: Int = 0,
        payload: JsonObject = JsonObject(emptyMap()),
        zh: String = title,
    ) = Node(
        id = id,
        type = type,
        parentId = parentId,
        order = order,
        title = LocalizedText.of("id" to title, "en" to title, "zh" to zh),
        payload = payload,
    )

    private fun lessonPayload(id: String) = buildJsonObject { put("lessonId", id) }
    private fun paperPayload(id: String) = buildJsonObject { put("paperId", id) }

    private fun shot(name: String, content: @Composable () -> Unit) =
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        tokens = Skins.byId("jade"),
                        strings = Strings("id", listOf(NodeStrings, PathStrings)),
                        motion = MotionLevel.Reduced,
                    ) {
                        content()
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }

    @Test
    fun nodesAllStates() = shot("nodes_all_states") {
        val t = LocalTokens.current
        val states = listOf(NodeState.Done(3), NodeState.Available, NodeState.Locked(LockReason.Prerequisite))
        Column(
            Modifier
                .fillMaxSize()
                .background(t.colors.bg)
                .padding(horizontal = 12.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(
                LessonNode to node("shot-lesson", "lesson", "Memesan", payload = lessonPayload("ls-u3l3")),
                ReviewNode to node("shot-review", "review", "Ulasan", payload = lessonPayload("ls-u3l5")),
                CheckpointNode to node("shot-checkpoint", "checkpoint", "Uji unit", payload = paperPayload("pp-u3")),
                PaperNode to node("shot-paper", "paper", "Ujian", payload = paperPayload("pp-u4")),
                MilestoneNode to node("shot-milestone", "milestone", "Peti"),
            ).forEach { (plugin, item) ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Top,
                ) {
                    states.forEach { state ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                            plugin.PathNode(item, state) {}
                        }
                    }
                }
            }
        }
    }

    @Test
    fun learnPath() = shot("learn_path") {
        val t = LocalTokens.current
        val tree = NodeTree(
            courseId = "hsk2",
            nodes = listOf(
                Node(
                    id = "u3",
                    type = "group",
                    order = 3,
                    title = LocalizedText.of("id" to "Di restoran", "en" to "At the restaurant", "zh" to "在饭馆"),
                    payload = buildJsonObject {
                        put("unitNo", 3)
                        put("section", 1)
                        put("hanzi", "在饭馆")
                    },
                ),
                node("u3l1", "lesson", "Kosakata", "u3", 0, lessonPayload("ls-u3l1")),
                node("u3l2", "lesson", "Pola kalimat", "u3", 1, lessonPayload("ls-u3l2")),
                node("u3l3", "lesson", "Memesan", "u3", 2, lessonPayload("ls-u3l3"), zh = "点菜"),
                node("u3c1", "milestone", "Peti", "u3", 3),
                node("u3l5", "review", "Ulasan", "u3", 4, lessonPayload("ls-u3l5")),
                node("u3t", "checkpoint", "Uji unit", "u3", 5, paperPayload("pp-u3")),
                node("u3p", "paper", "Ujian", "u3", 6, paperPayload("pp-u3p")),
                Node(
                    id = "u4",
                    type = "group",
                    order = 4,
                    title = LocalizedText.of("id" to "Belanja", "en" to "Shopping", "zh" to "购物"),
                    payload = buildJsonObject {
                        put("unitNo", 4)
                        put("section", 1)
                    },
                ),
                node("u4l1", "lesson", "Kosakata", "u4", 0, lessonPayload("ls-u4l1")),
            ),
            states = mapOf(
                "u3l1" to NodeState.Done(3),
                "u3l2" to NodeState.Done(2),
                "u3l3" to NodeState.Available,
                "u3c1" to NodeState.Locked(LockReason.Prerequisite),
                "u3l5" to NodeState.Locked(LockReason.Prerequisite),
                "u3t" to NodeState.Locked(LockReason.NoEntitlement(listOf("of-hsk2"))),
                "u3p" to NodeState.Locked(LockReason.Prerequisite),
                "u4l1" to NodeState.Locked(LockReason.NotYet(1_796_000_000_000)),
            ),
        )
        val course = Course(
            id = "hsk2",
            subjectId = "hsk",
            kind = "main",
            layout = "path",
            title = LocalizedText.of("id" to "HSK 2", "en" to "HSK 2", "zh" to "HSK 2"),
        )
        Box(Modifier.fillMaxSize().background(t.colors.bg)) {
            PathLayout.Layout(course, tree, Registry(allNodes)) {}
        }
    }
}
